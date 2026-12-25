## Runner v0.2.0

The second release of **Runner** — the aria2-powered Android downloader with the COUI 2.3.0
(ColorOS 17) UI. This one closes the v0.2 backlog: BitTorrent files, a failed-download list
with retry, copy link, and a rename step when saving a finished file.

### What's new

- **`.torrent` files** — "Add download" now has a *Choose .torrent file* action (system file
  picker → `aria2.addTorrent`). Magnet links keep working as before.
- **Failed downloads are visible** — a *Failed* section on the Downloads page shows aria2's
  error message, with **retry**, **copy link** and **remove**.
- **Retry** — drops the old error record and queues the same URI again.
- **Copy link** — on running, failed and finished tasks (snackbar confirms).
- **Save as…** — "Save to Downloads" asks for the file name first, so a finished file can be
  renamed on its way into the public Downloads folder.
- **Torrents finish** — `seed-time=0`, so a completed torrent/magnet stops seeding and reaches
  *Completed* instead of sitting in *active* forever.
- **Unfinished downloads come back** — a cold start restarts the engine when aria2's session
  still holds tasks (paused/running ones reappear; an empty session starts nothing).
- **Real engine version** — Settings → Engine reads `aria2.getVersion` instead of a constant.
- Tidier aria2 result list: `removed` records are pruned; a task without a file yet shows the
  last URI segment instead of its GID.

### Files

| File | Description |
| --- | --- |
| `app-release.apk` | Signed release APK (install it) |
| `LICENSE` | Runner's licence, GPL-3.0-or-later |
| `NOTICE` | Third-party notices (aria2, OpenSSL, libssh2, c-ares, libexpat, zlib, COUI) |

### Requirements

Android 13+ (API 33), `arm64-v8a` / `x86_64`. Upgrading from v0.1.0 keeps your data
(`versionCode` 1 → 2).

### Still planned (v0.3)

Metalink, renaming a download *before* it finishes (`aria2.changeOption`), a "download details"
view, and battery-optimisation / boot keep-alive.

### Licence / source availability (GPL)

Runner is licensed under **GPL-3.0-or-later**. It bundles **aria2 1.37.0**, which is
GPL-2.0-or-later, from the **unmodified** upstream release tarball:

- aria2 source: https://github.com/aria2/aria2/archive/refs/tags/release-1.37.0.tar.gz
- aria2 project: https://github.com/aria2/aria2

The exact build is reproducible with the scripts in this repository
(`tools/build-aria2/build-aria2.sh`, pinned versions in `tools/build-aria2/versions.env`)
and the `build-aria2` GitHub Actions workflow (NDK r27c, OpenSSL 1.1.1w).
See `NOTICE` and `docs/OPEN-SOURCE.md` for the full licence table.
