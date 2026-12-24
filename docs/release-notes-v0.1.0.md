## Runner v0.1.0

The first public release of **Runner** — a professional, open-source Android downloader
powered by [aria2](https://aria2.github.io/) and the COUI 2.3.0 (ColorOS 17) UI.

### What's in this release

- **aria2 1.37.0** engine bundled as `libaria2c.so` (`arm64-v8a` + `x86_64`)
- HTTP(S) / FTP direct downloads
- Download list with progress, speed and per-task pause / resume / remove
- A **Completed** page: save a finished file into the public `Downloads` folder, delete it
- Foreground service with a notification (progress, pause-all / resume-all, stop)
- COUI 2.3.0 UI (ColorOS 17 look; material blur, light/dark themes), English + 简体中文
- Signed release APK (min SDK 33, target SDK 37)

### Files

| File | Description |
| --- | --- |
| `app-release.apk` | Signed release APK (install it) |
| `LICENSE` | Runner's licence, GPL-3.0-or-later |
| `NOTICE` | Third-party notices (aria2, OpenSSL, libssh2, c-ares, libexpat, zlib, COUI) |

### Requirements

Android 13+ (API 33). `arm64-v8a` and `x86_64` devices.

### Licence / source availability (GPL)

Runner is licensed under **GPL-3.0-or-later**. It bundles **aria2 1.37.0**, which is
GPL-2.0-or-later, from the **unmodified** upstream release tarball:

- aria2 source: https://github.com/aria2/aria2/archive/refs/tags/release-1.37.0.tar.gz
- aria2 project: https://github.com/aria2/aria2

The exact build is reproducible with the scripts in this repository
(`tools/build-aria2/build-aria2.sh`, pinned versions in `tools/build-aria2/versions.env`)
and the `build-aria2` GitHub Actions workflow (NDK r27c, OpenSSL 1.1.1w).
See `NOTICE` and `docs/OPEN-SOURCE.md` for the full licence table.

### Known notes

- v0.1 supports direct URI downloads (HTTP/HTTPS/FTP). `.torrent` / Metalink files,
  file renaming, copy-link and error-state retry are planned for v0.2.
- The release ABIs are `arm64-v8a` and `x86_64` only.
