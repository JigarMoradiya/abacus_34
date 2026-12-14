package com.jigar.me

import com.jigar.me.ui.view.home.screens.home.HomeMenuOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Home tiles follow the Firebase "display_menu" list (owner 2026-12-08). Same cases as iOS Scripts/HomeMenuCheck. */
class HomeMenuOrderTest {
    private val drawn = setOf("abacus_free_mode", "practice_abacus", "abacus_exercise", "math_game", "exam", "ccm", "worksheets",
        "purchase_store", "video_tutorial")
    private val isDrawn: (String) -> Boolean = { it in drawn }
    /** What the server sends today, in its own order (Game Zone before Exam). */
    private val server = listOf("setting", "my_account", "abacus_free_mode", "practice_abacus", "abacus_exercise", "math_game", "exam",
        "ccm", "purchase_store", "video_tutorial")
    private val firebase = listOf("abacus_free_mode", "practice_abacus", "abacus_exercise", "exam", "ccm", "worksheets", "math_game",
        "purchase_store", "video_tutorial")

    @Test fun followsTheFirebaseOrderNotTheServerOrder() = assertEquals(firebase, HomeMenuOrder.names(firebase, server, isDrawn))

    @Test fun aReorderedFirebaseListReordersHome() =
        assertEquals(listOf("exam", "abacus_free_mode"), HomeMenuOrder.names(listOf("exam", "abacus_free_mode"), server, isDrawn))

    @Test fun noServerRowsEveryDrawnTileButNotPractice() =
        assertEquals(firebase - "practice_abacus", HomeMenuOrder.names(firebase, emptyList(), isDrawn))

    @Test fun aNameLeftOutOfFirebaseIsHidden() =
        assertFalse(HomeMenuOrder.names(firebase - "worksheets", server, isDrawn).contains("worksheets"))

    @Test fun anUnknownNameWithNoServerRowIsSkipped() =
        assertEquals(listOf("exam"), HomeMenuOrder.names(listOf("exam", "new_thing"), server, isDrawn))

    @Test fun aServerRowWithNoAppDrawingStillShows() =
        assertEquals(listOf("setting", "exam"), HomeMenuOrder.names(listOf("setting", "exam"), server, isDrawn))

    @Test fun aNameTwiceInFirebaseShowsOnce() =
        assertEquals(listOf("exam", "ccm"), HomeMenuOrder.names(listOf("exam", "exam", "ccm"), server, isDrawn))

    @Test fun emptyListShowsNothing() = assertEquals(emptyList<String>(), HomeMenuOrder.names(emptyList(), server, isDrawn))

    // Fixed badges (owner 2026-12-08): set in the app, not from Firebase or the server: Worksheets "New", Free Mode "Beginner".
    // Other tiles keep the server's tag ("-" or empty = none). `word` gives the text for a string id in the app language.
    private val word: (Int) -> String = { "<$it>" }
    @Test fun badgeWorksheetsShowsNew() = assertEquals("<${com.jigar.me.R.string.home_tag_new}>", HomeMenuOrder.tag("worksheets", "", word))
    @Test fun badgeFreeModeShowsBeginner() = assertEquals("<${com.jigar.me.R.string.beginner}>", HomeMenuOrder.tag("abacus_free_mode", "", word))
    @Test fun badgeGameZoneHasNone() = assertEquals(null, HomeMenuOrder.tag("math_game", "", word))
    @Test fun badgeStoreShowsPremium() = assertEquals("<${com.jigar.me.R.string.home_tag_premium}>", HomeMenuOrder.tag("purchase_store", "", word))
    @Test fun badgeServerCannotHideAFixedBadge() = assertEquals("<${com.jigar.me.R.string.home_tag_new}>", HomeMenuOrder.tag("worksheets", "-", word))
    @Test fun badgeFixedWinsOverServerTag() = assertEquals("<${com.jigar.me.R.string.beginner}>", HomeMenuOrder.tag("abacus_free_mode", "Hot", word))
    @Test fun badgeServerTagStillShowsOnItsTile() = assertEquals("Hot", HomeMenuOrder.tag("exam", "Hot", word))
    @Test fun badgeDashFromServerIsNone() = assertEquals(null, HomeMenuOrder.tag("exam", "-", word))
    @Test fun badgeNoTagIsNone() = assertEquals(null, HomeMenuOrder.tag("exam", "", word))

    // The Firebase "display_menu" text (owner edits it by hand): a mistake must never leave Home empty; same result as iOS
    private val fallback = listOf("abacus_free_mode", "exam")
    @Test fun shownReadsTheFirebaseList() = assertEquals(listOf("exam", "ccm"), HomeMenuOrder.shown("[\"exam\",\"ccm\"]", fallback))
    @Test fun shownDropsTheEmptyEntryOfATrailingComma() =
        assertEquals(listOf("exam", "ccm"), HomeMenuOrder.shown("[\"exam\",\"ccm\",]", fallback))
    @Test fun shownDropsNullAndBlankEntries() = assertEquals(listOf("exam"), HomeMenuOrder.shown("[\"exam\",null,\"\",\" \"]", fallback))
    @Test fun shownBrokenTextUsesTheAppList() = assertEquals(fallback, HomeMenuOrder.shown("[\"exam\", oops", fallback))
    @Test fun shownNotAListUsesTheAppList() = assertEquals(fallback, HomeMenuOrder.shown("{\"a\":1}", fallback))
    @Test fun shownEmptyUsesTheAppList() = assertEquals(fallback, HomeMenuOrder.shown("", fallback))
    @Test fun shownEmptyListUsesTheAppList() = assertEquals(fallback, HomeMenuOrder.shown("[]", fallback))

    // "What's free and Premium" lists a new feature only while its Home tile is in the saved Firebase list (owner 2026-12-14)
    @Test fun listedWhenInTheFirebaseList() = assertEquals(true, HomeMenuOrder.isListed("grade_test", "[\"exam\",\"grade_test\"]"))
    @Test fun notListedWhenLeftOutOfTheFirebaseList() = assertEquals(false, HomeMenuOrder.isListed("grade_test", "[\"exam\",\"worksheets\"]"))
    @Test fun nothingSavedUsesTheAppList() {
        assertEquals(true, HomeMenuOrder.isListed("worksheets", ""))
        assertEquals(false, HomeMenuOrder.isListed("grade_test", ""))   // Grade Test is not in the app's own list (Firebase switches it on)
    }
}
