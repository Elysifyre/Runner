## Runner v0.4.0

The fourth release of **Runner** — the aria2-powered Android downloader with the COUI 2.3.0
(ColorOS 17) UI. This one closes the two settings that were still on the roadmap and adds a way
to hand a link straight to Runner from a browser.

### What's new

- **Share → Runner** — share a link from a browser or any other app and Runner opens the add
  dialog with the link already filled in. If the shared text is not a bare link
  ("look at this: https://…") the first supported link is picked out of it. Magnet links work
  the same way.
- **Speed limit** — Settings → *Speed limit* caps the total download speed (Unlimited,
  256 KB/s, 512 KB/s, 1 MB/s, 2 MB/s, 5 MB/s).
- **Parallel downloads** — Settings → *Parallel downloads* chooses how many tasks aria2 runs at
  the same time (1–5).
- Both limits are pushed to the running engine with `aria2.changeGlobalOption`, so a change
  reaches the downloads already in flight — no restart, nothing to re-add. They are also written
  into `aria2.conf`, so they survive an engine restart or a reboot.

### Files

| File | Description |
| --- | --- |
| `app-release.apk` | Signed release APK (install it) |
| `LICENSE` | Runner's licence, GPL-3.0-or-later |
| `NOTICE` | Third-party notices (aria2, OpenSSL, libssh2, c-ares, libexpat, zlib, COUI) |

### Requirements

Android 13+ (API 33), `arm64-v8a` / `x86_64`. Upgrading from v0.1–v0.3 keeps your data
(`versionCode` 3 → 4).

### Notes

- Still planned: per-task notifications.
- Verified on a real device (Realme RMX3366, Android 14): a shared link lands in the add dialog
  pre-filled; a 5 MB/s cap shows up as `max-overall-download-limit=5120K` in `aria2.conf`, and
  switching the cap to 512 KB/s while a download is running is reported by
  `aria2.getGlobalOption` as `524288` bytes/s without restarting the engine.

### Licence / source availability (GPL)

Runner is licensed under **GPL-3.0-or-later**. It bundles **aria2 1.37.0**, which is
GPL-2.0-or-later, from the **unmodified** upstream release tarball:

- aria2 source: https://github.com/aria2/aria2/archive/refs/tags/release-1.37.0.tar.gz
- aria2 project: https://github.com/aria2/aria2

The exact build is reproducible with the scripts in this repository
(`tools/build-aria2/build-aria2.sh`, pinned versions in `tools/build-aria2/versions.env`)
and the `build-aria2` GitHub Actions workflow (NDK r27c, OpenSSL 1.1.1w).
See `NOTICE` and `docs/OPEN-SOURCE.md` for the full licence table.
