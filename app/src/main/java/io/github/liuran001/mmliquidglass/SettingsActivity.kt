package io.github.liuran001.mmliquidglass

import android.content.ClipData
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.Manifest
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import java.lang.ref.WeakReference
import java.util.concurrent.Executors

/** Standalone app controller. The host hook, provider and preference implementations stay Java. */
open class SettingsActivity : ComponentActivity() {
    protected open val aboutOnly: Boolean = false
    internal var frameworkText by mutableStateOf(frameworkName)
        private set
    internal var scopeText by mutableStateOf(frameworkScope)
        private set
    internal var frameworkConnected by mutableStateOf(false)
        private set
    internal var scopeKnown by mutableStateOf(false)
        private set
    internal var scopedTargets by mutableStateOf<Set<String>>(emptySet())
        private set
    internal var staleTargets by mutableStateOf<Set<String>>(emptySet())
        private set
    internal var wxCapability by mutableStateOf<CapabilityStore.Snapshot?>(null)
        private set
    internal var qqCapability by mutableStateOf<CapabilityStore.Snapshot?>(null)
        private set
    internal var wxAppearance by mutableStateOf<AppearanceStore.Snapshot?>(null)
        private set
    internal var qqAppearance by mutableStateOf<AppearanceStore.Snapshot?>(null)
        private set
    internal var latestReleaseTag by mutableStateOf<String?>(null)
        private set
    internal var releaseNotes by mutableStateOf("")
        private set
    internal var updateError by mutableStateOf<String?>(null)
        private set
    internal var lastUpdateCheck by mutableStateOf(0L)
        private set
    internal var launcherHidden by mutableStateOf(false)
        private set
    internal var diagnosticsStatus by mutableStateOf("无异常记录")
        private set
    internal var hasReport by mutableStateOf(false)
        private set
    internal var collecting by mutableStateOf(false)
        private set
    internal var releaseTag by mutableStateOf<String?>(null)
        private set
    internal var checkingUpdate by mutableStateOf(false)
        private set
    internal var reportText by mutableStateOf<String?>(null)
    internal var hideConfirmation by mutableStateOf(false)
    internal var updateNotificationAllowed by mutableStateOf(false)
        private set
    internal var updatePermissionPrompt by mutableStateOf(false)
        private set
    internal var updateRouteRequested by mutableStateOf(false)
        private set

    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        refreshUpdateNotification()
    }

    private fun refreshUpdateNotification() {
        updateNotificationAllowed = ReleaseNotifications.allowed(this)
        ReleaseNotifications.reconcile(this, true)
        if (updateNotificationAllowed || ReleaseNotifications.eligibleTag(this) == null)
            updatePermissionPrompt = false
        if (!aboutOnly && active.get() === this && !isFinishing && !isDestroyed &&
            ReleaseNotifications.shouldExplainPermission(this)) {
            ReleaseNotifications.markExplained(this)
            updatePermissionPrompt = true
        }
    }

    internal fun dismissUpdatePermissionPrompt(enable: Boolean) {
        updatePermissionPrompt = false
        if (enable) openUpdateNotificationSettings()
    }

    internal fun openUpdateNotificationSettings() {
        if (Build.VERSION.SDK_INT >= 33 && !ReleaseNotifications.hasRuntimePermission(this) &&
            (!ReleaseNotifications.requested(this) ||
                shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))) {
            ReleaseNotifications.markRequested(this)
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            runCatching { startActivity(ReleaseNotifications.settingsIntent(this)) }
        }
    }

    private fun consumeReleaseIntent(intent: Intent?) {
        if (intent?.action != ReleaseNotifications.ACTION_OPEN) return
        updateRouteRequested = ReleaseNotifications.accepts(this, intent)
        // A configuration recreation must not repeat a consumed notification tap.
        intent.removeExtra(ReleaseNotifications.TAG)
        intent.action = null
    }

    internal fun releaseRouteHandled() { updateRouteRequested = false }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeReleaseIntent(intent)
    }


    private val checkConnection = Runnable {
        if (service == null) {
            frameworkName = "框架未连接"
            val app=applicationContext
            io.execute{BridgeVisibility.reconcile(app,emptySet())}
            refreshState()
            recordFrameworkFailure("模块 5 秒内未连接框架")
        }
    }
    // One commit may change several fields. Read both hosts once per batch.
    private val refreshHosts = Runnable {
        refreshAppearance()
        refreshCapabilities()
    }
    private val hostsChanged = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        main.removeCallbacks(refreshHosts)
        main.post(refreshHosts)
    }
    private var packageReceiverRegistered=false
    private val packageChanged=object:BroadcastReceiver(){
        override fun onReceive(context:Context,intent:Intent){
            val pkg=intent.data?.schemeSpecificPart ?: return
            if(pkg==HostApp.WECHAT.pkg||pkg==HostApp.QQ.pkg)refreshCapabilities()
        }
    }
    private val reportsChanged = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == "manual" || key.endsWith("failure") ||
            key == "frameworkFailure" || key.endsWith("build")) main.post { refreshReports() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bridgeApp=applicationContext
        refreshLauncher()
        refreshReports()
        refreshAppearance()
        refreshCapabilities()
        // Same full-window setup as FlyKit. The route is drawn under system bar glyphs.
        enableEdgeToEdge()
        // ColorOS 17 requires the attached window parameters to be reapplied once for continuous BackEvents.
        if (android.os.Build.VERSION.SDK_INT == 37) {
            window.decorView.post { window.attributes = window.attributes }
        }
        ReleaseDownloads.refresh(this)
        consumeReleaseIntent(intent)
        setContent { LiquidGlassSettings(this, aboutOnly) }
        if (!listening) {
            listening = true
            XposedServiceHelper.registerListener(object : XposedServiceHelper.OnServiceListener {
                override fun onServiceBind(bound: XposedService) {
                    main.post {
                        service = bound
                        frameworkReadable=false
                        actualScope=null
                        frameworkScope=""
                        frameworkName="正在连接框架"
                        update()
                        refresh()
                    }
                }
                override fun onServiceDied(lost: XposedService) {
                    main.post {
                        if (service === lost) {
                            service = null
                            frameworkReadable=false
                            actualScope=null
                            frameworkName = "框架未连接"
                            frameworkScope = ""
                            val app=bridgeApp
                            if(app!=null)io.execute{BridgeVisibility.reconcile(app,emptySet())}
                            update()
                        }
                    }
                }
            })
        }
    }

    override fun onResume() {
        super.onResume()
        active = WeakReference(this)
        AppearanceStore.prefs(this).registerOnSharedPreferenceChangeListener(hostsChanged)
        CapabilityStore.prefs(this).registerOnSharedPreferenceChangeListener(hostsChanged)
        if(!packageReceiverRegistered){
            val filter=IntentFilter().apply{
                addAction(Intent.ACTION_PACKAGE_ADDED);addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_REPLACED);addDataScheme("package")
            }
            if(android.os.Build.VERSION.SDK_INT>=33)registerReceiver(packageChanged,filter,Context.RECEIVER_NOT_EXPORTED)
            else @Suppress("DEPRECATION") registerReceiver(packageChanged,filter)
            packageReceiverRegistered=true
        }
        refreshAppearance()
        refreshCapabilities()
        ReleaseDownloads.refresh(this)
        refreshLauncher()
        updateRelease(null, false)
        if (!aboutOnly) {
            ReleaseCheck.check(this, false)
            Diagnostics.prefs(this).registerOnSharedPreferenceChangeListener(reportsChanged)
            main.postDelayed(checkConnection, 5000)
            refreshReports()
        }
        // Scope can have changed while this Activity was backgrounded. Fail closed
        // until a fresh service reply rather than briefly showing old controls.
        if(service!=null){actualScope=null;frameworkScope=""}
        update()
        refresh()
    }

    override fun onPause() {
        if (active.get() === this) active.clear()
        main.removeCallbacks(checkConnection)
        main.removeCallbacks(refreshHosts)
        AppearanceStore.prefs(this).unregisterOnSharedPreferenceChangeListener(hostsChanged)
        CapabilityStore.prefs(this).unregisterOnSharedPreferenceChangeListener(hostsChanged)
        if(packageReceiverRegistered){unregisterReceiver(packageChanged);packageReceiverRegistered=false}
        if (!aboutOnly) Diagnostics.prefs(this).unregisterOnSharedPreferenceChangeListener(reportsChanged)
        super.onPause()
    }

    private fun refreshState() {
        frameworkText = frameworkName
        scopeText = frameworkScope
        frameworkConnected=service!=null&&frameworkReadable
        scopeKnown=frameworkConnected&&actualScope!=null
        scopedTargets=if(scopeKnown)actualScope.orEmpty() else emptySet()
        staleTargets=if(scopeKnown)staleProcesses else emptySet()
        refreshCapabilities()
        if (!aboutOnly && frameworkScope == "尚未勾选应用")
            recordFrameworkFailure("$frameworkName · $frameworkScope")
    }

    private fun refreshAppearance() {
        wxAppearance = AppearanceStore.snapshot(this, HostApp.WECHAT.pkg)
        qqAppearance = AppearanceStore.snapshot(this, HostApp.QQ.pkg)
    }

    private fun refreshCapabilities(){
        wxCapability=CapabilityStore.snapshot(this,HostApp.WECHAT.pkg)
        qqCapability=CapabilityStore.snapshot(this,HostApp.QQ.pkg)
        ModuleReload.observed(HostApp.WECHAT.pkg, wxCapability)
        ModuleReload.observed(HostApp.QQ.pkg, qqCapability)
    }

    internal fun gate(qq:Boolean,chat:Boolean):CapabilityGate.State{
        val cap=if(qq)qqCapability else wxCapability
        val appearance=if(qq)qqAppearance else wxAppearance
        val pkg=if(qq)HostApp.QQ.pkg else HostApp.WECHAT.pkg
        return CapabilityGate.state(frameworkConnected,scopeKnown,cap?.installed==true,pkg in scopedTargets,
            cap?.stale==true,if(chat)cap?.chat==true else cap?.tabs==true,
            appearance?.initialized==true && if(chat)appearance.knownChat else appearance.knownTabs)
    }

    internal fun canColor(qq:Boolean):Boolean{
        val state=if(qq)qqAppearance else wxAppearance
        if(state?.knownColor!=true)return false
        return gate(qq,false)==CapabilityGate.State.READY ||
            (qq&&gate(true,true)==CapabilityGate.State.READY)
    }
    internal fun canOffset(qq:Boolean):Boolean{
        val state=if(qq)qqAppearance else wxAppearance
        return state?.knownOffset==true&&gate(qq,false)==CapabilityGate.State.READY
    }
    internal fun setAppearance(qq: Boolean, key: String, value: Any, onSaved: () -> Unit = {}) {
        val eligible=when(key){
            "floating_tabs"->gate(qq,false)==CapabilityGate.State.READY
            "floating_chat"->gate(qq,true)==CapabilityGate.State.READY
            GlassConfig.TITLE_CAPSULE->gate(qq,true)==CapabilityGate.State.READY &&
                (if(qq)qqAppearance else wxAppearance)?.knownTitle==true
            "tab_color"->canColor(qq)
            GlassConfig.HOME_BAR_OFFSET->canOffset(qq)
            else->false
        }
        if(!eligible){toast("目标控件尚未识别或框架已断开");return}
        val pkg = if (qq) HostApp.QQ.pkg else HostApp.WECHAT.pkg
        val app = applicationContext
        io.execute {
            val saved = runCatching { AppearanceStore.setDesired(app,pkg,key,value) }.getOrDefault(false)
            if (saved) HostBridge.offer(app, pkg)
            main.post {
                if (isDestroyed || isFinishing) return@post
                refreshAppearance()
                if (!saved) toast("保存失败，请重试") else onSaved()
            }
        }
    }

    private fun refreshLauncher() {
        launcherHidden = packageManager.getComponentEnabledSetting(launcherAlias()) ==
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
    }

    private fun launcherAlias() = ComponentName(this, "io.github.liuran001.mmliquidglass.Launcher")

    internal fun showLauncher(show: Boolean) {
        if (show) setLauncherHidden(false) else hideConfirmation = true
    }

    internal fun setLauncherHidden(hidden: Boolean) {
        try {
            packageManager.setComponentEnabledSetting(launcherAlias(),
                if (hidden) PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                else PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP)
            refreshLauncher()
            toast("已更新，桌面可能需要稍后刷新")
        } catch (_: IllegalArgumentException) {
            toast("无法更改桌面图标")
        } catch (_: SecurityException) {
            toast("无法更改桌面图标")
        }
    }

    private fun recordFrameworkFailure(reason: String) {
        Diagnostics.prefs(this).edit().putString("frameworkFailure",
            "${Diagnostics.now()} · $reason\n${Diagnostics.environment(this)}").apply()
    }

    private fun refreshReports() {
        val errors = Diagnostics.failures(this)
        val manual = Diagnostics.prefs(this).contains("manual")
        diagnosticsStatus = when {
            errors.isNotEmpty() -> "有自动异常记录"
            manual -> "已收集报告"
            else -> "无异常记录"
        }
        hasReport = manual || errors.isNotEmpty()
    }

    internal fun collectReport(show: Boolean = true) {
        if (collecting) return
        collecting = true
        val current = if (frameworkScope.isEmpty()) frameworkName else getString(
            R.string.framework_scope, frameworkName, frameworkScope)
        val app = applicationContext
        io.execute {
            try {
                val report = Diagnostics.collect(app, current)
                Diagnostics.prefs(app).edit().putString("manual", report).apply()
                main.post {
                    if (isDestroyed || isFinishing) return@post
                    collecting = false
                    refreshReports()
                    if (active.get() === this && hasWindowFocus() && show) showReport()
                }
            } catch (_: Exception) {
                main.post {
                    if (isDestroyed || isFinishing) return@post
                    collecting = false
                    toast("收集失败，请重新尝试")
                }
            }
        }
    }

    internal fun showReport() {
        val errors = Diagnostics.failures(this)
        val manual = Diagnostics.prefs(this).getString("manual", "") ?: ""
        reportText = (if (errors.isEmpty()) "" else "自动记录\n$errors\n\n") +
            (if (manual.isEmpty()) "" else "手动报告（采集时的运行状态）\n$manual")
    }

    internal fun clearReport() {
        Diagnostics.prefs(this).edit().clear().apply()
        reportText = null
        refreshReports()
    }

    internal fun copy(text: String, label: String = "LiquidGlass") {
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(label, text))
        toast("已复制")
    }

    internal fun openUrl(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (_: android.content.ActivityNotFoundException) { copy(url, "网址") }
    }

    internal fun reloadTarget(qq: Boolean) {
        val bound = service ?: return
        val pkg = if (qq) HostApp.QQ.pkg else HostApp.WECHAT.pkg
        if (!scopeKnown || pkg !in scopedTargets) return
        val cap = CapabilityStore.snapshot(this, pkg)
        if (!cap.installed) return
        val intent = runCatching { packageManager.getLaunchIntentForPackage(pkg) }.getOrNull()
            ?: return toast("无法打开目标应用")
        val component = intent.component ?: return toast("无法确定目标应用入口")
        ModuleReload.request(applicationContext, pkg, bound, component)
    }

    internal fun openTargetSettings(qq: Boolean) {
        val pkg = if (qq) HostApp.QQ.pkg else HostApp.WECHAT.pkg
        try {
            startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null)))
        } catch (_: RuntimeException) { toast("无法打开应用信息，请在系统设置中手动操作") }
    }

    internal fun openTarget(qq:Boolean){
        val pkg=if(qq)HostApp.QQ.pkg else HostApp.WECHAT.pkg
        val launch=runCatching{packageManager.getLaunchIntentForPackage(pkg)}.getOrNull()
        if(launch==null){toast("无法打开目标应用");return}
        val current=if(frameworkConnected&&scopeKnown)scopedTargets else emptySet()
        val app=applicationContext
        io.execute{
            if(pkg in current)BridgeVisibility.reconcile(app,current)
            main.post{
                if(isDestroyed||isFinishing)return@post
                try{startActivity(launch)}catch(_:RuntimeException){toast("无法打开目标应用")}
            }
        }
    }

    internal fun openReleases() = openUrl(ReleaseCheck.PAGE)
    internal fun openAbout() = startActivity(Intent(this, AboutActivity::class.java))
    internal fun checkUpdate(manual: Boolean = true) { ReleaseCheck.check(this, manual) }
    internal fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    companion object {
        const val PROJECT = "WeChat_LiquidGlass"
        const val URL = "https://github.com/AieXile/$PROJECT"
        private val main = Handler(Looper.getMainLooper())
        private val io = Executors.newSingleThreadExecutor()
        private var active = WeakReference<SettingsActivity>(null)
        private var service: XposedService? = null
        private var frameworkReadable=false
        private var actualScope:Set<String>?=null
        private var staleProcesses:Set<String> = emptySet()
        private var listening = false
        private var bridgeApp:Context?=null
        private var frameworkName = "等待框架连接"
        private var frameworkScope = ""

        private fun refresh() {
            val bound = service ?: return
            io.execute {
                try {
                    val name = "${bound.frameworkName} ${bound.frameworkVersion}"
                    val targets=try{bound.scope.toSet()}catch(_:RuntimeException){null}
                    val stale = bridgeApp?.let { app ->
                        if (targets.isNullOrEmpty()) emptySet() else ModuleReload.staleHosts(app, bound, targets)
                    }.orEmpty()
                    val scopeLabel=if(targets==null)"" else when{
                        "com.tencent.mm" in targets&&"com.tencent.mobileqq" in targets->"微信、QQ 已勾选"
                        "com.tencent.mm" in targets->"已勾选微信"
                        "com.tencent.mobileqq" in targets->"已勾选 QQ"
                        else->"尚未勾选应用"
                    }
                    main.post {
                        if(service===bound){
                            frameworkName=name
                            frameworkScope=scopeLabel
                            frameworkReadable=true
                            actualScope=targets
                            staleProcesses=stale
                            val app=bridgeApp
                            if(app!=null&&targets!=null)io.execute{
                                BridgeVisibility.reconcile(app,targets)
                                main.post{update()}
                            }
                            update()
                        }
                    }
                } catch (_: RuntimeException) {
                    main.post {
                        if (service === bound) {
                            frameworkName = "暂时无法读取版本"
                            frameworkScope = ""
                            frameworkReadable=false
                            actualScope=null
                            update()
                        }
                    }
                }
            }
        }

        private fun update() {
            active.get()?.takeUnless { it.isDestroyed || it.isFinishing }?.refreshState()
        }

        @JvmStatic fun updateRelease(error: String?, manual: Boolean) {
            val page = active.get() ?: return
            if (page.isDestroyed || page.isFinishing) return
            val tag = ReleaseCheck.available(page)
            page.releaseTag = tag
            page.latestReleaseTag = ReleaseCheck.latestTag(page)
            page.releaseNotes = ReleaseCheck.notes(page)
            page.lastUpdateCheck = ReleaseCheck.lastSuccess(page)
            page.checkingUpdate = ReleaseCheck.checking
            page.updateError = if (ReleaseCheck.checking) null else ReleaseCheck.lastError(page)
            if (!ReleaseCheck.checking) ReleaseDownloads.refresh(page)
            page.refreshUpdateNotification()
        }
    }
}

class AboutActivity : SettingsActivity() {
    override val aboutOnly: Boolean = true
}
