package io.github.mangi.flyna.platform.coloros

import android.annotation.SuppressLint
import android.content.Context

/** ColorOS 17 在贴边动画开始前登记 FloatHandleInfo，动画结束后会重置小窗模式。 */
@SuppressLint("PrivateApi")
internal class ColorOsDockAccess(loader: ClassLoader) {
    private val fragment = loader.loadClass("com.android.server.wm.TaskFragment")
    private val activity = loader.loadClass("com.android.server.wm.ActivityRecord")
    private val task = loader.loadClass("com.android.server.wm.Task")
    private val controller = loader.loadClass("com.android.server.wm.FlexibleTaskController")
    private val handles = loader.loadClass("com.android.server.wm.FloatHandleController")
    private val bool = Boolean::class.javaPrimitiveType!!
    private val int = Int::class.javaPrimitiveType!!
    private val getInstance = handles.method("getInstance")
    private val getHandle = handles.method("getFloatHandleInfo", int)
    private val getPackageName = getHandle.returnType.method("getPackageName")
    private val getUserId = getHandle.returnType.method("getUserId")
    private val getTask = activity.method("getTask")
    private val id = task.field("mTaskId")
    private val packageName = activity.field("packageName")
    private val userId = activity.field("mUserId")
    private val finishing = activity.field("finishing")
    private val resumed = fragment.field("mResumedActivity")
    private val pausing = fragment.field("mPausingActivity")
    private val visible = activity.field("mVisibleRequested")
    private val context = controller.field("mContext")
    private val atms = controller.field("mAtms")
    private val globalLock = atms.type.field("mGlobalLock")
    private val shuttingDown = atms.type.field("mShuttingDown")

    val startPausing = fragment.method("startPausing", bool, bool, activity, activity, String::class.java)
    val sleepIfPossible = fragment.method("sleepIfPossible", bool)
    val changed = listOf(
        handles.method("removeFloatHandleInner", int, bool, int),
        handles.method("removeAllFloatHandle"),
        handles.method("updateInfoMapForAdd", getHandle.returnType),
        fragment.method("setResumedActivity", activity, String::class.java),
    )

    fun context(owner: Any) = context.get(owner) as Context
    fun lock(owner: Any): Any = requireNotNull(globalLock.get(atms.get(owner)))
    fun shuttingDown(owner: Any) = shuttingDown.getBoolean(atms.get(owner))

    private fun handle(taskId: Int): Any? = getHandle.invoke(getInstance.invoke(null), taskId)

    fun match(fragment: Any, record: Any): DockedActivity? {
        if (!isCurrent(fragment, record)) return null
        val taskId = id.getInt(getTask.invoke(record) ?: return null)
        val info = handle(taskId) ?: return null
        val pkg = packageName.get(record) as? String ?: return null
        if (pkg != getPackageName.invoke(info) || userId.getInt(record) != getUserId.invoke(info)) return null
        return DockedActivity(taskId, pkg, fragment, record, info)
    }

    fun isCurrent(fragment: Any, record: Any): Boolean =
        resumed.get(fragment) === record && pausing.get(fragment) == null && !finishing.getBoolean(record)

    fun stillDocked(entry: DockedActivity): Boolean =
        isCurrent(entry.fragment, entry.record) && handle(entry.taskId) === entry.handle

    /** 仅补发被拦下的暂停。若窗口已经恢复显示，则交回系统管理。 */
    fun release(entry: DockedActivity) {
        if (isCurrent(entry.fragment, entry.record) && !visible.getBoolean(entry.record)) {
            startPausing.invoke(entry.fragment, false, false, entry.record, null, "flyna-dock-release")
        }
    }

    private fun Class<*>.field(name: String): java.lang.reflect.Field {
        var type: Class<*>? = this
        while (type != null) {
            try {
                return type.getDeclaredField(name).apply { isAccessible = true }
            } catch (_: NoSuchFieldException) {
                type = type.superclass
            }
        }
        throw NoSuchFieldException(name)
    }

    private fun Class<*>.method(name: String, vararg args: Class<*>) =
        getDeclaredMethod(name, *args).apply { isAccessible = true }
}

internal class DockedActivity(
    val taskId: Int,
    val packageName: String,
    val fragment: Any,
    val record: Any,
    val handle: Any,
)
