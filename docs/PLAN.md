# Runner — 施工清单 (Construction Checklist)

> 版本: v0.9（已完成，阶段 13）
> 状态: v0.9 已发布；下一阶段 14（v1.0「自动化与系统集成」）待开工，后续 15（v1.1）/ 16（v1.2）已定稿
> 最后更新: 2027-01-01

---

## 0. 项目定位 (一句话)

**Runner** 是一个专业、开源的 Android 原生下载器：以 **aria2** 为下载引擎，以 **COUI**
(ColorOS 17 / COUI 17 设计语言，Compose Multiplatform 组件库) 为 UI，目标是
"像系统应用一样稳、像系统应用一样美"。

- 应用 ID: `com.elysifyre.runner`
- 最低系统: Android 13 (API 33) — 由 `coui-blur` 要求决定
- 目标系统: Android 17 (API 37)
- 分发: GitHub Releases (APK) + F-Droid 可选
- 许可证: **GPL-3.0-or-later**（原因见 §7 与 docs/OPEN-SOURCE.md）

---

## 1. Phase 0 验证结论（已实测，非推测）

### 1.1 工具链 / UI 栈 — 通过

| 项 | 结果 |
| --- | --- |
| Kotlin | **2.4.10** |
| Compose Multiplatform (`org.jetbrains.compose`) | **1.11.1** |
| AGP | 9.5.3 |
| Gradle | 9.6.0 (wrapper) |
| JDK | 25.0.4.1 (Android Studio JBR) |
| compileSdk / targetSdk | 37 / 37 |
| minSdk | **33**（`coui-blur-android:2.3.0` manifest 强制 >=33） |
| COUI | `io.github.suqi8.coui.kmp:*:2.3.0`，`-android` 制品 |
| 构建结果 | `:app:assembleDebug` **BUILD SUCCESSFUL**，APK 34.1MB |

**COUI 正确的入口 API（已从字节码核实，不是猜的）:**

```kotlin
// 真实类: io.github.suqi8.coui.kmp.theme.COUIThemeKt
val controller = remember { ThemeController(ColorSchemeMode.System) }
COUITheme(controller = controller) { ... }

COUITheme.colorScheme.labelPrimary / labelSecondary / backgroundWithCard / surface ...
COUITheme.textStyles.bodyL / headlineS / description ...
COUITheme.darkStyle / COUITheme.isDark / COUITheme.systemDarkStyle
// 枚举: ColorSchemeMode.{System,Light,Dark,MonetSystem,MonetLight,MonetDark}
// 枚举: DarkStyle.{Enhanced,Medium,Gentle}
```

> 教训记录（避免以后走歪路）：
> - COUI 的**包名**是 `io.github.suqi8.coui.kmp.*`，不是 `top.yukonga.miuix.kmp.*`（那是 Miuix，
>   COUI 的上游，API 名不同）。
> - **不存在** `COUIColorSchemeMode` / `COUIPalettesController` / `COUIPalettesTheme` 这类名字。
> - 文档里的 `Scaffold`、`TopAppBar`、`Card`、`CardListGroup`、`PreferenceCategory` 都在
>   `io.github.suqi8.coui.kmp.basic` / `.preference` 下。
> - **验证库 API 的可靠办法**：`javap -classpath <coui-ui-api.jar> <Class>`。
>   api jar 在 `~/.gradle/caches/9.6.0/transforms/*/transformed/coui-ui-api.jar`。

### 1.2 aria2 引擎 — 发现阻断性问题，需要决策

**实测**: 把 `devgianlu/aria2-android` 的预编译 `aria2c`（v1.37.0 与 v1.35.0）推送到
Android 13/17 模拟器并执行，**进程启动即失败**：

```
Exception caught
Exception: [Platform.cc:125] errorCode=1 OSSL_PROVIDER_load 'legacy' failed.
```

- 根因：该构建链用 **OpenSSL 3.x**（`build_openssl.sh` 用默认 openssl 子模块，且 `no-shared`
  静态链接），aria2 启动时会 `OSSL_PROVIDER_load("legacy")`，而 `legacy` provider 是
  运行时动态加载的模块，在静态链接的 Android 可执行文件里根本不存在 → 直接 throw。
- 用 `OPENSSL_CONF=/dev/null` / `OPENSSL_MODULES=/system/lib64` **都无法绕过**（已实测）。
- 官方 aria2 `Dockerfile.android` 用的是 **OpenSSL 1.1.1w**（没有 provider 机制），
  理论上不会踩这个坑，但：
  - 上游 Dockerfile 只编 **arm64-v8a**，且需要 Docker（本机无 Docker、无 WSL、无 NDK、无
    cmdline-tools）。
  - 本机没有 NDK，也没有 `sdkmanager` 可以直接装 NDK。

**因此：aria2 二进制的来源必须重新决策**，三条路线（按推荐排序）：

| 方案 | 做法 | 优点 | 成本/风险 |
| --- | --- | --- | --- |
| **A（推荐）** | **自建 aria2c**：用 NDK r27 + OpenSSL 1.1.1w，编出 4 ABI，作为项目自己维护的产物放进 `app/src/main/jniLibs/<abi>/libaria2c.so`，并写 `tools/build-aria2/` 构建脚本+文档，保证可复现 | 完全可控、可复现、可长期维护；仍是"aria2 当引擎" | 需要先在本机装 NDK，并写一套 Windows 下可跑的构建说明；一次性成本约 0.5–1 天 |
| **B** | 用 GitHub Actions（ubuntu runner）交叉编译出 aria2c，产物放 `jniLibs/` 或 release 附件 | 不依赖 Docker，最贴近上游 Dockerfile.android | 需要 CI；本地产物通过 CI 下载/提交 |
| **C（不推荐）** | 换成别的下载引擎（libaria2 的 JNI、或自己写 HTTP 引擎） | 避开 aria2 二进制的坑 | 违背"用 aria2 当下载引擎"的项目定义；libaria2 非线程安全且上游无 Android 构建 |

> **我的建议：A + B 结合** —
> 在 `tools/build-aria2/` 下提供一套 **GitHub Actions 工作流**（ubuntu runner，安装 NDK，
> 编 OpenSSL 1.1.1w + aria2 1.37.0，产出 4 ABI 的 `aria2c`），把产物以 `libaria2c.so`
> 提交到 `app/src/main/jniLibs/`（或 release 附件）。本机开发时直接复用这批产物做真机/模拟器验证。
> 这条路线**不依赖 Docker**，可复现，且符合"专业开源"的维护要求。

**已确认可用的部分**（为方案 A/B 铺路）：
- `aria2-android` 的 `build_aria2.sh` 的 configure 参数就是官方那套（`--with-openssl
  --with-libexpat --with-libcares --with-libz --with-libssh2 --without-sqlite3
  --without-libxml2`），可直接复用。
- `aria2c` 在 Android 上**可执行**已验证（`chmod 755` + 从 `/data/local/tmp` 执行时，
  确实运行到了 aria2 的 `Platform.cc` 里，只是 OpenSSL provider 崩了）→ 说明
  **"释放到可执行路径 + exec" 这条路本身是通的**。
- 二进制体量参考：x86_64 = 68.5MB（含 OpenSSL 3.x 静态），arm64 = 69.1MB。**需要用
  `llvm-strip` 剥离**后再打进 APK（预计可压到 ~10–20MB）。

**风险提醒（要写进 README）**：aria2c 二进制是 GPL-2.0-or-later，随 APK 分发会遇到许可
约束，详见 docs/OPEN-SOURCE.md。

### 1.3 环境现状

| 项 | 值 |
| --- | --- |
| AVD 可用 | `Medium_Phone_API_37.0`（x86_64）— 已在跑的模拟器实例 `emulator-5554` |
| adb | `C:\Users\wangh\AppData\Local\Android\Sdk\platform-tools\adb.exe` |
| Android SDK | `C:\Users\wangh\AppData\Local\Android\Sdk` |
| JDK | `C:\Program Files\Android\Android Studio\jbr`（需设 `JAVA_HOME`） |
| Docker / WSL / NDK / cmdline-tools | **均未安装** |
| git | 2.56.1，但**当前目录不是 git 仓库**（需 `git init`） |

---

## 2. 架构（三层 + 一个引擎进程）

```
 App (Compose + COUI)
  ui/
   ├ theme/RunnerTheme.kt        COUITheme + ThemeController，颜色/文字统一出口
   ├ nav/                        多页导航
   ├ screen/home/                下载中 · 列表（TopAppBar + LazyColumn + 任务卡）
   ├ screen/done/                已完成/历史
   ├ screen/settings/            PreferenceCategory+Card+CardListGroup
   └ component/                  任务卡、进度条、空态、速度/剩余时间格式化
 domain/
  DownloadTask / DownloadState / DownloadSpeed / Formatters
 data/
  aria2/
   ├ Aria2BinaryProvider      jniLibs/libaria2c.so → nativeLibraryDir
   ├ Aria2ProcessManager      启动/停止/健康检查/崩溃重启 + RPC 端口/secret
   ├ Aria2RpcClient           JSON-RPC over localhost（tellActive/tellWaiting/…）
   └ Aria2Options             生成 aria2.conf / 命令行参数
  repo/DownloadRepository     轮询 → 合并 → StateFlow<DownloadSnapshot>
 service/
  DownloadService : ForegroundService   常驻通知 + 进度 + 暂停/继续 按钮
             │ ProcessBuilder + localhost JSON-RPC (127.0.0.1:<random port>)
             ▼
     aria2c process  (--enable-rpc --rpc-secret=<随机> --dir=<app私有目录> …)
```

---

## 3. 施工清单（按阶段，每阶段可验收）

### 阶段 0（已完成）— 工具链对齐与可行性验证
- [x] 升级 Kotlin 2.4.10 / Compose Multiplatform 1.11.1 / COUI 2.3.0（`-android` 制品）
- [x] minSdk 调到 33（`coui-blur` 要求），`targetSdk/compileSdk 37`
- [x] `buildFeatures.compose = true`、`packaging.jniLibs.useLegacyPackaging = true`
- [x] 最小 COUI 页面跑通（`COUITheme` + `Scaffold` + `SmallTopAppBar` + `Text`）
- [x] **`:app:assembleDebug` 成功**
- [x] 发现并记录 aria2 预编译二进制在 Android 上崩（OpenSSL 3 legacy provider）→ 待决策
- [x] aria2 二进制来源决策：**A+B**（已确认，见 §8）

### 阶段 1（已完成）— 工程地基
- [x] `git init`（`main` 分支，首次 commit `649e654`：模板 + Phase 0 对齐）
- [x] `docs/`：`PLAN.md`、`ARCHITECTURE.md`、`OPEN-SOURCE.md`
- [x] `README.md`（构建方式、aria2 来源、许可）
- [x] `ktlint`（`ktlint-gradle 15.0.1`）+ `io.nlopez.compose.rules:0.7.0`，
      规则对齐 COUI 的 `module.spotless.gradle.kts`（`ktlintRuleset` configuration、
      `ktlint_function_naming_ignore_when_annotated_with=Composable` 等）→
      `./gradlew ktlintCheck` **BUILD SUCCESSFUL**
- [x] COUI `coui-app` skill 拷入 `.claude/skills/coui-app/`（SKILL.md + 4 个 references）
- [x] `AGENTS.md` 引用 skill、写明构建/真机测试命令
- [x] `JAVA_HOME` 约定写进 `README.md`
- [x] `.editorconfig` + `.gitattributes`（`* text=auto`，LF 规范化）

**阶段 1 验收记录（2026-12-25）**
- `./gradlew :app:assembleDebug` → **BUILD SUCCESSFUL**（36 tasks）
- `./gradlew ktlintCheck` → **BUILD SUCCESSFUL**
- 真机安装 → `adb -s 4165d652 install -r app-debug.apk` **Success**
- 真机启动 → `topResumedActivity = com.elysifyre.runner/.MainActivity`（COUI 页面渲染，无 FATAL）
- git 提交：`649e654`（baseline）、`924a586`（stage 1）、`6710f77`（.gitattributes）


### 阶段 2 — aria2 引擎层（已完成，真机验证通过）
- [x] `tools/build-aria2/`：`versions.env`、`build-aria2.sh`（OpenSSL 1.1.1w + aria2 1.37.0，
  per-ABI 独立源码副本）、`README.md`；`.github/workflows/build-aria2.yml`（ubuntu + NDK r27c）
- [x] 产出 ABI `libaria2c.so` → `app/src/main/jniLibs/<abi>/libaria2c.so`
  （由 `build-aria2` workflow 产出 `arm64-v8a` / `x86_64`，见 `tools/build-aria2/`）
- [x] `Aria2BinaryProvider`：从 `nativeLibraryDir` 取可执行路径 + `--version` probe
- [x] `Aria2Options`：生成 `aria2.conf`（`dir`/`enable-rpc`/`rpc-listen-all=false`/`rpc-listen-port`/
  `rpc-secret`/`save-session`/`input-file`/`max-concurrent-downloads`/`split`/`min-split-size`/
  `file-allocation=none`/`auto-file-renaming`/`allow-overwrite`/`continue`/…）
- [x] `Aria2ProcessManager`：启动（`--conf-path`）、`aria2.getVersion` 健康检查、停止（SIGTERM → 强制）
- [x] `Aria2RpcClient`：JSON-RPC 2.0 over HTTP（`addUri` `tellStatus` `tellActive` `tellWaiting`
  `tellStopped` `pause` `unpause` `remove` `pauseAll` `unpauseAll`），`token:<secret>` 首参数
- [x] `Aria2Settings`：随机高端口 + 随机 secret，存 SharedPreferences
- [x] `DownloadRepository`（`snapshot()` 同步合并 active/waiting/stopped + globalStat）
- [x] **验收**：真机上用 aria2 完成一个真实 HTTP 下载（`aria2.addUri` → 进度 → 完成），
  并能暂停/恢复/删除；重启 app 后任务还在（session 恢复）
  → **已验收**（aria2c 二进制来自 `build-aria2` workflow，见下方"端到端验收"）

**阶段 2 已验证（2026-12-25，真机 Realme RMX3366 / Android 14 / arm64）**
- ✅ NDK r27d 工具链可用：用 `aarch64-linux-android33-clang` 编出静态 ELF → 真机运行输出 `smoke-ok 3`
- ✅ **核心假设成立**：把该 ELF 以 `jniLibs/arm64-v8a/libaria2c.so` 打进 APK →
  真机 `nativeLibraryDir/.../libaria2c.so` `exists=true`、`canExecute=true`，
  且 `ProcessBuilder` 成功执行它（`--version` → `exit=0 out=smoke-ok 2`）
  → 说明 "jniLibs/libaria2c.so 可在 nativeLibraryDir 被执行" 的 W^X 方案 **实测可行**
- ✅ `:app:compileDebugKotlin`、`:app:assembleDebug`、`ktlintCheck` 全部 BUILD SUCCESSFUL
- ⚠️ 本机无 `make`（Git Bash 有 nproc/perl，无 make/gcc），`build-aria2.sh` 只能在 CI 跑
- ❌ **Windows 本地构建已尝试并放弃**（记录避免重复踩坑）：
  - 已装 NDK r27d（`sdkmanager` 装到 `...\Sdk\ndk\27.3.13750724`），已装 cmdline-tools；
  - 下载了 w64devkit（自带 `make`），但 OpenSSL 1.1.1w 的 `Configure` 在
    `Configurations/15-android.conf:106` 用 `which("clang")` 判断 NDK clang，
    Windows 上 `IPC::Cmd` 不可用（Git Bash perl 缺 `Locale::Maketext::Simple`）导致
    回退分支路径不匹配 → 误走 gcc 分支报 `no NDK aarch64-linux-android-gcc on $PATH`；
    另外 NDK 在 Windows 上编译器是 `.cmd` 包装器、缺 autotools，链路脆弱。
  - **结论：aria2c 只在 GitHub Actions（ubuntu）里构建**（`.github/workflows/build-aria2.yml`）。
  - **下一步（需要你）**：把项目推到 GitHub 后，在 Actions 页手动触发 `build-aria2`，
    下载 `aria2c-android` artifact，解出 `arm64-v8a` / `x86_64` 两个文件，
    分别放到 `app/src/main/jniLibs/<abi>/libaria2c.so`，然后重新 build + 真机验证。

