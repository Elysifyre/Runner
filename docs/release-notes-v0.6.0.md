## Runner v0.6.0

The sixth release of **Runner** — the aria2-powered Android downloader with the COUI 2.3.0
(ColorOS 17) UI. This one is about controlling the queue, one download at a time — and about a
crash that v0.5 could hit when a download changed state mid-poll.

### What's new

- **Per-task notification buttons** — a running download's notification now has *Pause* (or
  *Resume* when paused) and *Remove*, so a single task can be handled without opening the app.
- **Queue order** — a waiting download has up/down buttons on its card; they call
  `aria2.changePosition` to move it one place in the queue.
- **Per-task speed limit** — open a task's details → *Speed limit* and pick a cap (Unlimited,
  256 KB/s, 512 KB/s, 1 / 2 / 5 MB/s). It is `aria2.changeOption` `max-download-limit`, applied
  to that download on top of the global cap, read back from aria2 when the dialog opens.
- **Notifications are blocked** — if the notification permission was denied, Settings now says
  so and links to the system screen that can give it back.
- **No more duplicate-key crash** — aria2's active/waiting/stopped lists are three separate
  RPC calls, so a download that failed or finished between them came back twice; the list
  keyed by gid then threw `Key "…" was already used` and took the app (and the engine) down.
  The three lists are merged with one gid per section now, and the list keys carry the section.
- **Quieter notifications** — a poll that changes nothing no longer re-posts the notification.

### Files

| File | Description |
| --- | --- |
| `app-release.apk` | Signed release APK (install it) |
| `LICENSE` | Runner's licence, GPL-3.0-or-later |
| `NOTICE` | Third-party notices (aria2, OpenSSL, libssh2, c-ares, libexpat, zlib, COUI) |

### Requirements

Android 13+ (API 33), `arm64-v8a` / `x86_64`. Upgrading from v0.1–v0.5 keeps your data
(`versionCode` 5 → 6).

### Notes

- The notification actions are wired to the same service the summary notification uses; on the
  test device the shade never reaches an idle state for `uiautomator`, so the button *tap*
  itself was checked through `dumpsys notification` (titles + `startService` PendingIntents)
  rather than by a scripted click.
- Verified on a real device (Realme RMX3366, Android 14): a download that fails mid-poll no
  longer crashes; a paused download offers Resume/Remove in its notification; moving a waiting
  download changes aria2's queue order; a per-task cap shows up in `aria2.getOption`; revoking
  the notification permission makes the Settings row appear and open the system screen.

### Licence / source availability (GPL)

Runner is licensed under **GPL-3.0-or-later**. It bundles **aria2 1.37.0**, which is
GPL-2.0-or-later, from the **unmodified** upstream release tarball:

- aria2 source: https://github.com/aria2/aria2/archive/refs/tags/release-1.37.0.tar.gz
- aria2 project: https://github.com/aria2/aria2

The exact build is reproducible with the scripts in this repository
(`tools/build-aria2/build-aria2.sh`, pinned versions in `tools/build-aria2/versions.env`)
and the `build-aria2` GitHub Actions workflow (NDK r27c, OpenSSL 1.1.1w).
See `NOTICE` and `docs/OPEN-SOURCE.md` for the full licence table.
