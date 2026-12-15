# WeChat LiquidGlass 交接交付文档

## 2026-12-15 多版本适配与界面修正

最新版以 [兼容性记录](COMPATIBILITY.md) 为准。应用内开关仍在原位置。模块主页只保留教程、运行状态和关于入口，已移除全局颜色开关与按压涟漪。下文为历史验证记录。

## 2026-12-15 应用内开关

主工程基于 `89c6702`。QQ 在「设置 → 通用 → 主页底部导航栏设置」的「频道」下方，微信在「设置 → 界面与显示」的「支持横屏模式」下方，微信聊天栏开关在「设置 → 聊天」的「展示「可按住 转文字」」下方。首页悬浮底栏、底栏图标和文字变黑分别由两个应用保存。微信聊天悬浮输入栏可独立切换。首页悬浮底栏关闭后，返回首页时重建已装饰的 Activity，恢复原生布局。再次开启时沿用原颜色选择。

沿用 `LiquidGlassModule` 对 `android.app.Instrumentation.callActivityOnResume(android.app.Activity): void` 的后置回调。新增 `HostSettings` 检查页面和控件结构，无匹配则跳过插入。各自私有的 `wx_liquid_glass_cfg` 保存 `floating_tabs`、`black_tabs` 和微信的 `floating_chat`。首次单独修改颜色前使用 LSPosed 的 `appearance/black_tabs`。清除宿主应用数据会重置对应设置。

| 真机安装包（均为 base，无 split，热更新情况未核实） | SHA-256 | 实测入口 |
| --- | --- | --- |
| 微信 8.0.80（3220） | `024c53bfc192c463d56b66a676d9133f6d5b1cdcd435601d02d4f6632a333152` | `com.tencent.mm.plugin.setting.ui.setting_new.CommonSettingsUI` 的 Toolbar 标题和 WxRecyclerView 内唯一匹配的开关行 |
| QQ 9.3.90（17090） | `b52a195f6c95f6e6710b242caf0e0e1b69fdfbae76afea4b22a62c6e4b7a4cb0` | `com.tencent.mobileqq.activity.QPublicFragmentActivity` 的 `public_fragment_class` 为 `com.tencent.mobileqq.fragment.BottomTabSetting.NewBottomTabSettingFragment`，校验 SettingOverScrollRecyclerView 和唯一的频道开关 |

魅族 21、Android 16、LSPosed 2.2.2 实测。从正常入口打开，日志命中 WeChat native rows added、QQ native rows added after channel 和五项 native settings 读写回调。离开并重新进入后无重复，关闭首页悬浮栏时颜色开关禁用。开关首页后通过 dumpsys activity 核对原生底栏父节点和宽度，重启后确认设置保留。两端均验证选中项原色与黑色切换。微信在文件传输助手中验证了原生和悬浮输入栏，首页关闭时聊天仍可开启。未覆盖其他构建、横屏、系统深色和读屏。构建及 lintDebug 通过，0 错误、23 警告。

### 原生设置项适配

本地 DEX 核对和真机视图树验证。微信在两个简体中文页面分别匹配一个原生开关。以同类控件的尺寸创建 `com.tencent.mm.ui.widget.MMSwitchBtn(Context)`，调用 `setCheck(boolean): void`、`setSwitchListener(iu5.l2): void`，由 `iu5.l2.onStatusChange(boolean): void` 保存。新增行跟随列表项回收，退出时移除监听。

QQ 复用 `com.tencent.mobileqq.widget.listitem.QUIListItemAdapter.q: java.util.List` 中原有模型及监听，在唯一的频道项后插入两个 `x(x$b, x$c)` 模型。开关由 `x$c$f(boolean, CompoundButton.OnCheckedChangeListener, boolean)` 配置，调用 `QUIListItemAdapter.i0(Group[]): void` 交回 QQ 渲染。真机视图树确认三个 `com.tencent.widget.Switch`。版本升级时需重新检查混淆名和原生行结构。

已装测试包 SHA-256 为 `e6bfb8a15119ca697c3ec79f5505c931db5d26b3d29b48f3c97dbb6df4c833bc`。

## 2026-12-07 原交接记录

- **交接日期**：2026-12-07
- **代码仓库**：`liquidglass-android`（GitHub 远端：`https://github.com/AieXile/WeChat_LiquidGlass.git`，分支：`main`）
- **模块版本**：`io.github.liuran001.mmliquidglass` `0.2.3-backdrop.11`（`versionCode = 17`）
- **验证宿主**：微信 Android `8.0.80`（`versionCode = 3220`），真机序列号 `DEVICE_SERIAL`（Android SDK 36，测试签名密钥 `../liquidglass-chat/work/chat-test.keystore`，alias `chat-test`）