**端到端验收（2026-12-25，真机 Realme RMX3366 / Android 14 / arm64）**

aria2c 二进制来自 GitHub Actions `build-aria2` run 51659482022 的 `aria2c-android` artifact
（arm64-v8a 6.24MB、x86_64 6.37MB），已放入 `app/src/main/jniLibs/<abi>/libaria2c.so`。

- ✅ `aria2.getVersion` 返回 `1.37.0`（enabledFeatures: Async DNS, BitTorrent, GZip, HTTPS,
  Message Digest, Metalink, XML-RPC, SFTP）
- ✅ **UI 上加下载成功**（点 + → 填微信 APK 的 URL → 下载）：
  `weixin8081android3240_0x28005131_arm64_1.apk` 296,719,575 字节 → `complete`，速度约 6.7MB/s
- ✅ `aria2.addUri` 下载 HTTPS 文件成功：`aria2-1.37.0.tar.gz` 3,904,613 字节 → `status=complete`
- ✅ 大文件 100MB（proof.ovh.net/files/100Mb.dat）→ `complete` 104,857,600 字节
- ✅ `aria2.pause` → `paused`；`aria2.unpause` → `active`；`aria2.remove` → 成功
- ✅ 文件落盘：`/storage/emulated/0/Android/data/com.elysifyre.runner/files/Download/`
  （`aria2-1.37.0.tar.gz`、`100Mb.dat`、`weixin…apk` 等）
- ✅ 会话文件 `aria2.session` 在 aria2 正常退出前会 `Serialized session ... successfully`
- ⚠️ `am force-stop`（SIGKILL）时 aria2 来不及写 session —— 与系统「划掉」不同；
  正常路径（`DownloadService.onDestroy` → `processManager.stop()` → SIGTERM）会写

**真机跑通前修掉的 5 个真实问题（都是 Android 特有的坑）**

| # | 现象 | 原因 | 修复 |
| --- | --- | --- | --- |
| 1 | 看不到 aria2c 任何输出 | conf 里 `quiet=true` | 改 `quiet=false`；并加 `drainOutput` 线程把 aria2c 的
stdout/stderr 打到 logcat（否则管道满会阻塞 aria2c） |
| 2 | `aria2c exited before RPC` / `IOException: Cleartext HTTP traffic to 127.0.0.1 not permitted` | Android 9+ 默认禁明文 HTTP | `res/xml/network_security_config.xml` **只**对 `127.0.0.1`/`localhost` 放行明文 |
| 3 | aria2c 启动即退 | `--input-file=aria2.session` 文件不存在 → aria2 报错退出 | 启动前 `createNewFile()` |
| 4 | `SSL/TLS handshake failure: unable to get local issuer certificate` | Android 上没有 CA 证书 | 打包 `assets/cacert.pem`（curl 的 CA bundle），启动复制到 filesDir，`ca-certificate=<path>` |
| 4b | 修了 4 仍报同样错 | 下载 cacert.pem 时被 PowerShell 写成 ASCII 字节串（622KB 而非 189KB） | 改用 `curl.exe` 下载；`copyCaBundle` 校验首字节为 `#` 才复用 |
| 5 | UI 加下载后 `FileNotFoundException: http://127.0.0.1:46883/jsonrpc` | `addUri` 把 URI 当成 params 的一个**元素**（`[token, "url"]`），aria2 要的是**数组**（`[token, ["url"]]`）→ HTTP 400 `The parameter at 0 has wrong type.`；HttpURLConnection 把 400 包成 FileNotFoundException | `add(buildJsonArray { uris.forEach { add(it) } })` |
| 5b | 加下载失败无任何提示 | `runCatching {}` 吞异常；`DownloadService.start()` 异步、`addUri` 抢先跑 | 加 `Log.e` 日志；`addUri` 前 `processManager.start()`（阻塞到 RPC 就绪）；`@Synchronized` 串行化 `start/stop` |
| 5c | `addUri` 请求体被 chunked、aria2 报 `Parse error` | `HttpURLConnection.doOutput=true` 未设长度 → chunked | `setFixedLengthStreamingMode(bodyBytes.size)` |


### 阶段 3 — 前台服务与通知（已完成，真机 UI 验证通过）
- [x] `DownloadService`：ForegroundService（`dataSync` 类型，Android 14+ 需 `FOREGROUND_SERVICE_DATA_SYNC`）
- [x] 常驻通知：总进度条 / 速度 / 暂停·继续·停止 按钮（`PendingIntent` 回 `onStartCommand`）
- [x] 权限声明：`INTERNET`、`ACCESS_NETWORK_STATE`、`FOREGROUND_SERVICE`、
  `FOREGROUND_SERVICE_DATA_SYNC`、`POST_NOTIFICATIONS`
- [x] `RunnerEngine`：进程/仓库全局单例（Service 与 UI 共享同一个 aria2）
- [x] 进程保活：`BOOT_COMPLETED` 可选、电池优化白名单引导（`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`）
  → v0.3 已做：`BootReceiver` + 设置页「电池优化」行
- [x] **验收**：切到后台 10 分钟下载不被杀；通知栏按钮可控；app 被划掉后 aria2 也被正确清理
  → 后台 10 分钟：v0.6 实测（限速下载按 HOME 13 分 58 秒后 aria2c pid 不变、仍在下载，见 §3.8）；
    通知栏按钮：汇总通知 3 个 action（全部暂停 / 全部开始 / 停止）与每任务通知的「暂停/继续」「删除」
    在 `dumpsys notification` 里核对过标题与 `startService` PendingIntent，**手指点按本身未自动化**
    （该 ROM 的通知栏对 `uiautomator` 永远不 idle，非 exported 服务也不能 `am start-service`）；
    App 被划掉后 aria2 停止：`onDestroy` 调 `processManager.stop()`（v0.1 起，停服务即停引擎）

### 阶段 4 — COUI 界面（已完成，真机验证通过）
按 COUI skill 的硬规则（每条都要在 commit 里体现）：
- [x] `RunnerTheme`：`COUITheme(controller = ThemeController(ColorSchemeMode.System))`；
  **不硬编码任何颜色**，只用 `COUITheme.colorScheme.*` / `COUITheme.textStyles.*`
- [x] `ui/CouiBlur.kt` + `ui/CouiPage.kt`：从 COUI skill 的 `references/scaffold.md` 拷贝
  （`COUIScrollBehavior` + `overScrollVertical` + `nestedScroll` + `TopAppBarGlow` +
  `layerBackdrop` + `LocalPanelMaterialBlur`/`LocalPopupMaterialBlur`/`LocalMaterialBackdrop`）
- [x] **下载中页**：`CouiTopBarStyle.Large` 折叠大标题 + 任务卡（进度条/速度/暂停/继续/删除）+ `EmptyState`
  + 顶部 全部暂停/全部开始 + `FloatingActionButton` add
- [x] **已完成页**：同结构列表（`CompletedScreen`，空态 + 删除）
- [x] **新建任务**：`OverlayDialog` + `TextField` + `DialogButtonBar`（`ui/screen/AddTaskDialog.kt`；
  必须在 Scaffold 内 → 通过 `RunnerApp` 的 overlay 持有；**待接到页面的 overlays 槽**，目前放在 app root）
- [x] **设置页**：`PreferenceCategory + Card + CardListGroup { item { ArrowPreference / SwitchPreference } }`
  （下载目录只读展示、材质模糊开关、引擎、开源许可）
- [x] 文案：**Android res `values/strings.xml` + `values-zh/strings.xml`**（双语），
  UI 用 `stringResource(R.string.xxx)`；**展示文本不当 state 存**
  （说明：Android-only 项目不走 Compose Multiplatform resources —— 见 §"为什么用 Android res"）
- [x] 底部导航：`NavigationBar` + `NavigationBarItem`，放在每个页面的 `bottomBar` 槽里
- [x] blur：`isRuntimeShaderSupported()` 为 false 时 provider 返回 null（COUI 自带不透明回退）；
  minSdk 33 已满足
- [x] **验收**：暗色/亮色正确；无手写分割线/无硬编码色值；对照 `references/pitfalls.md` 逐条过一遍
  → `ktlintCheck` 通过（含 compose-rules 0.7.0）；无硬编码色值（颜色只来自 `COUITheme.colorScheme`）；
    无手写分割线（`CardListGroup` 分发）；`cmd uimode night yes` 下三个页面都能正常 dump、无崩溃
    （v0.6，见 §3.8）——**纯颜色观感**（对比度、层次）只做了文本/代码级核对，没有逐屏截图走查
- [x] `AddTaskDialog` 放在下载页的 `CouiPage(overlays = { … })` 槽里（`1d1e9ec`，原来挂在 `RunnerApp`）

### 阶段 5 — 打磨与开源（大部分完成）
- [x] 磁力链：`AddTaskDialog` 接受 `magnet:?` 链接（`aria2.addUri` 原生支持 magnet）
  - [x] `.torrent` 文件（`aria2.addTorrent`，base64）→ v0.2
  - [x] Metalink → v0.3（`aria2.addMetalink`，文件按内容分类）
- [x] `AddTaskDialog` 剪贴板预填 + URL scheme 校验（http/https/ftp/sftp/magnet；规则在 `Links.isSupported`）
- [x] 导出到公共下载目录：`MediaStoreExporter`（MediaStore.Downloads，无需权限），
      已完成页的卡片加「保存到下载目录」按钮
  - [x] 文件重命名 / 复制链接 → v0.2（下载前改名 v0.3）
- [x] 崩溃恢复、错误态设计（区分网络/磁盘/权限/校验失败）：v0.2 重试 + 显示 `errorMessage`；
      v0.5 错误分类提示（`DownloadErrors`）+ 引擎崩溃重启（退避）/ RPC 端口占用换端口
- [x] README（功能、构建、aria2 来源与许可、模块布局、文档索引）
- [x] `LICENSE`（GPL-3.0-or-later，SPDX 全文）+ `docs/OPEN-SOURCE.md` + `NOTICE`
- [x] GitHub Actions：`.github/workflows/ci.yml`（`ktlintCheck` + `test` + `:app:assembleDebug` + artifact）
- [x] Release 签名流程文档 `docs/RELEASE.md`；`versionCode/versionName` 规范；
      `keystore.properties` 读取的 signingConfig（文件缺失则保持 unsigned）
- [x] 单元测试：`FormattersTest`、`Aria2OptionsTest`（`testDebugUnitTest` 通过）
- [x] **验收**：`./gradlew :app:assembleRelease` 成功（含 R8 + lintVital，
      产物 `app/build/outputs/apk/release/app-release-unsigned.apk` 10.98MB）
- [x] GitHub 仓库发布（v0.1.0 → v0.4.0 均已打 tag 并发布 Release；`build-aria2` 由 tag 触发）

**阶段 5 验证记录（2026-12-25，真机 Realme RMX3366 / Android 14）**
- `ktlintCheck` / `testDebugUnitTest` / `:app:assembleDebug` / `:app:assembleRelease` → 全部 BUILD SUCCESSFUL
- 真机：install Success → 启动 → `topResumedActivity = MainActivity`，无 FATAL
- 提交：`1d1e9ec`（待办修复）、`138c479`（LICENSE/NOTICE/CI/RELEASE/签名）、
  `6179242`（磁力链+剪贴板）、`a116504`（MediaStore 导出）、`968e59f`（单测）

---

### 阶段 12（v0.8「专业底座」）— 引擎能力 + 任务管理（依据 §9 第 1–56 条）

**12.1 依赖**
- [x] `okhttp`（WebSocket / HEAD 探测 / 网页探测 / 更新检查）加入 `libs.versions.toml` 与 `app/build.gradle.kts`（5.5.1）
- [x] `jsoup`（网页链接探测解析）（1.24.1）

**12.2 引擎 / 网络全局选项**
- [x] `Aria2Options` 增：`split`、`max-connection-per-server`、`min-split-size`、`max-tries`、`retry-wait`、
      `connect-timeout`、`timeout`、`lowest-speed-limit`、`disable-ipv6`、`conditional-get`、`remote-time`、
      `http-accept-gzip`、`check-certificate`、`max-upload-limit`、`no-proxy`、`http-proxy/https-proxy/ftp-proxy`
      （另含 headers / HTTP+FTP 认证 / seed-ratio / bt-max-peers / listen-port / bt-remove-unselected-file / rpc-listen-all）
- [x] `Aria2Settings` 增对应持久化键 + 校验（单测）+ `options()` 构建器；`Aria2ProcessManager` 改走 `settings.options()`，暴露 `settings`
- [x] 设置页「下载」「网络与 RPC」补齐这些开关 / 输入框；`check-certificate=false` 显示警告文案
      （红字留给 v0.9 token 审计）；BT 分组补 seed-ratio / bt-max-peers / listen-port / bt-remove-unselected-file；
      真机验证：新行可见、开关写入 `shared_prefs/aria2.xml` 正常

**12.3 每任务选项**
- [x] 数据层：`domain/TaskOptions`（dir / out / split / max-connection-per-server / proxy / UA / referer / cookie /
      一行额外 header / HTTP 认证 / checksum）+ `domain/Checksums` 校验 + `DownloadRepository.addUri/addTorrent(options)`
      + `TaskOptionsTest`（8 个用例）
      - 约束记录：aria2 RPC 的 options 是 JSON 对象（键唯一），**每任务只能带一行 `header`**（cookie 优先）；
        多行 header 只在全局设置里支持
- [x] `AddTaskDialog` 高级选项：11 个字段（保存文件名 / 保存目录 / 连接数 / 代理 / UA / Referer / Cookie /
      额外请求头（单行）/ HTTP 用户名 / HTTP 密码 / 校验和）放在**独立对话框**里（内联会把按钮挤出屏幕）；
      剪贴板自动预填已移除，改为「用剪贴板链接」按钮（§9.1 第 7 条）
- [x] 下载前 HEAD 探测（`data/net/LinkProbe`，OkHttp）：显示 `文件名 · 大小 · 是否支持断点`，探测成功且文件名为空时自动填入
      「保存文件名」；`LinkProbeTest`（4 个用例）
- [x] 同名文件策略（`domain/SameFilePolicy`）：自动重命名（默认）/ 覆盖 / 跳过 → aria2 的
      `auto-file-renaming` + `allow-overwrite`；设置页「下载」分组下拉；「询问」留到后面（需 App 层加任务前检查）
- 真机验证：分享链接 → 对话框预填 → 探测显示 `probe-demo.bin · 8.0 MB · 支持断点续传` → 高级选项填连接数 4 →
  `aria2.getOption` 里 `split=4`；`DownloadTask` 暴露 `checksum`/`connections` 留到 12.7 详情页一起做

**12.4 WebSocket 事件（§9.8 R1 结论）**
- [x] `Aria2EventSocket`：OkHttp WebSocket 连 `ws://127.0.0.1:<port>/jsonrpc`，解析 `aria2.onDownload*` 通知
      （`Aria2Events.parse`，`Aria2EventsTest` 4 个用例）
- [x] 忽略无 `method` 的消息（aria2 对 Ping 回 `-32600`）；OkHttp 不设 pingInterval（默认不发 Ping）
- [x] 断线退避重连（1 s 起、翻倍、封顶 30 s）；每次连上发 `connected` → 立即全量刷新
      （`tellActive/tellWaiting/tellStopped` 走 `repository.snapshot()`）
