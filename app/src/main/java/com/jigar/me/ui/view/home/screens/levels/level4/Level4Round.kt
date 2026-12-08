package com.jigar.me.ui.view.home.screens.levels.level4

import com.jigar.me.utils.progress.ProgressSyncManager
import com.jigar.me.utils.progress.RoundQuestion

/**
 * Level 4 (Times Tables) rounds for the admin's student report (same as the iPhone's Level4Round): one round per finished
 * Learn & Drill, Fill the Blanks or Flashcard Quiz, handed to ProgressSyncManager at the result screen. English texts: for
 * the admin only, never shown in the app.
 */
object Level4Round {
    /** "Table 7" for one table, "Mix 2,3,4" for several. */
    fun level(tables: List<Int>): String =
        if (tables.size == 1) "Table ${tables[0]}" else "Mix " + tables.sorted().joinToString(",")

    /** [label]: "drill", "fill_blank" or "flashcard". */
    fun save(label: String, tables: List<Int>, questions: List<RoundQuestion>?, total: Int? = null, right: Int, seconds: Int) {
        ProgressSyncManager.addRound(
            type = "level4", label = label, level = level(tables), questions = questions, total = total, right = right, seconds = seconds,
        )
    }
}
