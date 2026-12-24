# tools/build-aria2

Cross-compiles `aria2c` for Android with **OpenSSL 1.1.1w** and uploads the
stripped binaries.

## Why OpenSSL 1.1.1w and not 3.x

The community OpenSSL 3.x static builds fail on Android at startup:

```
Exception: [Platform.cc:125] errorCode=1 OSSL_PROVIDER_load 'legacy' failed.
```

OpenSSL 3.x loads the `legacy` provider as a runtime module; in a statically
linked Android executable that module is not there. OpenSSL 1.1.1w has no
provider mechanism, so it does not hit this. See `docs/PLAN.md` §1.2.

## Versions

`versions.env` pins everything: aria2 1.37.0, OpenSSL 1.1.1w, expat 2.5.0,
zlib 1.3, c-ares 1.34.9, libssh2 11.0, NDK r27c (27.3.13750724), API 33,
ABIs `arm64-v8a` and `x86_64`.

## Status

The `build-aria2` workflow is **green**: its `aria2c-android` artifact produced
the `arm64-v8a` and `x86_64` binaries committed at
`app/src/main/jniLibs/<abi>/libaria2c.so`, and a real-device download through
Runner succeeded with them (see `docs/PLAN.md` §3.2).

## Run it

### GitHub Actions (the supported path)

Workflow: `.github/workflows/build-aria2.yml`.

1. Push the tag / branch, or run the **build-aria2** workflow manually from the
   Actions tab (`workflow_dispatch`).
2. Download the `aria2c-android` artifact.
3. Copy the binaries into the app:

   ```
   app/src/main/jniLibs/arm64-v8a/libaria2c.so  <- out/arm64-v8a
   app/src/main/jniLibs/x86_64/libaria2c.so     <- out/x86_64
   ```

### Locally (Linux or macOS; Windows needs Git Bash + make)

```bash
ANDROID_NDK_HOME=/path/to/ndk-r27c tools/build-aria2/build-aria2.sh
# or one ABI only:  tools/build-aria2/build-aria2.sh arm64-v8a
```

Output goes to `tools/build-aria2/out/<abi>`.

> On this Windows machine `make` is not installed (Git Bash has `nproc` and
> `perl` but no `make`), so the local build is not available; use the workflow.

## What the script builds

- OpenSSL: `no-shared no-tests <android target> -D__ANDROID_API__=33`
- expat, c-ares, libssh2: `--disable-shared`
- zlib: `--static`
- aria2: `--disable-nls --without-gnutls --with-openssl --without-sqlite3
  --without-libxml2 --with-libexpat --with-libcares --with-libz --with-libssh2`,
  `-fPIE -pie`, `-static-libstdc++`, then `llvm-strip`

Each ABI builds in its own source copy (`tools/build-aria2/.work/abi-<abi>`)
so one ABI's object files cannot leak into the next.

## Result size

Reference (devgianlu/aria2-android OpenSSL 3.x builds, before stripping):
arm64 ~69 MB, x86_64 ~68 MB. After `llvm-strip` expect a good deal less.