- [x] 轮询兜底：**空闲 12 s**；有任务运行/等待时仍 **1 s**（aria2 不推送进度，速度/百分比只能轮询）
- 真机验证：`logcat -s Aria2EventSocket` 看到 `ws connected on port 47791`、`event aria2.onDownloadStart/Complete <gid>`；
  RPC 加的任务在「已完成」页出现

**12.5 自由下载目录（§9.8 R3 结论）**
- [x] 权限引导：`Environment.isExternalStorageManager()` 轮询检测；未授权时「下载」卡片多出
      「授予「所有文件访问权限」」行 → `ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION`（回退到全局列表页）；
      未授权时 `downloadDir` 自动回退 app 专属目录
- [x] 设置「下载目录」：`DownloadDirDialog`（应用专属目录 + 5 个预设 Download/DCIM/Movies/Music/Documents +
      自定义路径，`DownloadDir.isValidPath` 校验必须 `/storage/emulated/0/…`、无 `..`；不做目录树浏览，不提供 SAF）；
      `domain/DownloadDir` + `DownloadDirTest`（4 个用例）
- [x] aria2 `--dir` 跟随（`Aria2ProcessManager.downloadDir` → `settings.options(dir=…)`）；改动调用 `onEngineSettingsChanged()` 重启引擎
- 真机验证：选 `/storage/emulated/0/Download` → `shared_prefs/aria2.xml` 写入 `download_dir` → 重启后 `files/aria2.conf` 里
  `dir=/storage/emulated/0/Download`；切回「应用专属目录」后 `download_dir` 清空

**12.6 队列与任务调度**
- [x] 队列策略：并发数（已有）+「顺序下载（一次一个）」（`Aria2Settings.sequentialQueue` → `max-concurrent-downloads=1`；
      aria2 本身在槽位空出时会自动开始下一个）
- [x] 失败自动重试：`domain/AutoRetryState`（按 URI 计数，最多 3 次，间隔 5 s / 15 s / 60 s，仅网络类；
      `AutoRetryStateTest` 5 个用例）+ `AppPrefs.autoRetry`（默认开）+ `DownloadService` 轮询钩子 + 设置页开关；
      **发现**：aria2 把连接被拒报成 `errorCode=1`（unknown）→ `DownloadErrors.kindOf(code, message)` 增加消息兜底
      （establish connection / connection refused / name resolution / timed out）
- [x] 按错误「换招重试」（详情对话框里对失败任务显示）：「少连接数重试」= `retry(task, TaskOptions(split=1, maxConnectionPerServer=1))`；
      「1 分钟后重试」= 以 `pause=true` 重新加入 + `DownloadService.scheduleResume(gid, 60 s)`（服务轮询里 `unpause`）；
      `TaskOptions.paused` 映射 `pause=true`；「换镜像重试」等 12.8 镜像管理（`changeUri`/多 URI）一起做
- [x] 重复检测：添加前过滤已在列表里的 URI（运行/等待/已完成/失败），全重复时 Snackbar「已在列表中」
- [x] 置顶：`DownloadRepository.moveToTop`（`changePosition(gid, 0, "POS_SET")`）+ 详情对话框「置顶」按钮（仅等待队列里非首位的任务）
- [x] 标签存储：`data/TagStore`（`filesDir/runner-state.json`，原子写，`setTag` / `tagOf` / `prune`）；
      标签 UI 留到 12.7 详情页
- 真机验证：连接被拒的任务自动重试 3 次（logcat：`auto-retry … (attempt 1/2/3)`，间隔 5 s / 15 s），之后停止

**12.7 任务管理 UI**
- [x] 多选模式：顶栏「选择」图标进入（或长按卡片）→ 卡片左侧 Checkbox → 点卡片切换；批量栏（横向滚动）：
      暂停 / 继续 / 删除 / 限速 / 标签；「已选 N 项」计数；顶栏「完成」退出
- [x] 排序（添加时间新→旧 / 名称 / 大小 / 状态）+ 筛选 chip 行（全部 / 进行中 / 失败）
      （`domain/TaskFilter`: `StatusFilter` / `SortOrder` / `byStatus` / `sorted`，`TaskFilterTest` 新增 4 个用例）
- [x] 按状态分组头 + 计数：「进行中 · N」/「失败 · N」；筛选后空分组自动隐藏
- [x] 添加时间记录：`TagStore.rememberSeen` / `addedAt`（`runner-state.json` 的 `addedAt` 映射，随 `prune` 清理）
- [x] 标签写入：批量「标签」→ `NameDialog`（留空清除）→ `TagStore.setTag`；标签展示留到详情页
- 真机验证：两个任务（一个 paused、一个 404 失败）→ chip 过滤、分组计数、选择模式「已选 1 项」、批量标签写入
  `runner-state.json`（`{"tags":{"c53e…":"test"},"addedAt":{…}}`）
- [x] 全屏任务详情页（`ui/screen/TaskDetailScreen`，替换 `TaskDetailDialog`，下载页与已完成页共用）：概览（进度条 /
      速度 / 剩余时间 / 60 s sparkline）/ 信息（状态、文件、链接（点按复制）、连接数、校验和、标签（点按编辑）、错误信息）/
      动作（按状态给出：暂停·继续 / 重试 / 少连接数重试 / 1 分钟后重试 / 限速 / 重命名 / 置顶 / 复制链接 / 删除）；
      `DownloadTask.checksum` 映射 aria2 的 `checksum`；改名 / 限速 / 标签三个对话框抽成 `TaskDialogs` 两页共用
- [x] 统计：`domain/TrafficStats`（今日 + 累计，`plus` 纯函数，`TrafficStatsTest` 4 个用例）+ `data/StatsStore`
      （`filesDir/stats.json`，进程内单例，服务每秒累加、每 30 次落盘 + 服务销毁时 `flush`）；
      下载页顶部卡片显示 今日 / 累计 上下行 + 最近 60 s 速度 sparkline（`ui/component/Sparkline`，Canvas）
- [x] 历史：`DownloadRepository.HISTORY_LIMIT = 200`（`tellStopped(0, 201)`）+ 服务轮询 `trimHistory`
      （`domain/History.excess`，`HistoryTest` 3 个用例）自动清最旧；「已完成」页原有「清空」按钮
- 真机验证：分享 `https://example.com/` → 下载完成 → 统计卡 `今日 ↓ 9.8 KB`、`files/stats.json`
  `{"day":"2026-12-26","todayDown":9616,…}`；失败任务详情页（概览 / 信息 / 动作：重试、少连接数重试、1 分钟后重试、限速、
  复制链接、删除）、已完成任务详情页（复制链接、删除）、系统返回键回到列表

**12.8 其它**
- [x] 剪贴板按钮（去掉 `AddTaskDialog` 自动预填，改显式「用剪贴板链接」）—— 12.3 已做
- [x] BT 进阶四项：`bt-max-peers`、`listen-port`、`seed-ratio`、`bt-remove-unselected-file`
      （`Aria2Options` + `Aria2Settings` + 设置页「BT」分组 + `Aria2OptionsTest`，12.2/12.4 已做）
- [x] 磁力先取元数据再选文件（`select-file`）：`domain/TorrentSelection`（`TorrentFile`/`TorrentFiles`、
      `SelectFile` 1-based 区间压缩与校验、`[METADATA]` 占位行不算真实文件列表，`SelectFileTest` 7 个用例）+
      `DownloadRepository.torrentFiles/changeOption/removeUnselectedTorrentFiles`；添加磁力后轮询元数据，
      `TorrentFilesDialog` 勾选文件 → `changeOption(select-file=…)` → `bt-remove-unselected-file`
- [x] 导入：`.txt` 链接列表与 aria2 输入文件（`domain/LinkImport` 同时接受两种格式、`#` 注释、忽略 `key=value`
      选项行，`LinkImportTest` 4 个用例）+ `PickedFiles.readLinks` + 下载页顶栏导入按钮（重复链接跳过）
- [x] 网页链接探测（JSoup）：`domain/WebLinks`（`Links.fromHref` 只取绝对链接与协议相对链接，不猜相对路径，
      `WebLinksTest` 6 个用例）+ `data/net/WebPages`（OkHttp GET、2 MB 上限、非 HTML 拒绝）+ `WebLinksDialog`
      （抓取 → 勾选 → 批量加入）
- [x] 局域网 RPC 连接信息：设置页「RPC 连接信息」对话框（本机 + 局域网地址 + 密钥，逐行复制，`InfoRowsDialog`）
- [x] Runner Connect 骨架：`GET /api/v1/ping`、`POST /api/v1/tasks`、`GET /api/v1/state`、`POST /api/v1/remote`；
      仅接受扩展 Origin + Bearer token + 仅 `127.0.0.1`；设置页「浏览器插件」连接码（开关 / 连接码 / 重置令牌）。
      真机验证（4165d652，adb forward）：401 无 token、ping `{"app":"runner","version":"0.8.0","api":1}`、
      state、tasks 入队（aria2 日志 `aria2.onDownloadStart`）、remote pause/resume 均 `{"ok":true}`
- [x] `runner://add?url=…` deep link（§9.4 L8）：`domain/RunnerLinks`（`url` 可重复、percent 解码、
      `text` 参数按分享文本抽链接、只接受 http/https/ftp/sftp/magnet；`RunnerLinksTest` 5 个用例）+
      `MainActivity.sharedText` 处理 `ACTION_VIEW` + manifest `scheme=runner` 过滤；链接只预填「添加下载」对话框
- 真机验证：`am force-stop` 后 `am start -a android.intent.action.VIEW -d 'runner://add?url=https%3A%2F%2Fexample.com%2Fdeeplink'`
  → 冷启动进「添加下载」对话框并预填 `https://example.com/deeplink`
- [x] 版本 `0.8.0`（versionCode 8）+ release notes（`docs/release-notes-v0.8.0.md`）+ tag/Release + 真机文本验证

**验收**：新增单测（options 映射、排序/筛选、重复检测、标签存储、Connect 鉴权）全绿；真机验证 WebSocket 事件、
自由目录写入、多选/详情/统计、Connect ping/tasks（adb forward + 文本 dump）。

---

### 阶段 13（v0.9「界面精修」）— 依据 `docs/DESIGN.md` v1（D1–D9 已拍板）

- [x] `ui/theme/RunnerTokens.kt`：`Spacing` / `Radius` / `Motion`（+ `TaskCardTokens`）；新代码已改用 tokens
      （全仓库旧的魔法数审计未做——见下方待办）
- [x] 任务卡片 2.0（§5.1）：44dp 类型容器 + 标题 + 元信息行 + 4dp 进度条 + 百分比 + 主操作 + 状态徽标；
      5 态字段表（`FileKinds` 8 类语义色图标，`FileKindsTest` 6 个用例）；`tnum` 数字
- [x] 列表：筛选 chip 行、排序入口、按状态分组头、多选（已有）+ 左滑 `SwipeActionItem`（暂停/删除，删除走
      `ConfirmDialog`）+ 下拉刷新（`PullToRefresh`，`CouiPage` 的 `refreshable` 开关）+ `animateItem()`（下载/已完成列表）
- [x] 全屏详情页：概览 / 信息卡 / 速度卡（60 s sparkline）/ 动作卡（12.7 已有）；共享元素过渡未做
- [x] 统计卡 + 设置页「外观」：颜色模式 6 项（含 `Monet*`，`AppPrefs.COLOR_MODES` → `ColorSchemeMode`）、
      深色风格 4 项（跟随/增强/适中/柔和 → COUI `DarkStyle`）、列表密度（标准/紧凑，`compact` 卡片）、
      动效开关（`AppPrefs.animations`）、blur 开关
- [x] 自绘资源：`FileKinds` 8 类语义色（COUI 图标）、通知小图标 `ic_stat_download`、空态插图 4 处
      （`EmptyIllustration`，Canvas 自绘）、新应用图标（方向 A + `ic_launcher_monochrome`）
- [x] 通知统一：4 渠道（service / progress / complete / error）、`GROUP_KEY = "runner"` + 汇总通知、
      完成/失败分渠道、小图标 `ic_stat_download`；完成通知点击打开 = 打开应用
- [x] 宽屏 ≥600dp：列表 + 详情双栏（`isWideWindow()` + `Row` 两栏，右侧 `detailPane()`）、设置限宽 640dp
- [x] 无障碍：所有图标按钮 `contentDescription` 已用 `stringResource`（无硬编码文本）；空态插图为装饰性
      （`clearAndSetSemantics {}`）；文字全部走 `COUITheme.textStyles`（sp，无写死字号）；标题可省略、速度/百分比不省略
- [x] Paparazzi 快照集：14 张（卡片 5 态 × 明暗 + compact：8，空态插图 4，详情页明暗 2）；
      设置页 / 双栏因需要活引擎或窗口尺寸未拍
- [x] 版本 `0.9.0`（versionCode 9）+ release notes（`docs/release-notes-v0.9.0.md`）+ tag/Release + 真机验证

### 阶段 14（v1.0「自动化与系统集成」）

- [ ] 定时任务：全局计划开始（时间 + 仅 Wi-Fi / 仅充电）+ 每任务「计划开始时间」（WorkManager + AlarmManager）
- [ ] 时间段限速：定时切换全局限速（`changeGlobalOption`）
- [ ] 完成后动作：自动导出到 `<Download>/Runner/<类型>/`（真实路径 + 媒体扫描）、打开、分享、震动、安装 APK
- [ ] Widget：4×1（总速度 + 进度 + 暂停/继续）+ 2×2（速度环 + 计数）
- [ ] 快捷设置磁贴：全部暂停 / 继续
- [ ] 长按图标快捷方式：新建任务 / 暂停全部 / 继续全部
- [ ] 检查更新（GitHub Releases API，每天最多一次，可关）：只提示 + 打开 release 页；更新日志页
- [ ] 崩溃日志：本地落盘 + 手动导出/分享；`PRIVACY.md` + 关于页隐私说明
- [ ] 诊断页：`getGlobalOption` 只读 + aria2.conf + 最近 aria2 输出 + RPC 错误
- [ ] 设置内搜索（COUI 规则 8）
- [ ] 发布自动化：tag 触发 Actions 出签名 release APK（keystore 走 GitHub Secrets）
- [ ] CI 加固：`build-aria2` 下载 `--retry` + `gzip -t` + 校验和
- [ ] 版本 `1.0.0`（versionCode 10）+ release notes + tag/Release + 真机文本验证

### 阶段 15（v1.1「浏览器插件」）— 依据 §9.6

- [ ] Connect 完善：`state` / `remote`、令牌轮换、连接码二维码/文本；`docs/EXTENSION.md`
- [ ] 扩展 v1（MV3 for Edge/Chromium + MV2 for Firefox，一份代码）：接管下载（默认接管全部 / 询问 / 仅某类 / 站点黑名单）、
      直链嗅探（视频/音频/播放列表/压缩包/APK/PDF + 图片分组 ≥200 KB）、popup 列表、角标、去重、忽略分片
- [ ] m3u8/mpd 只标注「需要合并（v1.2）」；`blob:`/`data:` 明确提示
- [ ] Runner 不可达不 cancel；deep link 拉起 Runner 再重试
- [ ] CI 打 Firefox / Chromium 两个 zip 挂 release；Edge Add-ons + AMO 提交（N10）
- [ ] 版本 `1.1.0`（versionCode 11）+ release notes + 真机 Edge 文本验证

### 阶段 16（v1.2「HLS 媒体下载」）

- [ ] m3u8 解析：master → 选码率（或默认最高）→ 媒体列表；直播（无 `ENDLIST`）不支持并提示
- [ ] 分段并发下载（OkHttp，带 Referer/Cookie/UA、重试、并发数）+ `EXT-X-KEY` AES-128 解密
- [ ] TS 顺序拼接产出 `.ts`（不转码）；fMP4（`EXT-X-MAP`）init + 片段拼接
- [ ] 扩展：m3u8/mpd 可发送给 Runner（走同一任务体系 / 独立进度模型）
- [ ] DRM/Widevine 不支持并提示
- [ ] 版本 `1.2.0`（versionCode 12）+ release notes + tag/Release + 真机验证

