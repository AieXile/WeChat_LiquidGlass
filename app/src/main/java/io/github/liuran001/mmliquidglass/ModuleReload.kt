package io.github.liuran001.mmliquidglass

import android.content.Context
import android.content.ComponentName
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.mutableStateMapOf
import io.github.libxposed.service.HookedTarget
import io.github.libxposed.service.XposedService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Explicit current-profile restart; only a real host report confirms the new module. */
internal object ModuleReload {
    enum class Stage(val text: String, val busy: Boolean = false, val fallback: Boolean = false) {
        REQUEST("正在请求 Root 并重启应用…", true),
        VERIFY("已请求重新启动，等待新版模块回报", true),
        ROOT_DENIED("Root 未授权或拒绝，请在 Root 管理器检查权限", fallback = true),
        ROOT_UNAVAILABLE("未找到可用 su，请检查 Root 环境", fallback = true),
        ROOT_TIMEOUT("Root 命令超时，未确认重启", fallback = true),
        STOP_FAILED("系统停止应用失败，请手动重启", fallback = true),
        MANUAL("无法启动重启流程，请检查框架作用域", fallback = true),
        STOPPED("应用已停止，但重新打开失败，请打开应用", fallback = true),
        TIMEOUT("未收到新版模块回报，可重试或手动重启", fallback = true)
    }

    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val jobs = mutableStateMapOf<String, Job>()
    private class Job(val stage: Stage) {
        @Volatile var cancelled = false
    }
    fun stage(pkg: String) = jobs[pkg]?.stage
    fun restartBusy() = jobs.values.any { it.stage == Stage.REQUEST }

    // Never select a push process, a clone in another profile or an ambiguous target.
    private fun target(app: Context, pkg: String, targets: List<HookedTarget>): HookedTarget? {
        val uid = app.packageManager.getApplicationInfo(pkg, 0).uid
        return targets.singleOrNull { CapabilityGate.mainTarget(pkg, uid, it.processName, it.uid) }
    }

    fun staleHosts(app: Context, service: XposedService, scope: Set<String>): Set<String> {
        val targets = runCatching { service.runningTargets }.getOrNull() ?: return emptySet()
        return listOf(HostApp.WECHAT.pkg, HostApp.QQ.pkg).filterTo(mutableSetOf()) { pkg ->
            pkg in scope && runCatching { target(app, pkg, targets)?.state }.getOrNull() == HookedTarget.State.STALE
        }
    }

    fun observed(pkg: String, cap: CapabilityStore.Snapshot?) {
        val job = jobs[pkg] ?: return
        if (cap?.installed != true || (job.stage != Stage.REQUEST && !cap.stale && CapabilityGate.accepts(cap.status))) {
            jobs.remove(pkg)?.cancelled = true
        }
    }

    fun request(app: Context, pkg: String, service: XposedService, component: ComponentName) {
        if (!AppearanceProtocol.host(pkg) || restartBusy() || stage(pkg)?.busy == true) return
        val job = Job(Stage.REQUEST)
        jobs[pkg] = job

        fun finish(next: Stage) {
            main.post {
                if (jobs[pkg] !== job) return@post
                val result = Job(next)
                jobs[pkg] = result
                if (next == Stage.VERIFY) {
                    observed(pkg, CapabilityStore.snapshot(app, pkg))
                    if (jobs[pkg] === result) main.postDelayed({
                        if (jobs[pkg] === result) {
                            observed(pkg, CapabilityStore.snapshot(app, pkg))
                            if (jobs[pkg] === result) jobs[pkg] = Job(Stage.TIMEOUT)
                        }
                    }, 20000L)
                }
            }
        }

        worker.execute {
            var process: java.lang.Process? = null
            try {
                if (job.cancelled || pkg !in service.scope) return@execute finish(Stage.MANUAL)
                val uid = app.packageManager.getApplicationInfo(pkg, 0).uid
                val command = CapabilityGate.restartAndLaunchCommand(pkg, android.os.Process.myUid(), uid,
                    component.packageName, component.className) ?: return@execute finish(Stage.MANUAL)
                runCatching { BridgeVisibility.reconcile(app, service.scope.toSet()) }
                if (job.cancelled) return@execute
                // Both operations run under the explicitly authorized root shell.
                // The launch no longer depends on the module Activity being in RESUMED state.
                process = try {
                    ProcessBuilder("su", "-c", command).redirectErrorStream(true)
                        .redirectOutput(java.io.File("/dev/null")).start()
                } catch (_: java.io.IOException) {
                    // Standard system su path on ROMs whose app PATH omits it.
                    val su = listOf("/system/bin/su", "/system/xbin/su", "/sbin/su")
                        .firstOrNull { java.io.File(it).canExecute() }
                        ?: return@execute finish(Stage.ROOT_UNAVAILABLE)
                    ProcessBuilder(su, "-c", command).redirectErrorStream(true)
                        .redirectOutput(java.io.File("/dev/null")).start()
                }
                if (!process.waitFor(30, TimeUnit.SECONDS)) {
                    process.destroyForcibly()
                    return@execute finish(Stage.ROOT_TIMEOUT)
                }
                finish(when (process.exitValue()) {
                    0 -> Stage.VERIFY
                    72 -> Stage.STOP_FAILED
                    73 -> Stage.STOPPED
                    else -> Stage.ROOT_DENIED
                })
            } catch (_: java.io.IOException) {
                process?.destroy()
                finish(Stage.ROOT_UNAVAILABLE)
            } catch (_: Exception) {
                process?.destroy()
                finish(Stage.MANUAL)
            } catch (_: LinkageError) {
                process?.destroy()
                finish(Stage.MANUAL)
            }
        }
    }
}