---

## 一、已完成工作与代码变更

### 1. 聊天栏液态玻璃视觉与材质升级
- **文件**：[LiquifyGlassRenderer.java](app/src/main/java/io/github/liuran001/mmliquidglass/LiquifyGlassRenderer.java)
- **实现内容**：
  - **移除外围黑影**：去掉聊天栏按钮、Metaball 合并胶囊及展开面板外侧的黑色 Drop Shadow，消除浅色背景下四周灰黑投影圈。
  - **边缘色散与透镜景深**：开启聊天栏边缘色散（`BUTTON_DISPERSION = 0.24f`）与景深折射（`BUTTON_DEPTH_EFFECT = 0.35f`，`BUTTON_BLUR_DP = 1.8f`，`BUTTON_REFRACTION_HEIGHT_DP = 14dp`，`BUTTON_REFRACTION_AMOUNT_DP = 26dp`）。
  - **自适应边缘倒角（非刺眼纯白 / 非死黑）**：浅底上采用半透明冷灰暗石板色外缘（`adaptiveRimHairlineColor`：`0x00141820` 随亮度插值 `8%..16%` alpha）搭配柔和内高光；深底上使用银白高光。
  - **深色/黑色壁纸自动提亮**：在 `ensureButtonBackdrop` 与 `ensureAdaptiveBackdrop` 中根据背景 `5x5` 平均亮度，在暗底（`lum < 0.55f`）时正向提升 `brightness`（按钮最高 `+0.24f`、面板最高 `+0.26f`）并叠加自适应磨砂白面，避免黑底发黑。

### 2. 按压/拖动动效与 Metaball 融合
- **文件**：[GlassButtonInteraction.java](app/src/main/java/io/github/liuran001/mmliquidglass/GlassButtonInteraction.java)、[LiquifyGlassRenderer.java](app/src/main/java/io/github/liuran001/mmliquidglass/LiquifyGlassRenderer.java)
- **实现内容**：
  - 弹簧参数对齐 `Kyant0/AndroidLiquidGlass`（`PRESS_DAMPING = 0.5f`、`PRESS_STIFFNESS = 300f`、`DRAG_RESPONSE = 0.05f`、`DRAG_SCALE_DP = 4dp`）。
  - 语音/文本切换与拖动靠近时通过 `drawMergedPair`（`MERGE2_GLASS_SHADER` `smoothMin`）渲染双元素 Metaball 融合作态。

### 3. 修复“按住 说话”录音失效并避免覆盖微信原生触摸监听
- **文件**：[LiquidGlassModule.java](app/src/main/java/io/github/liuran001/mmliquidglass/LiquidGlassModule.java)、[WeChatComposer.java](app/src/main/java/io/github/liuran001/mmliquidglass/WeChatComposer.java)
- **问题原因**：此前通过 `setOnTouchListener` 观察手势，覆盖了微信 `Button id/p6x`（按住说话）原生 `OnTouchListener`。
- **修复方式**：
  - 在 `LiquidGlassModule` 新增 `hookBefore` 并对 `ViewGroup.dispatchTouchEvent(MotionEvent)` 挂接轻量前置监听（仅匹配 `ACTIVE_BY_FOOTER` 中的当前 `ChatFooter` 实例）。
  - `WeChatComposer.onFooterDispatchTouch` 仅做只读坐标观测与动画调度，不消费事件也不覆盖任何控件原有的 `OnTouchListener` / `OnClickListener`。
  - 真机实测在语音模式下长按 `"按住 说话"`（`input swipe 500 2248 500 2248 1600`），成功触发微信录音并发送语音消息。