---

## 3.1 已知问题 / 待办

| # | 问题 | 状态 |
| --- | --- | --- |
| 1 | `AddTaskDialog` 曾在 `RunnerApp`（`Scaffold` 之外）；COUI skill 要求放页面的 `CouiPage(overlays = { … })` | ✅ 已修（`1d1e9ec`）：`showAddDialog` 移到 `DownloadsScreen`，走 `overlays` 槽 |
| 2 | 设置页「材质模糊」开关没接 `RunnerTheme(blurEnabled = …)` | ✅ 已修（`1d1e9ec`）：`blurEnabled` 提到 `MainActivity`（`rememberSaveable`），传给 `RunnerTheme` 与 `RunnerApp`/`SettingsScreen` |
| 3 | 设置页「下载目录」「开源许可」「引擎」点击无反应 | ✅ 已修（`1d1e9ec`）：点击弹出 `OverlayDialog` 显示路径 / 许可文本 / 引擎版本（静态 `aria2 1.37.0`；用 `aria2.getVersion` 的版本号留到有二进制后） |
| 4 | 已完成页 `onPause/onResume` 传空函数 | ✅ 已修（`1d1e9ec`）：`DownloadTaskCard` 的 `onPause`/`onResume`/`onExport` 改为可空，按回调与状态决定显示哪些按钮 |
| 5 | `START_STICKY` 与「用户主动停止」区分 | ✅ 已修（`1d1e9ec`）：`START_NOT_STICKY`；`onDestroy` 停 aria2；`ACTION_STOP` 停服务+引擎；`ACTION_START`/无 action 时启动 aria2 |
| 6 | 错误任务没有「重试」 | ✅ 已修（v0.2）：`DownloadRepository.retry(task)` = 先 `removeDownloadResult` 丢掉旧的 `error` 记录，再 `addUri` 原始 URI；失败任务现在显示在下载页「失败」分组（`PreferenceCategory`）里，带错误信息 + 重试 / 复制链接 / 删除按钮 |
| 7 | `.torrent` 文件 / Metalink / 文件重命名 / 复制链接 | ✅ 已修（v0.2 + v0.3）：`.torrent`（`aria2.addTorrent` + SAF 选择器，读字节 → base64，校验 bencode 头 `d`）、Metalink（#16）、复制链接（Downloads/Completed 卡片）、改名（v0.2 导出时改名，v0.3 下载前改名，见 §3.4 / §3.5） |
| 8 | 设置页「引擎」版本号是静态字符串（未查 `aria2.getVersion`） | ✅ 已修（v0.2）：`DownloadRepository.engineVersion()` 走 `aria2.getVersion`，`SettingsScreen` 用 `produceState` 每 2s 重试直到引擎起来，拿不到时回退静态文案 |
| 9 | 已完成页点「删除」闪退 | ✅ 已修（`9c8da83`）：`aria2.remove` 对 `complete` 任务报 HTTP 400 `Active Download not found for GID#…`，且 `scope.launch` 里没 `runCatching` → FATAL；改用 `aria2.removeDownloadResult`（`Aria2RpcClient.removeDownloadResult` / `DownloadRepository.removeCompleted`），并把所有 RPC 调用包 `runCatching` + `Log.e` |
| 10 | 已完成页点文件夹图标「没反应」 | ✅ 已修（`9c8da83`）：导出本身成功（文件已出现在 `/sdcard/Download/`），只是没有 UI 反馈；`CompletedScreen` 用 `CouiPage(snackbarHostState = …)` 显示「已将 X 保存到下载目录 / 保存失败」；`MediaStoreExporter` 先 `delete` 同名 Downloads 行再插入，避免重复导出堆出 `name (1).apk` |
| 11 | 隐含：`/sdcard/Download` 里出现 `weixin… (1)(2)(3).apk` | ✅ 已修：同 #10 的 MediaStore 去重（先按 DISPLAY_NAME + RELATIVE_PATH 删除旧行） |
| 12 | 磁力 / `.torrent` 下完一直「进行中」：aria2 继续做种，状态停在 `active`，永远进不了「已完成」 | ✅ 已修（v0.2）：`Aria2Options` 写入 `seed-time=0`（手册原文：*Specifying `--seed-time=0` disables seeding after download completed*） |
| 13 | `aria2.remove` 掉的任务以 `removed` 态留在 `tellStopped` 里，而 Runner 只显示 complete/error → 记录只增不减 | ✅ 已修（v0.2）：`DownloadRepository.snapshot()` 对 `removed` 记录调 `removeDownloadResult` 清掉（真机 aria2 实测该调用对 `removed` 返回 OK） |
| 14 | 冷启动时下载页是空的：aria2 只随服务运行，session 文件里的未完成任务看不到 | ✅ 已修（v0.2）：`RunnerApp` 启动时 `Aria2ProcessManager.hasSavedSession()` 为真且引擎没跑 → `DownloadService.start()`，session 里的任务恢复显示（空 session 不启动服务、不弹通知） |
| 15 | 未写出文件的任务（session 恢复的暂停任务 / 响应头都没到的失败任务）名字显示成 GID | ✅ 已修（v0.2）：`Aria2TaskMapper` 在 `files[0].path` 为空时退到 URI 最后一段（magnet 除外），再退到 GID；有单测 `Aria2TaskMapperTest` |
| 16 | Metalink 没有入口（`follow-metalink=false` 且只能加链接） | ✅ 已修（v0.3）：`aria2.addMetalink` + 文件选择器按内容分类（首字节 `d` → 种子；前 1 KB 含 `<metalink` → Metalink）；`PickedFiles` 取代 `TorrentFiles`，按钮文案改成「选择 .torrent / Metalink 文件」 |
| 17 | 等待/暂停的任务不能改名（v0.2 只做了「导出时改名」） | ✅ 已修（v0.3）：`aria2.changeOption(gid, {out})` + 先把磁盘上的半成品和 `*.aria2` 控制文件一起改名（`DownloadFiles.renamePartial`），这样重命名后继续下载不会从头开始；只对单文件、非种子、waiting/paused 的任务开放 |
| 18 | 卡片上的信息被截断（完整路径、链接、长错误信息看不到） | ✅ 已修（v0.3）：点卡片打开 `TaskDetailDialog`（状态 / 大小 / 速度 / 连接数 / 文件 / 链接 / 错误），「重命名」入口也在这里（不再占卡片图标位） |
| 19 | 后台存活：没有电池优化豁免入口，重启后不恢复 | ✅ 已修（v0.3）：设置页「电池优化」调系统豁免弹窗（`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`，失败回退到设置列表），每 2s 重新读一次状态；`BootReceiver` 收 `BOOT_COMPLETED`，只有 session 非空才起服务 |
| 22 | 通知只有一条汇总的（v0.3/v0.4 release notes 里的 *Still planned: per-task notifications*） | ✅ 已修（v0.5）：`DownloadService` 给每个在跑的任务一条进度通知（静默通道 `downloads_tasks`，`setOnlyAlertOnce`，进度条），完成/失败时换成一次性提醒（`downloads_results`，`IMPORTANCE_DEFAULT`）；设置页「每任务通知」开关（`AppPrefs`，默认开）；首次启动申请 `POST_NOTIFICATIONS`（Android 13+ 运行时权限，之前在 manifest 里声明了但没申请） |
| 23 | 引擎挂了不自愈：aria2c 崩溃后任务永远停在原地；随机端口被别的 App 占了就起不来（`ARCHITECTURE.md` §5 写了「自动重启」「换端口重试」，代码里其实没有） | ✅ 已修（v0.5）：`DownloadService` 轮询发现 `isRunning()` 为假 → 重启 aria2（5s 起、失败翻倍、上限 60s；启动后 5s 宽限期内不打扰）；`Aria2ProcessManager.start()` 采集 aria2c 输出，`Aria2StartFailure` 认出 `Address already in use`/`Failed to bind` → `Aria2Settings.regeneratePort()` 换端口重试一次，`RunnerEngine` 同时作废缓存里的 RPC 客户端 |
| 24 | 失败任务只有 aria2 的英文原文（`errorMessage`），看不出是哪类问题 | ✅ 已修（v0.5）：`DownloadErrors.kindOf(errorCode)` 按 aria2 手册 EXIT STATUS 把失败码分成 网络 / 找不到资源 / 存储 / 服务器 / 文件损坏 五类（未知码不给提示）；卡片与详情对话框显示「分类 · 原文」，文案在 `error_kind_*` 资源里 |
| 25 | 只能分享链接文本；分享/打开 `.torrent`、Metalink 文件没有入口 | ✅ 已修（v0.5）：manifest 追加 `ACTION_SEND` + `ACTION_VIEW`（`application/x-bittorrent`、`application/metalink4+xml`）；`MainActivity.sharedStream` 取 `EXTRA_STREAM`/`data`，`DownloadsScreen.addPickedFile()` 复用选择器那条读取+添加路径 |
| 26 | **崩溃**：aria2 在 `tellActive`/`tellWaiting`/`tellStopped` 三次 RPC 之间改变状态时，同一个 gid 出现在两个列表里；`LazyColumn` 在「运行中」与「失败」两处都用 `gid` 做 key → `IllegalArgumentException: Key "…" was already used` → FATAL，进程和引擎一起退出 | ✅ 已修（v0.6）：`DownloadSnapshot.merge()` 按 gid 去重（active > waiting > stopped），`DownloadRepository.snapshot()` 走它；列表 key 再加分段前缀（`running-`/`failed-`/`done-`）兜底；`DownloadSnapshotMergeTest` 3 例 |
| 27 | 每任务通知只有进度文字，不能暂停/继续/删除单个任务（v0.5 已知限制） | ✅ 已修（v0.6）：进度通知带「暂停/继续」（按状态）+「删除」两个 action，`PendingIntent.getService` 带 gid → `DownloadService.onStartCommand` 的 `ACTION_TASK_PAUSE/RESUME/REMOVE` → `repository.pause/unpause/remove`（`remove` 失败回退 `removeDownloadResult`） |
| 28 | 每任务通知暂时没有单任务按钮；通知权限被拒后没有任何引导 | ✅ 已修（v0.6）：设置页在 `NotificationManagerCompat.areNotificationsEnabled()` 为假时显示「通知已被系统关闭」一行，点击跳 `ACTION_APP_NOTIFICATION_SETTINGS`（失败回退应用详情页），每 2s 重读状态 |
| 29 | 每次轮询都 `notify()` 同一条通知（内容不变也重发） | ✅ 已修（v0.6）：汇总通知按「任务数 / 全局速度 / 已完成字节」签名、每任务通知按「状态 / 完成 / 总量 / 速度」签名，签名不变就不重发；顺带让通知栏能被 `uiautomator` dump 到静止状态 |
| 30 | 等待中的任务不能调整队列顺序 | ✅ 已修（v0.6）：`Aria2RpcClient.changePosition`（`POS_CUR` ±1）/ `DownloadRepository.moveInQueue`，等待中任务的卡片上有上移/下移按钮（`COUIIcons.ExpandLess` / `ExpandMore`，首/尾不显示对应按钮） |
| 31 | 只能全局限速，不能给单个任务限速 | ✅ 已修（v0.6）：详情对话框 negative 位「限速」→ `TaskSpeedLimitDialog`（`OverlaySingleChoiceDialog`，档位来自 `SpeedLimits.CHOICES_KB`，打开时用 `aria2.getOption` 读当前值）→ `aria2.changeOption(max-download-limit)` |
| 32 | 任务多了没法找（README 的 *Still planned: task search and filtering*） | ✅ 已修（v0.7）：下载页与已完成页都有 COUI `TopAppBarSearchBar` + `rememberTopAppBarSearchState`（§4 rule 6：`CouiPage` 新增 `searchState` / `searchResults`，内容与结果各自 `LazyColumn` + `topAppBarSearchContent/Results`）；`TaskFilter.matching` 按名称或链接忽略大小写过滤，空查询返回全部，无匹配显示「没有匹配的任务」 |
| 33 | 没地方改代理 / UA / Referer / Cookie | ✅ 已修（v0.7）：设置页「网络」组，四项文本设置存 `Aria2Settings`，写进 `aria2.conf`（`all-proxy` / `user-agent` / `referer` / `header=Cookie: …`），改完 `RunnerEngine.restartEngine()` 重启引擎让新 conf 生效（aria2 SIGTERM 存 session，任务自动续）；代理用 `ProxyUrl.isValid` 按 aria2 格式 `[http://][user[:pass]@]host[:port]` 校验——aria2 不支持 SOCKS，`socks5://` 会让它启动即退出 |
| 34 | BT：做种时长写死 `seed-time=0`，没有 tracker 设置 | ✅ 已修（v0.7）：设置页「BitTorrent」组——做种时长下拉（不做种 / 5 / 30 / 60 分钟）写 `seed-time`；Tracker 文本框写 `bt-tracker` |
| 35 | 「失败」「已完成」只能逐条删；一次只能加一个链接 | ✅ 已修（v0.7）：「失败」标题右侧「清除」+ 「已完成」顶栏删除图标，各带确认框（`ConfirmDialog` → `DownloadRepository.removeCompleted(gids)`）；`AddTaskDialog` 支持多行/空格分隔的多个链接（`Links.parseAll`，每条一次 `addUri`） |
| 36 | 部分文件管理器把 `.torrent` 报成 `application/octet-stream`，Runner 不出现在分享列表里（v0.5 有意为之） | ✅ 已修（v0.7）：`SEND` 过滤器加上 `application/octet-stream`（内容仍由 `PickedFiles` 校验，非种子/Metalink 会提示「这不是 .torrent 或 Metalink 文件」）；另外新增 `SEND_MULTIPLE` 一次分享多个文件 |
| 37 | 下载目录那一行点开只显示路径，看不出「为什么不能自选目录」 | ✅ 已修（v0.7）：弹窗带上说明（Android 只允许写应用自己的共享存储目录，aria2 需要真实路径而非 content://，完成文件可在「已完成」页导出到公共下载目录）；`InfoDialog` 支持标题 |
| 20 | 从浏览器 / 其它 App 分享链接给 Runner 没有入口（只能进 App 手动粘贴） | ✅ 已修（v0.4）：`MainActivity` 加 `ACTION_SEND` + `text/plain` intent-filter、`launchMode=singleTop` + `onNewIntent`；`Links.firstLink` 从分享文本里挑第一个受支持的链接；落在下载页「添加下载」对话框并预填（`AddTaskDialog(prefill = …)`，优先于剪贴板） |
| 21 | 设置页没有限速 / 并行下载数（v0.3 release notes 里还写着 *Still planned*） | ✅ 已修（v0.4）：两个 `OverlayDropdownPreference`（限速 不限 / 256 KB/s / 512 KB/s / 1 / 2 / 5 MB/s；并行 1–5）；存 prefs 并写进 `aria2.conf`（`max-overall-download-limit` / `max-concurrent-downloads`）；引擎在跑时用 `aria2.changeGlobalOption` 立即生效（`RunnerEngine.setLimits`） |

**为什么用 Android res 而不是 Compose Multiplatform resources**

COUI skill 的规则是为 KMP 项目写的（`compose.components.resources` + `composeResources/values/`）。
Runner 是 **Android-only** 项目：`org.jetbrains.compose` 插件在这个工程里不会生成
`Res` 访问器（`generateDebugComposeResourceAccessors` 任务不存在）。因此 UI 文案走
**Android res**（`values/strings.xml` + `values-zh/strings.xml`）+ `stringResource(R.string.xxx)`，
与 COUI 规则的精神一致（双语、不硬编码展示文本），也是 Android 原生项目的标准做法。
`DownloadService`（Android Service）本来也只能用 `getString(R.string.xxx)`。

