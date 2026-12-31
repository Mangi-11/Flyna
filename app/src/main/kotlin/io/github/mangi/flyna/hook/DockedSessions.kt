package io.github.mangi.flyna.hook

import io.github.mangi.flyna.platform.coloros.DockedActivity
import java.util.IdentityHashMap

/** 由 ATMS 全局锁串行访问。一个贴边图标对应一次会话，不能仅凭包名或任务编号延续。 */
internal class DockedSessions {
    class Session(val id: Int, val activity: DockedActivity)

    private var nextId = 1
    private val held = IdentityHashMap<Any, Session>()

    fun snapshot() = held.values.toList()
    fun find(fragment: Any) = held[fragment]
    fun end(session: Session) = held.remove(session.activity.fragment, session)

    fun start(entry: DockedActivity): Session {
        val current = find(entry.fragment)
        if (current?.activity?.handle === entry.handle && current.activity.record === entry.record) return current
        return Session(nextId++, entry).also { held[entry.fragment] = it }
    }

    companion object {
        const val DOCK_PAUSE = "pauseInRecentsAnim"

        fun canDefer(reason: String, locked: Boolean, keepWhenLocked: Boolean): Boolean =
            when (reason) {
                DOCK_PAUSE -> !locked
                "makeInvisible", "pauseBackTasks", "make-active" -> !locked || keepWhenLocked
                "sleep" -> keepWhenLocked
                else -> false
            }
    }
}