### 4. `+` 菜单与表情面板几何及全区域透明自适应玻璃
- **文件**：[WeChatComposer.java](app/src/main/java/io/github/liuran001/mmliquidglass/WeChatComposer.java)、[LiquifyGlassRenderer.java](app/src/main/java/io/github/liuran001/mmliquidglass/LiquifyGlassRenderer.java)
- **实现内容**：
  - **贴边与圆角**：`updatePanelCardClipping` 将面板铺满 `(0, 0, pw, visiblePanelH)`，左、右、下三边贴齐屏幕边缘无空隙，仅顶部与聊天栏保持间隔；`Outline` 与 Shader 仅在左上/右上应用 `24dp` 圆角，左下/右下为 `0dp`。
  - **仅顶部高光**：`drawAdaptivePanel` 内禁用 Shader 四周高光，改为仅沿着顶部直边与左上/右上圆角绘制高光与冷灰边线（渐变至 `top + r` 处归零），左、右、下三边无高光。
  - **清除原面板遮罩**：在 `stripOpaquePanelChildBgs` 中清除 `AppPanel` 与 `SmileyPanelImpl` 内部全宽容器背景（含 `id/dcy` 透明化），并额外保存/清除 `NestedBounceView`（`id/dcb`）的 `NinePatchDrawable` `foreground`，在面板关闭或 `restore()` 时完整还原。
  - **自适应前景文字**：在暗底背景上将聊天栏 `toggle`、`emoji`、`+`、`record`（`"按住 说话"`）、`editor` 与 `+` 面板标签（`id/a12`）、表情分组标题（`id/dd3`）切换为浅色以保证可读性。

---

## 二、真机已验证范围

在设备 `DEVICE_SERIAL`（微信 `8.0.80` 浅色主题）下完成以下实测截图与交互确认：
- **浅色默认聊天背景（`#EDEDED`）**：聊天栏休息态、输入单行文本 `"Hello"` 居中与绿色发送按钮（`v5`）、`+` 面板与表情面板贴边圆角及顶部高光。
- **深色纹理聊天壁纸**：聊天栏自动提亮、`+` 面板与表情面板整体上下统一磨砂玻璃效果（`v8_idle` / `v8_plus` / `v8_emoji` / `v8_voice`）。
- **语音/文本模式切换 & 按住说话**：点击左侧切换按钮可正常切换模式，长按 `"按住 说话"` 可正常触发录音并发送。

---

## 三、未完成与待继续优化项

### 1. 光学效果进一步贴近参考 GIF（[5E69C06557B9200F496CE355FEA402B4.gif](../5E69C06557B9200F496CE355FEA402B4.gif)）
- 参考 GIF 的交互液滴内部几乎无模糊、透镜放大更清澈，边缘仅在划过文字/图标高对比边缘时呈现明显红青色散与柔和双层玻璃棱边。当前 `BUTTON_BLUR_DP = 1.8f`、磨砂白面叠加与色散系数（`0.24f`）属于折中版本，后续可拆出“低模糊透明光学胶囊”调优折射弧度曲线与色散强度。

### 2. 深色壁纸下的部分内部控件自适应反白未完善
- 在深色壁纸自动提亮后的聊天栏与面板中，以下原生控件因 WeChat 自定义绘制或独立颜色字段尚未适配亮色：
  - 输入框右侧内嵌语音图标（`WeImageView` 内部自定义 icon tint，见于 `mep` 内图标）。
  - 输入框提示文字（`"可按住 转文字"`）仍显示较暗灰色。
  - 表情面板顶部未选中 Tab 图标（`id/n0v`）及自定义表情空态提示（`"拍自己的表情"`）。

### 3. 尚未完成或尚未重新回归的测试场景
- **微信系统级深色模式（Dark Mode）**：本轮仅在浅色主题下测试了浅底与深色壁纸，未切换微信深色模式验证配色与前景还原。
- **多行文本输入与展开按钮（`id/b0i`）**：最新 `v8` 代码修改后未单独截图复验多行输入拉伸与左下展开按钮位置/点击热区。
- **拖动与取消录音手势回归**：未针对手指在聊天栏按钮上大范围拖拽的动态过程、语音录制中“上滑取消”以及连续高频切换语音/文字做视频/多帧回归。
- **其他模块页面与静态检查**：主底栏（`LiquidGlassInstaller` / `TabBarBridge`）与设置页未做回归；最新提交尚未单独重跑 `./gradlew :app:lintDebug` 与未知微信版本的降级路径验证。

---

## 四、后续构建与真机部署命令

```powershell
# 1. 编译 Debug APK 与 Lint
.\gradlew.bat :app:assembleDebug :app:lintDebug

# 2. 使用测试签名密钥重签并覆盖安装（示例路径）
copy app\build\outputs\apk\debug\app-debug.apk app\build\outputs\apk\debug\app-debug-signed.apk
apksigner sign --ks ..\liquidglass-chat\work\chat-test.keystore --ks-pass pass:android --ks-key-alias chat-test --key-pass pass:android app\build\outputs\apk\debug\app-debug-signed.apk
adb -s DEVICE_SERIAL install -r app\build\outputs\apk\debug\app-debug-signed.apk
adb -s DEVICE_SERIAL shell am force-stop com.tencent.mm
```
