# LiquidGlass

这是从 `LiquidGlass-v0.2.3-backdrop.11.apk` 恢复的可编辑 Java 工程。使用标准 Gradle Wrapper 和 Android application 模块，包含原版微信、QQ 底栏玻璃效果、微信聊天输入栏及模块设置页。

## 使用

在 LSPosed 中启用模块，勾选微信或 QQ 后重启对应应用。模块首页提供教程和框架状态，「关于项目」显示项目地址及本机信息。

- 微信首页底栏开关位于「我 → 设置 → 界面与显示 → 支持横屏模式」下方。
- 微信聊天输入栏开关位于「我 → 设置 → 聊天」的转文字提示选项下方。
- QQ 底栏开关位于「头像 → 设置 → 通用 → 主页底部导航栏设置 → 频道」下方。

颜色开关跟随各自的首页悬浮底栏。关闭底栏后保留颜色选择。当前已核对的构建、已知限制和验证命令见 [兼容性记录](COMPATIBILITY.md)。

## 打开与构建

在 Android Studio 中通过 **File → Open** 打开本目录 `liquidglass-android`。Gradle 使用 JDK 21，Wrapper 固定为 Gradle 9.9.1，Android Gradle Plugin 固定为 9.5.1。SDK Manager 需提供 Android SDK Platform 37.0 与 Build Tools 36.0.0。本机的 `local.properties` 已指向具备这两项的 SDK。换机器时由 Android Studio 设置 `sdk.dir`，或提供 `ANDROID_HOME`。

在本目录的 PowerShell 中执行：

```powershell
.\gradlew.bat :app:assembleDebug :app:lintDebug
```

- APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。
- Lint 报告位于 `app/build/reports/lint-results-debug.html`。
- 源码位于 `app/src/main/java`，字符串位于 `app/src/main/res`，LSPosed 元数据位于 `app/src/main/resources/META-INF/xposed`。

## 发布正式版

从 [GitHub Releases](https://github.com/AieXile/WeChat_LiquidGlass/releases/latest) 下载签名 APK。首次由测试版切换到正式版需要卸载旧模块，重新安装并确认 LSPosed 作用域。无需卸载微信或 QQ。

将待发布提交推到主分支后，为该提交推送形如 `v主版本.次版本.修订号` 的新标签。例如发布下一个版本时执行

```bash
git tag -a v0.2.5 -m "LiquidGlass v0.2.5"
git push origin refs/tags/v0.2.5
```

[Android Release](.github/workflows/release.yml) 使用去掉 `v` 的标签作为版本名，版本号为 17 加该工作流的运行序号。首次发布为 `0.2.4`（18），重新运行同一次构建会保留版本号。普通分支推送不会发布。

工作流运行兼容性测试和 Release Lint，构建并签名，核验证书、清单、对齐和 LSPosed 元数据，最后发布 APK 及 SHA-256 文件。可在打标签前添加 `release-notes/v0.2.5.md` 等同名说明文件，缺省使用 GitHub 自动生成的说明。

仓库 Actions Secrets 中的 `RELEASE_KEYSTORE_BASE64` 保存 Base64 编码的 PKCS#12 签名库，`RELEASE_KEYSTORE_PASSWORD` 为库和密钥共用的密码，别名为 `liquidglass`。请单独备份签名库和密码，保留同一正式证书以支持覆盖升级。

## 基线与验证

- 原版 APK 的 SHA-256 为 `236571869fb6103b170a0dd928b0d7420d62cc425b5b303a0faa190cdef03a1b`。Java 和资源由 JADX 1.5.7 从该包提取。对照原 DEX 修复了拖动指示器的分支、反射调用的异常路径及回调的 Java 编译问题。源码保留了部分反编译命名。
- 原版包名 `io.github.liuran001.mmliquidglass`，版本名称 `0.2.3-backdrop.11`，版本号 `17`，最低 API `26`，目标 API `34`。新工程使用 API 37 编译。libxposed API `102.0.0` 仅用于编译，服务由 Maven 依赖 `io.github.libxposed:service:102.0.0` 提供。
- 已完成干净构建和 Lint，共 0 个错误、22 条警告。已核对 APK 对齐、签名、设置页和服务 Provider、模块类，以及全部 7 项字符串的值和资源 ID。4 个 Xposed 元数据文件与原版逐字节相同。构建包中未发现 Liquify 或打包进去的 libxposed API 类。
- Debug APK 使用本机 Android 调试证书。原版与重建包的证书不同，Android 无法直接覆盖安装。真机运行需在测试设备上安装后从模块设置页打开，并在 LSPosed 中验证微信、QQ 的模块加载、底栏点击和滑动，以及微信输入栏。此迁移尚未完成这些运行时验证。
- 公开的 [WeChat-LiquidGlass v0.2.3 源码](https://github.com/liuran001/WeChat-LiquidGlass/tree/f2d40f4e40172aa6728cbc70485ca8cf727b930c) 用于核对来源与构建信息。`backdrop.11` 的恢复内容以本地原版 APK 为准。公开版本的 MIT 许可见 [LICENSE](LICENSE)。
