# Runner 设计规范（v1 · 已拍板 D1–D9，2026-12-25）

> 这是 v0.9「界面精修」的设计底稿。条目带 **[D#]** 的已按 §9 拍板（全部按推荐）。
> 所有颜色 / 文字必须来自 `COUITheme.colorScheme` / `COUITheme.textStyles`（`io.github.suqi8.coui.kmp.theme`），
> 不得出现硬编码色值（`docs/PLAN.md` §4）。

## 1. 原则

1. **一眼四答**：任务卡一屏之内回答「在做什么 / 多快 / 还剩多少 / 要不要我处理」。
2. **COUI 17 语言**：圆角卡片浮在窗口底上（`Card` + 16dp 页面边距 + 12dp 卡间距）、设置页是
   `PreferenceCategory` + `Card` + `CardListGroup { item { …Preference } }`、弹层全部 `Overlay*` 且住在 `Scaffold` 里、
   不手画分隔线、不给行图标加 padding。
3. **动效只为状态服务**：进度 / 出现 / 消失 / 展开才动，不做装饰性循环动画。
4. **克制用色**：语义色只出现在小面积（图标、徽标、进度条、错误文案）；大面积只用 `primary` 与 `container*`。
5. **资源自绘**：图标、插图、通知小图标、应用图标全部本仓库矢量（R6 决定）。

## 2. 颜色（语义 → COUI 槽位）

| 语义 | 槽位（`COUITheme.colorScheme`） | 用在哪 |
| --- | --- | --- |
| 页面底 | `backgroundWithCard` | `Scaffold` 自带，不在页面里手动铺 |
| 卡片面 | `cardBackground` | `Card` 默认 |
| 主文字 | `labelPrimary` | 任务名、统计数字 |
| 次文字 | `labelSecondary` | 状态行、速度、ETA、路径 |
| 三级文字 | `labelTertiary` | 时间戳、占位、空态说明 |
| 主强调 | `primary` | 进度条填充、FAB、主按钮、选中态 |
| 成功 | `green` / `containerGreen` | 完成徽标、校验通过 |
| 警告 | `yellow` / `orange` | 排队、限速生效、空间不足 |
| 错误 | `error` / `containerRed` | 失败徽标、错误文案 |
| 信息 | `blue` / `containerBlue` | 提示、链接、视频类型 |
| 小容器底 | `container4` / `container8` | 类型图标容器、队列徽标 `#2` |
| 进度轨道 | `container4`（`LinearProgressIndicator` 默认即可） | 进度条底 |

- 深色、浅色由 COUI 自动换；**动态取色**用 `ColorSchemeMode.MonetSystem / MonetLight / MonetDark`（已确认存在），
  设置页「外观」里给 6 项：跟随系统 / 浅色 / 深色 / 动态取色·跟随系统 / 动态取色·浅色 / 动态取色·深色。
- `colors.isDark` 只用于选择 blur 预设与插图明暗变体。

## 3. 文字（`COUITheme.textStyles`）

| 用途 | 样式 | 备注 |
| --- | --- | --- |
| 页面大标题 | `TopAppBar` 自带（40sp 等） | 不手写 |
| 卡片标题（任务名） | `bodyL` | 1 行省略 |
| 元信息行 | `bodyS` | 次文字色，`·` 分隔 |
| 徽标 / 标签 | `Tag` 或 `Caption` | 不超 4 个字 |
| 区块头（分组 + 计数） | `headlineXS` | 「进行中 · 3」 |
| 按钮 | `buttonM` | COUI 按钮默认 |
| 统计大数字 | `displayS` / `headlineS` | 见下 |
| 详情页字段值 | `bodyM` | |

- **数字防抖**：所有速度 / 进度 / 百分比文本用 `texts.bodyS.copy(fontFeatureSettings = "tnum")`（等宽数字），
  避免每 500 ms 刷新时宽度跳动。
- 字号跟随系统字体缩放（用 `sp`，不写死 `dp` 字号）。

## 4. 间距、圆角、触控

- 间距刻度：**4 / 8 / 12 / 16 / 24**。页面边距 16、卡片间距 12、卡片内边距 16、图标-文字 12、行内 8、徽标内 4/8。
- 圆角：卡片用 COUI 默认（`COUIRoundCorner`）；类型图标容器 12dp；徽标全圆；进度条圆头（4dp 高）。
- 触控目标 ≥ 48dp；`IconButton` 用它默认尺寸，不缩小。
- 统一进 `ui/theme/RunnerTokens.kt`：`object Spacing { val xs = 4.dp; val s = 8.dp; val m = 12.dp; val l = 16.dp; val xl = 24.dp }`，
  `object Radius`，`object Motion`（§6）。**不允许在组件里散落魔法数**（审计项）。

## 5. 组件规范

### 5.1 任务卡片 2.0

```
┌──────────────────────────────────────────────────────┐
│  ┌──────┐   Ubuntu 24.04.iso                 ⋯   ⏸   │   ← 44dp 类型容器 · 标题 bodyL · 「⋯」+ 主操作
│  │  ▶   │   4.2 MB/s · 剩 1:32 · 620 MB / 3.4 GB     │   ← 元信息行 bodyS secondary，tnum
│  └──────┘   ▓▓▓▓▓▓▓▓▓▓▓▓▓░░░░░░░░░░░░░░░░  62%      │   ← 进度条 4dp + 百分比右对齐
└──────────────────────────────────────────────────────┘
```

- 左：44dp 圆角容器（`container4` 底 + 类型语义色 glyph，见 §5.9）。
- 中：标题 `bodyL`（1 行）；元信息行 `bodyS`，字段随状态变：

  | 状态 | 元信息行 | 右侧徽标 |
  | --- | --- | --- |
  | Active | `4.2 MB/s · 剩 1:32 · 620 MB / 3.4 GB` | 无 |
  | Waiting | `排队中 · #2`（`#2` 是 `container4` 小徽标） | 无 |
  | Paused | `已暂停 · 620 MB / 3.4 GB` | 无 |
  | Error | 错误提示（`error` 色） | `失败`（`containerRed`） |
  | Complete | `已完成 · 3.4 GB · 12-25 14:02` | `完成`（`containerGreen`，校验通过加 ✓） |

- 右上：`⋯`（`OverlayListDialog` 全部动作）+ **一个主操作**（Active → 暂停；Paused/Waiting → 继续；Error → 重试；
  Complete → 打开）。**[D1]** 主操作放右上与 `⋯` 并排（推荐）还是右下单独一行？
- 进度条：**[D2]** 细线性条（推荐，4dp，`primary`）；详情页用环形。
- 徽标：**[D3]** 只给非 Active 状态（推荐，Active 的「在跑」由速度与进度条表达）。
- 失败卡：元信息下加一行「错误分类 + 换招重试」（`TextButton`，`error` 色文字）。
- 完成卡：`已完成 · 3.4 GB · 12-25 14:02`，`⋯` 里给 分享 / 导出 / 复制链接 / 删除。
- 卡片点击 → 详情页（全屏，`coui-nav`）；长按 → 进入多选。

### 5.2 列表、分组、筛选

- 顶部：`TopAppBar` 大标题（「下载」/「已完成」/「设置」）+ 搜索胶囊（`rememberTopAppBarSearchState`，已有）。
- 大标题下：**筛选 chip 行**（`ChipTabRow` 或 `ChipGroup`）：全部 / 进行中 / 已完成 / 失败；
  右侧「排序」入口（添加时间 ↓ 默认 / 名称 / 大小 / 状态）。
- **[D4]** 分组头默认按状态分组（推荐：`进行中 · 3` / `等待 · 2` / `失败 · 1` / `已完成 · 12`），用 `PreferenceCategory`；
  选了筛选 chip 时隐藏分组头只留筛选结果。
- 多选模式：长按卡片进入；顶栏换成「已选 3 项」+ 全选 / 反选；底部 `FloatingToolbar`：暂停 / 继续 / 删除 / 更多（限速、标签）。
- 左滑（`SwipeActionItem`）：暂停 / 删除；删除一律走 `ConfirmDialog`。
- 下拉刷新：`PullToRefresh`（重连 RPC + 拉一次 `tellActive/tellWaiting/tellStopped`）。
- 列表项动画：`animateItem()`（出现 / 消失 / 移动）。
- 密度（设置项）：标准（卡片内边距 16）/ 紧凑（12，元信息行只留速度与百分比）；默认标准 **[D8]**。

### 5.3 任务详情（全屏页，替换 `TaskDetailDialog`）

```
←   Ubuntu 24.04.iso
┌ 概览 ────────────────────────────────────────┐
│  (环)  62%   4.2 MB/s · 剩 1:32              │
│        620 MB / 3.4 GB                        │
└──────────────────────────────────────────────┘
┌ 信息 ────────────────────────────────────────┐
│  保存路径   /storage/emulated/0/Download/…   ⧉ │
│  下载地址   https://…                        ⧉ │
│  分片       16 × 8 连接                       │
│  校验和     sha256 ✓ 通过                     │
│  添加时间   12-25 13:40                       │
└──────────────────────────────────────────────┘
┌ 速度 ────────────────────────────────────────┐
│  ╱╲╱‾╲╱‾‾╲___   60 秒 sparkline（Canvas）    │
└──────────────────────────────────────────────┘
┌ 动作 ────────────────────────────────────────┐
│ 暂停/继续 · 限速 · 改文件名 · 打开 · 分享 · 删除 │
└──────────────────────────────────────────────┘
```

- 过渡：共享元素（类型图标容器）+ 页面淡入；返回手势用 `coui-nav`。
- 宽屏（≥600dp）：`ListDetailLayout`，左列表右详情（**[D9]** 推荐）。

### 5.4 统计卡（下载页顶部或独立「统计」页）

- 今日流量卡：下行 / 上行（`displayS` tnum）+ 今日累计 + 60 s sparkline。
- 当前全局速度与限速状态（限速生效时 `yellow` 小徽标「限速 1 MB/s」）。

### 5.5 设置页

- 分组（`PreferenceCategory`）：**下载** / **网络与 RPC** / **外观** / **通知** / **自动化** / **浏览器插件** / **关于**。
- 「浏览器插件」页（v0.8 起）：开关「启用本地接口」、端口、Token（掩码 + 复制）、「复制连接码」、「局域网访问」子项（默认关）。
- 外观页：颜色模式 6 项、深色风格（跟随 / 增强 / 适中 / 柔和，COUI `DarkStyle`）、列表密度、动效开关。
- 关于页：版本、检查更新、更新日志、隐私说明、崩溃日志导出、开源许可。

### 5.6 弹层

- 对话框：`OverlayDialog` + `DialogButtonBar`；输入：`OverlayInputDialog`；列表单选/多选：`OverlayListDialog`；
  长按菜单：`OverlayContextMenu`；底部表单：`OverlayBottomSheet`。
- 所有 `Overlay*` 放在页面 `Scaffold` 的 overlays 槽，**不放 lazy item 里**。
- 结果反馈：`SnackbarHostState.showSnackbar`。

### 5.7 通知

- 渠道：`progress`（低重要性、静默、无声音）、`complete`（默认）、`error`（高）、`service`（常驻、低）。
- 小图标：自绘单色矢量 `ic_stat_download.xml`（替换 `android.R.drawable.*`）。
- 汇总通知：速度 + 进度 + 暂停/继续动作；每任务通知由现有开关控制。
- 完成通知：点击打开文件；动作「分享」「打开文件夹」。
- 同组 `groupKey = "runner"`，汇总为 group summary。

### 5.8 空态与插图

- 位置：下载页空 / 已完成空 / 搜索无结果 / 历史空。
- 用 `EmptyState`（COUI 组件）+ 自绘矢量插图（160dp，线宽 2，圆角端点，单色 `container*` + `primary` 点缀），
  明暗两套通过 `colors.isDark` 选。

### 5.9 图标

- 功能图标：`COUIIcons`（`coui-icons`）。
- 自绘文件类型图标：视频 / 音频 / 文档 / 压缩包 / 安装包 / 图片 / 种子 / 其它。
  规格：24dp glyph，容器 44dp，圆角 12，容器底 `container4`，glyph 语义色：
  视频 `blue`、音频 `purple`、文档 `orange`、压缩包 `yellow`、安装包 `green`、图片 `cyan`、种子 `violet`、其它 `labelSecondary`。
- **[D6]** 用上表语义色（推荐）还是全部 `labelSecondary` 单色？

### 5.10 应用图标（v0.9）

- 现为 Android Studio 模板（绿色机器人头），需重画：`ic_launcher_background.xml` + `ic_launcher_foreground.xml` +
  `monochrome` 变体，`mipmap-anydpi` 自适应。
- **[D7]** 两个方向（我推荐 A）：
  - **A**：深色 squircle 底（`#0B1220` → `#123B6D` 渐变）+ 白色下载箭头 + 主色速度弧线；monochrome 只留箭头与弧线。
  - **B**：白底 + 主色圆角方块 + 白色箭头（更亮、更「系统」）。

## 6. 动效（`object Motion`）

| 场景 | 时长 | 曲线 |
| --- | --- | --- |
| 按压 / chip 切换 | 150 ms | `CubicBezier(0.2f, 0f, 0f, 1f)` |
| 出现 / 消失 / 展开 / 徽标切换 | 250 ms | 同上 |
| 页面过渡（详情页） | 350 ms | `coui-nav` 默认 |
| 进度条数值 | 400 ms linear | 数值插值 |
| 速度数字 | 每 500 ms 刷新，`tnum` 防抖 | — |

- 不确定状态（连接中）用 COUI `InfiniteProgressIndicator`。
- 触感：进入多选、暂停/继续、完成、删除确认用 `rememberCouiHaptic()`（`CouiHapticEffect.Switch / SteppingShort`）。
- 系统关闭动画（`Settings.Global.ANIMATOR_DURATION_SCALE == 0`）时把上表时长置 0。

## 7. 宽屏与无障碍

- ≥600dp：列表 + 详情双栏（`ListDetailLayout`）；设置页内容限宽 640dp 居中；FAB 保留。
- 无障碍：所有图标按钮有 `contentDescription`；`stringResource` 覆盖中英；触控 ≥48dp；TalkBack 朗读顺序 = 视觉顺序；
  动态字体不截断关键信息（标题可省略，速度/百分比不省略）。

## 8. 资源与文件清单（v0.9 交付物）

- `ui/theme/RunnerTokens.kt`（`Spacing` / `Radius` / `Motion`）
- `ui/component/FileTypeIcon.kt`、`TaskCard.kt`（2.0 版）、`Sparkline.kt`、`EmptyIllustration.kt`
- `res/drawable/ic_stat_download.xml` 等通知小图标、`res/drawable/ic_file_*.xml`（如走矢量）
- 新应用图标（`ic_launcher_background/foreground.xml` + 重生成 `mipmap-*/ic_launcher*.webp`，脚本导出）
- Paparazzi（或 Roborazzi）快照：卡片 5 态 × 明暗、详情页、设置页、空态、双栏布局

## 9. 已拍板（D1–D9，2026-12-25：全部按推荐）

| # | 问题 | 结论 |
| --- | --- | --- |
| D1 | 主操作位置：右上与 `⋯` 并排 / 右下单独一行 | 右上并排 |
| D2 | 进度条：4dp 线性条 / 环形 | 线性条（详情页用环） |
| D3 | 状态徽标：只给非 Active / 每张卡都给 | 只给非 Active |
| D4 | 默认分组：按状态分组 / 平铺 | 按状态分组 |
| D5 | 默认排序：添加时间新→旧 / 其它 | 添加时间新→旧 |
| D6 | 类型图标：语义色 / 单色 | 语义色 |
| D7 | 应用图标：方向 A / B | A |
| D8 | 列表密度默认：标准 / 紧凑 | 标准 |
| D9 | 宽屏双栏：做 / 不做 | 做 |

