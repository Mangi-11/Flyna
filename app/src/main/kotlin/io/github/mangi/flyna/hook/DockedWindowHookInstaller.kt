package io.github.mangi.flyna.hook

import android.os.Handler
import android.os.Looper
import android.util.Log
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import io.github.mangi.flyna.platform.coloros.ColorOsDockAccess

/**
 * 只保留贴边前已经 RESUMED 的 Activity。窗口可见性、焦点、锁屏及显示器休眠仍交给系统。
 * 只有所有符号和回调都就绪后才接管暂停，其他 ROM 保持原行为。
 */
internal class DockedWindowHookInstaller(
    private val module: XposedModule,
    private val configuration: ProcessConfiguration,
    private val environment: ModuleEnvironmentState,
) {
    private val handler = Handler(Looper.getMainLooper())
    private val sessions = DockedSessions()
    private lateinit var access: ColorOsDockAccess
    private lateinit var owner: Any
    private lateinit var lock: Any
    private lateinit var notice: DockedWindowNotice
    @Volatile private var installed = false
    @Volatile private var ready = false
    @Volatile private var active = false

    fun install(loader: ClassLoader) {
        try {
            access = ColorOsDockAccess(loader)
            module.hook(access.startPausing)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .setId("flyna.system.dock_pause")
                .intercept { chain ->
                    val fragment = chain.thisObject
                    val record = chain.getArg(2)
                    val reason = chain.getArg(4) as? String
                    if (ready && fragment != null && record != null && reason != null &&
                        (active || reason == DockedSessions.DOCK_PAUSE) &&
                        shouldDefer(fragment, record, reason)
                    ) false else chain.proceed()
                }
            module.hook(access.sleepIfPossible)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .setId("flyna.system.dock_sleep")
                .intercept { chain ->
                    val fragment = chain.thisObject
                    // 只跳过本小窗的 sleep 分支。若只拦 startPausing，系统会一直等待暂停完成。
                    if (active && fragment != null && chain.getArg(0) == false && keepDuringSleep(fragment)) {
                        true
                    } else {
                        chain.proceed()
                    }
                }
            for (method in access.changed) {
                module.hook(method)
                    .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                    .setId("flyna.system.dock_" + method.name)
                    .intercept { chain ->
                        val result = chain.proceed()
                        if (active) refresh()
                        result
                    }
            }
            installed = true
        } catch (e: Exception) {
            module.log(Log.WARN, TAG, "DOCK_TARGET_UNAVAILABLE", e)
        } catch (e: LinkageError) {
            module.log(Log.WARN, TAG, "DOCK_TARGET_LINKAGE_FAILED", e)
        }
    }

    fun bind(controller: Any) {
        if (!installed) return
        handler.post {
            try {
                owner = controller
                lock = access.lock(controller)
                notice = DockedWindowNotice(access.context(controller)) { id -> reconcile(stop = id) }
                environment.observe { if (active) refresh() }
                configuration.observe { if (active) refresh() }
                ready = true
                module.log(Log.INFO, TAG, "DOCK_READY")
            } catch (e: Exception) {
                module.log(Log.WARN, TAG, "DOCK_BIND_FAILED", e)
            }
        }
    }

    private fun allowed() = configuration.snapshot.keepDockedResumed &&
        environment.isModuleAllowed() && !access.shuttingDown(owner)

    private fun shouldDefer(fragment: Any, record: Any, reason: String): Boolean = synchronized(lock) {
        if (!allowed() || !DockedSessions.canDefer(
                reason, environment.isScreenLocked, configuration.snapshot.keepDockedWhenLocked,
            )
        ) return false
        if (reason == DockedSessions.DOCK_PAUSE) {
            val entry = access.match(fragment, record) ?: return false
            sessions.start(entry)
            active = true
            refresh()
            return true
        }
        val entry = sessions.find(fragment)?.activity ?: return false
        entry.record === record && access.stillDocked(entry)
    }

    private fun keepDuringSleep(fragment: Any): Boolean = synchronized(lock) {
        val entry = sessions.find(fragment)?.activity ?: return false
        allowed() && configuration.snapshot.keepDockedWhenLocked && access.stillDocked(entry)
    }

    private val refreshTask = Runnable { reconcile() }

    private fun refresh() {
        if (!handler.hasCallbacks(refreshTask)) handler.post(refreshTask)
    }

    private fun reconcile(stop: Int? = null) {
        val locked = environment.isScreenLocked
        val notify = mutableListOf<DockedSessions.Session>()
        synchronized(lock) {
            for (session in sessions.snapshot()) {
                val keep = try {
                    stop != session.id && allowed() && (!locked || configuration.snapshot.keepDockedWhenLocked) &&
                        access.stillDocked(session.activity)
                } catch (e: Exception) {
                    module.log(Log.WARN, TAG, "DOCK_CHECK_FAILED", e)
                    false
                }
                if (!keep) release(session) else if (locked) notify += session
            }
        }
        val shown = mutableSetOf<Int>()
        for (session in notify) {
            val posted = try {
                notice.show(session.id, session.activity.packageName)
            } catch (e: Exception) {
                module.log(Log.WARN, TAG, "DOCK_NOTICE_FAILED", e)
                false
            }
            // 通知不可用时，不能留下无法从锁屏停止的会话。
            if (posted) shown += session.id else synchronized(lock) { release(session) }
        }
        try {
            notice.dismissExcept(shown)
        } catch (e: RuntimeException) {
            module.log(Log.WARN, TAG, "DOCK_DISMISS_FAILED", e)
        }
    }

    private fun release(session: DockedSessions.Session) {
        if (!sessions.end(session)) return
        active = sessions.snapshot().isNotEmpty()
        try {
            access.release(session.activity)
        } catch (e: Exception) {
            module.log(Log.WARN, TAG, "DOCK_RELEASE_FAILED", e)
        }
    }

    private companion object {
        const val TAG = "Flyna"
    }
}
