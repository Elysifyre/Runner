## Runner v0.7.0

The seventh release of **Runner** — the aria2-powered Android downloader with the COUI 2.3.0
(ColorOS 17) UI. This one closes the last item on the roadmap (search) and adds the settings
that make a downloader fit a network: a proxy, a User-Agent, Referer and Cookie, and BitTorrent
seeding time and trackers.

### What's new

- **Search** — both the Downloads and Completed pages have a COUI search bar (top-bar search
  with the results view). It matches the task's name or link, ignoring case; a query with no
  matches says so instead of showing an empty list.
- **Several links at once** — the add dialog takes one link per line (or separated by spaces)
  and queues each of them separately.
- **Clear in one go** — *Clear* on the Failed header and the bin icon on the Completed page
  remove the whole list after a confirmation.
- **Network settings** — Settings → *Network*: an HTTP proxy (`all-proxy`), *User-Agent*,
  *Referer* and *Cookie*. They are written into `aria2.conf` and the engine is restarted so the
  new configuration takes effect (aria2 saves its session first, so downloads continue).
  The proxy is validated against aria2's own format — aria2 speaks HTTP proxies only, and a
  `socks5://` value would otherwise stop the engine from starting at all.
- **BitTorrent settings** — Settings → *BitTorrent*: seeding time (none / 5 / 30 / 60 minutes,
  `seed-time`) and a tracker list (`bt-tracker`).
- **Share `.torrent` files reported as `application/octet-stream`** — some file managers label
  them that way; Runner now shows up for those too and checks the content before queueing
  (anything that is not a torrent or a Metalink is refused with a message). Sharing several
  files at once (`ACTION_SEND_MULTIPLE`) is wired up as well.
- **Download folder explanation** — tapping the download folder row now explains why Runner
  cannot use an arbitrary folder (Android scoped storage, aria2 needs a real path) and points
  to the Completed page for saving files to the public Downloads folder.

### Files

| File | Description |
| --- | --- |
| `app-release.apk` | Signed release APK (install it) |
| `LICENSE` | Runner's licence, GPL-3.0-or-later |
| `NOTICE` | Third-party notices (aria2, OpenSSL, libssh2, c-ares, libexpat, zlib, COUI) |

### Requirements

Android 13+ (API 33), `arm64-v8a` / `x86_64`. Upgrading from v0.1–v0.6 keeps your data
(`versionCode` 6 → 7).

### Notes

- Changing a network or BitTorrent setting restarts the engine: downloads resume from the
  session, but their connections reconnect.
- The proxy must be an HTTP proxy (`[http://][user:password@]host[:port]`); SOCKS is not
  supported by aria2. `User-Agent`, `Referer`, `Cookie` and the tracker list are passed through
  as typed.
- Search looks at the task name and link only.
- Verified on a real device (Realme RMX3366, Android 14): two links added in one go both ended
  up in the Failed section; a search for `a.zip` narrowed the list to that one task; clearing
  the Failed section and the Completed list emptied both; a shared `application/octet-stream`
  torrent was queued; a proxy of `http://127.0.0.1:8080` came back from `aria2.getGlobalOption`
  and disappeared again when cleared; seeding time `30` showed up in `aria2.conf`.
  (`ACTION_SEND_MULTIPLE` could not be driven from adb — `am` cannot build a Uri-list extra —
  so it was reviewed rather than exercised.)

### Licence / source availability (GPL)

Runner is licensed under **GPL-3.0-or-later**. It bundles **aria2 1.37.0**, which is
GPL-2.0-or-later, from the **unmodified** upstream release tarball:

- aria2 source: https://github.com/aria2/aria2/archive/refs/tags/release-1.37.0.tar.gz
- aria2 project: https://github.com/aria2/aria2

The exact build is reproducible with the scripts in this repository
(`tools/build-aria2/build-aria2.sh`, pinned versions in `tools/build-aria2/versions.env`)
and the `build-aria2` GitHub Actions workflow (NDK r27c, OpenSSL 1.1.1w).
See `NOTICE` and `docs/OPEN-SOURCE.md` for the full licence table.
