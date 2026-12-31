# Runner

[![License: GPL-3.0-or-later](https://img.shields.io/badge/License-GPL--3.0--or--later-blue.svg)](LICENSE)
[![ci](../../actions/workflows/ci.yml/badge.svg)](../../actions/workflows/ci.yml)
[![Release](https://img.shields.io/badge/release-v0.9.0-green.svg)](https://github.com/Elysifyre/Runner/releases/tag/v0.9.0)

**Runner** — a professional, open-source Android downloader.

- **Engine**: [aria2](https://github.com/aria2/aria2) (1.37.0) — HTTP(S), FTP
- **UI**: [COUI](https://github.com/suqi8/coui) 2.3.0 — ColorOS 17 / COUI 17 design language
  (Compose Multiplatform 1.11.1)
- **Kotlin** 2.4.10 · **AGP** 9.5.3 · **Gradle** 9.6.0 · **compileSdk/targetSdk** 37 ·
  **minSdk** 33

> Status: **v0.9.0** released — see [Releases](https://github.com/Elysifyre/Runner/releases/tag/v0.9.0).
> See [`docs/PLAN.md`](docs/PLAN.md) for the construction checklist, the verified facts and the
> design constraints.

## Download

**v0.9.0** — signed APK: [`app-release.apk`](https://github.com/Elysifyre/Runner/releases/download/v0.9.0/app-release.apk)
(Android 13+, `arm64-v8a` / `x86_64`). See the [release notes](https://github.com/Elysifyre/Runner/releases/tag/v0.9.0),
[`LICENSE`](LICENSE) and [`NOTICE`](NOTICE).

## Features

- HTTP(S) / FTP direct downloads, magnet links, `.torrent` files and Metalink (`.meta4`) via aria2
- **Share → Runner**: a link shared from a browser or another app lands in the add dialog, and a
  shared / opened `.torrent` or Metalink file is queued straight away (several at once too; a
  file reported as `application/octet-stream` is accepted as well and sniffed for content)
- **Search** on the Downloads and Completed pages
- **Several links at once**: paste one per line into the add dialog
- **Clear** the whole failed section or the whole Completed list in one go
- Download list with progress, speed, pause / resume / remove, copy link
- **Per-task notifications**: one progress notification per download — with **Pause** / **Resume**
  and **Remove** on it — plus a ping when it finishes or fails (switchable in Settings)
- **Failed** section: the kind of failure (network / not found / storage / server / damaged
  file), aria2's own error message, retry, copy link, remove
- **Completed** list: save a finished file to the public Downloads folder (rename it on the way)
- Tap a task for **details** (path, link, connections, error), to **rename** a waiting/paused
  download, or to give one download its own **speed limit**
- **Queue order**: a waiting download can be moved up or down
- Unfinished downloads come back after a restart — and after a reboot; a crashed aria2 is
  restarted automatically, and a taken RPC port is replaced
- Foreground service + summary notification with pause-all / resume-all / stop
- COUI (ColorOS 17) interface: collapsing top bar, cards, `EmptyState`, dialogs, bottom nav
- **Runner Connect** — a loopback-only local API for the browser extension (`ping`, `tasks`,
  `state`, `remote`), with a connection code and token rotation in Settings
- **Web links on a page** and **link import** (`.txt` list or an aria2 input file)
- **Torrent file selection** after a magnet link's metadata arrives (`select-file`)
- **Filters, sorting, multi-select, batch actions, tags, a full-screen detail page, traffic
  statistics and a 200-record history**
- Settings: **RPC connection info** with copy buttons, the full aria2 option set (timeouts,
  connections, IPv6, certificate checks, BitTorrent peers / port / seed ratio), and per-task
  options in the add dialog's *Advanced* section
- **Task card 2.0** — file-type icon (8 kinds, semantic colours), state-dependent meta line with
  tabular digits, 4dp progress bar and a state badge
- **Appearance** — colour mode (follow system / light / dark / dynamic colour ×3), dark style
  (follow system / enhanced / medium / gentle), list density, animations, material blur
- **Gestures** — swipe a card left to pause or delete; pull down to refresh
- **Wide screens** — list and detail side by side at ≥600dp; settings capped at 640dp
- **Unified notifications** — four channels (service / progress / finished / failed) in one
  group, with a self-drawn status icon
- **New app icon** with a monochrome variant; self-drawn empty-state illustrations

## Roadmap

- **v1.0 — automation & system integration**: scheduled and conditional downloads, time-window
  speed limit, post-completion actions, home-screen widgets, Quick Settings tile, app shortcuts,
  update check, crash log, diagnostics, release automation
- **v1.1 — browser extension**: take over browser downloads and sniff media, then hand off to Runner
  (Edge for Android, Firefox for Android)
- **v1.2 — HLS**: m3u8 downloads (segments + AES-128, TS concat, no transcoding)

Details and the per-item checklist live in [`docs/PLAN.md`](docs/PLAN.md) (stages 12–16).

## Build

Requirements: Android SDK 37, JDK 25 (Android Studio's bundled JBR works).

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:assembleDebug
```

Install on a real device (testing is on real hardware only; no emulator):

```powershell
adb -s 4165d652 install -r app/build/outputs/apk/debug/app-debug.apk
```

## Documentation

| File | Contents |
| --- | --- |
| [`docs/PLAN.md`](docs/PLAN.md) | Construction checklist, Phase 0 verified facts, design constraints, milestones |
| [`docs/DESIGN.md`](docs/DESIGN.md) | Design spec for v0.9: tokens, task card 2.0, detail page, motion, icons, theme |
| [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) | Layers, process model, state source of truth, failure modes |
| [`docs/OPEN-SOURCE.md`](docs/OPEN-SOURCE.md) | Licensing strategy and third-party licences |
| [`docs/RELEASE.md`](docs/RELEASE.md) | Versioning, signing, release steps, CI |
| [`AGENTS.md`](AGENTS.md) | Rules for AI assistants (COUI skill, build/test commands) |

## Module layout

```
app/src/main/java/com/elysifyre/runner/
  MainActivity.kt
  data/            aria2 process manager, JSON-RPC client, download repository, prefs
  domain/          DownloadTask, DownloadSnapshot, Formatters, Links, DownloadErrors, SpeedLimits,
                   TaskFilter, ProxyUrl
  service/         DownloadService (foreground service + summary / per-task notifications)
  ui/              CouiBlur, CouiPage (COUI skill scaffold), screens, components, theme
tools/build-aria2/ cross-compile aria2c for Android (GitHub Actions workflow)
```

## aria2 engine

Runner ships `aria2c` as `libaria2c.so` in `app/src/main/jniLibs/<abi>/` so Android extracts
it into `nativeLibraryDir`, where it can be executed (Android 11+ W^X rule).

- aria2 1.37.0, built with **OpenSSL 1.1.1w** (the OpenSSL 3.x static builds fail on Android with
  `OSSL_PROVIDER_load 'legacy' failed` — see `docs/PLAN.md` §1.2).
- Build scripts: [`tools/build-aria2/`](tools/build-aria2/) (GitHub Actions workflow included).
- ABI: `arm64-v8a` + `x86_64`.
- **The binaries are produced by the `build-aria2` workflow**; download the artifact and drop
  it into `app/src/main/jniLibs/<abi>/libaria2c.so`.

## Licence

Runner is licensed under **GPL-3.0-or-later** (`LICENSE`). It bundles aria2
(GPL-2.0-or-later) and is built with COUI (Apache-2.0). See [`NOTICE`](NOTICE) and
[`docs/OPEN-SOURCE.md`](docs/OPEN-SOURCE.md).