---

## 3.2 阶段 3–4 验收记录（2026-12-25，真机 Realme RMX3366 / Android 14）

- `:app:compileDebugKotlin` → BUILD SUCCESSFUL
- `:app:assembleDebug` → BUILD SUCCESSFUL
- `ktlintCheck` → BUILD SUCCESSFUL（COUI 规则集，含 compose-rules 0.7.0）
- `adb -s 4165d652 install -r app-debug.apk` → Success
- 启动 → `topResumedActivity = com.elysifyre.runner/.MainActivity`，无 FATAL
- 提交：`5639abe`（service + 通知）、`f8934d2`（COUI 三页 + 对话框 + 底部导航）

**COUI 组件 API 实测记录（javap 从 api jar 核实，避免踩坑）：**

| 组件 | 实际签名要点 |
| --- | --- |
| `EmptyState` | `EmptyState(title, modifier, subtitle, actionText, onActionClick, sizeType, …, illustration)` —— 第二个文本叫 **`subtitle`** 不是 `summary` |
| `TextField` | 有 `TextFieldState` / `TextFieldValue` / `String` 三个重载；没有 `placeholder`，用 `label` + `useLabelAsPlaceholder = true` |
| `OverlayDialog` | `OverlayDialog(show, modifier, title, summary, onDismissRequest, onConfirm, …) { content }`，**必须在 Scaffold 内** |
| `DialogButtonBarAction` | `DialogButtonBarAction(text, enabled, recommended, onClick)` |
| `CardListGroup` | `CardListGroup(showDividers = true) { item(key?, showDivider?) { … } }` |
| `PreferenceCategory` | `PreferenceCategory(title = …, …)`，要放在 `Card` 外、`CardListGroup` 前 |
| `NavigationBar` | `NavigationBar { RowScope: NavigationBarItem(selected, onClick, icon: ImageVector, label: String) }` |
| `FloatingActionButton` | `FloatingActionButton(onClick) { content }` |
| icons | `COUIIcons.Delete / Download / FileDownloads / Settings / Add / Back / Pause / Play / Info` 都在 `io.github.suqi8.coui.kmp.icon.extended.*`（扩展 val，需要 import） |
| `CouiPage` | 由 `references/scaffold.md` 拷贝；额外加了 `bottomBar` 与 `floatingActionButton` 参数（skill 原版没有） |

**阶段 5 真机修复验证（`9c8da83`，2026-12-25）：**

- `:app:assembleDebug` + `testDebugUnitTest`（`Aria2RpcClientTest` 5 个用例）+ `ktlintCheck` → BUILD SUCCESSFUL
- 真机：UI 添加 `README.md` 的 raw URL → 下载完成（3389 B）→ 「已完成」页出现该任务
- 点文件夹图标 → `/sdcard/Download/README.md` 生成；Snackbar 弹出「已将 README.md 保存到下载目录」；
  再点一次仍只有单个 `README.md`（无 `(1)` 副本）
- 点删除图标 → 无 FATAL、进程存活，任务从「已完成」列表消失（页面回到 empty state），logcat 无
  `remove completed failed` 日志
- 新增单测：`Aria2RpcClientTest.removeDownloadResultSendsTheGidAsAPlainString`

**aria2 RPC 语义（实测结论，写代码前必读）：**

- `aria2.remove(gid)` 只对 **active / waiting / paused** 有效；对 `complete` 报
  HTTP 400 `Active Download not found for GID#…` → 删除已完成任务必须用 `aria2.removeDownloadResult(gid)`
- 全部清空已停止列表：`aria2.purgeDownloadResult`
- 任何 RPC 调用都可能因 aria2 已退出 / 任务已不存在而抛异常：UI 的 `scope.launch` 里必须 `runCatching`

---

## 3.3 v0.1.0 发布记录（2026-12-25）

- 版本：`versionCode = 1` / `versionName = "0.1.0"`（`app/build.gradle.kts`）
- tag：`v0.1.0`；GitHub Release 附件：`app-release.apk`、`LICENSE`、`NOTICE`
- Release APK：`app/build/outputs/apk/release/app-release.apk`（16.3 MB，R8 + lintVital 通过，
  `apksigner verify` 通过，签名证书 DN `CN=Runner`）
- Release keystore：`C:\keys\runner-release.jks`（PKCS12；`keystore.properties` 已 gitignore，不进仓库）
- 构建：`./gradlew ktlintCheck testDebugUnitTest :app:assembleDebug :app:assembleRelease` → BUILD SUCCESSFUL
- 单测：`Aria2OptionsTest`、`Aria2RpcClientTest`（5 用例）、`FormattersTest` 全通过
- 真机已验证：下载 / 暂停 / 恢复 / 删除 / 完成后删除（`removeDownloadResult`）/ 导出到
  `/sdcard/Download`（Snackbar 反馈 + 去重）/ 通知栏按钮 / 后台存活 / 283MB 文件下载完成

---

## 3.4 v0.2 变更记录（2026-12-25）

**功能（对应 §3.1 #6/#7/#8）**

- `.torrent`：新增任务对话框里加「选择 .torrent 文件」（`ActivityResultContracts.OpenDocument`，
  `*/*`，内容校验 bencode 头 `d`）→ `TorrentFiles.readBase64` 用 `java.util.Base64`（无换行）→
  `aria2.addTorrent(token, base64, [], options)`。
- 失败任务：下载页新增「失败」分组（`PreferenceCategory` + 卡片），错误信息显示在卡片副标题；
  按钮 = 重试（`COUIIcons.Refresh`，`retry`）/ 复制链接 / 删除（`removeDownloadResult`）。
- 复制链接：`COUIIcons.Copy`，Downloads 与 Completed 卡片都有，Snackbar 提示「已复制链接」。
- 改名：已完成卡片的「保存到下载目录」先弹 `SaveAsDialog`（`OverlayDialog` + `TextField`），
  `MediaStoreExporter.export(context, file, name)` 用新名字写 `MediaStore.Downloads`。
- 引擎版本：`aria2.getVersion` → 设置页「引擎」显示真实版本（取不到时回退静态 `aria2 1.37.0`）。
- 冷启动恢复 session（§3.1 #14）；`seed-time=0`（#12）；清理 `removed` 记录（#13）；
  GID → URI 末段作为任务名兜底（#15）。

**为什么「改名」只改导出文件名**

aria2 用 `files[0].path` 作为任务的唯一身份：把应用内目录里的文件改名后，`tellStopped` 里那条
已完成记录还指向旧路径，导出/删除都会失败。要让 aria2 的记录跟着变只能 `aria2.changeOption` +
重下（手册允许改 `out`，但已下载的 `.aria2` 控制文件会失配，等于重下）。所以改名发生在
**导出这一步**（`Save as`），应用内目录与 aria2 记录保持一致。`changeOption` 的可行性已查证
（手册 1.37.0：`out` 不在禁止列表内），留作 v0.3 的「下载前改名」候选。

**RPC 语义（对真实 aria2 1.37.0 验证，Windows 版同版本号 `aria2c.exe`）**

- `aria2.addTorrent` 的参数字形：`[token, base64, [], options]`（空的 `uris` 数组不能省，否则
  `options` 位置错）→ 返回 GID；任务 `status=active`、`files[0].uris=[]`、有 `bittorrent` 键。
- `aria2.remove` 的活动任务在 `tellStopped` 里是 `status=removed`，`errorCode=31`；
  `removeDownloadResult` 对 `error` 与 `removed` 都返回 `OK`（所以 snapshot 里清 `removed` 是安全的）。
- 失败任务记录：`status=error`、`errorCode`、`errorMessage`（如 `3` / `Resource not found`），
  `files[0].uris[0].uri` 仍在 → 重试有 URI 可用。
- 重试序列：`removeDownloadResult(旧 gid)` + `addUri(同一 URI)` → 只剩新记录。
- 使用与本 App 相同的 conf（含 `seed-time=0`、`follow-torrent=false`）启动 aria2c 无「unknown option」报错
  → 生成的所有选项名都合法。

**真机验证（Realme RMX3366 / Android 14，`4165d652`）**

- 失败流程：加 `http://127.0.0.1:1/x` → 下载页出现「失败」分组 + `Connection refused`；点重试 →
  GID 从 `51295c47…` 变成 `3b634a62…`（旧记录被丢掉）；点复制链接 → Snackbar「已复制链接」；
  点删除 → 回到空状态。
- `.torrent`：`adb push` 一个手写 bencode 的 127B `.torrent`（sha1("hello")，piece 16K）→ 选择器选中 →
  任务出现（`hello`，`0 B / 5 B`），说明 `content://` 读取 + base64 + `addTorrent` 全通。
- 改名/导出：`adb forward` 到 App 的 aria2 RPC 拿到 conf 里的端口/密钥，直接 `addUri` 一个
  `NOTICE` 文件 → 已完成页 → 点文件夹 → `SaveAsDialog` 预填 `NOTICE` → 改成 `NOTICEv2` → 保存 →
  `/sdcard/Download/NOTICEv2`（1719 B）出现。
- 冷启动恢复：`addUri` 大文件 + `pause` → 等 session 落盘（文件里出现 `pause=true`）→
  `am force-stop` → 重新打开 → 服务自动起来、`libaria2c.so` 在跑、暂停任务回到列表。
- 设置页「引擎」= `aria2 1.37.0`（无 `getVersion failed` 日志 → 走的是 RPC）。
- `ktlintCheck testDebugUnitTest :app:assembleDebug` → BUILD SUCCESSFUL；
  单测 28 个：`Aria2OptionsTest` 7、`Aria2RpcClientTest` 6、`Aria2TaskMapperTest` 3、
  `TorrentFilesTest` 3、`FormattersTest` 8、`ExampleUnitTest` 1。

**排查记录：新建任务对话框里的「旧链接」不是 bug**

调试时看到 `AddTaskDialog` 打开后输入框带着上次的链接（甚至卸载重装后还在），一度怀疑
COUI `TextField` 内部有可保存状态。实际是 **剪贴板预填**（v0.1 的功能）：此前点过失败任务的
「复制链接」，剪贴板里就是 `http://127.0.0.1:1/x`，`LaunchedEffect(show)` 在输入框为空时把它
填了进来。清掉剪贴板后行为正常 —— 无需改动。

---

## 3.5 v0.3 变更记录（2026-12-25）

**功能（对应 §3.1 #16~#19）**

- **Metalink**：`aria2.addMetalink(token, base64, options)`（返回 GID 数组）＋文件选择器按内容分类：
  首字节 `d` → 种子；前 1 KB（UTF-8）里出现 `<metalink` → Metalink（`PickedFiles.kindOf`，
  BOM/XML 声明都能跳过）。`PickedFiles` 取代了 v0.2 的 `TorrentFiles`。
- **下载前改名**：点卡片 → 详情 → 「重命名」（只在 waiting / paused、非种子时出现）
  → `NameDialog` → `DownloadRepository.rename()`：先把 `<dir>/<旧名>` 和 `<dir>/<旧名>.aria2`
  改成新名字（`DownloadFiles.renamePartial`），再 `aria2.changeOption(gid, {out: 新名})`；
  `changeOption` 失败时把文件改回去。`DownloadFiles.isValidName` 拒空、`.`、`..`、含 `/` `\`、
  以 `.aria2` 结尾的名字。
- **任务详情**：`TaskDetailDialog`（状态 / 大小 / 速度 / 连接数 / 文件 / 链接 / 错误信息），
  卡片 `Card(onClick = …)` 打开；对话框里的任务跟着轮询刷新（按 gid 从 snapshot 取当前值）。
- **后台存活**：设置页「电池优化」行（`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`，
  `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` 失败回退 `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`），
  状态用 `produceState` 每 2s 重读；`BootReceiver` + `RECEIVE_BOOT_COMPLETED`，`am broadcast` 无法
  模拟（受保护广播），见下。

**真机验证（Realme RMX3366 / Android 14，`4165d652`）**

- **Metalink**：手写 262 B 的 `.meta4`（`<metalink>` 包一个 `<file name="metalink-notice.md">` +
  `<url>`）→ `adb push` 成 `.txt` 只为进「最近文件」，选择器选中 → aria2 日志
  `Download complete: …/metalink-notice.md`，已完成页显示 `metalink-notice.md 1.7 KB`。
- **详情**：点卡片 → 「状态 已完成 / 大小 1.7 KB / 1.7 KB / 文件 …/metalink-notice.md /
  链接 https://raw.githubusercontent.com/…/NOTICE」。
- **改名**：用 `adb forward` 到 App 的 RPC 加一个 17 MB APK 并 `pause`（半成品 2.65 MB +
  `app-release.apk.aria2` 61 B）→ 详情 → 重命名 → 改成 `app-release.apkx2` →
  列表名字变了、磁盘上 `app-release.apkx2` + `app-release.apkx2.aria2` 都在 →
  `aria2.unpause` 后**直接完成**（`status=complete completed=17062093 total=17062093
  path=…/app-release.apkx2`），说明进度没丢。
- **电池优化**：设置页点该行 → 系统弹窗 `RequestIgnoreBatteryOptimizations`（「要允许应用始终在
  后台运行吗？」）→ 点允许 → `dumpsys deviceidle whitelist` 里出现
  `user,com.elysifyre.runner,10372`；设置页 2s 内自动变成「Runner 已忽略电池优化」。
- **开机恢复**：`dumpsys package` 显示 `BOOT_COMPLETED → .service.BootReceiver` 已注册，
  `RECEIVE_BOOT_COMPLETED` / `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` 均 `granted=true`。
  **未能实测**：`BOOT_COMPLETED` 是受保护广播，`adb shell am broadcast` 返回 255 发不出去；
  真正验证需要重启手机。Android 15+ 对 `dataSync` 前台服务从 BOOT_COMPLETED 启动会抛
  `ForegroundServiceStartNotAllowedException`，代码里 `runCatching` + `Log.w` 兜住（最多不自动恢复）。
- 构建：`ktlintCheck testDebugUnitTest :app:assembleDebug` → BUILD SUCCESSFUL；
  单测 **37** 个：`Aria2OptionsTest` 7、`Aria2RpcClientTest` 8（+`addMetalink` / `changeOption` 参数字形）、
  `DownloadFilesTest` 5、`PickedFilesTest` 5、`Aria2TaskMapperTest` 3、`FormattersTest` 8、`ExampleUnitTest` 1。

## 3.6 v0.4 变更记录（2026-12-25）

**功能（对应 §3.1 #20/#21）**

- **分享链接进来**：`MainActivity` 加 `ACTION_SEND` + `text/plain` 的 intent-filter 与
  `launchMode="singleTop"`（Runner 已在前台时走 `onNewIntent`，不重建 Activity）。
  `MainActivity.sharedText()` 取 `EXTRA_TEXT` → `Links.firstLink()`（按空白切词，取第一个
  以 `http://` / `https://` / `ftp://` / `sftp://` / `magnet:?` 开头的片段；都没有时原样返回，
  让用户看到到底分享了什么）。链接经 `RunnerApp(sharedUrl = …)` 切到下载页 →
  `DownloadsScreen(pendingUrl = …)` 打开「添加下载」并 `prefill`；`AddTaskDialog` 的预填优先级
  是 `prefill` > 剪贴板，关闭/确认后清掉。
- **`Links`（`domain/Links.kt`）**：`isSupported()` / `firstLink()`，有 `LinksTest`（4 例）。
  `AddTaskDialog` 里原来的私有 `isValidUri()` 删掉，链接规则只剩这一处。
