# LiquidGlass

为 Android 微信和 QQ 添加悬浮玻璃底栏，也可以单独开启微信聊天输入栏。文字模式下，表情按钮在输入框内。切到语音模式，它会分离成独立的圆形按钮。

**[下载正式版 APK](https://github.com/AieXile/WeChat_LiquidGlass/releases/latest) · [版本记录](https://github.com/AieXile/WeChat_LiquidGlass/releases)**

> [!WARNING]
> **仅供学习、研究和个人测试。** 本项目与腾讯、微信、QQ 及 Apple 均无官方关联。模块通过 LSPosed 在应用进程中修改界面，可能触发账号风控，存在功能受限或封号风险。请勿使用主账号测试。
>
> 应用更新、第三方主题或其他模块可能导致界面错位、输入异常或闪退。实时模糊和折射也会增加耗电与发热。建议先备份重要数据，在测试设备上按需开启。

## 微信聊天栏实拍

| 文字输入 | 按住说话 |
| --- | --- |
| ![表情按钮嵌在输入框右端](.github/assets/text.png) | ![表情按钮与语音按钮分开](.github/assets/voice.png) |

## 玻璃效果来自哪里？

本项目沿用 [liuran001 的 WeChat-LiquidGlass](https://github.com/liuran001/WeChat-LiquidGlass) 模块基础。微信聊天页直接依赖 [Kyant0 的 AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) 发布的 Backdrop 2.0.2 和 Shapes 1.2.1。原生 View 负责触摸和输入，KyantLens 通过 KyantScope 连接 Backdrop 的效果作用域和 Android RenderNode。作用域适配依赖该版本的 JVM 实现，升级时需复测。圆形按钮采用 LiquidButton 的参数，输入框采用 LiquidBottomTabs 的参数。顶栏背景清晰，渐变模糊仅覆盖系统状态栏。Android 13 起支持透镜，Android 12 保留模糊，更早版本使用半透明底色。旧版融合效果参考 [Liquify 2.0.0](https://github.com/3bdul7akim/liquify/tree/78e011c458a722d1df058d7c01d8e7f969e41cb8)。

**这里采用的液态玻璃方案主要还原 iOS 26 风格。** 当前没有 iOS 27 风格，也没有切换到该效果的选项。如果你想要的是 iOS 27 的液态玻璃效果，本项目目前不适合你。

## 安装与启用

1. 确认设备已安装支持 **libxposed API 102** 的 LSPosed 框架。模块最低支持 Android 8.0，完整的聊天栏折射与融合需要 Android 13 或更高版本并开启硬件加速。
2. 从上方发布页下载并安装 APK。打开一次 LiquidGlass，查看框架状态。
3. 在 LSPosed 中启用 LiquidGlass，作用域只勾选需要的应用。完全退出并重新打开微信或 QQ。
4. 在对应应用的设置里找到下表中的开关。当前入口按简体中文菜单适配。

| 想改的功能 | 在哪里打开 | 开关名称 |
| --- | --- | --- |
| 微信首页底栏 | 我 → 设置 → 界面与显示 →「支持横屏模式」下方 | 首页悬浮底栏 |
| 微信聊天栏 | 我 → 设置 → 聊天 → 转文字提示选项下方 | 聊天悬浮输入栏 |
| QQ 首页底栏 | 头像 → 设置 → 通用 → 主页底部导航栏设置 →「频道」下方 | 首页悬浮底栏 |

开启首页底栏后，点「底栏图标和文字颜色」即可选预设色、调 RGB 或输入六位色码（如 `#1677FF`）。选择「跟随应用」可恢复原色。微信与 QQ 分别保存，深色模式会自动提亮偏暗的颜色。角标和聊天栏不受影响。

## 常见问题

**怎么恢复原来的界面？**

关闭对应开关，再重新进入页面。如果应用无法启动，在 LSPosed 里取消该应用的作用域或停用模块，然后重启应用。无需清除聊天数据。

**没有开关，或者更新微信后效果失常？**

先检查作用域和应用语言。微信 8.0.80（3220）、QQ 9.3.70（16410）和 9.3.90（17090）有过真机测试。同版本的不同渠道包也可能存在差异。

微信聊天顶栏、输入栏、消息菜单和设置入口已检查 8.0.71（3080）、8.0.72（3100）、8.0.74（3120）、8.0.76（3141）、8.0.77（3160）、8.0.78（3180）、8.0.79（3200）、8.0.80（3220）、8.0.81（3240）安装包的布局和方法签名。聊天进场动画和未读数字在 8.0.80 上做了真机验证，其余构建仅做静态检查。定位时参考了 [WCX 的 FloatingChatHeader](https://github.com/Johnny520/wcx/blob/dcd753c/app/src/main/java/com/Johnny/wcx/features/items/chat/FloatingChatHeader.kt) 对内嵌聊天页和独立窗口的区分。

**怎么反馈问题？**

先复现，再打开 LiquidGlass → 适配诊断 → 收集信息 → 查看记录。报告保存在本机，可复制或清空，包含系统、框架、作用域、应用版本、APK 指纹、控件尺寸与回调状态。诊断不采集聊天内容、账号、截图或系统日志，不自动上传。分享前请检查报告，附上操作步骤、系统主题和实际现象。

**怎么更新？**

模块首页每 6 小时至多自动向 GitHub 查询一次正式版，也可在「关于项目」右上角手动检查。更新需要自行下载安装。若从测试版换到正式版时提示签名冲突，只卸载旧的 LiquidGlass 模块，安装后重新确认作用域。保留微信和 QQ。

## 源码与许可

使用 JDK 21、Android SDK Platform 37.2 和 Build Tools 36.0.0。在项目根目录运行 `./gradlew :app:assembleDebug`，Windows 使用 `.\gradlew.bat :app:assembleDebug`。

工程从 `LiquidGlass-v0.2.3-backdrop.11.apk` 恢复。原模块采用 [MIT 许可](LICENSE)，Liquify 和 AndroidLiquidGlass 采用 Apache-2.0 许可。
