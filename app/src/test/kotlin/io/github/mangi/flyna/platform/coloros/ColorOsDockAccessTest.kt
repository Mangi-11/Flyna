package io.github.mangi.flyna.platform.coloros

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@Suppress("unused", "UNUSED_PARAMETER")
class ColorOsDockAccessTest {
    private val access = ColorOsDockAccess(object : ClassLoader() {
        override fun loadClass(name: String): Class<*> = when (name) {
            "com.android.server.wm.TaskFragment" -> Fragment::class.java
            "com.android.server.wm.ActivityRecord" -> Record::class.java
            "com.android.server.wm.Task" -> Task::class.java
            "com.android.server.wm.FlexibleTaskController" -> Controller::class.java
            "com.android.server.wm.FloatHandleController" -> Handles::class.java
            else -> super.loadClass(name)
        }
    })
    private val task = Task(10)
    private val record = Record(task)
    private val fragment = Fragment(record)

    @Before fun resetHandle() {
        Handles.current = Handle("app", 0)
    }

    @Test fun requiresIdentityOfTaskPackageUserAndResumedActivity() {
        assertNull(access.match(fragment, Record(task)))
        task.mTaskId = 20
        assertNull(access.match(fragment, record))
        task.mTaskId = 10
        Handles.current = null
        assertNull(access.match(fragment, record))
        Handles.current = Handle("other", 0)
        assertNull(access.match(fragment, record))
        Handles.current = Handle("app", 999)
        assertNull(access.match(fragment, record))
        Handles.current = Handle("app", 0)
        fragment.mPausingActivity = record
        assertNull(access.match(fragment, record))
        fragment.mPausingActivity = null
        record.finishing = true
        assertNull(access.match(fragment, record))
    }

    @Test fun onlyReleasesTheOriginalHiddenAndResumedActivity() {
        val entry = requireNotNull(access.match(fragment, record))
        assertTrue(access.stillDocked(entry))
        access.release(entry)
        assertNull(fragment.reason)
        record.mVisibleRequested = false
        fragment.mResumedActivity = Record(task)
        access.release(entry)
        assertNull(fragment.reason)
        fragment.mResumedActivity = record
        access.release(entry)
        assertEquals("flyna-dock-release", fragment.reason)
    }

    @Test fun replacementOfHandleEndsOldSessionEvenWhenIdIsReused() {
        val entry = requireNotNull(access.match(fragment, record))
        Handles.current = Handle("app", 0)
        assertFalse(access.stillDocked(entry))
    }

    private class Task(var mTaskId: Int)
    private open class Container { var mVisibleRequested = true }
    private class Record(val task: Task) : Container() {
        val packageName = "app"
        val mUserId = 0
        var finishing = false
    }

    private class Fragment(var mResumedActivity: Record?) {
        var mPausingActivity: Record? = null
        var reason: String? = null
        fun startPausing(leaving: Boolean, sleeping: Boolean, prev: Record, next: Record?, reason: String): Boolean {
            this.reason = reason
            return true
        }
        fun sleepIfPossible(shuttingDown: Boolean) = true
        fun setResumedActivity(record: Record?, reason: String) = Unit
    }

    private class Service {
        val mGlobalLock = Any()
        val mShuttingDown = false
    }
    private class Controller {
        val mAtms = Service()
        val mContext = Any()
    }
    private class Handle(val packageName: String, val userId: Int)
    private class Handles {
        fun getFloatHandleInfo(id: Int): Handle? = if (id == 10) current else null
        fun removeFloatHandleInner(id: Int, animate: Boolean, flag: Int) = Unit
        fun removeAllFloatHandle() = Unit
        fun updateInfoMapForAdd(info: Handle) = Unit
        companion object {
            var current: Handle? = null
            @JvmStatic fun getInstance() = Handles()
        }
    }
}
