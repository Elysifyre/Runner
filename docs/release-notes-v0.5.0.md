## Runner v0.5.0

The fifth release of **Runner** — the aria2-powered Android downloader with the COUI 2.3.0
(ColorOS 17) UI. This one is about knowing what is going on: a notification per download,
clearer failure messages, and an engine that gets itself back up.

### What's new

- **Per-task notifications** — every download that starts gets its own progress notification
  (name, bytes done / total, speed, progress bar) on a silent channel; when it finishes or
  fails, that notification turns into a one-off alert (separate channel, so only results make
  a sound). Settings → *Per-task notifications* turns it off.
- **Notification permission** — Runner asks for `POST_NOTIFICATIONS` on first launch
  (Android 13+), which those notifications need.
- **Failure hints** — a failed download now says what kind of problem it is — network, not
  found on the server, could not write the file, the server refused the request, damaged file —
  above aria2's own message, on the card and in the details dialog. Unknown error codes only
  show aria2's message.
- **Engine self-healing** — if aria2c dies while Runner's service is alive it is restarted
  (5 s backoff, doubling, 60 s cap); if the random RPC port has been taken by another app,
  Runner picks a new one and retries instead of failing to start.
- **Share / open a `.torrent` or Metalink file** — sharing one from a file manager, or opening
  it with Runner, queues it straight away, like the shared link added in v0.4.

### Files

| File | Description |
| --- | --- |
| `app-release.apk` | Signed release APK (install it) |
| `LICENSE` | Runner's licence, GPL-3.0-or-later |
| `NOTICE` | Third-party notices (aria2, OpenSSL, libssh2, c-ares, libexpat, zlib, COUI) |

### Requirements

Android 13+ (API 33), `arm64-v8a` / `x86_64`. Upgrading from v0.1–v0.4 keeps your data
(`versionCode` 4 → 5).

### Notes

- Per-task notifications carry no per-task buttons yet: pause-all / resume-all / stop stay on
  the summary notification.
- Only `application/x-bittorrent` and `application/metalink4+xml` are claimed for `.torrent` /
  Metalink sharing, so Runner does not show up for generic `application/octet-stream` shares.
- Verified on a real device (Realme RMX3366, Android 14): a 17 MB download under a 512 KB/s cap
  shows a per-task notification next to the summary one and an alert on completion; turning the
  setting off removes the per-task ones; a killed aria2c comes back in about a second, and a
  deliberately occupied RPC port is replaced (46777 → 47791) without losing the speed cap.

### Licence / source availability (GPL)

Runner is licensed under **GPL-3.0-or-later**. It bundles **aria2 1.37.0**, which is
GPL-2.0-or-later, from the **unmodified** upstream release tarball:

- aria2 source: https://github.com/aria2/aria2/archive/refs/tags/release-1.37.0.tar.gz
- aria2 project: https://github.com/aria2/aria2

The exact build is reproducible with the scripts in this repository
(`tools/build-aria2/build-aria2.sh`, pinned versions in `tools/build-aria2/versions.env`)
and the `build-aria2` GitHub Actions workflow (NDK r27c, OpenSSL 1.1.1w).
See `NOTICE` and `docs/OPEN-SOURCE.md` for the full licence table.
