## Runner v0.9.0

The ninth release of **Runner** — the aria2-powered Android downloader with the COUI 2.3.0
(ColorOS 17) UI. v0.9 is the *interface polish* release: the task card is redesigned, the app
follows the ColorOS dark styles and dynamic colour, notifications are unified into four
channels, and the layout scales to tablets.

### What's new

- **Task card 2.0** — a 44dp rounded file-type container with a semantic-coloured glyph (video,
  audio, document, archive, installer, image, torrent, other), a one-line title, a state-dependent
  meta line with equal-width (`tnum`) digits so speeds do not jitter, a 4dp progress bar with the
  percentage beside it, a state badge (non-active states only) and the main action plus remove.
- **Design tokens** — `ui/theme/RunnerTokens.kt` (`Spacing` / `Radius` / `Motion` /
  `TaskCardTokens`); new UI takes its numbers from there instead of writing `16.dp` inline.
- **Appearance settings** — Settings → *Appearance*: colour mode (follow system / light / dark /
  dynamic colour ×3, i.e. COUI's `MonetSystem` / `MonetLight` / `MonetDark`), dark style
  (follow system / enhanced / medium / gentle, COUI `DarkStyle`), list density (standard /
  compact), animations and the material-blur switch.
- **List interactions** — swipe a task card left for pause / delete (delete always asks first),
  pull down to refresh (re-polls aria2), and list items animate in and out.
- **Wide screens (≥600dp)** — the task list and the open task's detail sit side by side; the
  settings page is capped at 640dp and centred.
- **Unified notifications** — four channels (background service, download progress, finished,
  failed), all notifications in one group with the service notification as the summary, and a
  self-drawn status icon (`ic_stat_download`) instead of the system `stat_sys_download`.
- **New app icon** — direction A: a deep-blue squircle with a white download arrow inside a
  primary-coloured speed arc, plus a `monochrome` variant for themed icons.
- **Empty states** — four self-drawn illustrations (downloads, completed, search, history) that
  follow the colour scheme; the rest of the page keeps the COUI `EmptyState` text.
- **Accessibility** — every icon button carries a `stringResource` content description (no
  hard-coded labels), the illustrations are hidden from TalkBack, and all text uses the COUI
  text styles (scaled by the system font size) with the title allowed to ellipsize while speeds
  and percentages stay whole.

### Fixed

- The swipe action labels were hard-coded English; they now come from the string resources.
- The downloads top bar had two icon buttons that looked identical to the add FAB and
  select-all; web links and import now have their own icons.

