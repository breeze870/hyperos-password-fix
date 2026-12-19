# 微秘钥

## 功能

当澎湃 OS 自带设置无法切换凭据服务时，通过 Shizuku 直接修改系统配置，分别选择**账号密码自动填充**和**通行密钥首选**服务。切换后读回系统配置确认，未授权时只读。已有密码和通行密钥仍保存在原管理器中。

## 第 1.3 版界面

春季矿山昼夜场景和宝石钥匙图标。首页分别选择自动填充和通行密钥服务，右上角进入二级权限设置。底栏并列显示两项实际选择。未授权时只读，系统限制读取时会显示未能读取。保存后以系统读回的结果为准。

下载安装包请看 [GitHub Releases](https://github.com/breeze870/hyperos-password-fix/releases/latest)。需要 Android 14 或更高版本。

## 原版真机验证环境

仅在 **小米 15（24129PN74C）**、**国行澎湃 OS 4.0.3.0（OS4.0.3.0.XOCCNXM）** 上做过真机验证。

| 软件 | 真机版本 |
| --- | --- |
| Bitwarden | `2026.10.1` |
| Google 密码管理工具 | `2026.08.09.965935303.1-release` |
| 小米密码管理器 | `1.1.26` |
| Google Play 服务（提供 Google 凭据服务） | `26.34.36 (260400-981326859)` |
| Shizuku（thedjchi 版） | `13.7.0-thedjchi` |

## 构建与安装

需要 JDK 17 或更高版本、Android SDK Platform 36.1 和 Build Tools 37.0.0。SDK 若装在自定义位置，先设置 `ANDROID_SDK_ROOT`。

```sh
./build.sh
adb install -r build/hyperos-password-fix.apk
```

包名保持为 `app.hyperos.passwordfix`。官方 Release 可直接安装，覆盖同包名的旧版需要相同签名。通过本地临时密钥构建的 APK 不应覆盖正式版。首次使用时，在右上角权限设置里确认 Shizuku 状态。

## 通过 GitHub Actions 发布

发布相关文件推送到 `main` 后，Actions 自动选择正式版本号、签名、验证 APK 并在 Android 35 模拟器执行普通安装。验证通过才创建新的 Git 标签与 GitHub Release；已有标签和附件不会被覆盖。下载文件名为 `MicroKey-X.Y.Z.apk`，Release 上显示中文应用名称并附 SHA-256 校验文件。仓库声明版本未高于已有正式版本时，自动使用最新正式版本的下一个补丁号。在 Actions 里也可手动重跑；已为同一提交发布时不重复发版。

继续使用仓库的 `ANDROID_RELEASE_KEYSTORE_BASE64`、`ANDROID_RELEASE_KEYSTORE_PASSWORD` 和原密钥别名 `hyperos-password-fix`。请保管好同一份签名密钥，后续版本保持覆盖升级兼容。
