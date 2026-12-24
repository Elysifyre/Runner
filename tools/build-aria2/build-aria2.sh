#!/usr/bin/env bash
# Cross-compile aria2c for Android (static, no OpenSSL 3 provider dependency).
#
# Usage:
#   ANDROID_NDK_HOME=/path/to/ndk ./build-aria2.sh [abi ...]
#
# Output: ./out/<abi>/aria2c  (ELF, static deps; copy to
#         app/src/main/jniLibs/<abi>/libaria2c.so)
#
# Why OpenSSL 1.1.1w: the OpenSSL 3.x static builds fail on Android with
#   OSSL_PROVIDER_load 'legacy' failed
# (see docs/PLAN.md §1.2). 1.1.1w has no provider mechanism.
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
# shellcheck source=versions.env
. "$HERE/versions.env"

: "${ANDROID_NDK_HOME:?ANDROID_NDK_HOME must point at the Android NDK}"
ABIS="${*:-$ANDROID_ABIS}"

WORK="${WORK:-$HERE/.work}"
OUT="${OUT:-$HERE/out}"
SRC="$WORK/src"
PREFIX="$WORK/prefix"
mkdir -p "$SRC" "$PREFIX" "$OUT"

HOST_TAG=linux-x86_64
case "$(uname -s)" in
  Darwin) HOST_TAG=darwin-x86_64 ;;
esac
TOOLCHAIN="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/$HOST_TAG"
export PATH="$TOOLCHAIN/bin:$PATH"

fetch() { # url dest
  [ -f "$2" ] || curl -fL --retry 3 -o "$2" "$1"
}

echo "== fetch sources =="
# zlib.net serves old releases under /fossils/; c-ares is only published on GitHub.
fetch "https://www.openssl.org/source/openssl-$OPENSSL_VERSION.tar.gz" "$SRC/openssl.tar.gz"
fetch "https://github.com/libexpat/libexpat/releases/download/R_2_5_0/expat-$LIBEXPAT_VERSION.tar.bz2" "$SRC/expat.tar.bz2"
fetch "https://zlib.net/fossils/zlib-$ZLIB_VERSION.tar.gz" "$SRC/zlib.tar.gz"
fetch "https://github.com/c-ares/c-ares/releases/download/v$CARES_VERSION/c-ares-$CARES_VERSION.tar.gz" "$SRC/cares.tar.gz"
fetch "https://libssh2.org/download/libssh2-$LIBSSH2_VERSION.tar.bz2" "$SRC/libssh2.tar.bz2"
fetch "https://github.com/aria2/aria2/releases/download/release-$ARIA2_VERSION/aria2-$ARIA2_VERSION.tar.gz" "$SRC/aria2.tar.gz"

for t in openssl expat zlib cares libssh2 aria2; do
  d="$SRC/$t"
  [ -d "$d" ] || { mkdir -p "$d"; tar -xf "$SRC/$t.tar."* -C "$d" --strip-components=1; }
done

# Each ABI builds in its own copy of the sources: the configure/make steps write
# per-target objects, and sharing one tree would make the second ABI link the
# first ABI's objects.
for abi in $ABIS; do
  case "$abi" in
    arm64-v8a)   HOST=aarch64-linux-android;   OPENSSL_TARGET=android-arm64 ;;
    x86_64)      HOST=x86_64-linux-android;    OPENSSL_TARGET=android-x86_64 ;;
    armeabi-v7a) HOST=armv7a-linux-androideabi; OPENSSL_TARGET=android-arm ;;
    x86)         HOST=i686-linux-android;      OPENSSL_TARGET=android-x86 ;;
    *) echo "unknown abi $abi" >&2; exit 1 ;;
  esac
  A="$WORK/abi-$abi"
  B="$A/src"
  P="$PREFIX/$abi"
  mkdir -p "$B" "$P"
  for t in openssl expat zlib cares libssh2 aria2; do
    [ -d "$B/$t" ] || cp -r "$SRC/$t" "$B/$t"
  done
  # Release tarballs ship generated autotools files; their timestamps can make make
  # try to re-run aclocal-1.16, which the runner does not have. Touching the outputs
  # marks them up to date.
  for f in $(find "$B" -name aclocal.m4 -o -name configure -o -name 'Makefile.in' -o -name 'config.h.in' -o -name 'aclocal.m4' 2>/dev/null); do
    touch "$f"
  done
  CC="$TOOLCHAIN/bin/${HOST}${ANDROID_API}-clang"
  CXX="$TOOLCHAIN/bin/${HOST}${ANDROID_API}-clang++"
  export AR="$TOOLCHAIN/bin/llvm-ar" RANLIB="$TOOLCHAIN/bin/llvm-ranlib" STRIP="$TOOLCHAIN/bin/llvm-strip"
  export CC CXX

  echo "== [$abi] openssl $OPENSSL_VERSION =="
  ( cd "$B/openssl" && ./Configure no-shared no-tests "$OPENSSL_TARGET" \
      -D__ANDROID_API__="$ANDROID_API" --prefix="$P" >/dev/null && \
    make -j"$(nproc)" >/dev/null && make install_sw >/dev/null )

  echo "== [$abi] expat $LIBEXPAT_VERSION =="
  ( cd "$B/expat" && ./configure --host="$HOST" --prefix="$P" --disable-shared --without-docbook >/dev/null && \
    make -j"$(nproc)" >/dev/null && make install >/dev/null )

  echo "== [$abi] zlib $ZLIB_VERSION =="
  ( cd "$B/zlib" && CC="$CC" ./configure --prefix="$P" --static >/dev/null && \
    make -j"$(nproc)" >/dev/null && make install >/dev/null )

  echo "== [$abi] c-ares $CARES_VERSION =="
  ( cd "$B/cares" && ./configure --host="$HOST" --prefix="$P" --disable-shared >/dev/null && \
    make -j"$(nproc)" >/dev/null && make install >/dev/null )

  echo "== [$abi] libssh2 $LIBSSH2_VERSION =="
  ( cd "$B/libssh2" && ./configure --host="$HOST" --prefix="$P" --disable-shared >/dev/null && \
    make -j"$(nproc)" >/dev/null && make install >/dev/null )

  echo "== [$abi] aria2 $ARIA2_VERSION =="
  # The release tarball ships a generated `configure`; no autoreconf needed.
  ( cd "$B/aria2" && ./configure --host="$HOST" \
      --disable-nls --without-gnutls --with-openssl \
      --without-sqlite3 --without-libxml2 --with-libexpat \
      --with-libcares --with-libz --with-libssh2 \
      CXXFLAGS="-Os" CFLAGS="-Os" CPPFLAGS="-fPIE" \
      LDFLAGS="-fPIE -pie -L$P/lib -static-libstdc++" \
      PKG_CONFIG_LIBDIR="$P/lib/pkgconfig" >/dev/null && \
    make -j"$(nproc)" >/dev/null && \
    cp src/aria2c "$OUT/$abi" && \
    "$STRIP" "$OUT/$abi" )

  echo "== [$abi] done: $(ls -l "$OUT/$abi" | awk '{print $5}') bytes"
done

echo "== all done =="
ls -l "$OUT"