- **限速**：`Aria2Settings` 新增 `max_download_limit_kb`（默认 0 = 不限）；
  `Aria2Options` 的 `max-overall-download-limit` 早就存在，`Aria2ProcessManager` 启动时把设置
  传进去（0 不写该行）。设置页下拉：不限 / 256 KB/s / 512 KB/s / 1 / 2 / 5 MB/s。
- **并行下载数**：`Aria2Settings` 新增 `max_concurrent_downloads`（默认 3，范围 1–10）；
  设置页下拉 1–5（`PARALLEL_CHOICES = 1..5`，标签就是数字）。同样写进 `aria2.conf`。
- **即时生效**：`Aria2RpcClient.changeGlobalOption(options)`（`aria2.changeGlobalOption`）→
  `DownloadRepository.applyLimits()`（`0` 传 `"0"`，否则 `"512K"`）→ `RunnerEngine.setLimits()`
  先存 prefs、引擎在跑时才下发；`RunnerApp.updateLimits()` 在 `Dispatchers.IO` 上调用并
  `runCatching` + `Log.w`。所以改设置不用重启引擎，也不影响已在下载的任务。
- **标签**：`Formatters.speedLimit(kb, unlimited)`（`0` → 资源里的「不限 / Unlimited」，
  整 MB → `"5 MB/s"`，其余 → `"512 KB/s"`）+ 2 个单测；`settings_speed_limit` /
  `settings_speed_limit_summary` / `settings_speed_unlimited` 三条新字符串（`settings_max_concurrent*`
  两条在 v0.3 前就在资源里、这次才用上）。

**真机验证（Realme RMX3366 / Android 14，`4165d652`）**

- **分享**：`am start -a android.intent.action.SEND -t text/plain --es
  android.intent.extra.TEXT 'look at this: https://example.com/shared.zip'
  -n com.elysifyre.runner/.MainActivity`，App 已在前台 → 系统提示
  `intent has been delivered to currently running top-most instance`（走 `onNewIntent`）→
  落在下载页弹出「添加下载」，输入框预填 `https://example.com/shared.zip`（uiautomator dump 可见）。
  踩坑：带空格的分享文本必须整体加引号交给设备 shell，否则 `adb shell` 按空格拆参数，
  报 `unable to resolve Intent … pkg=at`。
- **启动写 conf**：设置页选 `5 MB/s` → 点「添加下载」把引擎拉起来 →
  `files/aria2.conf` 出现 `max-concurrent-downloads=3` 与 `max-overall-download-limit=5120K`。
- **运行中生效**：`adb forward tcp:18080 tcp:<conf 里的 rpc-listen-port>` 后调
  `aria2.getGlobalOption`：`max-overall-download-limit = 5242880`；引擎运行中把限速改成
  `512 KB/s` → 立刻读到 `524288`（`shared_prefs/aria2.xml` 同步 `512`）；改「不限」→ `0`。
  并行下载数改 `2` → RPC `max-concurrent-downloads = 2`，改回 `3` → `3`。
- 构建：`ktlintCheck testDebugUnitTest :app:assembleDebug` → BUILD SUCCESSFUL；
  单测 **44** 个：`Aria2OptionsTest` 7、`Aria2RpcClientTest` 9（+`changeGlobalOption` 参数字形）、
  `DownloadFilesTest` 5、`PickedFilesTest` 5、`Aria2TaskMapperTest` 3、`FormattersTest` 10
  （+2 `speedLimit`）、`LinksTest` 4、`ExampleUnitTest` 1。

**排查记录：`files/aria2.conf` 不存在 ≠ bug**

验证时先在设置页选了 5 MB/s，`shared_prefs/aria2.xml` 里有值，但 `files/aria2.conf` 找不到 ——
conf 只在引擎启动时重写，而这次安装之后引擎从没起来过（`files/` 里连 `aria2.session` 都没有），
所以「运行中下发」那条路径当时根本没被执行。点一次「添加下载」启动引擎后，conf 与
`getGlobalOption` 两边就都对上了。

---

## 3.7 v0.5 变更记录（2026-12-25）

**功能（对应 §3.1 #22~#25）**

- **每任务通知**（`DownloadService`）：除了前台服务必须的那条汇总通知（id=1，`downloads`
  通道），每个「在本次服务生命周期里跑过」的任务有一条进度通知：静默通道 `downloads_tasks`
  （`IMPORTANCE_LOW`，`setOnlyAlertOnce`，有总长时显示进度条，没有总长时用不确定进度）。
  任务完成/失败时换成一次性提醒：通道 `downloads_results`（`IMPORTANCE_DEFAULT`），
  `下载完成 · 大小` / `下载失败 · errorMessage`，`setAutoCancel`。状态机是
  `shownStates: gid -> 上次显示的状态`：只有从 Running 变成 Complete/Error 才提醒，aria2 不认识的
  gid 通知随之取消；从 session 恢复出来的暂停任务不会凭空弹通知。通知 id 由
  `taskIds: gid -> id`（从 2 开始）发一次、复用。
- **开关与权限**：`AppPrefs`（`runner` prefs）存 `task_notifications`（默认 true），设置页
  「每任务通知」`SwitchPreference`；`DownloadService` 每次轮询读它，关掉就撤掉所有每任务通知。
  `RunnerApp` 首次启动检查并申请 `POST_NOTIFICATIONS`（Android 13+ 运行时权限；之前只在
  manifest 声明、从未申请），打开开关时若仍未授权会再申请一次。
- **引擎自愈**：`DownloadService` 轮询先看 `processManager.isRunning()`，不在了就
  `ensureEngineAlive()` —— 5s 起步、失败翻倍、上限 60s 退避；`onStartCommand` 记下
  `engineStartedAt`，`STARTUP_GRACE_MS = 5s` 内不打扰首次启动。引擎不在时**不**更新通知
  （否则空 snapshot 会把屏幕上的通知全清掉）。
- **端口占用换端口**：`Aria2ProcessManager.start()` 分成 `start()`（调度 + 重试）与
  `startOnce()`；`drainOutput` 把最后 40 行采集进 `recentOutput`，`Aria2StartFailure.isPortConflict`
  匹配 `Address already in use` / `Failed to bind`；命中就 `Aria2Settings.regeneratePort()`
  （保证与旧端口不同）→ `onRpcPortChanged()` 让 `RunnerEngine` 丢掉缓存的 `DownloadRepository`
  → 再 `startOnce()`。
- **错误分类**：`domain/DownloadErrors.kindOf(errorCode)`（aria2 手册 EXIT STATUS）：
  2/5/6/19 网络、3/4 找不到资源、9/13~18 存储、8/21~24/29 服务器、10/25~28/32 文件损坏，其余
  Unknown；`ui/component/ErrorKindHint.kt` 把它映射到 `error_kind_*` 文案，失败卡片与
  `TaskDetailDialog` 显示「分类 · 原文」；Unknown 只显示原文（不硬凑）。
- **分享 / 打开种子与 Metalink 文件**：manifest 给 `MainActivity` 追加 `ACTION_SEND` 与
  `ACTION_VIEW`（`application/x-bittorrent`、`application/metalink4+xml`，不接
  `application/octet-stream` 以免抢走所有二进制分享）；`MainActivity.sharedStream` 取
  `EXTRA_STREAM` / `data`，经 `RunnerApp(sharedFile = …)` → `DownloadsScreen(pendingFile = …)`
  → `addPickedFile(uri)`（选择器那条路径抽出来的公共函数，`PickedFiles.read` → `addTorrent` /
  `addMetalink`）。

**真机验证（Realme RMX3366 / Android 14，`4165d652`，全部文本方式：uiautomator dump / dumpsys
notification / RPC / logcat）**

- **权限**：冷启动 → 系统弹「允许“Runner”向你发送通知?」→ 点允许 →
  `dumpsys package` 里 `POST_NOTIFICATIONS: granted=true`。
- **每任务通知**：限速 512 KB/s 后经分享入口加 v0.4.0 release APK（17 MB）→ `dumpsys notification`
  同时有 `id=1 [正在下载 1 个任务] [485.6 KB/s]` 与
  `id=3 [app-release.apk] [4.7 MB / 16.4 MB · 486.9 KB/s]`；下完后 `id=3` 变成
  `channel=downloads_results importance=3 [下载完成 · 16.4 MB]`；用 RPC `removeDownloadResult`
  删掉任务后该通知随之消失。
- **开关**：设置页关掉「每任务通知」（`runner.xml` → `task_notifications=false`）→ 以 256 KB/s
  限速再下一个 → 只有汇总通知；打开开关（改回 `true`）→ 3 秒内出现
  `id=5 [app-release.1.apk] [3.3 MB / 16.4 MB · 248.9 KB/s]`，**未重启服务**。
  踩坑：一开始以为限速失效（17 MB 4 秒下完），实际是本地已有同名同大小文件，
  `continue=true` 让 aria2 直接判定完成；换一个未下过的 URL 就正常了。
- **崩溃自愈**：`run-as … kill -9 <aria2c pid>` → logcat
  `aria2c exited with code 137` → `aria2 is gone, restarting it (backoff 5000ms)` →
  `aria2c started: port=46777` → `aria2 is running again`，新进程 pid 换了。
- **端口占用**：`adb reverse tcp:46777 tcp:18081` 占住设备端口 + 杀 aria2c → aria2 打印
  `failed to bind TCP port 46777` / `Address already in use` / `Failed to setup RPC server.` →
  `RPC port 46777 is taken, retrying with a new one` → `aria2c started: port=47791` →
  `aria2 is running again`；`shared_prefs/aria2.xml` 的 `rpc_port` 变 47791，`files/aria2.conf`
  重写、限速 `max-overall-download-limit=512K` 仍在。
- **错误分类**：`errorCode=1`（`SSL/TLS handshake failure`）→ 卡片只显示原文（不硬凑分类）；
  `errorCode=3`（GitHub raw 上不存在的文件）→ 卡片 `服务器上找不到该文件 · Resource not found`，
  通知 `下载失败 · Resource not found`。
- **分享种子文件**：手写 87 B bencode 种子 → `files/hello.torrent` →
  `am start -a SEND -t application/x-bittorrent --eu android.intent.extra.STREAM file:///data/user/0/com.elysifyre.runner/files/hello.torrent`
  → 列表出现 `hello 0 B / 5 B`，通知 `id=4 [hello] [0 B / 5 B · 0 B/s]`。
- 构建：`ktlintCheck testDebugUnitTest :app:assembleDebug` → BUILD SUCCESSFUL；
  单测 **53** 个：`Aria2OptionsTest` 7、`Aria2RpcClientTest` 9、`Aria2StartFailureTest` 3、
  `DownloadFilesTest` 5、`PickedFilesTest` 5、`Aria2TaskMapperTest` 3、`DownloadErrorsTest` 6、
  `FormattersTest` 10、`LinksTest` 4、`ExampleUnitTest` 1。

**已知限制**

- 每任务通知没有单任务操作按钮（暂停/继续只有汇总通知上有「全部暂停/全部开始/停止」）。
  → **v0.6 已加**：进度通知带「暂停/继续」+「删除」。
- `DownloadService` 结束时会把每任务通知一起撤掉（用户划掉 App 时不会留下进度通知）。
- 分享 `.torrent` 只认 `application/x-bittorrent` / `application/metalink4+xml`；某些文件管理器把
  种子报成 `application/octet-stream`，这类分享不会出现在 Runner 的选择列表里（有意为之）。

---

## 3.8 v0.6 变更记录（2026-12-25）

**功能（对应 §3.1 #26~#31）**

- **gid 重复键崩溃修复**：`domain/DownloadSnapshot.merge(active, waiting, stopped, …)` —— 三次
  `tell*` 调用之间状态变化的下载会同时出现在两个列表里，merge 按 gid 归到第一个看到它的分段
  （active → waiting → stopped）；`DownloadRepository.snapshot()` 改用它；`DownloadsScreen` /
  `CompletedScreen` 的 `items(key = …)` 也加上 `running-` / `failed-` / `done-` 前缀。
- **每任务通知按钮**：`DownloadService` 新增 `ACTION_TASK_PAUSE` / `ACTION_TASK_RESUME` /
  `ACTION_TASK_REMOVE`（`EXTRA_GID` 带 gid，`PendingIntent.getService` 用 `(action+gid).hashCode()`
  当 requestCode）；进度通知按状态给「暂停」或「继续」，再加「删除」；`removeTask` 先
  `aria2.remove`，对已完成/失败记录回退 `removeDownloadResult`。
- **队列调序**：`Aria2RpcClient.changePosition(gid, pos, "POS_CUR")` + `DownloadRepository.moveInQueue`；
  `DownloadTaskCard` 多了 `onMoveUp` / `onMoveDown`（`COUIIcons.ExpandLess` / `ExpandMore`）；
  只有 `snapshot.waiting` 里的任务有按钮，队首不给上移、队尾不给下移。
- **每任务限速**：`SpeedLimits`（`domain`）统一档位 `CHOICES_KB`、`aria2Value`（`"512K"` / `"0"`）、
  `kbPerSecond`（解析 aria2 回报的 `"524288"` / `"512K"` / `"2M"`）；`DownloadRepository.setTaskSpeedLimit`
  走 `aria2.changeOption(max-download-limit)`，`taskSpeedLimitKb` 走 `aria2.getOption`；UI 是
  `TaskSpeedLimitDialog`（`OverlaySingleChoiceDialog`），入口在 `TaskDetailDialog` 的 negative 按钮
  （完成/已移除的任务不显示）。
- **权限引导**：`SettingsScreen` 在 `NotificationManagerCompat.areNotificationsEnabled()` 为假时
  多一行「通知已被系统关闭 → 点击在系统设置里允许通知」（`ACTION_APP_NOTIFICATION_SETTINGS`，
  回退 `ACTION_APPLICATION_DETAILS_SETTINGS`），每 2s 重读。
- **通知去重**：`updateSummary` 用「任务数 / 全局速度 / 已完成字节」签名，`showTaskProgress` 用
  「状态 / 完成 / 总量 / 速度」签名，签名不变就不 `notify`。
- **搜索/筛选**：`CouiPage` 增加 `searchState: TopAppBarSearchState?` 与 `searchResults:
  (LazyListScope.() -> Unit)?`：内容列表走 `Modifier.topAppBarSearchContent(state)`
  （`isContentVisible` 时显示），结果列表走 `Modifier.topAppBarSearchResults(state)`
  （`isResultsVisible` 时显示），滚动条跟随当前可见的那个；下载页与已完成页各自
  `rememberSaveable` 的 `searching`/`query` + `rememberTopAppBarSearchState(active = searching)`
  + `TopAppBarSearchBar(...)` 放进 `topBarBottomContent`。过滤逻辑是
  `TaskFilter.matching(tasks, query)`（名称或 `uri` 含查询、忽略大小写；空查询原样返回）。
- **网络设置**：`Aria2Settings` 新增 `all_proxy` / `user_agent` / `referer` / `cookie`（默认空）；
  `Aria2Options` 仅非空时写 `all-proxy` / `user-agent` / `referer` / `header=Cookie: …`；
  `Aria2ProcessManager` 暴露同名属性；`RunnerEngine.restartEngine()`（引擎在跑时 stop + start）
  由 `RunnerApp` 的 `onEngineSettingsChanged` 在 IO 线程调用；设置页「网络」组四个
  `ArrowPreference` 各弹一个复用 `NameDialog` 的文本框，代理用 `ProxyUrl.isValid` 校验。
- **BT 设置**：`seed_time_minutes`（`seed-time`，下拉 不做种 / 5 / 30 / 60 分钟）+
  `bt_trackers`（`bt-tracker`，文本框）。
