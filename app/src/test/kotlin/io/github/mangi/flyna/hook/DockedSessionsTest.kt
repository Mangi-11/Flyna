package io.github.mangi.flyna.hook

import io.github.mangi.flyna.platform.coloros.DockedActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DockedSessionsTest {
    @Test fun onlyAnUnlockedDockTransitionStartsAHold() {
        assertTrue(DockedSessions.canDefer("pauseInRecentsAnim", false, false))
        assertFalse(DockedSessions.canDefer("pauseInRecentsAnim", true, true))
        for (reason in listOf("makeInvisible", "pauseBackTasks", "make-active")) {
            assertTrue(DockedSessions.canDefer(reason, false, false))
            assertFalse(DockedSessions.canDefer(reason, true, false))
            assertTrue(DockedSessions.canDefer(reason, true, true))
        }
    }

    @Test fun sleepBeforeScreenOffBroadcastStillNeedsOptIn() {
        for (locked in listOf(true, false)) {
            assertFalse(DockedSessions.canDefer("sleep", locked, false))
            assertTrue(DockedSessions.canDefer("sleep", locked, true))
        }
    }

    @Test fun finishReplacementAndUnknownReasonsAlwaysPassThrough() {
        for (reason in listOf("finish", "resumeTopActivity", "flyna-dock-release", "unknown")) {
            assertFalse(DockedSessions.canDefer(reason, false, true))
            assertFalse(DockedSessions.canDefer(reason, true, true))
        }
    }

    @Test fun aStaleStopCannotAffectANewHandleOrAnotherWindow() {
        val sessions = DockedSessions()
        val fragment = Any()
        val record = Any()
        val first = DockedActivity(10, "app", fragment, record, Any())
        val original = sessions.start(first)
        assertSame(original, sessions.start(first))
        val other = sessions.start(DockedActivity(11, "app", Any(), Any(), Any()))
        val next = sessions.start(DockedActivity(10, "app", fragment, record, Any()))
        assertNotEquals(original.id, next.id)
        assertFalse(sessions.end(original))
        assertSame(next, sessions.find(fragment))
        assertTrue(sessions.end(next))
        assertEquals(listOf(other), sessions.snapshot())
    }
}
