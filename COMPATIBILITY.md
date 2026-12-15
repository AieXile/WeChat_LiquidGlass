# 兼容性记录 · 2026-12-15

测试基线为 `89c6702` 之后的本地源码，模块 `io.github.liuran001.mmliquidglass` 仍为 `0.2.3-backdrop.11`（17）。用包哈希区分本轮产物。

| 应用与构建 | 样本 SHA-256 | 来源和验证范围 |
| --- | --- | --- |
| 微信 8.0.79（3200） | `f2a725bc04302ad218a563533ae79356e66b64aa711b275bc919a8d432f7e15d` | [腾讯 CDN](https://dldir1v6.qq.com/weixin/android/weixin8079android3200_0x28004f30_arm64_1.apk)，DEX 与布局静态候选 |
| 微信 8.0.80（3220） | `024c53bfc192c463d56b66a676d9133f6d5b1cdcd435601d02d4f6632a333152` | 魅族 21 真机，Android 16，LSPosed 2.2.2 |
| 微信 8.0.81（3240） | `60d653e1ab015a9f7a186771fcde6f9dfaccb20ef0de7f38bc7a917d157d83db` | [腾讯 CDN](https://dldir1v6.qq.com/weixin/android/weixin8081android3240_0x28005130_arm64.apk)，DEX 与布局静态候选 |
| QQ 9.3.70（16410） | `5a332058262f868367370b9141d40047a92d73e75900ccb4ee65d545798b1be7` | OnePlus PLZ110 真机，Android 17，LSPosed 2.2.1 |
| QQ 9.3.90（17090） | `b52a195f6c95f6e6710b242caf0e0e1b69fdfbae76afea4b22a62c6e4b7a4cb0` | 魅族 21 真机，Android 16，LSPosed 2.2.2 |

两台手机均为 base 单包，未核实运行时热更新。微信两个下载样本从[历史版本索引](https://github.com/xutengc/wechat-android-history-versions)定位，签名证书 SHA-256 与真机 3220 一致。未替换手机上的微信或 QQ。静态命中不能证明界面可用。当前设置入口按简体中文标题匹配，其他语言、横屏、读屏及深色模式未做完整回归。

## 定位方式

- 微信和 QQ 主进程复用 `Instrumentation.callActivityOnResume(Activity):void`。底栏桥检查 `LauncherUIBottomTabView.setTo(int):void`、`getCurIdx():int` 或 `QQTabLayout.setCurrentTab(int):void`。底栏类缺失时只接受唯一的结构候选。设置列表无法定位时保留原生页面。
- 微信三份 APK 均有一个 `com.tencent.mm.pluginsdk.ui.chat.ChatFooter` 声明。静态检查 `onAttachedToWindow():void`，实际沿用布局监听和 `ViewGroup.dispatchTouchEvent(MotionEvent):boolean` 的前置回调。核对 `r/p/t8.xml` 的 qhl 输入行、o44 输入区、p6x 语音按钮、bpe/bqr/bjz 三按钮和 bkc 面板。bkc 从第 3 个子项变为第 4 个，按资源名定位。语音遮罩从 sve 变为 sw9、sxq，现从唯一的 SpeechInputLayout 及兄弟控件类型定位。独立定位 ChattingContent 和 MMWeUIBounceView。主控件不匹配时不接管聊天栏。
- 微信 `CommonSettingsUI` 根据标题和唯一原生行区分两个页面。`MMSwitchBtn.setCheck(boolean):void` 与 `setSwitchListener(T):void` 的监听接口 T 分别为 `ou5.d2`、`iu5.l2`、`gz5.l2`，均有 `onStatusChange(boolean):void`。使用运行时接口类型。原生锚点已带底线，只在新增行之间绘制一条线。
- QQ `NewBottomTabSettingFragment.onViewCreated(View, Bundle):void` 使用 `QUIListItemAdapter.q:List`。通过唯一的公开实例方法 `(Group[]):void` 和 `(a):void` 提交列表、刷新开关。两份样本各命中一个，分别为 k0/e0 和 i0/c0。保留原分组模型和频道监听。类名、字段或方法签名不符时仅跳过注入。未使用跨版本持久化定位缓存。

## 真机复查

1. 从两个应用的正常入口进入设置。检查五个开关、关闭悬浮底栏时颜色项禁用、重进无重复。QQ 两版日志分别命中 k0/e0、i0/c0，开关写入回调均触发。
2. 微信 3220 的会话和通讯录列表滑到底，底栏下方无灰带。界面与显示页的三条分隔线均为 1 px，起点 x=43，浅色 RGB 均为 229。文件传输助手验证悬浮聊天栏和加号面板，恢复测试前的关闭状态。
3. OnePlus 由用户执行系统分享后返回 QQ。底栏可用高 164 px，内部行从 164 变为 220，文字布局由 100–146 变为 156–202。只调整实际溢出的标题，平移 −56 px，分享前后截图对齐。魅族上 146 px 高、89–130 的文字不偏移。尚不能判定系统是唯一成因。
4. 两台实测功能包 SHA-256 为 `199b0351b83564c778a99054d128a7bcbe2d76fe8715c8240f468731ae6748aa`。随后仅修改模块界面按钮和状态文本资源。魅族最终包为 `2e2f8355ca8f2bd912259d85a590e9645f889b1e0e27eac80357b59c1330d5ff`。确认关于与返回按钮按下无涟漪，跳转正常。OnePlus 尚未安装这次界面微调。

## 上游核对

- [乐信 92ae8bf，MIT](https://github.com/lex0m/lexin/blob/92ae8bf/assets/anchors.json) 的 chat_footer 在 8.0.72 至 8.0.80 的七份版本记录使用同一精确类名。输入行下的控件再用当前 APK 核对。
- [ZilinVchat 603a479，MIT](https://github.com/zilinhero/ZilinVchat/blob/603a479/app/src/main/java/io/github/zilinhero/zilinvchat/WeChatBuildFingerprint.java) 和 [ChatListCompatibility](https://github.com/zilinhero/ZilinVchat/blob/603a479/app/src/main/java/io/github/zilinhero/zilinvchat/ChatListCompatibility.java) 提供构建区分和控件角色的参考。离线工具记录清单、资源表和 DEX 的 ZIP 元数据指纹，另存完整包 SHA-256。
- [WCX 643b416，GPL-3.0](https://github.com/Johnny520/wcx/blob/643b416/app/src/main/java/com/Johnny/wcx/features/api/ui/WeSettingsInjector.kt) 的旧 SettingsUI 从 getPreferenceScreen 插入 Preference。当前新版页面为 RecyclerView，未移植其源码。

## 可重复检查

在工程根目录用 JDK 21 执行。静态检查依赖本工作区的 smali-dexlib2 3.0.9 与 Guava。传入可信的本地 APK 路径，脚本只读取 DEX 和 ZIP 元数据。缺失和多命中降级由独立测试覆盖。

```powershell
.\gradlew.bat --offline :app:assembleDebug :app:lintDebug
$src = 'app/src/main/java/io/github/liuran001/mmliquidglass'
$cp = '../liquidglass-chat/work/deps/*;build/test-compat'
javac -cp $cp -d build/test-compat "$src/MemberResolver.java" "$src/TabGeometry.java" tools/CompatibilityTest.java tools/CheckHost.java
java -ea -cp $cp io.github.liuran001.mmliquidglass.CompatibilityTest
java -cp $cp CheckHost build/wx8079.apk ../liquidglass-chat/work/wechat-8.0.80-device.apk build/wx8081.apk build/qq-9370.apk build/qq.apk
```
