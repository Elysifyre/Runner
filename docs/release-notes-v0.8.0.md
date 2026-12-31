## Runner v0.8.0

The eighth release of **Runner** — the aria2-powered Android downloader with the COUI 2.3.0
(ColorOS 17) UI. v0.8 is the "professional foundation" release: the aria2 engine is now driven
through the full option set, the task list became a real manager (filters, sorting, tags,
queue control, batch actions, a full-screen detail page and traffic statistics), and Runner
gains its own local API for the browser extension.

### What's new

- **Runner Connect** — a loopback-only (`127.0.0.1`) HTTP API for the Runner browser extension:
  `GET /api/v1/ping`, `POST /api/v1/tasks`, `GET /api/v1/state`, `POST /api/v1/remote`
  (pause / resume all). It accepts only extension origins (`chrome-extension://…`,
  `moz-extension://…`) and a Bearer token, answers CORS and Chrome's Private Network Access
  preflight, and starts with the engine. Settings → *Browser extension*: the switch, the
  connection code (`port:token`) with copy buttons, and *Rotate token*.
- **RPC connection info** — Settings shows the aria2 RPC address (this device, and the LAN
  address while LAN access is on) plus the secret, each with a copy button — for AriaNg and
  other aria2 front ends.
- **Per-task options** — the add dialog's *Advanced* section sets `dir`, `out`, `split`,
  `all-proxy`, `user-agent`, `referer`, `cookie`, an extra `header`, `http-user`,
  `http-passwd` and a checksum; a *Probe link* button runs a `HEAD` request and fills the file
  name, size and resumability.
- **Full aria2 option set** — Settings covers every option Runner maps: speed limits, parallel
  downloads, connection timeouts, `max-connection-per-server`, `min-split-size`, IPv6,
  conditional GET, `remote-time`, gzip accept, certificate checks, file allocation, overwrite /
  auto-rename / continue, follow-torrent / follow-metalink, seeding, and the BitTorrent group
  (`bt-max-peers`, `listen-port`, `seed-ratio`, `bt-remove-unselected-file`).
- **Task management** — filter chips (all / running / failed), sorting (added, name, size,
  status), multi-select with batch pause / resume / retry / remove, tags per task, a
  full-screen detail page (overview, info with copy, speed sparkline, actions), move-to-top,
  a *retry with fewer connections* and *retry later* action, and a 200-record history.
- **Traffic statistics** — a card on the Downloads page shows today's and lifetime traffic
  plus a 60-second speed sparkline; the totals are kept in `filesDir/stats.json`.
- **Free download folder** — the download directory can be any real path the user grants
  (all-files access), not only the app's own folder; aria2 always receives a real path.
- **Same-file policy** — adding a link whose file already exists follows the user's choice
  (overwrite / rename / skip).
- **WebSocket events** — aria2's JSON-RPC notifications (`aria2.onDownloadComplete`, …) are
  subscribed over a WebSocket and trigger an immediate refresh instead of waiting for the poll.
- **Links on a page** — fetch a web page, pick the links on it (jsoup) and add the ticked ones.
- **Import links** — import a `.txt` link list or an aria2 input file (`--input-file` format)
  through the file picker; duplicates already in the list are skipped.
- **Torrent file selection** — a magnet link's metadata is fetched first, then the file picker
  shows the torrent's files; the chosen ones are set with `select-file` and the rest removed
  with `bt-remove-unselected-file`.
- **`runner://add` deep link** — `runner://add?url=…` (repeatable, percent-decoded; `text`
  pulls links out of shared text) opens the add dialog prefilled; only http/https/ftp/sftp/magnet
  links are accepted.
- **Clipboard button** — the add dialog no longer reads the clipboard on its own; an explicit
  *Paste from clipboard* button fills the field.

### Fixed

- The add dialog no longer prefills from the clipboard on open (a privacy fix — the clipboard
  is only read when the user presses the button).
- `aria2.remove` on a finished task now drops the record with `removeDownloadResult` instead
  of failing.
- History is trimmed to the newest 200 records instead of growing without bound.

