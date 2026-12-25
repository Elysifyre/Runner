## Runner v0.3.0

The third release of **Runner** — the aria2-powered Android downloader with the COUI 2.3.0
(ColorOS 17) UI. This one rounds out the task list: Metalink, renaming a download before it
finishes, a details view, and two background-life improvements.

### What's new

- **Metalink** — the add dialog's file picker now accepts `.meta4` / `.metalink` documents as
  well as `.torrent` files (it sniffs the content: a bencoded dictionary is a torrent, an XML
  document with a `<metalink>` root is a Metalink). A Metalink may describe several files;
  aria2 queues them all.
- **Rename before it finishes** — tap a waiting or paused download → *Rename*. Runner renames
  the partial file **and** its `*.aria2` control file, then asks aria2 for the new `out`
  option, so the download resumes where it was instead of starting over.
- **Details** — tapping a task opens a dialog with everything aria2 knows: status, size, speed,
  connections, full path, source link and the full error message (cards truncate them).
- **Battery optimisation** — Settings has a row that opens the system exemption dialog (with a
  fallback to the app list), and it updates itself once the exemption is granted.
- **Resume after a reboot** — a `BOOT_COMPLETED` receiver brings the engine back when the
  aria2 session still holds unfinished downloads (an empty session starts nothing, so there is
  no stray notification).

### Files

| File | Description |
| --- | --- |
| `app-release.apk` | Signed release APK (install it) |
| `LICENSE` | Runner's licence, GPL-3.0-or-later |
| `NOTICE` | Third-party notices (aria2, OpenSSL, libssh2, c-ares, libexpat, zlib, COUI) |

### Requirements

Android 13+ (API 33), `arm64-v8a` / `x86_64`. Upgrading from v0.1/v0.2 keeps your data
(`versionCode` 2 → 3).

### Notes

- The reboot path is the one thing that could not be automated-tested here: `BOOT_COMPLETED`
  is a protected broadcast, so `adb shell am broadcast` cannot send it; it needs a real reboot.
  Android 15+ may also refuse a `dataSync` foreground service from a boot broadcast — Runner
  logs that and simply skips the auto-resume in that case.
- Still planned: speed-limit and parallel-downloads settings, per-task notifications.

### Licence / source availability (GPL)

Runner is licensed under **GPL-3.0-or-later**. It bundles **aria2 1.37.0**, which is
GPL-2.0-or-later, from the **unmodified** upstream release tarball:

- aria2 source: https://github.com/aria2/aria2/archive/refs/tags/release-1.37.0.tar.gz
- aria2 project: https://github.com/aria2/aria2

The exact build is reproducible with the scripts in this repository
(`tools/build-aria2/build-aria2.sh`, pinned versions in `tools/build-aria2/versions.env`)
and the `build-aria2` GitHub Actions workflow (NDK r27c, OpenSSL 1.1.1w).
See `NOTICE` and `docs/OPEN-SOURCE.md` for the full licence table.
