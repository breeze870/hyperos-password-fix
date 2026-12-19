# 微秘钥

在 HyperOS 选择密码自动填充和通行密钥首选服务。右上角进入权限设置，先运行 Shizuku，再授权。只修改系统服务选择，按系统读回的值显示结果。应用不读取密码内容。

模拟器验证未授权流程，已授权切换和读回请在支持的 HyperOS 设备上核对。

[下载正式版](https://github.com/breeze870/micro-key/releases/latest) · Android 14 及以上 · `com.micro.key`

2.0 使用独立应用标识，请重新授权和设置。

## 构建与测试

使用 JDK 17、Android SDK Platform 36 与 Build Tools 36.0.0。项目使用 Gradle Wrapper、Java 和原生 View。运行 `./gradlew :app:testReleaseUnitTest :app:lintRelease :app:assembleRelease`。正式签名由 GitHub Actions 完成。

源码按界面、规则、数据和系统适配分包。单元测试位于 `app/src/test`，模拟器回归脚本位于 `ci/`。

## 发布

在 `version.properties` 递增版本。推送主分支后，工作流校验包名、版本、签名并在 Android 16 模拟器运行已签名 APK。成功后发布 `MicroKey-版本号.apk` 与 SHA-256 文件。请将发布密钥和口令保存在对应仓库的 Actions Secrets 中。
