# Runner — Release 流程

> 版本: v0.1
> 最后更新: 2026-12-25

## 1. 版本号规范

`app/build.gradle.kts` 里：

```kotlin
versionCode = 1      // 每次发版 +1，永不复用
versionName = "0.1.0"  // 语义化：0.1.0 / 0.2.0 / 1.0.0
```

- 发 `v0.x` 时 `versionName` 用 `0.<n>.0`。
- `versionCode` 必须是单调递增整数（Play 与升级安装都靠它）。

**当前发布状态：v0.2.0**（`versionCode = 2`，`versionName = "0.2.0"`）已打 tag 并发布
GitHub Release；release APK 用上面 §2 的 `C:\keys\runner-release.jks` 签名（`apksigner verify` 通过）。
v0.1.0（`versionCode = 1`）的 APK 仍在 `v0.1.0` 那个 tag 下可下载。

## 2. 签名

仓库**不包含** keystore。首次配置：

```bash
keytool -genkeypair -v -keystore runner-release.jks -alias runner \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Runner"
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

**实测注意（v0.1.0 踩过，务必照做）：**

- keystore 类型是 `PKCS12`（JDK 9+ 的 `keytool` 默认）。AGP 的 `KeystoreHelper`
  用 `KeyStore.getDefaultType()` 打开 store —— 在 JDK 11+ 上这是 `PKCS12`，
  所以**不要把 store 转成 JKS**；JKS 会报
  `KeytoolException: ... Keystore was tampered with, or password was incorrect`。
- `-dname` 里**不要带逗号+空格的额外字段**（`CN=Runner, OU=Runner, …` 在
  PowerShell `Start-Process -ArgumentList` / `cmd /c` 里会被拆成多个参数，keytool
  会把 `OU=Runner` 当成 illegal option，或生成一个 key password 与 store
  password 不一致的 keystore）。用 `-dname "CN=Runner"` 就够了。
  `storePassword` 与 `keyPassword` 必须相同（PKCS12 的要求）。
- 若报 `keystore password was incorrect` 且 `keytool -list -storepass <pw>` 能打开
  store —— 说明 store 密码对、**key 密码不对**，重新生成 keystore（不要试图修）。
- `keystore.properties` 里的反斜杠要写成 `\\`（properties 转义）；写成 `\k` 会丢字符。

**安全提醒**：

- `keystore.properties` 与 `.jks` **绝不提交**（`.gitignore` 已含 `keystore.properties`、
  `*.jks`、`*.keystore`）。
- 泄漏了 key 就没法再给同一个包名升级（同一个 `applicationId` 只认同一个签名）。
- CI 里用 GitHub Secrets 注入 keystore（base64 + 密码），不要写进 workflow 明文。
- **keystore 与密码要备份**（当前 v0.1.0 的 release key 在 `C:\keys\runner-release.jks`，
  密码在同目录 `pw.txt`；丢了就永远无法给 `com.elysifyre.runner` 发升级包）。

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
