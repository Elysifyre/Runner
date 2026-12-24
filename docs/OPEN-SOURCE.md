# Runner — 开源与许可策略

> 状态: 待审核
> 最后更新: 2026-12-25

## 1. 结论

- **Runner 自身代码：GPL-3.0-or-later**
- **Must ship**：`LICENSE`、`NOTICE`、`docs/OPEN-SOURCE.md`（本文件）、应用内「关于 →
  开源许可」入口。
- **第三方清单**（必须逐个保留版权/许可声明）：

| 组件 | 版本 | 许可 | 用途 |
| --- | --- | --- | --- |
| aria2 | 1.37.0 | GPL-2.0-or-later | 下载引擎（`aria2c` 可执行文件，随 app 以 `libaria2c.so` 分发） |
| OpenSSL | 1.1.1w | OpenSSL/SSLeay（Apache-1.0 + 4-clause BSD-like） | aria2 依赖（TLS） |
| libssh2 | 1.11.0 | Revised BSD | aria2 依赖（SFTP） |
| c-ares | 1.21.0 | MIT | aria2 依赖（异步 DNS） |
| libexpat | 2.5.0 | MIT | aria2 依赖（Metalink/XML 解析） |
| zlib | 1.3 | zlib license (permissive) | aria2 依赖（gzip） |
| COUI | 2.3.0 | Apache-2.0 | UI 组件库（Compose Multiplatform） |
| Kotlin / Compose Multiplatform | 2.4.10 / 1.11.1 | Apache-2.0 | 语言/UI 框架 |
| AndroidX | 依 Gradle 解析 | Apache-2.0 | 基础库 |

（版本号会随构建脚本最终固定；以 `tools/build-aria2/versions.env` 与 Gradle 依赖报告为准，
并同步更新本表与 `NOTICE`。）

## 2. 为什么整项目选 GPL-3.0-or-later

- 我们要**随 APK 分发 `aria2c`**。aria2 是 **GPL-2.0-or-later**，属于强 copyleft。
- 只要你的程序分发了 GPL 程序，并与之构成一个作品，整个作品都要以兼容的 GPL 许可分发。
  Runner 自己的 Kotlin/Compose 代码与 aria2c 一起打入同一个 APK，最清晰、最不容易
  出合规争议的做法就是**整项目 GPL-3.0-or-later**。
- 这与同类开源项目的做法一致（Aria2Android / Aria2App 都走 GPL 路线）。
- **COUI 是 Apache-2.0**：GPL-3.0 项目可以包含 Apache-2.0 代码（两者兼容，
  GPLv3 §5/§6 + Apache-2.0 的兼容性条款）。我们不会改 COUI，只是依赖它。
- 若要在 APK 里带上 COUI 的图标/资源，保留其 Apache-2.0 的 NOTICE 即可。
- **未来可评估的替代方案**（不是首发方案）：改成"首次启动由用户自行获取 aria2c"（比如
  用户从 F-Droid/GitHub 下 aria2c 后导入），这时 Runner 自身代码可改用 Apache-2.0。
  但这会牺牲开箱即用体验，且仍然要处理"用户得到的 aria2c 也是 GPL"这件事，复杂度更高。

## 3. 具体 checklist（阶段 5 执行）

- [ ] 根目录 `LICENSE`：GPL-3.0-or-later 全文（从 https://www.gnu.org/licenses/gpl-3.0.txt 取）
- [ ] 根目录 `NOTICE`：列出上表所有第三方组件 + 版权行 + 许可名
- [ ] `docs/OPEN-SOURCE.md`（本文件）随仓库发布
- [ ] 每个 `.kt` 文件可选加 SPDX 头？→ **不强制**（大仓库通常只在 LICENSE + NOTICE 写明），
      但 Project 的 `README.md` 顶部要有 GPL-3.0 徽章与"License"小节
- [ ] 应用内「关于」页：可点击的「开源许可」入口（用 COUI preferences 的 ArrowPreference 打开
      一个 overlay 或系统 webview 里展示 licenses）
- [ ] README 写明 aria2 源码版本（1.37.0）、我们的 `tools/build-aria2/` 如何复现构建、
      以及 aria2c 二进制对应的 commit/tag
- [ ] `tools/build-aria2/` 里保存完整的构建参数（configure flags、OpenSSL 版本、NDK 版本、
      各 ABI 的 target），确保任何人能复现同样的二进制
- [ ] GitHub 仓库设置：License 识别为 GPL-3.0；Security 开启；Releases 附上 LICENSE/NOTICE
- [ ] （建议）在 README 声明 Runner 与 aria2 项目无隶属关系，只是使用其引擎

## 4. 合规注意

- **不要把 aria2 的修改版说成我们的**：保留 aria2 的版权声明与 `AUTHORS`/`COPYING`。
  由于我们**不修改** aria2 源码（只是编译），责任很小；如果 `tools/build-aria2/` 里打了任何
  patch，必须在 `tools/build-aria2/patches/` 保留并注明。
- 我们用了 aria2 的官方源码，**没有修改**也要提供源码可得性：GPL-3.0 要求分发二进制时
  可获取对应源码。做法：README 里给出 aria2 1.37.0 源码地址 + 我们的构建脚本，
  并在 Release 说明里附上源码链接。
- 不要移除 OpenSSL 等库的版权头；它们在静态链接进 `aria2c` 后依然存在，需要在 `NOTICE`
  中列出。
- 应用内**不**放任何与 GPL 冲突的闭源二进制（本方案无）。