- **批量操作**：`DownloadRepository.removeCompleted(gids: List<String>)`；「失败」
  `PreferenceCategory(endWidget = TextButton 「清除」)`、已完成页顶栏删除图标 →
  `ConfirmDialog`（新组件）→ 批量删；`AddTaskDialog.onConfirm` 改为 `(List<String>) -> Unit`，
  输入框多行（`singleLine = false, minLines = 1, maxLines = 5`），确认时 `Links.parseAll`，
  `DownloadsScreen` 对每条链接各调一次 `addUri`（aria2 把一次调用里的多个 URI 当镜像）。
- **分享**：`SEND` 过滤器加 `application/octet-stream`；新增 `SEND_MULTIPLE`；
  `MainActivity.sharedStreams(intent): List<Uri>`（`ACTION_SEND` / `ACTION_SEND_MULTIPLE`
  `getParcelableArrayListExtra` / `ACTION_VIEW`）→ `RunnerApp(sharedFiles)` →
  `DownloadsScreen(pendingFiles)`。
- **下载目录说明**：`settings_download_dir_info` 多行文案；`InfoDialog` 改成接收
  `DialogInfo(title, body)`。

**真机验证（Realme RMX3366 / Android 14，`4165d652`，文本方式）**

- **多链接**：添加对话框输入 `https://example.com/a.zip https://example.com/b.zip` → 点「下载」
  → 「失败」分组出现 `a.zip` 与 `b.zip` 两张卡（各自一条 `addUri`）。
- **搜索**：下载页点「搜索」输入 `a.zip` → 结果只剩 `a.zip`（`b.zip` 被过滤）；输入无匹配串 →
  「没有匹配的任务」；点「取消」回到原列表。
- **清除失败**：点「失败」右侧「清除」→ 确认框（清除失败记录？/ 失败的记录会从列表移除…）→
  确认后回到空态「暂无下载」。
- **清除已完成**：下载 `NOTICE` 完成后进已完成页 → 顶栏「清除已完成」→ 确认 → 「还没有记录」。
- **octet-stream 分享**：`am start -a SEND -t application/octet-stream --eu
  android.intent.extra.STREAM file:///data/user/0/com.elysifyre.runner/files/t1.torrent` →
  任务 `hello 0 B / 5 B` 入队。
- **网络设置**：先把代理填成 `socks5://127.0.0.1:1080`（旧文案的示例）→ 保存 → 引擎重启后
  `errorCode=28 … '--all-proxy' … unrecognized proxy format`，aria2 启动即退出、watchdog 60s
  重试一直失败 → 由此确认 **aria2 不支持 SOCKS 代理**；随即加 `ProxyUrl` 校验并把文案改成 HTTP
  代理格式，清空代理后引擎干净启动（`aria2.conf` 无 `all-proxy` 行）。再填
  `http://127.0.0.1:8080` → 引擎重启（pid 28620 → 28817），`aria2.conf` 出现
  `all-proxy=http://127.0.0.1:8080`，`aria2.getGlobalOption` 回报
  `all-proxy=http://127.0.0.1:8080/`；清空后该行消失。
- **BT**：做种时长选 `30 分钟` → prefs `seed_time_minutes=30` + conf `seed-time=30` + 引擎重启
  （pid 变）；改回「不做种」→ `seed-time=0`。
- **下载目录**：点开弹窗显示「下载目录」标题 + 路径 + 说明（Android 只允许写应用自己目录 /
  aria2 要真实路径 / 可用已完成页导出）。
- **未能自动化**：`SEND_MULTIPLE`（`am` 构造不出 `ArrayList<Uri>` 的 extra）；它与 `SEND` 共用
  `sharedStreams`，只做了代码审阅。
- 构建：`ktlintCheck testDebugUnitTest :app:assembleDebug` → BUILD SUCCESSFUL；单测 **70** 个
  （新增 `TaskFilterTest` 4、`ProxyUrlTest` 4，`LinksTest` +2、`Aria2OptionsTest` +1）。

**已知限制**

- 代理只接受 HTTP 代理（aria2 无 SOCKS 支持）；格式不对时输入框标红、确定按钮禁用。
- 网络/BT 设置改完会重启引擎：aria2 存 session 后恢复，任务继续，但正在传输的连接会重连。
- `bt-tracker` 原样传给 aria2，不校验；`user-agent` / `referer` / `cookie` 同理。
- 搜索只匹配名称与链接，不搜路径与错误信息。

**真机验证（Realme RMX3366 / Android 14，`4165d652`，文本方式）**

- **崩溃修复**：先复现过原崩溃（`IllegalArgumentException: Key "94bf6ec660237e7e" was already used`，
  加 v0.2.0 release APK 时 aria2 立刻报 `total length mismatch`、任务在两次 RPC 之间由 active 变
  error）；修复后再加同一个链接 → 崩溃缓冲为空，任务正常落在「失败」分组
  （`app-release.1.apk / Download aborted.`）。
- **每任务通知按钮**：`dumpsys notification --noredact` 里暂停中的任务通知是
  `actions={ [0] "继续" -> startService PendingIntent, [1] "删除" -> startService PendingIntent }`、
  `android.text=已暂停`。
  **未能自动化点按**：该 ROM 的通知栏对 `uiautomator dump` 永远 `could not get idle state`，
  非 `exported` 的服务也无法用 `am start-service`（`run-as … am start-service` 实测没送达，
  logcat 无痕）。所以按钮标题与 PendingIntent 已核对，点击后的处理逻辑
  （`ACTION_TASK_*` → `repository.pause/unpause/remove`）与 v0.1–v0.5 用到的同一组 RPC 相同，
  但“真机上手指点一下”这一步没做。
- **通知去重**：暂停任务与空闲状态下 `dumpsys notification` 的 `when=` 不再每秒变化
  （之前每秒一次）；有进度变化时仍每秒更新。
- **队列调序**：`max-concurrent-downloads=1` 下加两个任务 → 两张等待中的卡片分别是「下移」
  （队首）和「上移」（队尾，uiautomator 的 `content-desc` 可见）；点队首的「下移」→ `tellWaiting`
  的两条互换，点「上移」→ 换回。
- **每任务限速**：全局 16 KB/s 时加一个任务 → 详情 → 「限速」→ 选 `512 KB/s` →
  `aria2.getOption(gid)["max-download-limit"] = 524288`；把全局限速改回 0 后 `tellStatus` 的
  `downloadSpeed = 494929`（≈512 KB/s），说明单任务限速对运行中的任务即时生效。
- **通知权限引导**：这台 ROM 上 `pm revoke POST_NOTIFICATIONS` 被系统拒绝
  （`SecurityException: Neither user 2000 nor current process has REVOKE_RUNTIME_PERMISSIONS`），
  `cmd appops set … POST_NOTIFICATION ignore` 也不支持；改从系统「应用通知设置」页关掉「允许通知」
  并在应用弹出的权限框点「拒绝」→ 设置页出现「通知已被系统关闭 / 点击在系统设置里允许通知」，
  点它跳到 `com.oplus.notificationmanager/AppNotificationSettingsActivity`（即该 ROM 的
  `ACTION_APP_NOTIFICATION_SETTINGS` 目标）；再打开开关后权限回到 `granted=true`。
- **深色模式走查**：`cmd uimode night yes` → 下载页 / 已完成页 / 设置页文本都能 dump 出来
  （失败任务显示 `服务器上找不到该文件 · Resource not found`）、崩溃缓冲为空；再切回 `night no`。
- **后台 10 分钟**（阶段 3 验收）：限速 16 KB/s 的 12.46 MB 下载 → 按 HOME → 13 分 58 秒后回来看：
  aria2c pid 没变、`tellStatus` 仍在 `active`（8.05/12.46 MB，17.6 KB/s），期间 adb USB 抖动过一次
  （那几分钟的 RPC 超时是转发断了，不是 App 被冻结）。
- 构建：`ktlintCheck testDebugUnitTest :app:assembleDebug` / `:app:assembleRelease` → BUILD SUCCESSFUL；
  单测 **59** 个（新增 `DownloadSnapshotMergeTest` 3、`SpeedLimitsTest` 3）。

---

## 4. 关键设计约束（不可违反，来自 COUI skill / 实测）

1. **所有 `Overlay*`（对话框/菜单/弹层）必须在 `Scaffold` 内**，否则不渲染。
2. **不自己画分割线、不给行图标加 padding**：交给 `CardListGroup`。
3. 颜色只从 `COUITheme.colorScheme`，文字只从 `COUITheme.textStyles`。**零硬编码色值**。
4. 字符串放 Compose resources（`values/`、`values-zh/`），**不把展示文本当 state/键**。
5. 列表弹层（`OverlayListPopup`）要与打开它的按钮**包在同一个 `Box`** 里，不要直接放进
   top bar `actions` 的 `Row`。
6. 若用带搜索的 top bar，必须是 `TopAppBarSearchBar` + `rememberTopAppBarSearchState`
   的联动方案，不要静态 slot 自己过滤。
7. aria2 只认**真实文件路径**：默认下载目录 = `context.getExternalFilesDir(DIRECTORY_DOWNLOADS)`，
   绝不传 `content://`。
8. RPC 只绑 127.0.0.1、随机端口 + 随机 `rpc-secret`，**`--rpc-listen-all` 必须 false**。
9. 状态的**唯一真相源是 aria2**（`--save-session` / `--input-file` 恢复），UI 只做轮询合并，
   不在本地维护一份「会和 aria2 对不上」的任务表。
10. `aria2c` 以 `libaria2c.so` 放 `jniLibs/<abi>/`（`useLegacyPackaging = true`），运行时用
    `nativeLibraryDir/libaria2c.so` 启动（Android 11+ 的 W^X 规则）。

---

## 5. 里程碑（可发布）

| 里程碑 | 内容 | 估算 |
| --- | --- | --- |
| **M1 · 引擎跑通** | 阶段 1–2 完成；能在模拟器里 aria2 下载真实文件 | 3–4 天 |
| **M2 · 可用下载器** | 阶段 3–4；三页 COUI UI + 前台服务 | 3–4 天 |
| **M3 · 开源首发 v0.1** | 阶段 5；README/许可/CI/release | 2–3 天 |
| **v0.2** | `.torrent`、失败列表 + 重试、复制链接、导出改名、session 恢复 | 已发布 |
| **v0.3** | Metalink、下载前改名、任务详情、电池优化豁免、开机恢复 | 已发布 |
| **v0.4** | 分享链接进来、限速、并行下载数（运行中生效） | 已发布 |
| **v0.5** | 每任务通知、引擎崩溃重启/端口占用重试、失败原因分类、分享种子文件 | 已发布 |
| **v0.6** | 每任务通知按钮、队列调序、每任务限速、通知权限引导、gid 重复键崩溃修复 | 已发布 |
| **v0.7**（当前） | 搜索筛选、批量清除/多链接添加、网络与 BT 设置、octet-stream / 多文件分享 | 已发布 |

---

## 6. 验证/测试策略

- **单测**（JUnit4）：`Aria2RpcClient` 的 JSON-RPC 序列化/反序列化（本地 fake HttpHandler /
  假 server），`Aria2Options` 参数拼装，格式化工具
- **仪器/模拟器测试**：引擎层（aria2 进程）用 `Medium_Phone_API_37.0` 真机验证；UI 用模拟器
  手工走查（COUI 组件、blur、暗色）；可加 Compose UI test，但注意与 COUI 测试稳定性
- **CI**：GitHub Actions `ubuntu-latest`，`./gradlew assembleDebug ktlintCheck test`
  + `tools/build-aria2` 工作流

---

## 7. 开源与合规（摘要，详见 docs/OPEN-SOURCE.md）

- **Runner 自身代码**：**GPL-3.0-or-later**。理由：要随 APK 分发 `aria2c`
  (GPL-2.0-or-later)，最省事、最清晰的组合就是整项目 GPL-3.0（与 Aria2Android/Aria2App
  同路线）。**COUI 是 Apache-2.0**，GPL-3.0 项目可以包含 Apache-2.0 代码。
- 必须保留 aria2 / OpenSSL / libssh2 / c-ares / expat / zlib 的版权与许可声明
  （`NOTICE` + `docs/OPEN-SOURCE.md` + 关于页里放许可入口）。
- README 必须写明 aria2 源码版本（1.37.0）与自建方式（`tools/build-aria2/README.md`）。
- 若将来想改成"让用户自行下载 aria2c"（规避随包分发），可再评估，但不是首发方案。

---

## 8. 决策记录（已确认，2026-12-25）

| # | 决策点 | 结论 |
| --- | --- | --- |
| 1 | **aria2 二进制来源** | **A + B**：`tools/build-aria2/` 提供 GitHub Actions 工作流（ubuntu + NDK + OpenSSL 1.1.1w + aria2 1.37.0）产出 ABI 的 `aria2c`；产物以 `libaria2c.so` 落到 `app/src/main/jniLibs/<abi>/` |
| 2 | **许可证** | **GPL-3.0-or-later** |
| 3 | **minSdk** | **33**（已落地） |
| 4 | **ABI 列表** | **`arm64-v8a` + `x86_64`**（真机 + 模拟器） |
| 5 | **v0.1 范围** | 只做 **HTTP(S) / FTP 直链**；磁力/种子放 **v0.2** |

### 测试设备约定（已确认）

- **只用真机测试**，不使用 Android 模拟器（用户已连接真机，模拟器太卡）。
- 真机：**Realme RMX3366** — `arm64-v8a`、**Android 14 (API 34)**。
  `adb -s 4165d652 ...`（`serial = 4165d652`）。
- 含义：
  - aria2c 必须包含 **arm64-v8a**；
  - 真机 API 34 ≥ minSdk 33，可正常安装；
  - 构建/安装验证命令一律带 `-s 4165d652`。

---

## 9. v0.8–v1.2 规划（已定稿，2026-12-25）

> 状态：**已定稿**——四轮拍板（§9.1–§9.5，编号 1–56）+ D1–D9（`docs/DESIGN.md` §9）+ spike 结果（§9.8）。
> 正式施工清单见 §3「阶段 12–16」；本节保留决策记录与讨论稿备查。

### 9.1 已拍板（第一轮，2026-12-25）

| # | 决策点 | 结论 |
| --- | --- | --- |
| 1 | 版本节奏 | 合并成 **3 个版本**（内容边界见 §9.2，待确认） |
| 2 | 自定义下载目录 | **A：申请 `MANAGE_EXTERNAL_STORAGE`**，换自由目录（aria2 直接写真实路径） |
| 3 | 局域网 RPC | 提供「允许局域网访问 RPC」（自定义端口 + 密钥，**默认关**） |
| 4 | UI 重做范围 | v0.9 按第一轮 8 条全做（卡片 2.0 / 动效 / token 审计 / 自绘图标与插图 / 主题 / 宽屏 / 密度 / 通知统一） |
| 5 | 新依赖 | 不排斥，只要对功能与 UI 有利 |
| 6 | 引擎事件 | **直接上 WebSocket**（`aria2.onDownload*` 通知），轮询做兜底 |
| 7 | 剪贴板 | **不再自动预填/自动检测**：提供显式按钮让用户主动使用剪贴板链接（`AddTaskDialog` 现在的自动剪贴板预填要改成按钮） |
| 8 | 仅 Wi-Fi 下载 | 默认**关** |
| 9 | 检查更新 / 崩溃日志 | **做** |

### 9.2 版本划分（提案，已按第 10 条拍板）

- **v0.8「专业底座」**：引擎能力 + 任务管理 —— 连接/分段/重试/超时/校验/认证/请求头/HTTP 选项、WebSocket 事件、
  每任务选项、自由下载目录（A 方案）、队列与调度、剪贴板按钮、局域网 RPC、重复检测、BT 进阶、任务导入导出、
  多选 / 排序 / 过滤 / 分组 / 全屏详情 / 统计
- **v0.9「界面精修」**：设计 token 审计、卡片 2.0、动效、自绘资源（应用图标 / 通知图标 / 空态插图 / 文件类型图标）、
  主题（跟随 / 浅 / 深 + 动态取色）、宽屏双栏、列表密度、通知统一、无障碍
