package com.jigar.me

import com.jigar.me.data.local.StaleMark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** "The History list must fetch again" survives the app being closed (same checks as the iPhone's ProgressCheck). */
class StaleMarkTest {
    @get:Rule val dir = TemporaryFolder()
    private fun mark(file: File = File(dir.root, "report_history.stale")) = StaleMark(file)

    @Test fun `no mark at first`() = assertNull(mark().read())

    // the bug: the mark was in memory only, so closing the app right after a round lost it (the list waited 30 minutes)
    @Test fun `a mark survives the app being closed`() {
        mark().set()
        assertNotNull(mark().read())
    }

    @Test fun `a finished fetch removes the mark it saw`() {
        val m = mark()
        m.set()
        m.settle(m.read())
        assertNull(m.read())
    }

    @Test fun `a result sent while the fetch ran keeps its mark`() {
        val m = mark()
        m.set()
        val seen = m.read()
        m.set()
        m.settle(seen)
        assertNotNull(m.read())
    }

    @Test fun `log out clears the mark`() {
        val m = mark()
        m.set()
        m.clear()
        assertNull(m.read())
    }

    @Test fun `a fetch with no mark changes nothing`() {
        val m = mark()
        m.settle(null)
        assertNull(m.read())
        m.set()
        val now = m.read()
        m.settle(null)
        assertEquals(now, m.read())
    }
}
