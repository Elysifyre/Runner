# AGENTS.md — Runner

Project: **Runner** — a native Android downloader with **aria2** as the download engine and
**COUI** (ColorOS 17 / COUI 17 design language, Compose Multiplatform) as the UI.

Read `docs/PLAN.md` first: it is the construction checklist, the verified facts, and the
non-negotiable design constraints. This file is the short version for AI assistants.

## When writing UI with COUI

Follow `.claude/skills/coui-app/SKILL.md` and the files in its `references/` folder.

- Package root: `io.github.suqi8.coui.kmp` (`-android` artifacts, Maven group
  `io.github.suqi8.coui.kmp`, version `2.3.0`).
- Theme: `COUITheme(controller = ThemeController(ColorSchemeMode.System))`.
- Page = `Scaffold` + `TopAppBar(scrollBehavior = COUIScrollBehavior())` + `LazyColumn`
  with `Modifier.overScrollVertical()` and the bar's `nestedScrollConnection`.
- Settings = `PreferenceCategory` + `Card` + `CardListGroup { item { …Preference } }`.
- Colours from `COUITheme.colorScheme`, text from `COUITheme.textStyles`.
- `Overlay*` dialogs / sheets / menus must be inside a `Scaffold`.
- Strings in Compose resources (`values/`, `values-zh/`), never display text as state.

If code imports `top.yukonga.miuix.kmp` or uses COUI 1.x names (`onBackground`, `textStyles.main`,
`PlainTooltip`, …), port it with `references/migration.md` first.

**Verify an API name before using it.** `javap -classpath <coui-ui-api.jar> <Class>` is the
reliable oracle; the api jar lives under
`~/.gradle/caches/9.6.0/transforms/*/transformed/coui-ui-api.jar`.

## Build / test

- JDK: Android Studio JBR — set `JAVA_HOME=C:\Program Files\Android\Android Studio\jbr`.
- Build: `.\gradlew.bat :app:assembleDebug`
- **Testing is on a real device only** — no emulator (too slow on this machine).
  Device: Realme RMX3366, `arm64-v8a`, Android 14 (API 34), serial `4165d652`.
  Install: `adb -s 4165d652 install -r app/build/outputs/apk/debug/app-debug.apk`
- Lint/format: `.\gradlew.bat ktlintCheck` (see `docs/PLAN.md` §3).

## Non-negotiable constraints

See `docs/PLAN.md` §4 (10 rules). The highlights: no hard-coded colours; no hand-made
dividers or row padding; aria2 only accepts real file paths (never `content://`);
RPC listens on 127.0.0.1 only with a random port and secret; aria2 is the source of truth
for task state.