- **v1.0「自动化与系统集成」**：定时与条件任务（仅 Wi-Fi / 仅充电）、时间段限速、完成后动作（自动导出、
  按类型子目录、打开 / 分享 / 震动）、Widget、快捷设置磁贴、长按快捷方式、检查更新、崩溃日志、CI 加固、
  发布自动化

### 9.3 已拍板（第二轮，2026-12-25）

| # | 决策点 | 结论 |
| --- | --- | --- |
| 10 | 三版边界 | **按 §9.2 提案**（v0.8 专业底座 / v0.9 界面精修 / v1.0 自动化与系统集成） |
| 11 | HTTP 客户端 | **引入 OkHttp**（下载前探测、网页链接探测、更新检查、WebSocket 共用） |
| 12 | 引擎事件 | 用 **OkHttp WebSocket** 连 aria2 的 JSON-RPC 通知，轮询降级兜底 |
| 13 | 每任务选项 | **全做**（代理 / UA / Referer / Cookie / 请求头 / 认证 / 校验和 / 文件名 / 连接数） |
| 14 | 探测功能 | **两个都做**：下载前 HEAD 探测、网页链接探测（并入 v0.8） |
| 15 | 删除可撤销 | **不做** |
| 16 | 标签 / 自定义分组 | **做**（gid→标签 映射存 App，随任务清理） |
| 17 | F-Droid 影响 | **接受**：`MANAGE_EXTERNAL_STORAGE` 若导致 F-Droid 拒收，以 GitHub Releases 直发为主 |
| 18 | Paparazzi 截图测试 | **引入** |
| 19 | 发布自动化 | **做**：tag 触发 Actions 出签名 release APK，keystore 放 GitHub Secrets |
| 20 | 小默认值 | 失败自动重试 3 次；完成后提示音开；触感开；同名文件策略默认「自动重命名」；更新检查最多每天一次、可关 |

### 9.4 已拍板（第三轮，2026-12-25）——浏览器插件

| # | 决策点 | 结论 |
| --- | --- | --- |
| 21 | 目标浏览器 | **Microsoft Edge for Android 作为主测试目标**（Chromium，官方已支持扩展、体验好）；Firefox for Android 同样做（MV2） |
| 22 | L1 版本位置 | **Runner Connect 骨架进 v0.8**；**浏览器插件单开 v1.1** |
| 23 | L2 m3u8/HLS | **(c)** v1.1 先只做直链嗅探；HLS 合并单独立项放 **v1.2** |
| 24 | L3 blob:/MSE | **(a)** 不支持，插件里明确提示 |
| 25 | L4 接管默认策略 | **默认「接管全部」**，可切「询问」/「仅某类」，另有站点黑名单；popup 可临时暂停接管 |
| 26 | L5 嗅探范围 | 视频 / 音频 / 播放列表 / 压缩包 / APK / PDF **外加图片**（图片需阈值与分组，见 §9.6） |
| 27 | L6 安全策略 | **只接受扩展 Origin**（`chrome-extension://` / `moz-extension://`）+ Bearer token + 仅 `127.0.0.1` |
| 28 | L7 清单版本 | Chromium/Edge → **MV3**；Firefox → **MV2**（阶段 0 实测后再看能否 MV3） |
| 29 | L8 未运行时 | 做 **deep link**（`runner://add?…`）把 Runner 拉起再重试 |
| 30 | L9 真机 | 在 **Edge Android** 上测（可装扩展），Firefox 作为第二目标 |


### 9.5 已拍板（第四轮，2026-12-25）——剩余取舍与预研

| # | 决策点 | 结论 |
| --- | --- | --- |
| 31 | N1 Tracker 自动订阅 | **backlog**；v1.0 只做手动粘贴 + 一键应用 |
| 32 | N2 按错误「换招重试」 | **v0.8**（与失败自动重试同处） |
| 33 | N3 完成后安装 APK | **v1.0**（`REQUEST_INSTALL_PACKAGES` + FileProvider） |
| 34 | N4 诊断页 | **v1.0**：`getGlobalOption` 只读 + aria2.conf + 最近 aria2 输出 + RPC 错误 |
| 35 | N5 繁中 / 日文 | **backlog** |
| 36 | N6 RSS 自动抓取 | **backlog** |
| 37 | N7 网页链接探测解析 | **JSoup** |
| 38 | N8 检查更新 | **只提示 + 打开 release 页**（应用内下载安装留后续） |
| 39 | N9 崩溃日志 | **本地落盘 + 手动导出/分享**，不自动上传；About 页写隐私说明 |
| 40 | N10 插件上架 | v1.1 **先发 zip + 文档**；Edge Add-ons / AMO 提交作为 v1.1 收尾 |
| 41 | N11 自动导出/分类目录 | 直接写真实路径 `<Download>/Runner/<类型>/` + 媒体扫描，**不走 MediaStore** |
| 42 | N12 应用图标 | 现为模板图标，**v0.9 重画**（自适应 + monochrome） |
| 43 | N13 Widget | **4×1**（总速度 + 进度 + 暂停/继续）+ **2×2**（速度环 + 计数） |
| 44 | N14 历史 | 完成/失败记录保留，**上限 200 条**，自动清最旧 + 手动清空 |
| 45 | N15 定时语义 | **全局计划开始**（时间 + 仅 Wi-Fi/仅充电）+ 每任务「计划开始时间」 |
| 46 | N16 持久化 | `SharedPreferences("runner")` + `filesDir/runner-state.json`（`kotlinx.serialization` 原子写），**不引 Room** |
| 47 | N17 局域网 Connect | **可选、默认关**；局域网总开关下 aria2 RPC 与 Connect 各自勾选 |
| 48 | N18 Google Play | **不上**（以 GitHub Releases 直发为主） |
| 49 | R1 aria2 WS 通知 | **已验证**（§9.8）：`ws://127.0.0.1:<port>/jsonrpc` 推送 `onDownload*`；轮询降级 10–15 s |
| 50 | R2 Paparazzi × COUI | 最小快照用例验证；不兼容则换 **Roborazzi**（Robolectric） |
| 51 | R3 存储权限 | `MANAGE_EXTERNAL_STORAGE` 引导页；aria2 直写真实路径；**SAF tree URI 不给 aria2**，自定义目录只浏览真实目录 |
| 52 | R4 Edge Android 扩展 | 阶段 0 实测（见 §9.6） |
| 53 | R5 spike | **允许定稿前先做** |
| 54 | R6 视觉资源 | **手写矢量**（VectorDrawable / Compose Canvas），需要位图处脚本导出 |
| 55 | R7 文档 | 新增 `docs/DESIGN.md`、`docs/EXTENSION.md`、`PRIVACY.md` |
| 56 | D1–D9 设计细节 | **全部按推荐**（`docs/DESIGN.md` §9 已改为「已拍板」） |

### 9.6 浏览器插件（讨论稿，第三轮，2026-12-25）

> 目标：安卓浏览器上的扩展接管下载 + 资源嗅探后交给 Runner。定稿前不写代码。

**目标浏览器与前置验证**

- 官方 Chrome for Android 不支持扩展 → **Microsoft Edge for Android**（Chromium，官方已支持扩展商店，
  **主测试目标**）与 **Firefox for Android**（AMO，第二目标）；Chromium 分支（Lemur / Mises 类）顺带兼容。
- 必须做「阶段 0 验证」再定实现细节：Edge Android 上 MV3 `downloads.onCreated/cancel`、
  `webRequest.onResponseStarted`（只读读 Content-Type/Length）、`cookies.getAll`、action popup；
  Firefox Android 上 MV2 同等 API 是否可用；两边对 `127.0.0.1` 的 fetch 与 PNA 预检表现。
- 分发：Edge Add-ons 商店（免费账号，需审核）+ AMO（Firefox）；release 附件同时放两个 zip。
  manifest 不需要固定扩展 ID（Connect 只校验 Origin 前缀）。

**架构**

- Runner 侧新增 **Runner Connect**：本地 HTTP 服务（默认 `127.0.0.1`，端口可配，Token 鉴权，
  处理 CORS 与 Chrome Private Network Access 预检）。与 aria2 RPC 分开：aria2 RPC 仍留给
  AriaNg（`rpc-listen-all` 默认关），Connect 给插件/未来桌面端用，协议是 Runner 自己的。
  - `GET /api/v1/ping` → `{app, version, api}`
  - `POST /api/v1/tasks` → `{items:[{url, referer?, userAgent?, cookie?, filename?, headers?}]}`
    → 逐条 `addUri` + 每任务选项
  - `GET /api/v1/state`（可选）→ 进行中数量 / 全局速度（插件角标）
  - `POST /api/v1/remote`（可选）→ 全部暂停 / 全部继续
- 插件侧：一份代码，WebExtension API 兼容层，CI 打 Firefox（AMO）与 Chromium（zip）两个包；
  仓库 `tools/browser-extension/`，GPL-3.0；文档 `docs/EXTENSION.md`。

**功能 A：接管浏览器下载**

- `downloads.onCreated` → 按策略（接管全部 / 仅某类 / 站点黑名单）→ `cancel()` 原下载 →
  带 Referer（页面 URL）/UA/Cookie 发到 Connect；**Runner 不可达则不 cancel**（交还浏览器）。
- `blob:` / `data:` 下载无法用 URL 交接。

**功能 B：资源嗅探**

- 只读 `webRequest.onResponseStarted`：Content-Type（video/*、audio/*、mpegurl、dash+xml、
  zip、apk、pdf、image/*）+ URL 后缀 + Content-Length 阈值；内容脚本补充 `<video>/<audio>/<source>`、
  `<img>`/背景图 与 `performance.getEntriesByType('resource')`。
- 图片单独分组（「图片」折叠区，默认阈值 ≥ 200 KB，可调；提供「本页图片全选」），避免淹没视频/音频。
- popup 列表（类型/大小/来源/发送到 Runner），工具条角标显示数量；去重、忽略 m3u8 分片。
- m3u8 / mpd：**v1.1 只嗅探并标注「需要合并（v1.2）」**，不发送给 Runner；HLS 合并在 v1.2 单独立项。

### 9.7 待议 / 下一步

- **设计规范**：`docs/DESIGN.md` v1（D1–D9 已拍板，2026-12-25）。
- **spike**：R1 / R2 / R3 通过（§9.8）；R4 走 Edge Add-ons 隐藏提交，等审核后回填。
- **定稿**：已完成——§3「阶段 12–16」+ README 路线图。
- **已知待办**：CI 加固（`build-aria2` 下载 `--retry` + `gzip -t` + 校验和）已列 v1.0，但可提前顺手做。

### 9.8 spike 结果

**R1（2026-12-25，真机 4165d652，aria2 1.37.0）——通过**

- 端点 `ws://127.0.0.1:<rpc_port>/jsonrpc`；**接收通知不需要 token**（广播给所有已连的 WS 客户端）。
- 通知形状：`{"jsonrpc":"2.0","method":"aria2.onDownloadStart","params":[{"gid":"d71dab72a855fcec"}]}`。
- 实测收到：`onDownloadStart`（`addUri` 后立即）、`onDownloadComplete`（8 MB @ 800K，约 11.8 s）、
  `onDownloadPause`、`onDownloadStart`（`unpauseAll` 后）、`onDownloadError`。
- **坑 1**：WS 连上之前发生的事件**不补发** → 每次（重）连后必须做一次全量
  `tellActive / tellWaiting / tellStopped` 对账；轮询兜底保留（10–15 s）。
- **坑 2**：客户端发 WS Ping 帧时 aria2 会回 `{"id":null,"jsonrpc":"2.0","error":{"code":-32600,"message":"Invalid Request."}}`
  （约每 20 s，websockets 默认 ping 间隔）→ 客户端忽略没有 `method` 的消息，或 OkHttp `pingInterval` 设 0。
- 坑 3（测试环境，不是 aria2 问题）：Python `http.server` 不支持 Range，断点续传会 `errorCode 8 Invalid range header`。
- 复现脚本（临时，不入库）：`%TEMP%\r1spike\r1_ws.py` / `r1_query.py`。

**R2（2026-12-25，JVM）——通过**

- Paparazzi **2.0.0-alpha06** 与 AGP 9.5.3 / Kotlin 2.4.10 / CMP 1.11.1 / COUI 2.3.0 兼容。
- `.\gradlew.bat :app:recordPaparazziDebug` 首次 2m02s；快照写到 `app/src/test/snapshots/images/`
  （`DownloadTaskCardSnapshotTest_activeCard.png`，461×1000，63 种颜色 = 真实渲染的 COUI Card + 文字）。
- 日志里只有无害警告（byte-buddy 的 `sun.misc.Unsafe`、layoutlib 17.0.3 的 restricted method）；blur 在 layoutlib 下
  走 COUI 的 opaque 回退。
- 落地：插件配置（`libs.versions.toml` `paparazzi` + `app.cash.paparazzi`）与种子测试
  `DownloadTaskCardSnapshotTest` 保留，v0.9 扩成卡片 5 态 × 明暗 / 详情页 / 设置页 / 空态 / 双栏的快照集。

**R3（2026-12-25，真机 4165d652）——通过**

- `AndroidManifest.xml` 加 `MANAGE_EXTERNAL_STORAGE`（`tools:ignore="ScopedStorage"`），debug 构建安装。
- **ColorOS 不允许 shell 直接 `appops set`**（`uid 2000 does not have MANAGE_APP_OPS_MODES`）→ 授权只能走系统页面：
  `am start -a android.settings.MANAGE_APP_ALL_FILES_ACCESS_PERMISSION -d package:com.elysifyre.runner`
  → 「所有文件访问权限」页 → 开关「授予管理所有文件的权限」（无二次确认弹窗）。**这就是 App 内引导要做的跳转**。
- 授权后 `appops get` 显示 `MANAGE_EXTERNAL_STORAGE: allow`；RPC `aria2.addUri` 带
  `dir=/storage/emulated/0/Download` → `complete`，文件真实落在 `/sdcard/Download/r3-spike.bin`（8 388 608 B）。
- 结论：A 方案（自由目录 + aria2 直写真实路径）可行；SAF tree URI 仍然不能给 aria2，设置页只浏览真实目录。

**R4（2026-12-25，真机 4165d652，Edge Android 147.0.3912.87）——进行中：卡在安装入口**

- Edge 包名 `com.microsoft.emmx`（不是 `edge`）；Edge Android 的「扩展」面板只有：搜索框、已安装列表（Gopeed / Mister Download Manager /
  Aria2 整合 / Dark Reader / Bitwarden / Get cookies.txt …）、每项「更多选项」、商店推荐与「搜索更多扩展」。
  **没有开发者模式 / 加载未打包扩展的入口**（上下列表滚到底确认过）。
- 所以自研 MV3 扩展只能走商店（Edge Add-ons / AMO）或换一个支持加载未打包扩展的 Chromium 分支。
- 已备物料：`%TEMP%\r4spike\extension`（MV3：`downloads.onCreated` + 可选 `cancel`、`webRequest.onResponseStarted`
  读 Content-Type/Length、`cookies.getAll`、`fetch 127.0.0.1`、popup 文本日志），已推到 `/sdcard/r4spike`；
  `%TEMP%\r4spike\r4_server.py`（CORS + `Access-Control-Allow-Private-Network: true` 的 ping 服务）。
- **路线已定**：用户走 **Edge Add-ons（Partner Center）隐藏提交**。物料已备：`runner-connect-spike-0.0.1.zip`
  （manifest 在根 + 图标）、`store-logo-300.png`、`store-screenshot-1280x800.png`、`EDGE_SUBMIT.md`（字段与步骤）。
  审核通过后拿商店链接 → 手机 Edge 安装 → 跑 popup `run all` / 下载 / 嗅探 / cancel 验证 5 个问题，结果回填本节。

