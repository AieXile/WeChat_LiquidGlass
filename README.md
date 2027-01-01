# LiquidGlass

LiquidGlass 是一款 Android LSPosed 模块，为 QQ 和微信添加悬浮玻璃底栏、聊天顶栏和输入栏；微信还支持圆角分组卡片与会话左滑操作。首页和聊天页的效果可以分别开启。

**[下载正式版 APK](https://github.com/AieXile/WeChat_LiquidGlass/releases/latest) · [LSPosed 模块仓库](https://github.com/Xposed-Modules-Repo/io.github.aiexile.liquidglass) · [版本记录](https://github.com/AieXile/WeChat_LiquidGlass/releases) · [Telegram 更新频道](https://t.me/wechat_liquidglass) · [Telegram 交流群](https://t.me/WeChat_Liquidglassgroup)**

[效果预览](#效果预览) · [主要功能](#主要功能) · [安装与启用](#安装与启用) · [兼容性说明](#兼容性说明) · [常见问题](#常见问题)

> [!WARNING]
> **仅供学习、研究和个人测试。** 本项目与腾讯、QQ、微信及 Apple 均无官方关联。模块通过 LSPosed 在应用进程中修改界面，可能触发账号风控，存在功能受限或封号风险。请勿使用主账号测试。
>
> 应用更新、第三方主题或其他模块可能导致界面错位、输入异常或闪退。实时模糊和折射也会增加耗电与发热。建议先备份重要数据，在测试设备上按需开启。

## 效果预览

点击任意图片可查看原图。

### QQ

依次为聊天页（悬浮顶栏、无框输入栏与快捷工具栏）、键盘弹出态和联系人页悬浮底栏。

<p align="center">
  <a href=".github/assets/qq-chat.webp"><img src=".github/assets/qq-chat.webp" width="31%" alt="QQ 聊天页默认态，悬浮顶栏和双排无框输入栏与快捷工具栏"></a>
  &nbsp;
  <a href=".github/assets/qq-chat-keyboard.webp"><img src=".github/assets/qq-chat-keyboard.webp" width="31%" alt="QQ 聊天页键盘弹出态，悬浮输入栏贴合键盘上方并调整圆角"></a>
  &nbsp;
  <a href=".github/assets/qq-contacts.webp"><img src=".github/assets/qq-contacts.webp" width="31%" alt="QQ 联系人页和悬浮玻璃底部导航栏"></a>
</p>

### 微信

文字模式下表情按钮嵌在输入框右端；切到语音模式时分离成独立圆键。右图为「我」页面的圆角分组卡片与悬浮底栏。

<p align="center">
  <a href=".github/assets/wechat-chat-text.webp"><img src=".github/assets/wechat-chat-text.webp" width="31%" alt="微信聊天页文字输入模式，表情按钮嵌在输入框右端"></a>
  &nbsp;
  <a href=".github/assets/wechat-chat-voice.webp"><img src=".github/assets/wechat-chat-voice.webp" width="31%" alt="微信聊天页语音输入模式，表情按钮分离为独立圆形按钮"></a>
  &nbsp;
  <a href=".github/assets/wechat-me.webp"><img src=".github/assets/wechat-me.webp" width="31%" alt="微信「我」页面的个人资料卡、圆角分组卡片和悬浮底栏"></a>
</p>

## 主要功能

### 模块管理

- **主页**：查看框架和微信、QQ 实际适配状态，在识别到对应控件后直接管理开关及配色。
- **设置**：收集适配信息，查看使用与配置指引，管理桌面图标和更新通知。
- **关于**：检查和下载正式版本，查看更新日志或前往项目社区。

### QQ

- **禁言群**也能使用悬浮顶栏和玻璃底栏。禁言提示和发言限制由 QQ 管理。折叠的群待办使用半透明背景，保留原有的点击和关闭操作。
- **悬浮顶栏**：聊天效果默认开启。昵称或群名与后面的标识、人数一起居中，状态行独立居中，长标题会为两侧按钮留白；左侧玻璃包裹返回键与未读数，右侧随通话、菜单等按钮展开。
- **无框双排输入栏**：输入框和快捷工具共用一块悬浮玻璃。输入区没有单独的底色和描边，两者之间用两端渐隐的细线分隔，聚焦时随「底栏和发送键颜色」轻微加深。输入多行文字时，底栏随输入框增高。
- **引用条与发送键**：引用条使用同色系圆角背景，在适配的布局中向发送键一侧延伸，点按和取消引用仍由 QQ 处理。发送键显示为圆形上箭头，空输入时呈灰色，可发送时使用自选颜色（默认蓝色，浅色按钮配深色箭头）。浅色模式下，「我的电脑」快捷入口和「＋」面板图标使用淡蓝灰底色。
- **圆角适配与键盘过渡**：Android 12 及以上，贴近屏幕底部的双排聊天栏会根据系统报告的屏幕圆角调整四个外角，半径最多为玻璃高度的一半。键盘开合时，圆角和两侧间距平滑过渡（关闭系统动画时直接切换）。底部沿用 QQ 原有间距，不额外为系统导航条抬高。
- **透出与交互**：已适配的聊天页滚动历史消息时，消息可从玻璃后方经过；按住按钮拖动有跟手效果，松手回弹。发送、键盘切换及原有点击、长按操作仍由 QQ 处理。

### 微信

- **聊天顶栏与输入栏**：文字模式下表情按钮嵌在输入框右端，切换语音模式时分离为独立圆形按钮；顶栏采用悬浮圆形返回与更多按钮。
- **圆角分组卡片**：开启「首页悬浮底栏」后，「我」和「发现」按原有分组显示圆角卡片，红点和各项入口照常使用。
- **会话左滑操作**：开启「首页悬浮底栏」后，在首页向左滑动会话可选择「标为已读／未读」「不显示」或「删除」。右滑、轻点列表其他位置或上下滚动即可收起，滑到底不会自动删除。操作沿用微信简体中文长按菜单，特殊会话缺少对应选项时会显示原菜单。

### 自定义配色

- **入口**：模块主页识别到对应功能后，可直接调整配色。也可在对应应用内操作：QQ 开启「首页悬浮底栏」或「聊天悬浮输入栏」后点「底栏和发送键颜色」；微信开启「首页悬浮底栏」后点「底栏图标和文字颜色」。
- **方式与规则**：支持预设色、RGB 调节或六位色码（如 `#1677FF`），选「跟随应用」可恢复原色。QQ 与微信分别保存，深色模式会自动提亮偏暗的颜色；角标和微信聊天栏不受影响。

## 玻璃效果来自哪里？

本项目沿用 [liuran001 的 WeChat-LiquidGlass](https://github.com/liuran001/WeChat-LiquidGlass) 模块基础。微信聊天页直接依赖 [Kyant0 的 AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)（Backdrop 2.0.2 和 Shapes 1.2.1）：原生 View 负责触摸和输入，圆形按钮采用 LiquidButton 参数，输入框采用 LiquidBottomTabs 参数；顶栏背景清晰，渐变模糊仅覆盖系统状态栏。作用域适配依赖该版本的底层实现，升级时需复测。旧版融合效果参考 [Liquify 2.0.0](https://github.com/3bdul7akim/liquify/tree/78e011c458a722d1df058d7c01d8e7f969e41cb8)。

- **Android 13 及以上**：支持透镜与完整折射。
- **Android 12**：保留模糊效果。
- **Android 8.0–11**：使用半透明底色。

**当前液态玻璃方案主要还原 iOS 26 风格。** 暂无 iOS 27 风格或切换选项；如果你想要的是 iOS 27 的液态玻璃效果，本项目目前不适合你。

## 安装与启用

1. 确认设备已安装支持 **libxposed API 102** 的 LSPosed 框架。模块最低支持 Android 8.0，完整的聊天栏折射与融合需要 Android 13 及以上并开启硬件加速。
2. 从上方[发布页](https://github.com/AieXile/WeChat_LiquidGlass/releases/latest)下载并安装 APK，打开一次 LiquidGlass 查看框架状态。
3. 在 LSPosed 中启用 LiquidGlass，作用域只勾选需要的应用，然后完全退出并重新打开 QQ 或微信。
4. 进入需要适配的首页或聊天页，返回 LiquidGlass 模块主页，识别到对应功能后即可直接管理开关及配色。原应用内的设置入口仍然保留（按简体中文菜单适配）。

| 想改的功能 | 在哪里打开 | 开关名称 |
| --- | --- | --- |
| QQ 首页底栏 | 头像 → 设置 → 通用 → 主页底部导航栏设置 →「频道」下方 | 首页悬浮底栏 |
| QQ 聊天顶栏、输入框和快捷工具栏 | 头像 → 设置 → 通用 → 主页底部导航栏设置 | 聊天悬浮输入栏 |
| 微信首页底栏 | 我 → 设置 → 界面与显示 →「支持横屏模式」下方 | 首页悬浮底栏 |
| 微信聊天顶栏和输入栏 | 我 → 设置 → 聊天 | 聊天悬浮输入栏 |

> 微信的「聊天悬浮输入栏」通常在转文字提示选项下方，部分版本会显示在「使用独立的发送按钮」或「使用听筒播放语音消息」下方。

> [!NOTE]
> **从 v0.2.5 或旧测试版迁移**：v0.2.6 起统一使用新包名 `io.github.aiexile.liquidglass`，需要单独安装。请先在 LSPosed 停用旧模块，安装并打开新版，重新勾选 QQ 或微信后完全退出并重开对应应用，再重新配置开关和颜色，避免同时启用两个版本。确认正常后可卸载旧模块，无需卸载 QQ 或微信。

## 兼容性说明

- 已对 QQ 9.3.70（16410）、9.3.90（17090）、9.3.95（17260）和 9.5.5（17600）的设置入口与聊天页关键方法做过静态检查，并在 9.5.5 上核对了禁言群和群待办的控件布局。不同构建的实际显示效果可能有差异。
- **真机测试**：微信 8.0.80（3220）、QQ 9.3.70（16410）和 9.3.90（17090）的首页底栏做过真机测试。QQ 9.3.70 在 OnePlus PLZ110 上验证了浅色竖屏下的无框输入区、长引用和键盘开合时的圆角过渡；QQ 9.3.90 在魅族 21 上验证过早期版本的聊天页玻璃、清空输入和键盘收起，以及返回键、菜单、空输入发送键和六个快捷图标的拖动回弹。无框输入栏、引用延伸和键盘过渡在 9.3.90 上仅做了静态检查。
- **微信静态与真机范围**：已检查 8.0.71（3080）、8.0.72（3100）、8.0.74（3120）、8.0.76（3141）、8.0.77（3160）、8.0.78（3180）、8.0.79（3200）、8.0.80（3220）、8.0.81（3240）安装包的聊天顶栏、输入栏、消息菜单和设置入口布局及方法签名。聊天进场动画、未读数字和键盘避让在 8.0.80 上做了真机验证，其余构建仅做静态检查。定位参考了 [WCX 的 FloatingChatHeader](https://github.com/Johnny520/wcx/blob/dcd753c/app/src/main/java/com/Johnny/wcx/features/items/chat/FloatingChatHeader.kt) 对内嵌聊天页和独立窗口的区分。

## 常见问题

**微信分身怎么启用？**

模块识别的微信包名和主进程名都是 `com.tencent.mm`。如果系统分身使用独立用户空间，请在 LSPosed 中切换到分身所在用户，确认该空间已安装并启用 LiquidGlass，勾选该空间的微信，再完全退出并重开分身。若管理器没有列出分身，或分身改了包名，仅勾选主空间的微信无法覆盖它。

**怎么隐藏或恢复桌面图标？**

先确认能从 LSPosed 的 LiquidGlass 模块设置打开模块主页，再到「设置 → 通用」关闭「显示桌面图标」。恢复时从同一入口打开模块，重新开启「显示桌面图标」。如果管理器无法打开，可在已授权的电脑上执行 `adb shell am start -n io.github.aiexile.liquidglass/io.github.liuran001.mmliquidglass.SettingsActivity` 打开主页。

**怎么恢复原来的界面？**

关闭对应开关，再重新进入页面。如果应用无法启动，在 LSPosed 里取消该应用的作用域或停用模块，然后重启应用，无需清除聊天数据。

**没有开关，或者更新应用后效果失常？**

先确认 LSPosed 作用域包含目标应用、应用语言为简体中文，再完全退出并重新打开应用。进入相应首页或聊天页后返回模块主页；未实际识别到控件的功能不会显示开关。不同渠道的同版本安装包可能存在差异，详见[兼容性说明](#兼容性说明)。

**怎么反馈问题？**

先复现，再打开 LiquidGlass → 设置 → 适配诊断 → 收集信息 → 查看记录。若模块中没有回调记录，也可以在微信「设置 → 聊天」或 QQ「主页底部导航栏设置」中复制适配诊断。

报告保存在本机，可复制或清空，包含系统、框架、作用域、应用版本、APK 指纹、控件尺寸与回调状态。模块不采集聊天内容、账号、截图或系统日志，也不会自动上传。分享前请检查报告，并附上操作步骤、系统主题和实际现象。

遇到输入栏异常时，请在出现问题的聊天页点一下输入框，打开并收起键盘，再立即收集。请保留末尾的控件结构（包括 `LG1` 后面的各行），在 Issue 中用代码块粘贴。微信输入栏、QQ 会话、设置匹配失败和底栏查找失败各保留最近一次结构，时间可能不同。请核对报告时间，区分旧记录与刚才的复现。

<details>
<summary>维护者如何从日志复查微信输入栏</summary>

先核对版本号、构建号、base 和 split 指纹。依次查看 `RESUME`、`WX_CHAT_WATCH`、`WX_STRUCTURE`、`WX_FOOTER`、`CHAT_BOUND`、`WX_STATE`、`WX_DRAW`。若有 `WX_UNBOUND`、`WX_BLOCKED`、`CHAT_LAYOUT`，结合时间和后续恢复记录判断。绘制回调不能证明最终视觉效果。

把完整诊断保存为 UTF-8 的 `report.txt`，在仓库根目录用 JDK 运行以下命令。工具直接调用模块的结构匹配逻辑，输出「原资源名→实际资源名@节点序号」。节点坐标相对于父控件，单位为像素。结构截断或缺行时需要补充完整样本。

```sh
javac -encoding UTF-8 -d build/replay app/src/main/java/io/github/liuran001/mmliquidglass/LayoutTrace.java tools/ReplayLayout.java
java -cp build/replay io.github.liuran001.mmliquidglass.ReplayLayout report.txt
```

定位参考 [乐信的 chat_footer](https://github.com/lex0m/lexin/blob/7e6871a9bdb92eb7ccf1376007e069cbe8b95a2a/assets/anchors.json)。8.0.80 的上游记录对应 3220。用现有 8.0.71、72、74、76、77、78、79、80、81 布局样本替换资源名后，结构规则均能找回 11 个控件。该结果仅为静态验证，Play 3204 仍需单独核对。

</details>

**怎么更新？**

打开模块时每 6 小时至多自动向 GitHub 查询一次正式版，也可在「关于 → 版本更新」中手动检查。发现新版本后，主页显示提示卡片；授权更新通知后，每个版本仅提醒一次。支持跳过版本、暂停和断点续传。下载与安装仍需主动确认；安装包会校验大小、可用的 SHA-256、包名、版本与签名，损坏时限次重试。安装成功后会清理过时更新文件，系统限制后台处理时在下次打开模块时补做清理。从旧包名迁移时，请按上方迁移说明重新启用新版。

## 源码与许可

使用 JDK 21、Android SDK Platform 37.2 和 Build Tools 36.0.0。在项目根目录运行 `./gradlew :app:assembleDebug`（Windows 使用 `.\gradlew.bat :app:assembleDebug`）。

工程从 `LiquidGlass-v0.2.3-backdrop.11.apk` 恢复。原模块采用 [MIT 许可](LICENSE)，Liquify 和 AndroidLiquidGlass 采用 Apache-2.0 许可。

模块管理界面使用 [Costben/coui17](https://github.com/Costben/coui17/tree/60675c85154f746339fb281b2bcb095e1770c537) 的 COUI17 组件（基于 [COUI](https://github.com/suqi8/COUI) 与 [Miuix](https://github.com/compose-miuix-ui/miuix)），导航使用 Miuix Nav 0.9.5-rc06，感谢相关开源项目贡献者。适用的 Apache-2.0 许可、NOTICE 与 Material Symbols 图标署名随 APK 一并提供；COUI17 所含 MPL-2.0 部分源码及许可见其上游仓库。
