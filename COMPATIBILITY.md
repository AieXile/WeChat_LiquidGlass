# 兼容性记录 · 2026-12-17

## 微信主题重建、悬浮输入栏与手势

本轮测试包为 0.2.4（18），SHA-256 为 `52e3bfe57edc6bfa3119bcb306e2167574e34ef27fb974587ec98adf242f13d7`。签名、对齐和真机安装包哈希已核对。魅族 21、Android 16、LSPosed 2.2.2，微信 8.0.80（3220）来自该设备，base SHA-256 为 `024c53bfc192c463d56b66a676d9133f6d5b1cdcd435601d02d4f6632a333152`，无 split，热更新未知。

| 检查 | 证据与范围 |
| --- | --- |
| 静态定位 | 3220 的 classes9.dex 中唯一 `com.tencent.mm.ui.LauncherUIBottomTabView.setTo(int):void` 写入 `d:int`，`getCurIdx():int` 读取同一字段。重建时先读此值再回退到页面位置。输入行沿用下文乐信 92ae8bf 的 chat_footer 类和已核对的 qhl、bkc。该机视图树中 ChattingContent 下唯一 `com.tencent.mm.pluginsdk.ui.tools.ScrollControlRecyclerView` 为 bp0，壁纸容器为 bk_。 |
| 安装与回调 | 日志命中 callActivityOnResume、setTo 安装和底栏布局完成。切换系统主题时重建底栏，第四项定位 x=631。聊天设置开关先关再开，日志先后命中 floating_chat=false 和 true，重进设置只有一行。没有单独统计 setTo 的调用次数。 |
| 首页 | 旧包在「我」切深色后仍显示设置行，高亮停在「微信」。新包从「我」切到深色，点通讯录再点我，切回浅色，检查设置行及高亮一致。 |
| 聊天 | 在文件传输助手试过文字、语音、键盘和多行输入，清空测试文字。另在已有消息的聊天中滚动，按钮间能看到消息，玻璃内有模糊。滑到底依次打开加号和表情，末条消息完整位于输入栏上方。未发送消息或录音。 |
| 动效 | 以用户 GIF 为视觉参考，在 Android View 上按 Liquify 78e011c 的合并距离场思路实现。触摸按下直接驱动过渡，原生状态负责确认。按住切换键时已能看到分离或融合，抬手后标签随微信改变。语音模式向上拖表情键，左右两侧同时黏连，上沿完整，松手还原。 |

保留微信的消息列表尺寸、滚动范围和底部留白，只延展壁纸、放开可见项及输入栏的绘制裁剪。已被微信回收的消息不会额外绘制。退出时恢复裁剪、控件变换、背景与触摸代理。Android 13 以下或着色器不可用时保留简化外观。

离线 Debug 构建和 Lint 通过（0 错误、24 警告）。兼容性测试与下表五个 APK 的静态检查通过。未在其他设备实测本轮动效，未完整覆盖横屏、读屏、录音、第三方主题及自定义壁纸。

## 诊断、调色与深色适配

本轮使用下表同一台魅族 21、Android 16、LSPosed 2.2.2。重新核对微信 3220 和 QQ 17090 的 base SHA-256，均与下表一致，无 split，热更新未知。其余三份样本只做静态检查。

- 调色范围为首页底栏图标、文字和拖动镜像。沿用原生设置入口，`tab_color` 为零表示跟随应用，无此项时沿用宿主 `black_tabs` 或框架默认值。深色处理仅作用于绘制。对照本地 Liquify 2.0.0 示例源码 `78e011c458a722d1df058d7c01d8e7f969e41cb8`（Apache-2.0）的 `catalog/.../ui/Theme.kt`、`components/LiquidBottomTabs.kt` 与 `liquify/.../LiquifyTheme.kt`。本模块沿用自身 Java 渲染器，暗色容器为 40% 的 #121212、指示器为 10% 白色，深色前景单独提亮，QQ 的蓝色选中图形和白色细节分开着色。第三方 QQ 主题的色彩可能不同。
- 两版 QQ 各有一处 `NewBottomTabSettingFragment.onViewCreated(View, Bundle):void` 调用 `com.tencent.mobileqq.fragment.bottomtab.b(LinearLayout, QQAppInterface)`，行字段为 `E:android.widget.LinearLayout`。设置页通过同级预览、标题和图标文字结构确认唯一候选。颜色行复用 `com.tencent.mobileqq.widget.listitem.a.x(View.OnClickListener):a`、`a.r(boolean):void`、`x$c$g(CharSequence,boolean,boolean)` 和 `x$c$g.h(CharSequence):void`。未知结构保留原生预览。预览使用原生图标，默认第一项展示选中胶囊，不接管首页的拖动和切页。
- 模块首页手动收集生成包含包哈希的本机报告。宿主在回调、布局、设置等阶段写入有限状态，失败记录独立保留。没有回调并不等于确定未生效。测试副本将 QQ 颜色行类名替换为不存在的名称，实机确认仍显示原生频道项及首页开关，自动记录「颜色选项适配失败」。已恢复正常构建。
- GitHub 更新检查面向正式发布的三段数字版本。测试时仓库私有，匿名接口返回 404，实机检查显示无法找到公开正式版。另用临时缓存模拟 v0.2.5，验证首页提示后还原，未发布新版本。没有仓库凭据打包入应用。

实机操作与交付

1. 从微信「我 → 设置 → 界面与显示」打开颜色行，旧黑色设置显示 #000000，输入 #16a3ff 后返回首页验证着色。恢复黑色后切换系统深色，对比同页同一选中项，四项由黑色变为白色与浅灰。
2. 从 QQ「头像 → 设置 → 通用 → 主页底部导航栏设置」进入，验证夜间选中图标内部圆点和角标、关闭时预览恢复全宽、重新开启后四项完整显示，选择蓝色后预览立即同步。切回日间、重进设置验证黑色及四项仍在。两款应用最终均保持原有黑色选择，系统和 QQ 已恢复日间。
3. 从模块首页检查 LSPosed 版本与作用域、手动报告、查看和清空。微信和 QQ 均命中页面回调及布局完成记录，切换方法 Hook 分别安装 1 和 2 个，不能据此推断所有切换回调均已触发。未完整覆盖拖动、读屏、横屏及第三方主题。
4. 测试签名 APK 0.2.4（18）SHA-256 为 `629c25e561e5c13ca5813cf99e8717314443ada97934582969a2095dcf47be48`。与手机安装包一致。离线构建、签名、对齐、五样本静态检查和兼容测试通过，Debug Lint 为 0 错误、24 警告。

## 2026-12-15 基线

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
javac -encoding UTF-8 -cp $cp -d build/test-compat "$src/MemberResolver.java" "$src/TabGeometry.java" "$src/TabTint.java" "$src/DiagnosticEvent.java" "$src/ReleaseVersion.java" "$src/ComposerMorph.java" tools/CompatibilityTest.java tools/CheckHost.java
java -ea -cp $cp io.github.liuran001.mmliquidglass.CompatibilityTest
java -cp $cp CheckHost build/wx8079.apk ../liquidglass-chat/work/wechat-8.0.80-device.apk build/wx8081.apk build/qq-9370.apk build/qq.apk
```
