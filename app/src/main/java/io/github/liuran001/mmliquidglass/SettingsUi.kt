package io.github.liuran001.mmliquidglass

import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.core.view.WindowCompat
import io.github.suqi8.coui.kmp.basic.*
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.layerBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Back
import io.github.suqi8.coui.kmp.icon.extended.Home
import io.github.suqi8.coui.kmp.icon.extended.Settings
import io.github.suqi8.coui.kmp.icon.extended.Info
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.preference.*
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.ColorSchemeMode
import io.github.suqi8.coui.kmp.theme.ThemeController
import io.github.suqi8.coui.kmp.theme.lightColorScheme
import io.github.suqi8.coui.kmp.utils.rememberGalleryDensity
import io.github.suqi8.coui.kmp.window.WindowAlertDialog
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import androidx.compose.foundation.shape.RoundedCornerShape
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.nav.transition.navTransitionSource

@Serializable
private sealed interface Route : NavKey {
    @Serializable data object Root : Route
    // Each entry row has a distinct key, even when the destination UI is shared.
    @Serializable enum class Detail : Route {
        HomeUpdate, AboutUpdate, Collect, ViewReport, WeChatGuide, QQGuide, WeChatColor, QQColor, WeChatOffset, QQOffset
    }
}
private typealias OpenDetail = (Route.Detail) -> Unit
private val Route.Detail.isReport get() = this == Route.Detail.Collect || this == Route.Detail.ViewReport

@Composable
private fun DetailPreference(
    route: Route.Detail, title: String, statusText: String? = null, enabled: Boolean = true,
    cardListPosition: CardListPosition, onOpen: OpenDetail
) {
    val radius = CardDefaults.GroupCornerRadius
    val top = if (cardListPosition == CardListPosition.Head || cardListPosition == CardListPosition.Full) radius else 0.dp
    val bottom = if (cardListPosition == CardListPosition.Tail || cardListPosition == CardListPosition.Full) radius else 0.dp
    val shape = RoundedCornerShape(top, top, bottom, bottom)
    ArrowPreference(
        title = title, statusText = statusText, enabled = enabled, cardListPosition = cardListPosition,
        modifier = Modifier.navTransitionSource(
            route, cornerRadius = maxOf(top, bottom), containerColor = COUITheme.colorScheme.background, shape = shape
        ).background(CardDefaults.defaultColors().color, shape),
        onClick = { onOpen(route) }
    )
}

@Composable
internal fun LiquidGlassSettings(activity: SettingsActivity, aboutOnly: Boolean) {
    val controller = remember {
        ThemeController(colorSchemeMode = ColorSchemeMode.System,
            lightColors = lightColorScheme(background = Color(0xFFF0F1F2)))
    }
    COUITheme(controller = controller) {
        val pageColor = COUITheme.colorScheme.background
        val dark = isSystemInDarkTheme()
        SideEffect {
            // Edge-to-edge is set by the Activity; never repaint an opaque fixed
            // status/navigation strip or replace the system UI visibility flags.
            val controller=WindowCompat.getInsetsController(activity.window,activity.window.decorView)
            controller.isAppearanceLightStatusBars=!dark
            controller.isAppearanceLightNavigationBars=!dark
        }
        val stack = rememberNavBackStack<Route>(Route.Root)
        val systemRadius = rememberNavSystemCornerRadius()
        val preview = remember { DetailBackPreview() }
        var clearConfirmation by rememberSaveable { mutableStateOf(false) }
        var selectedLink by remember { mutableStateOf<Pair<String,String>?>(null) }
        val open: OpenDetail = { route ->
            if (stack.lastOrNull() == Route.Root) {
                preview.reset()
                stack.add(route)
                if (route == Route.Detail.Collect) {
                    activity.reportText = null
                    activity.collectReport()
                } else if (route == Route.Detail.ViewReport) activity.showReport()
            }
        }

        LaunchedEffect(activity.updateRouteRequested) {
            if (activity.updateRouteRequested) {
                preview.reset()
                if (stack.lastOrNull() != Route.Detail.HomeUpdate &&
                    stack.lastOrNull() != Route.Detail.AboutUpdate) {
                    while (stack.size > 1) stack.removeLastOrNull()
                    stack.add(Route.Detail.HomeUpdate)
                }
                activity.releaseRouteHandled()
            }
        }

        NavDisplay(
            backStack = stack, transition = NavTransitions.Expansion,
            modifier = Modifier.fillMaxSize()
                .background(lerp(pageColor, Color.Black, .3f))
                .detailBackPreview(preview, systemRadius),
            effects = NavDisplayEffects(cornerClipRadius = systemRadius)
        ) {
            entry<Route.Root> {
                RootTabs(activity, aboutOnly, stack.lastOrNull() != Route.Root, open) { selectedLink = it }
            }
            entry<Route.Detail> { route ->
                val back: () -> Unit = {
                    if (stack.lastOrNull() == route) stack.removeLastOrNull()
                }
                preview.Handler(enabled = stack.lastOrNull() == route, onBack = back)
                if (route.isReport) {
                    DisposableEffect(route) {
                        onDispose {
                            if ((stack.lastOrNull() as? Route.Detail)?.isReport != true) activity.reportText = null
                        }
                    }
                    LaunchedEffect(route, activity.collecting, activity.hasReport) {
                        if (!activity.collecting && activity.reportText == null && activity.hasReport) activity.showReport()
                    }
                }
                when (route) {
                    Route.Detail.WeChatGuide -> SettingsScaffold("微信适配", false, back) { hostGuide(false) }
                    Route.Detail.QQGuide -> SettingsScaffold("QQ 适配", false, back) { hostGuide(true) }
                    Route.Detail.Collect, Route.Detail.ViewReport -> ReportPage(activity, back) { clearConfirmation = true }
                    Route.Detail.HomeUpdate, Route.Detail.AboutUpdate -> UpdatePage(activity, back)
                    Route.Detail.WeChatColor -> ColorPage(activity, false, back)
                    Route.Detail.QQColor -> ColorPage(activity, true, back)
                Route.Detail.WeChatOffset -> OffsetPage(activity, false, back)
                Route.Detail.QQOffset -> OffsetPage(activity, true, back)
                }
            }
        }
        WindowAlertDialog(
            show=activity.updatePermissionPrompt,
            title="开启更新通知？",
            summary="发现新的正式版本时，通过系统通知提醒你，每个版本只提醒一次。不会自动下载或安装。",
            confirmText="开启",cancelText="暂不",neutralText=null,
            onConfirm={activity.dismissUpdatePermissionPrompt(true)},
            onCancel={activity.dismissUpdatePermissionPrompt(false)}
        )
        WindowAlertDialog(
            show=activity.hideConfirmation,title="隐藏桌面图标？",
            summary="隐藏后，仍可从 LSPosed 的 LiquidGlass 模块设置打开此页。模块功能不会受到影响。",
            confirmText="隐藏",cancelText="取消",neutralText=null,
            onConfirm={ activity.hideConfirmation=false;activity.setLauncherHidden(true) },
            onCancel={ activity.hideConfirmation=false }
        )
        WindowAlertDialog(
            show=clearConfirmation,title="清空适配记录？",
            summary="已自动记录的异常和手动收集的报告将被清空。",
            confirmText="清空",cancelText="取消",neutralText=null,
            onConfirm={ clearConfirmation=false;activity.clearReport();if ((stack.lastOrNull() as? Route.Detail)?.isReport == true) stack.removeLastOrNull() },
            onCancel={ clearConfirmation=false }
        )
        val link=selectedLink
        WindowAlertDialog(
            show=link!=null,title=link?.first,summary=link?.second,
            confirmText="打开",cancelText="关闭",neutralText="复制地址",
            onConfirm={ link?.second?.let(activity::openUrl);selectedLink=null },
            onNeutral={ link?.second?.let{activity.copy(it,"网址")};selectedLink=null },
            onCancel={ selectedLink=null }
        )
    }
}

