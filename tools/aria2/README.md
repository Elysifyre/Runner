# tools/aria2 — 验证用 aria2c 二进制（不提交，仅供 Phase 0 验证）

本目录在 Phase 0 验证时临时存放了预编译的 `aria2c`，**不要提交到 git**（已在 .gitignore 中排除）。

## Phase 0 验证结论（重要）

从 `devgianlu/aria2-android` v1.37.0 / v1.35.0 下载的预编译 `aria2c`（x86_64 / arm64-v8a）
推送到 Android 模拟器后**无法启动**：

```
Exception caught
Exception: [Platform.cc:125] errorCode=1 OSSL_PROVIDER_load 'legacy' failed.
```

原因：这些构建使用 **OpenSSL 3.x** 且 `no-shared` 静态链接；aria2 启动时尝试加载
`legacy` provider 模块，但该模块在静态链接的 Android 可执行文件里不存在。

结论：**不能直接用社区预编译产物**，需要自己构建（见 `docs/PLAN.md` §1.2、§3 阶段 2）。
