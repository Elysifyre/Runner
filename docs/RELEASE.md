# Runner — Release 流程

> 版本: v0.1
> 最后更新: 2026-12-25

## 1. 版本号规范

`app/build.gradle.kts` 里：

```kotlin
versionCode = 1      // 每次发版 +1，永不复用
versionName = "1.0"  // 语义化：0.1.0 / 0.2.0 / 1.0.0
```

- 发 `v0.x` 时 `versionName` 用 `0.<n>.0`。
- `versionCode` 必须是单调递增整数（Play 与升级安装都靠它）。

## 2. 签名

仓库**不包含** keystore。首次配置：

```bash
keytool -genkeypair -v -keystore runner-release.jks -alias runner \
  -keyalg RSA -keysize 2048 -validity 10000
```

把 keystore 放到仓库根目录之外（例如 `C:\keys\runner-release.jks`），然后在
**仓库根目录**创建 `keystore.properties`（已 gitignore）：

```properties
storeFile=C:\\keys\\runner-release.jks
storePassword=<store password>
keyAlias=runner
keyPassword=<key password>
```

之后 `./gradlew :app:assembleRelease` 会自动读取它并签名；没有该文件时 release APK
保持 **unsigned**（构建仍成功）。

**安全提醒**：

- `keystore.properties` 与 `.jks` **绝不提交**（`.gitignore` 已含 `keystore.properties`、
  `*.jks`、`*.keystore`）。
- 泄漏了 key 就没法再给同一个包名升级（同一个 `applicationId` 只认同一个签名）。
- CI 里用 GitHub Secrets 注入 keystore（base64 + 密码），不要写进 workflow 明文。

## 3. 发布步骤

1. 更新 `versionCode` / `versionName`。
2. 更新 `NOTICE` / `docs/OPEN-SOURCE.md` 的版本表（如果依赖版本变了）。
3. 真机验证：`assembleDebug` → `adb install -r` → 走一遍下载、暂停、恢复、删除。
4. `./gradlew :app:assembleRelease` → `app/build/outputs/apk/release/app-release.apk`。
5. `git tag v0.x.0` + `git push --tags`。
6. GitHub Release：上传 APK + 附上 `LICENSE` 与 `NOTICE`，
   并在说明里给出 aria2 1.37.0 的源码地址与 `tools/build-aria2/` 复现方式（GPL 要求）。
7. 打 tag 后手动触发 `build-aria2` workflow，把 `aria2c-android` artifact 的
   `arm64-v8a` / `x86_64` 放进 `app/src/main/jniLibs/<abi>/libaria2c.so` 并提交
   （或者把二进制作为 release 附件）。

## 4. CI

- `.github/workflows/ci.yml`：`ktlintCheck` + `test` + `:app:assembleDebug`，
  并上传 debug APK artifact。
- `.github/workflows/build-aria2.yml`：交叉编译 aria2c（ubuntu + NDK r27c），
  上传 `aria2c-android` artifact。**这个 workflow 必须在 aria2c 二进制到位后手动触发一次。**