/** One real COUI17 floating capsule remains fixed while the independent pages swipe underneath.
 * The pager easing and targetPage selection follow the user's FlyKit; COUI owns the chrome. */
@Composable
private fun RootTabs(
    activity: SettingsActivity, aboutOnly: Boolean, covered: Boolean,
    open: OpenDetail, showLink:(Pair<String,String>)->Unit
) {
    val bg=COUITheme.colorScheme.background
    val backdrop=rememberLayerBackdrop{ drawRect(bg);drawContent() }
    val pager=rememberPagerState(initialPage=if(aboutOnly)2 else 0){3}
    val scope=rememberCoroutineScope()
    val download by ReleaseDownloads.state.collectAsState()
    val labels=listOf("主页","设置","关于")
    // COUI's stock icon set has no outline/filled pairs for these three destinations.
    // Six small Apache-licensed Google Material Symbols Rounded vector assets only;
    // the actual glass bar, icon animation and selected-state renderer remain COUI17.
    val icons=listOf(ImageVector.vectorResource(R.drawable.lg_nav_home_outline),
        ImageVector.vectorResource(R.drawable.lg_nav_settings_outline),
        ImageVector.vectorResource(R.drawable.lg_nav_info_outline))
    val selectedIcons=listOf(ImageVector.vectorResource(R.drawable.lg_nav_home_filled),
        ImageVector.vectorResource(R.drawable.lg_nav_settings_filled),
        ImageVector.vectorResource(R.drawable.lg_nav_info_filled))
    Scaffold(
        modifier=Modifier.fillMaxSize(),containerColor=bg,
        contentWindowInsets=WindowInsets(0,0,0,0),
        edgeToEdge=true,
        bottomBar={
            val gallery=rememberGalleryDensity()
            val fontScale=LocalDensity.current.fontScale
            CompositionLocalProvider(
                LocalBackdrop provides backdrop,
                LocalPlatformBottomBarMaterialEnabled provides false, // Cobo Shell.kt uses the same COUI Compose renderer.
                LocalDensity provides Density(gallery.density,fontScale)
            ){
                Box(Modifier.fillMaxWidth().padding(bottom=BottomFloatingNavigationBarDefaults.navigationBarPadding()),
                    contentAlignment=Alignment.Center){
                    BottomFloatingAccessoryNavigationBar(
                        startAccessoryVisible=false,endAccessoryVisible=false,
                        startAccessory=null,endAccessory=null
                    ){
                        labels.forEachIndexed { index,label->
                            BottomFloatingNavigationBarItem(
                                selected=pager.targetPage==index,
                                onClick={ scope.launch{ pager.animateScrollToPage(index,animationSpec=tween(320,easing=FastOutSlowInEasing)) } },
                                icon=icons[index],selectedIcon=selectedIcons[index],label=label
                            )
                        }
                    }
                }
            }
        }
    ){navigationInsets->
        HorizontalPager(state=pager,key={labels[it]},userScrollEnabled=!covered,
            modifier=Modifier.fillMaxSize().layerBackdrop(backdrop)){index->
            Box(Modifier.fillMaxSize()){
                SettingsScaffold(if(index==0)"LiquidGlass" else labels[index],true,{},extraBottom=navigationInsets.calculateBottomPadding()){
                    when(index){
                        0->home(activity,download,open)
                        1->settings(activity,open)
                        2->about(activity,download,open,showLink)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScaffold(
    title:String, root:Boolean, onBack:()->Unit,
    extraBottom:androidx.compose.ui.unit.Dp=0.dp,
    actions:@Composable RowScope.()->Unit={},
    bottom:@Composable ()->Unit={},
    list:LazyListScope.()->Unit
){
    val background=COUITheme.colorScheme.background
    val listState = rememberLazyListState()
    val header = rememberTopAppBarState()
    // COUI's default snaps on the first content offset. Let a slow drag stop
    // anywhere, including on a page that fits once the title has partly shrunk.
    val behavior = COUIScrollBehavior(
        state = header,
        canScroll = { listState.canScrollForward || listState.canScrollBackward || header.heightOffset < 0f },
        expandOnContentScroll = true,
        snapAnimationSpec = null
    )
    val backdrop=rememberLayerBackdrop{ drawRect(background);drawContent() }
    val safeInsets=WindowInsets.systemBars.union(WindowInsets.displayCutout)
    Scaffold(modifier=Modifier.fillMaxSize().nestedScroll(behavior.nestedScrollConnection),
        containerColor=background,edgeToEdge=true,
        contentWindowInsets=if(root)safeInsets.only(WindowInsetsSides.Horizontal+WindowInsetsSides.Top) else safeInsets,
        topBar={
            CompositionLocalProvider(LocalBackdrop provides backdrop){
                TopAppBar(title=title,color=background,scrollBehavior=behavior,gradientGlass=true,
                    gradientGlassExtraHeight=if(root)14.dp else 8.dp,
                    navigationIcon={
                        if(!root)HighlightedIconButton(onClick=onBack,modifier=Modifier.couiTopAppBarActionItem()){
                            Icon(COUIIcons.Back,contentDescription="返回")
                        }
                    },actions=actions)
            }
        },bottomBar={
            if(root)bottom() else Box(Modifier.windowInsetsPadding(safeInsets.only(WindowInsetsSides.Bottom))){
                bottom()
            }
        }
    ){padding->
        Box(Modifier.fillMaxSize().layerBackdrop(backdrop),contentAlignment=Alignment.TopCenter){
            LazyColumn(state=listState,modifier=Modifier.widthIn(max=620.dp).fillMaxSize(),
                contentPadding=PaddingValues(start=12.dp,end=12.dp,
                    top=padding.calculateTopPadding()+8.dp,
                    bottom=padding.calculateBottomPadding()+extraBottom+24.dp),
                verticalArrangement=Arrangement.spacedBy(10.dp), content=list)
        }
    }
}

@Composable
private fun secondaryPageText():Color=lerp(COUITheme.colorScheme.onBackgroundVariant,COUITheme.colorScheme.onBackground,.10f)

@Composable
private fun Group(title:String?=null,content:@Composable ColumnScope.()->Unit){
    Column {
        if(title!=null)SmallTitle(title,textColor=secondaryPageText(),insideMargin=PaddingValues(horizontal=16.dp,vertical=8.dp))
        Card(modifier=Modifier.fillMaxWidth(),cornerRadius=CardDefaults.GroupCornerRadius,
            weight=CardDefaults.GroupWeight,insideMargin=PaddingValues(0.dp),content=content)
    }
}
@Composable
private fun Hint(copy:String){
    Text(copy,color=secondaryPageText(),style=COUITheme.textStyles.footnote1,
        modifier=Modifier.padding(horizontal=16.dp,vertical=2.dp))
}

private fun LazyListScope.home(activity:SettingsActivity,download:DownloadView,open:OpenDetail){
    if(activity.releaseTag!=null && !(download.skipped && download.assetTag==activity.releaseTag))item("update-prompt"){
        Group {
            DetailPreference(Route.Detail.HomeUpdate,"发现新版本",statusText=activity.releaseTag,cardListPosition=CardListPosition.Full,onOpen=open)
        }
    }
    item("framework-home"){
        Group("模块状态"){
            BasicComponent(
                title=if(activity.frameworkConnected)"框架已连接" else "框架未连接",
                summary=when{
                    !activity.frameworkConnected->"请在 LSPosed 管理器启用模块、勾选目标应用，再重新启动目标应用。"
                    !activity.scopeKnown->"${activity.frameworkText} · 尚未读取作用域"
                    else->"${activity.frameworkText} · ${activity.scopeText}"
                },
                cardListPosition=CardListPosition.Full)
        }
    }
    item("wechat-features"){ HostControls(activity,false,open) }
    item("qq-features"){ HostControls(activity,true,open) }
}

private fun position(index:Int,count:Int):CardListPosition=when{
    count<=1->CardListPosition.Full
    index==0->CardListPosition.Head
    index==count-1->CardListPosition.Tail
    else->CardListPosition.Middle
}

@Composable
private fun HostControls(activity:SettingsActivity,qq:Boolean,open:OpenDetail){
    val appName=if(qq)"QQ" else "微信"
    val pkg=if(qq)HostApp.QQ.pkg else HostApp.WECHAT.pkg
    val cap=if(qq)activity.qqCapability else activity.wxCapability
    val state=if(qq)activity.qqAppearance else activity.wxAppearance
    val tabGate=activity.gate(qq,false)
    val chatGate=activity.gate(qq,true)
    val readyTabs=tabGate==CapabilityGate.State.READY
    val readyChat=chatGate==CapabilityGate.State.READY
    val showTitle=readyChat && state?.knownTitle==true
    val selectableColor=activity.canColor(qq)
    val selectableOffset=activity.canOffset(qq)
    val showOpen=cap?.installed==true&&activity.frameworkConnected&&activity.scopeKnown
            && pkg in activity.scopedTargets
            && (!readyTabs||!readyChat)
    val oldModule=showOpen && CapabilityGate.needsReload(cap.status,pkg in activity.staleTargets)
    val reload=ModuleReload.stage(pkg)
    val manual=showOpen && reload?.fallback==true
    val restartNeeded=showOpen && (oldModule || cap.stale || cap.status==CapabilityGate.Report.NONE ||
        cap.status==CapabilityGate.Report.UNAVAILABLE)
    val canReload=(restartNeeded || manual) && reload?.busy!=true && !ModuleReload.restartBusy()
    val openApp=showOpen && reload?.busy!=true
    val n=(if(readyTabs)1 else 0)+(if(readyChat)1 else 0)
    val bound=n>0
    val summary=when{
        cap==null->"正在读取安装状态"
        !cap.installed->"未安装或当前用户不可见"
        !activity.frameworkConnected->"已安装 · 等待框架连接"
        !activity.scopeKnown->"等待读取作用域"
        tabGate==CapabilityGate.State.OUT_OF_SCOPE->"尚未勾选作用域"
        reload!=null->reload.text
        oldModule->"正在运行旧版模块，请重新启动$appName"
        n==0&&cap.status==CapabilityGate.Report.HOST_MISMATCH
            ->"宿主安装信息不一致，请重启目标应用"
        n==0&&(cap.status==CapabilityGate.Report.INVALID||cap.status==CapabilityGate.Report.STORAGE_FAILED)
            ->"识别记录校验或保存失败，可在设置中收集信息"
        cap.stale->"应用或模块版本已变更，需要重新识别"
        n==0 && (tabGate==CapabilityGate.State.CONFIG_UNKNOWN||chatGate==CapabilityGate.State.CONFIG_UNKNOWN)
            ->"已识别控件 · 正在等待首次配置同步"
        n==0&&cap.status==CapabilityGate.Report.NONE&&cap.visibility=="failed"
            ->"模块与宿主通讯授权失败，请收集诊断"
        n==0&&cap.status==CapabilityGate.Report.NONE
            ->"尚未收到宿主回报，请重新打开目标应用"
        n==0->"宿主已连接 · 待识别原生底栏或聊天输入栏"
        state?.pending==true->"已识别 $n/2 项 · 配置待目标应用同步"
        else->"已识别 $n/2 项 · ${if(n==2)"已读取配置" else "另有控件待识别"}"
    }
    // A status row always reflects real state. No switch or sample default is rendered until
    // that specific native feature has been recognized and initial configuration is known.
    val total=1+n+(if(showTitle)1 else 0)+(if(selectableColor)1 else 0)+(if(selectableOffset)1 else 0)+
            listOf(canReload,manual,openApp).count { it }
    Group(appName){
        var index=0
        BasicComponent(title=if(cap?.installed==true)cap.version else appName,summary=summary,
            cardListPosition=position(index++,total))
        if(readyTabs&&state!=null)SwitchPreference(title="首页悬浮底栏",checked=state.tabs,
            onCheckedChange={activity.setAppearance(qq,"floating_tabs",it)},cardListPosition=position(index++,total))
        if(selectableOffset&&state!=null)DetailPreference(
            if(qq)Route.Detail.QQOffset else Route.Detail.WeChatOffset,
            "主页底栏悬浮距离",statusText="${state.offsetDp} dp",
            enabled=state.tabs,cardListPosition=position(index++,total),onOpen=open)
        if(readyChat&&state!=null)SwitchPreference(title="聊天悬浮输入栏",checked=state.chat,
            onCheckedChange={activity.setAppearance(qq,"floating_chat",it)},cardListPosition=position(index++,total))
        if(showTitle)SwitchPreference(title=HostSettings.TITLE_CAPSULE,checked=state.titleCapsule,
            summary=if(state.chat)"用玻璃胶囊包裹好友名或群名" else "开启「聊天悬浮输入栏」后生效",
            onCheckedChange={activity.setAppearance(qq,GlassConfig.TITLE_CAPSULE,it)},cardListPosition=position(index++,total))
        if(selectableColor&&state!=null)DetailPreference(
            if(qq) Route.Detail.QQColor else Route.Detail.WeChatColor,
            if(qq)"底栏和发送键颜色" else "底栏图标和文字颜色",
            statusText=TabTint.label(state.color),
            enabled=(readyTabs&&state.tabs)||(qq&&readyChat&&state.chat),
            cardListPosition=position(index++,total),onOpen=open)
        if(canReload)ArrowPreference(if(manual)"重试自动重启$appName" else "一键重启$appName",
            summary="需要 Root 授权；请先保存草稿、结束通话与传输",
            cardListPosition=position(index++,total),onClick={activity.reloadTarget(qq)})
        if(manual)ArrowPreference("手动重启$appName",summary="前往系统应用信息",cardListPosition=position(index++,total),
            onClick={activity.openTargetSettings(qq)})
        if(openApp)ArrowPreference("打开$appName",cardListPosition=position(index,total),onClick={activity.openTarget(qq)})
    }
    if(manual){
        Hint("请先保存草稿，等通话和文件传输结束。在应用信息中点「强行停止」，再返回这里打开$appName。")
    } else if(reload?.busy==true){
        Hint("正在处理$appName。只有新版模块回报后才会更新识别状态。")
    } else if(restartNeeded){
        Hint("只停止并打开当前用户的$appName，不清除数据。未获 Root 授权时可手动重启。")
    } else if(showOpen){
        val needed=when{
            !readyTabs&&!readyChat->"打开首页及任一聊天页，返回后查看识别结果。"
            !readyTabs->"打开应用首页，返回后查看底栏识别结果。"
            else->"打开任一聊天页，返回后查看输入栏识别结果。"
        }
        Hint(needed)
    } else if(bound){
        Hint("控件已在当前应用版本识别。同步仅表示配置已加载，不代表当前正在绘制。")
    }
}

private fun LazyListScope.settings(activity:SettingsActivity,open:OpenDetail){
    item("framework"){
        Group("模块状态"){
            BasicComponent(title=activity.frameworkText,
                summary=activity.scopeText.ifEmpty{"作用域未读取"},cardListPosition=CardListPosition.Full)
        }
    }
    item("reports"){
        Group("适配诊断"){
            BasicComponent(title="报告状态",summary=activity.diagnosticsStatus,cardListPosition=CardListPosition.Head)
            DetailPreference(Route.Detail.Collect,if(activity.collecting)"收集进度" else "收集信息",
                cardListPosition=if(activity.hasReport) CardListPosition.Middle else CardListPosition.Tail,
                onOpen=open)
            if(activity.hasReport)DetailPreference(Route.Detail.ViewReport,"查看记录",
                cardListPosition=CardListPosition.Tail,enabled=!activity.collecting,
                onOpen=open)
        }
        Hint("报告包含控件结构和尺寸，不包含聊天内容。先在目标应用复现异常，再回此处收集。")
    }
    item("guides"){
        Group("使用与适配"){
            DetailPreference(Route.Detail.WeChatGuide,"微信设置入口",
                cardListPosition=CardListPosition.Head,onOpen=open)
            DetailPreference(Route.Detail.QQGuide,"QQ 设置入口",
                cardListPosition=CardListPosition.Tail,onOpen=open)
        }
    }
    item("launcher"){
        Group("通用"){
            SwitchPreference(title="显示桌面图标",checked=!activity.launcherHidden,
                onCheckedChange=activity::showLauncher,summary="隐藏后仍可从 LSPosed 打开模块设置",
                cardListPosition=CardListPosition.Full)
        }
    }
    item("update-notifications"){
        Group("更新"){
            ArrowPreference("更新通知",
                summary="发现新版本时提醒，每个版本一次",
                statusText=if(activity.updateNotificationAllowed)"已开启" else "未开启",
                cardListPosition=CardListPosition.Full,onClick=activity::openUpdateNotificationSettings)
        }
    }
    item("environment"){
        val model=if(Build.MODEL.startsWith(Build.MANUFACTURER,ignoreCase=true))Build.MODEL else "${Build.MANUFACTURER} ${Build.MODEL}"
        Group("运行环境"){
            BasicComponent(title="当前机型",summary=model,cardListPosition=CardListPosition.Head)
            BasicComponent(title="系统版本",summary="Android ${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT}",
                cardListPosition=CardListPosition.Middle)
            BasicComponent(title="系统构建",summary=Build.DISPLAY,cardListPosition=CardListPosition.Middle)
            BasicComponent(title="框架版本",summary=activity.frameworkText,cardListPosition=CardListPosition.Tail)
        }
    }
}

private fun LazyListScope.hostGuide(qq:Boolean){
    item("paths"){
        Group("应用内设置入口"){
            BasicComponent(title="首页悬浮底栏",
                summary=if(qq)"头像 → 设置 → 通用 → 主页底部导航栏设置\n在「频道」下方开启。"
                    else "我 → 设置 → 界面与显示\n在「支持横屏模式」下方开启。",
                cardListPosition=CardListPosition.Head)
            BasicComponent(title="聊天悬浮输入栏",
                summary=if(qq)"头像 → 设置 → 通用 → 主页底部导航栏设置\n分别控制返回键、菜单、输入框和下方工具栏的玻璃效果。"
                    else "我 → 设置 → 聊天\n在「可按住 转文字」下方单独开启。",
                cardListPosition=CardListPosition.Middle)
            BasicComponent(title=HostSettings.TITLE_CAPSULE,
                summary="在「聊天悬浮输入栏」下方设置。默认关闭，微信和 QQ 分别保存。",
                cardListPosition=CardListPosition.Tail)
        }
    }
    item("appearance"){
        Group("配色"){
            BasicComponent(title=if(qq)"底栏和发送键颜色" else "底栏图标和文字颜色",
                summary="选择预设色，或输入 #RRGGBB。微信与 QQ 的颜色分别保存。",cardListPosition=CardListPosition.Full)
        }
    }
    item("diagnostic-steps"){
        Group("复现与诊断"){
            BasicComponent(title="在应用中复现异常",summary="打开出现问题的界面。",cardListPosition=CardListPosition.Head)
            BasicComponent(title="输入栏异常",summary="点开输入框，展开并收起键盘。",cardListPosition=CardListPosition.Middle)
            BasicComponent(title="收集诊断",summary="回到模块设置收集信息，也可以在应用内复制适配诊断。",
                cardListPosition=CardListPosition.Tail)
        }
    }
}

@Composable
private fun ReportPage(activity:SettingsActivity,back:()->Unit,clear:()->Unit){
    val report=activity.reportText.orEmpty()
    val collecting=activity.collecting
    SettingsScaffold("适配信息",false,back,bottom={
        Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=12.dp),
            horizontalArrangement=Arrangement.spacedBy(10.dp)){
            Button(onClick=clear,modifier=Modifier.weight(1f),enabled=!collecting&&report.isNotEmpty()){Text("清空记录")}
            Button(onClick={activity.copy(report)},modifier=Modifier.weight(1f),enabled=!collecting&&report.isNotEmpty(),
                colors=ButtonDefaults.buttonColorsPrimary()){Text("复制")}
        }
    }){
        item("report-note"){Hint("只读诊断记录。长按可选取文字，复制按钮可复制完整报告。")}
        item("report"){
            Card(modifier=Modifier.fillMaxWidth(),cornerRadius=CardDefaults.GroupCornerRadius,
                weight=CardDefaults.GroupWeight,insideMargin=PaddingValues(16.dp)){
                SelectionContainer {
                    Text(if(collecting)"正在收集适配信息…" else report.ifBlank{"暂无报告"},style=COUITheme.textStyles.body2,
                        color=COUITheme.colorScheme.onBackground,modifier=Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun AppIdentity(activity:SettingsActivity){
    val icon=remember(activity){BitmapPainter(activity.applicationInfo.loadIcon(activity.packageManager).toBitmap(216,216).asImageBitmap())}
    AppInfoPreference(appName="LiquidGlass",appVersion="v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        icon=icon,onVersionLongClick={activity.copy("LiquidGlass v${BuildConfig.VERSION_NAME}")})
}

private fun LazyListScope.about(activity:SettingsActivity,download:DownloadView,open:OpenDetail,showLink:(Pair<String,String>)->Unit){
    item("identity"){AppIdentity(activity)}
    item("version"){
        Group{
            DetailPreference(Route.Detail.AboutUpdate,"版本更新",statusText=activity.releaseTag?.let{if(download.skipped && download.assetTag==it)"已跳过 $it" else "新版本 $it"}?:BuildConfig.VERSION_NAME,cardListPosition=CardListPosition.Head,onOpen=open)
            BasicComponent(title="项目维护",summary="AieXile",cardListPosition=CardListPosition.Middle)
            BasicComponent(title="原作",summary="liuran001",cardListPosition=CardListPosition.Tail)
        }
    }
    item("community"){
        Group("项目与社区"){
            ArrowPreference("GitHub 项目主页",cardListPosition=CardListPosition.Head,
                onClick={showLink("GitHub 项目主页" to SettingsActivity.URL)})
            ArrowPreference("Telegram 更新频道",cardListPosition=CardListPosition.Middle,
                onClick={showLink("Telegram 更新频道" to "https://t.me/wechat_liquidglass")})
            ArrowPreference("Telegram 交流群",cardListPosition=CardListPosition.Tail,
                onClick={showLink("Telegram 交流群" to "https://t.me/WeChat_Liquidglassgroup")})
        }
    }
    item("library"){
        Group("界面库"){
            ArrowPreference("COUI 17",summary="Costben/coui17 · Apache-2.0",cardListPosition=CardListPosition.Full,
                onClick={showLink("COUI 17" to "https://github.com/Costben/coui17")})
        }
    }
}

@Composable
private fun UpdatePage(activity:SettingsActivity,back:()->Unit){
    val download by ReleaseDownloads.state.collectAsState()
    LaunchedEffect(Unit){activity.checkUpdate(manual=activity.lastUpdateCheck==0L)}
    val available=activity.releaseTag
    val latest=activity.latestReleaseTag
    val same=download.assetTag==available
    val skipped=download.skipped&&same&&available!=null
    val downloadable=same&&available!=null&&download.assetName!=null&&download.totalBytes>0
    val busy=download.phase==DownloadPhase.DOWNLOADING||download.phase==DownloadPhase.VERIFYING
    val status=when{
        activity.checkingUpdate->"正在检查更新…"
        activity.updateError!=null->"检查更新失败"
        activity.lastUpdateCheck==0L->"尚未检查"
        skipped->"已跳过 $available"
        available!=null->"发现新版本 $available"
        latest!=null&&ReleaseVersion.newer(BuildConfig.VERSION_NAME,latest)->"当前版本高于最新正式版"
        else->"已是最新版本"
    }
    SettingsScaffold("版本更新",false,back,actions={
        if(!activity.checkingUpdate)HighlightedIconButton(onClick={activity.checkUpdate()},modifier=Modifier.couiTopAppBarActionItem()){
            Icon(COUIIcons.Refresh,contentDescription="重新检查")
        }
    },bottom={
        Column(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            when{
                download.phase==DownloadPhase.DOWNLOADING -> UpdateActions("取消下载","暂停",
                    {ReleaseDownloads.cancel(activity)},{ReleaseDownloads.pause()})
                download.phase==DownloadPhase.VERIFYING -> UpdateActions("取消","正在校验…",
                    {ReleaseDownloads.cancel(activity)},{},primaryEnabled=false)
                skipped -> Button(onClick={ReleaseDownloads.unskip(activity,available!!)},
                    modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColorsPrimary()){Text("恢复此版本")}
                download.phase==DownloadPhase.PAUSED && downloadable -> UpdateActions("取消下载","继续下载",
                    {ReleaseDownloads.cancel(activity)},{ReleaseDownloads.start(activity)})
                download.ready && downloadable -> UpdateActions("删除安装包","安装更新",
                    {ReleaseDownloads.cancel(activity)},{ReleaseDownloads.install(activity)})
                downloadable -> UpdateActions("跳过此版本",if(download.phase==DownloadPhase.FAILED)"重试下载" else "下载更新",
                    {ReleaseDownloads.skip(activity,available!!)},{ReleaseDownloads.start(activity)})
                available!=null -> UpdateActions("跳过此版本","查看发布页",
                    {ReleaseDownloads.skip(activity,available)},activity::openReleases)
                else -> Button(onClick={activity.checkUpdate()},modifier=Modifier.fillMaxWidth(),
                    enabled=!activity.checkingUpdate,colors=ButtonDefaults.buttonColorsPrimary()){
                    Text(if(activity.checkingUpdate)"正在检查…" else "重新检查")
                }
            }
            if(available!=null && !busy && !skipped && download.phase!=DownloadPhase.PAUSED && !download.ready)
                TextButton(text="重新检查",onClick={activity.checkUpdate()},enabled=!activity.checkingUpdate,modifier=Modifier.fillMaxWidth())
        }
    }){
        item("identity"){AppIdentity(activity)}
        item("status"){
            Group {
                BasicComponent(title=status,
                    summary=activity.updateError ?: if(available!=null){
                        if(downloadable) "当前版本 ${BuildConfig.VERSION_NAME}，可下载正式安装包"
                        else "当前版本 ${BuildConfig.VERSION_NAME}；未找到可验证的单一 APK 附件"
                    } else if(latest!=null) "当前版本 ${BuildConfig.VERSION_NAME} · 最新正式版 $latest" else "当前版本 ${BuildConfig.VERSION_NAME}",
                    cardListPosition=CardListPosition.Full)
            }
        }
        if(download.assetName!=null && (downloadable||busy)) item("download"){
            Group("安装包"){
                BasicComponent(title=download.assetName!!,summary=android.text.format.Formatter.formatFileSize(activity,download.totalBytes),
                    cardListPosition=CardListPosition.Full)
                if(download.phase!=DownloadPhase.IDLE){
                    Column(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=12.dp),
                        verticalArrangement=Arrangement.spacedBy(8.dp)){
                        if(download.phase==DownloadPhase.DOWNLOADING||download.phase==DownloadPhase.PAUSED||
                            download.phase==DownloadPhase.VERIFYING||download.ready){
                            LinearProgressIndicator(progress=(download.completedBytes.toFloat()/download.totalBytes.coerceAtLeast(1)).coerceIn(0f,1f),
                                modifier=Modifier.fillMaxWidth())
                            Text("${android.text.format.Formatter.formatFileSize(activity,download.completedBytes)} / ${android.text.format.Formatter.formatFileSize(activity,download.totalBytes)}",
                                style=COUITheme.textStyles.footnote1,color=COUITheme.colorScheme.onBackgroundVariant)
                        }
                        Text(when(download.phase){
                            DownloadPhase.DOWNLOADING->"下载中"
                            DownloadPhase.PAUSED->"已暂停 · 可恢复"
                            DownloadPhase.VERIFYING->"正在校验包名、版本、大小和签名"
                            DownloadPhase.READY->"验证通过，可安装"
                            DownloadPhase.FAILED->"下载或校验失败"
                            DownloadPhase.CANCELLED->"已取消"
                            DownloadPhase.IDLE->"等待下载"
                        },style=COUITheme.textStyles.body2)
                        download.message?.let{Text(it,style=COUITheme.textStyles.footnote1,color=COUITheme.colorScheme.onBackgroundVariant)}
                    }
                }
            }
            Hint("下载需要你主动确认。APK 的包名、版本、签名等会在安装前验证；安装仍由 Android 系统确认。")
        }
        if(latest!=null)item("release-notes"){
            Group("发布日志 · $latest"){
                Column(Modifier.fillMaxWidth().padding(16.dp)){
                    ReleaseNotes(activity.releaseNotes)
                }
            }
            if(activity.updateError!=null)Hint("上述日志来自上次成功检查。")
        }
        item("github"){
            Group{ArrowPreference("GitHub 发布页",cardListPosition=CardListPosition.Full,onClick=activity::openReleases)}
        }
    }
}

@Composable
private fun UpdateActions(secondary:String,primary:String,onSecondary:()->Unit,onPrimary:()->Unit,primaryEnabled:Boolean=true){
    if(LocalDensity.current.fontScale>=1.5f){
        Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
            Button(onClick=onPrimary,enabled=primaryEnabled,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColorsPrimary()){Text(primary)}
            Button(onClick=onSecondary,modifier=Modifier.fillMaxWidth()){Text(secondary)}
        }
    }else{
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
            Button(onClick=onSecondary,modifier=Modifier.weight(1f)){Text(secondary)}
            Button(onClick=onPrimary,enabled=primaryEnabled,modifier=Modifier.weight(1f),colors=ButtonDefaults.buttonColorsPrimary()){Text(primary)}
        }
    }
}

/** Plain release notes are rendered with library Text styles; no executable HTML or remote image. */
@Composable
private fun ReleaseNotes(body:String){
    SelectionContainer {
        Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
            body.ifBlank{"暂无发布日志。"}.lines().forEach{raw->
                val line=raw.trimEnd()
                when{
                    line.isBlank()->Spacer(Modifier.height(8.dp))
                    line.matches(Regex("^#{1,6}\\s+.*"))->Text(line.replaceFirst(Regex("^#{1,6}\\s+"),""),
                        style=COUITheme.textStyles.headline2,modifier=Modifier.padding(top=6.dp,bottom=2.dp))
                    line.startsWith("- ")||line.startsWith("* ")->Text("• "+line.drop(2),style=COUITheme.textStyles.body2)
                    else->Text(line,style=COUITheme.textStyles.body2)
                }
            }
        }
    }
}

@Composable
private fun OffsetPage(activity:SettingsActivity,qq:Boolean,back:()->Unit){
    val state=if(qq)activity.qqAppearance else activity.wxAppearance
    val min=AppearanceProtocol.OFFSET_MIN_DP
    val max=AppearanceProtocol.OFFSET_MAX_DP
    var offset by rememberSaveable(qq){mutableIntStateOf((state?.offsetDp?:AppearanceProtocol.OFFSET_DEFAULT_DP).coerceIn(min,max))}
    val available=activity.canOffset(qq)&&state?.tabs==true
    SettingsScaffold(if(qq)"QQ 底栏悬浮距离" else "微信底栏悬浮距离",false,back,bottom={
        Box(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=12.dp)){
            Button(onClick={activity.setAppearance(qq,GlassConfig.HOME_BAR_OFFSET,offset,back)},
                enabled=available,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColorsPrimary()){
                Text("应用")
            }
        }
    }){
        if(!available){item("unavailable"){Hint("请先识别并开启主页悬浮底栏。")};return@SettingsScaffold}
        item("offset"){
            Group("底部间距"){
                Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,
                        verticalAlignment=Alignment.CenterVertically){
                        Text("距底部额外距离",style=COUITheme.textStyles.body1)
                        Text("$offset dp",style=COUITheme.textStyles.headline1,color=COUITheme.colorScheme.primary)
                    }
                    Slider(value=offset.toFloat(),onValueChange={offset=kotlin.math.round(it).toInt().coerceIn(min,max)},
                        valueRange=min.toFloat()..max.toFloat(),steps=max-min-1,modifier=Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                        Text("贴近底部",style=COUITheme.textStyles.footnote1,color=COUITheme.colorScheme.onBackgroundVariant)
                        Text("向上悬浮",style=COUITheme.textStyles.footnote1,color=COUITheme.colorScheme.onBackgroundVariant)
                    }
                    Box(Modifier.fillMaxWidth().height(132.dp).background(COUITheme.colorScheme.background,
                        RoundedCornerShape(16.dp)),contentAlignment=Alignment.BottomCenter){
                        // The fixed-height capsule moves vertically; only the gap changes.
                        Box(Modifier.padding(bottom=(offset+12).dp).fillMaxWidth(.74f).height(56.dp)
                            .background(COUITheme.colorScheme.surfaceContainer,RoundedCornerShape(50)),
                            contentAlignment=Alignment.Center){
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
                                Icon(COUIIcons.Home,null,tint=COUITheme.colorScheme.primary)
                                Icon(COUIIcons.Info,null,tint=COUITheme.colorScheme.onBackgroundVariant)
                                Icon(COUIIcons.Settings,null,tint=COUITheme.colorScheme.onBackgroundVariant)
                            }
                        }
                        Box(Modifier.padding(bottom=4.dp).width(32.dp).height(4.dp)
                            .background(COUITheme.colorScheme.onBackgroundVariant,RoundedCornerShape(50)))
                    }
                    Text("悬浮距离预览（示意）",style=COUITheme.textStyles.footnote1,color=COUITheme.colorScheme.onBackgroundVariant)
                }
                ArrowPreference(title="恢复默认",statusText="${AppearanceProtocol.OFFSET_DEFAULT_DP} dp",
                    cardListPosition=CardListPosition.Full,onClick={offset=AppearanceProtocol.OFFSET_DEFAULT_DP})
            }
        }
        item("hint"){Hint("从系统导航安全区上沿算起的额外距离。0 dp 贴近安全区，数值越大底栏越向上；底栏尺寸不变。微信和 QQ 独立保存。")}
    }
}

@Composable
private fun ColorPage(activity:SettingsActivity,qq:Boolean,back:()->Unit){
    if(!activity.canColor(qq)){
        SettingsScaffold(if(qq)"QQ 配色" else "微信配色",false,back){
            item("unavailable"){Hint("框架未连接、作用域未勾选或目标控件尚未识别。当前无法修改配色。")}
        }
        return
    }
    val state=if(qq)activity.qqAppearance else activity.wxAppearance
    val initial=state?.color ?: 0
    var original by rememberSaveable{mutableStateOf(initial==0)}
    var code by rememberSaveable{mutableStateOf(if(initial==0)"" else TabTint.label(initial))}
    val valid=code.trim().removePrefix("#").matches(Regex("[0-9a-fA-F]{6}"))
    val preview=if(valid)TabTint.parse(code) else 0
    val preset=remember{listOf(0xff000000.toInt(),0xff566579.toInt(),0xffffffff.toInt(),0xff07c160.toInt(),0xff009688.toInt(),
        0xff1677ff.toInt(),0xff7653cf.toInt(),0xffe34784.toInt(),0xffe44d37.toInt(),0xffef9622.toInt())}
    SettingsScaffold(if(qq)"QQ 配色" else "微信配色",false,back,bottom={
        Box(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=12.dp)){
            Button(onClick={activity.setAppearance(qq,"tab_color",if(original)0 else preview,back)},
                enabled=original||valid,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColorsPrimary()){
                Text("保存")
            }
        }
    }){
        item("follow"){
            Group {
                SwitchPreference(title="跟随应用",checked=original,onCheckedChange={original=it},
                    summary="关闭后可选择预设或输入自定义颜色",cardListPosition=CardListPosition.Full)
            }
        }
        if(!original)item("chooser"){
            Group("自定义颜色"){
                Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                    Card(modifier=Modifier.fillMaxWidth(),
                        colors=CardDefaults.defaultColors(color=COUITheme.colorScheme.background),
                        insideMargin=PaddingValues(8.dp)){
                        Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,
                            verticalArrangement=Arrangement.spacedBy(4.dp)){
                            preset.chunked(5).forEach{row->
                                ColorSwatchPicker(colors=row.map{Color(it)},selectedIndex=row.indexOf(preview),
                                    onSwatchSelected={code=TabTint.label(row[it])})
                            }
                        }
                    }
                    TextField(value=code,onValueChange={code=it.take(7)},label="#RRGGBB",modifier=Modifier.fillMaxWidth())
                    Text(if(valid)"颜色 · ${TabTint.label(preview)}" else "请输入六位十六进制颜色",
                        color=COUITheme.colorScheme.onBackgroundVariant,style=COUITheme.textStyles.footnote1)
                }
            }
        }
        item {Hint("预设颜色来自原模块，微信与 QQ 分别保存。保存后等待目标应用加载配置。")}
    }
}
