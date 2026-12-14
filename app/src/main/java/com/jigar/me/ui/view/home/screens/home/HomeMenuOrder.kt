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

    /**
     * The tile names from the Firebase "display_menu" text, a JSON list the owner edits by hand. Empty, null or blank entries
     * (e.g. from a trailing comma) are dropped; text that is not a list, or a list left empty, gives [fallback] (the app's own
     * list), so a typing mistake never leaves Home without tiles. iOS gets the same result from its strict reading.
     */
    fun shown(raw: String?, fallback: List<String>): List<String> {
        val names = try {
            val json = com.google.gson.JsonParser.parseString(raw ?: "")
            if (!json.isJsonArray) return fallback
            json.asJsonArray.mapNotNull { item ->
                if (item.isJsonPrimitive && item.asJsonPrimitive.isString) item.asString.trim().takeIf { it.isNotEmpty() } else null
            }
        } catch (e: Exception) {
            return fallback
        }
        return names.ifEmpty { fallback }
    }

    /** The list Home uses until Firebase has loaded once (the same list as HomeFragmentViewModel.getDisplayMenuList and iOS). */
    val FALLBACK = listOf(
        com.jigar.me.utils.AppConstants.HomeClicks.Menu_Abacus_Free_Mode,
        com.jigar.me.utils.AppConstants.HomeClicks.Menu_Practice_Abacus,
        com.jigar.me.utils.AppConstants.HomeClicks.Menu_Abacus_Exercise,
        com.jigar.me.utils.AppConstants.HomeClicks.Menu_Exam,
        com.jigar.me.utils.AppConstants.HomeClicks.Menu_CCM,
        com.jigar.me.utils.AppConstants.HomeClicks.Menu_Worksheets,
        com.jigar.me.utils.AppConstants.HomeClicks.Menu_Math_Game,
        com.jigar.me.utils.AppConstants.HomeClicks.Menu_Video_Tutorial,
        com.jigar.me.utils.AppConstants.HomeClicks.Menu_Purchase_Store,
    )

    /**
     * Is this tile name in the Home list ([raw] = the saved Firebase "display_menu" text, read like Home reads it). Used by the
     * "What's free and Premium" page, so it only lists features the child can open from Home.
     */
    fun isListed(name: String, raw: String?): Boolean = name in shown(raw, FALLBACK)

    /** Fixed badges (owner 2026-12-08), set here in the app, not from Firebase or the server: tile name -> text. */
    val FIXED_TAGS = mapOf(
        com.jigar.me.utils.AppConstants.HomeClicks.Menu_Worksheets to com.jigar.me.R.string.home_tag_new,
        com.jigar.me.utils.AppConstants.HomeClicks.Menu_Grade_Test to com.jigar.me.R.string.home_tag_new,
        com.jigar.me.utils.AppConstants.HomeClicks.Menu_Abacus_Free_Mode to com.jigar.me.R.string.beginner,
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
