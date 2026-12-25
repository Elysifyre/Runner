# Runner — 架构

> 状态: 与 v0.5 代码同步（阶段 9）
> 最后更新: 2026-12-25

## 1. 全景

Runner 是一个 **单模块 Android app**（`:app`），内部分四层，彼此单向依赖：

```
ui  ──▶  domain  ──▶  data  ──▶  aria2 (external process)
                           ▲
service ───────────────────┘
```

- `ui`（Compose + COUI）：只读 `StateFlow`、发 intent（回调），不直接碰 aria2。
- `domain`：纯 Kotlin 模型 + 格式化；不依赖 Android。
- `data`：`Aria2ProcessManager` / `Aria2RpcClient` / `DownloadRepository`。
- `service`：`DownloadService`（前台服务）保证进程存活并驱动通知。

## 2. 进程模型

```
Runner app 进程 (Kotlin/Compose)
   │  ProcessBuilder(nativeLibraryDir/libaria2c.so, --conf-path=…, …)
   │  JSON-RPC over HTTP  127.0.0.1:<random>  secret=<random>
   ▼
aria2c 子进程 (native, GPL-2.0-or-later)
   │  写文件 ← aria2 自己按 --dir 落盘
   ▼
应用私有外部存储 getExternalFilesDir(DIRECTORY_DOWNLOADS)
```

- **二进制**：`app/src/main/jniLibs/<abi>/libaria2c.so`（`useLegacyPackaging = true`），
  运行时路径取 `applicationInfo.nativeLibraryDir + "/libaria2c.so"`。
- 为什么叫 `lib*.so`：Android 11+ 的 W^X 规则不允许执行 app 数据目录里新写入的文件，
  但 `nativeLibraryDir` 下的 `lib*.so` 是系统安装时解压的可执行文件。
- **配置**：`Aria2Options` 负责把设置写成一份 `aria2.conf` + 生成 `--dir` / `--save-session` /
  `--input-file` 等参数。
- **RPC 安全**：只绑 `127.0.0.1`（`--rpc-listen-all=false` 是默认值，绝不打开）、随机端口、
  随机 `--rpc-secret`，secret 持久化在 SharedPreferences，UI 不展示。

## 3. 数据与状态

- **真相源是 aria2**：`--save-session=<file>` 落盘会话，重启后 `--input-file=<file>` 恢复。
- `DownloadRepository` 每 ~1s 调 `aria2.tellActive` / `aria2.tellWaiting` / `aria2.tellStopped`，
  合并成一个不可变的 `DownloadSnapshot`（`active` / `waiting` / `stopped` 列表 + 全局速度），
  以 `StateFlow` 暴露给 UI。**不在本地维护第二份任务表。**
- `DownloadTask` 是从 aria2 的 `tellStatus` 字段映射出的 UI 模型（gid、name、totalLength、
  completedLength、downloadSpeed、status、dir、files…）。
- 状态机（aria2 的 `status`）：`active` / `waiting` / `paused` / `error` / `complete` /
  `removed`。
- 三段列表按 gid 去重（`DownloadSnapshot.merge`）：三次 `tell*` 调用之间状态变化的任务会重复出现，
  列表又按 gid 作 key，重复即崩溃。
- 通知（`DownloadService`）：一条前台服务必需的汇总通知 + 可关的每任务进度/结果通知；内容签名
  不变就不重发。

## 4. UI 结构（阶段 4 落地，COUI 配方）

```
RunnerApp
 └ COUITheme(controller = ThemeController(mode))
    └ NavHost (或多页 state)
       ├ 下载中 (Home)   Scaffold + LargeTopAppBar + LazyColumn(任务卡)
       ├ 已完成 (Done)   Scaffold + TopAppBar + LazyColumn
       └ 设置 (Settings) Scaffold + 设置类 PreferenceCategory/Card/CardListGroup
```

硬规则见 `docs/PLAN.md` §4 与 `.claude/skills/coui-app/`。摘要：
- 页面骨架 `Scaffold` + `TopAppBar(scrollBehavior = COUIScrollBehavior())` +
  `LazyColumn(Modifier.overScrollVertical().nestedScroll(...))`
- 颜色只用 `COUITheme.colorScheme.*`，文字只用 `COUITheme.textStyles.*`
- `Overlay*` 必须在 `Scaffold` 内；列表弹层与按钮同 `Box`
- 不手画分割线，交给 `CardListGroup`
- 文案进 Android res（`values/strings.xml` + `values-zh/strings.xml`，Runner 是 Android-only 项目，理由见 `docs/PLAN.md` §3.1）

## 5. 关键路径与失败模式

| 场景 | 处理 |
| --- | --- |
| aria2c 启动失败 | `Aria2ProcessManager` 捕获 stderr → 上报 UI（错误态） |
| aria2c 崩溃 | `DownloadService` 轮询发现 `isRunning()` 为假 → 重启 aria2，退避 5 s 起、翻倍、上限 60 s |
| RPC 端口占用 | 随机高端口；`start()` 从 aria2c 输出认出 `Address already in use` / `Failed to bind` → 换端口重试一次（`Aria2Settings.regeneratePort()`），缓存的 RPC 客户端作废 |
| app 被划掉 | 前台服务 `onDestroy` 停 aria2；下次启动重新读 session |
| 后台被杀 | 前台服务 + 通知；电池优化白名单引导 |
| 通知权限被拒 | 设置页显示「通知已被系统关闭」并跳到系统通知设置（每 2 s 重读状态） |
| 磁盘满/权限不足 | aria2 的 `error` 状态透传到 UI（区分网络/磁盘/权限） |
| 下载目录 | `getExternalFilesDir(DIRECTORY_DOWNLOADS)`，绝不传 `content://` |

## 6. 模块边界（写入代码时遵守）

| 包 | 允许依赖 | 不允许 |
| --- | --- | --- |
| `com.elysifyre.runner.ui` | `domain`, `data` 的只读模型 | 直接 `ProcessBuilder` |
| `com.elysifyre.runner.domain` | 纯 Kotlin | Android / Compose |
| `com.elysifyre.runner.data` | `domain` | Compose / UI |
| `com.elysifyre.runner.service` | `data`, `domain` | Compose |
