package com.jigar.me

import com.jigar.me.ui.view.home.screens.grade_test.GTProgress
import com.jigar.me.utils.progress.LevelRound
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A pass made offline waits in the round queue. "Log out anyway" (or an expired login) clears the passes on the phone but
 * keeps the queue; at the next login the restore runs before the queue is sent, so the server does not know the pass yet
 * (review 2026-12-14). The restore therefore also takes this child's queued passes.
 */
class GTQueuedPassesTest {
    private fun round(student: String, type: String, label: String, level: String?, right: Int = 9, total: Int = 10) =
        LevelRound("ID-$student-$type-$label-$level", student, type, label, level, null, total, right, 120, "2026-12-14T08:30:00.000Z")

    @Test fun aQueuedPassOfThisChildCounts() {
        val passes = GTProgress.queuedPasses(listOf(round("s1", "grade", "pass", "3")), "s1")
        assertEquals(1, passes.size)
        assertEquals(3, passes[0].grade)
        assertEquals(9, passes[0].right)
        assertEquals(10, passes[0].total)
        assertEquals(GTProgress.serverTime("2026-12-14T08:30:00.000Z"), passes[0].playedAt)
    }

    @Test fun failsOtherChildrenAndOtherRoundsDoNotCount() {
        val list = listOf(
            round("s1", "grade", "fail", "4"),
            round("s2", "grade", "pass", "5"),
            round("s1", "level3", "pass", "2"),
            round("s1", "grade", "pass", "11"),
            round("s1", "grade", "pass", null),
        )
        assertTrue(GTProgress.queuedPasses(list, "s1").isEmpty())
    }

    @Test fun afterTheMergeTheOfflinePassIsBack() {
        val restored = GTProgress.mergeRestored(GTProgress(), GTProgress.queuedPasses(listOf(round("s1", "grade", "pass", "3")), "s1"))
        assertEquals(3, restored.highestPassed)
        assertTrue(restored.records.containsKey(3))
    }
}
