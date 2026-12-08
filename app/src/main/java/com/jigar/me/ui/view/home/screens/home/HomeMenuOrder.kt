package com.jigar.me.ui.view.home.screens.home

/**
 * The Home tiles (owner 2026-12-08): they follow the Firebase "display_menu" list, in its order, and do not need the server.
 * A server row for a name is still used when there is one (it may carry a badge, and the server picture for a tile the app
 * has no drawing for). Practice Abacus shows only with its server row: its lessons come from the server (and it opens by the
 * row's id). Same rule on iOS (HomeMenuOrder.swift); checked by HomeMenuOrderTest.
 */
object HomeMenuOrder {
    val NEEDS_SERVER = listOf(com.jigar.me.utils.AppConstants.HomeClicks.Menu_Practice_Abacus)

    /**
     * The names to show, in the order of [shown] (the Firebase list): each once, when the server sent a row for it or the app
     * draws it itself ([drawn]); otherwise skipped.
     */
    fun names(shown: List<String>, server: List<String>, drawn: (String) -> Boolean): List<String> {
        val out = mutableListOf<String>()
        for (name in shown) {
            if (name in out) continue
            if (name in server || (drawn(name) && name !in NEEDS_SERVER)) out.add(name)
        }
        return out
    }

    /** Fixed badges (owner 2026-12-08), set here in the app, not from Firebase or the server: tile name -> text. */
    val FIXED_TAGS = mapOf(
        com.jigar.me.utils.AppConstants.HomeClicks.Menu_Worksheets to com.jigar.me.R.string.home_tag_new,
        com.jigar.me.utils.AppConstants.HomeClicks.Menu_Abacus_Free_Mode to com.jigar.me.R.string.beginner,
        com.jigar.me.utils.AppConstants.HomeClicks.Menu_Math_Game to com.jigar.me.R.string.home_tag_fun,
        com.jigar.me.utils.AppConstants.HomeClicks.Menu_Purchase_Store to com.jigar.me.R.string.home_tag_premium,
    )

    /**
     * The badge on a tile: its fixed badge ([word] gives the text for a string id in the app language), else the server's tag;
     * "-" or empty = none.
     */
    fun tag(name: String, server: String, word: (Int) -> String): String? {
        FIXED_TAGS[name]?.let { return word(it) }
        return if (server.isEmpty() || server.startsWith("-")) null else server
    }
}
