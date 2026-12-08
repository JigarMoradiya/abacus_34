package com.jigar.me.ui.view.home.screens.levels.level3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jigar.me.R
import com.jigar.me.utils.progress.MinuteLog
import com.jigar.me.utils.progress.ProgressSyncManager
import com.jigar.me.utils.progress.RoundQuestion

/**
 * Level 3 rounds for the admin's student report (same as the iPhone's Level3RoundLog). Guided Series, Semi-Anzan, Full
 * Anzan and Flash Challenge: every answer of one visit to the mode is one round, handed to ProgressSyncManager when the
 * child leaves the mode or the app goes to the back (only if something was answered). Speed Drill sends each finished run
 * (score only). The texts are English: they are for the admin, never shown in the app.
 */
class Level3RoundLog(private val label: String, private val level: String) {
    private val questions = mutableListOf<RoundQuestion>()
    private var startedAt = System.currentTimeMillis()   // 0 = not running (the app is in the back)

    /** One answered sum: "3+4-2" (the app's "−" sent as "-") and the typed number. */
    fun answered(session: L3Session, typed: Int) {
        if (startedAt == 0L) startedAt = System.currentTimeMillis()
        questions += RoundQuestion(session.reportText(), typed.toString(), typed == session.answer, questions.size + 1)
    }

    /** The app came back to the front with this mode open: its time counts again. */
    fun resumed() {
        if (startedAt == 0L) startedAt = System.currentTimeMillis()
    }

    /** The visit ended (the mode closed, or the app went to the back): the answers so far are one round. */
    fun finish() {
        val seconds = if (startedAt > 0L) ((System.currentTimeMillis() - startedAt) / 1000L).coerceIn(0L, MinuteLog.MAX_STRETCH_SECONDS) else 0L
        startedAt = 0L
        if (questions.isEmpty()) return
        ProgressSyncManager.addRound(
            type = "level3", label = label, level = level, questions = questions.toList(),
            right = questions.count { it.is_correct }, seconds = seconds.toInt(),
        )
        questions.clear()
    }
}

/** The log of this visit to a Level 3 mode: it ends when the screen goes away or the app goes to the back. */
@Composable
fun rememberLevel3RoundLog(label: String, level: String): Level3RoundLog {
    val log = remember { Level3RoundLog(label, level) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> log.resumed()
                Lifecycle.Event.ON_STOP -> log.finish()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            log.finish()
        }
    }
    return log
}

/** The mode's name as the server keeps it. */
val L3Mode.reportLabel: String
    get() = when (this) {
        L3Mode.GUIDED -> "guided"
        L3Mode.SEMI_ANZAN -> "semi_anzan"
        L3Mode.FULL_ANZAN -> "full_anzan"
        L3Mode.SPEED_DRILL -> "speed_drill"
        L3Mode.FLASH -> "flash"
    }

/**
 * The settings as the admin's report shows them: "1 digit · 5 numbers", plus the flash speed for Anzan, "auto abacus" for
 * Guided Series, the time for Speed Drill.
 */
val L3Config.reportLevel: String
    get() {
        val parts = mutableListOf(l3DigitsText(digits))
        when (mode) {
            L3Mode.SPEED_DRILL -> parts += "$timeLimitSecs s"
            L3Mode.GUIDED -> { parts += "$terms numbers"; if (autoAbacus) parts += "auto abacus" }
            L3Mode.SEMI_ANZAN, L3Mode.FULL_ANZAN, L3Mode.FLASH -> { parts += "$terms numbers"; parts += "$flashMs ms" }
        }
        return parts.joinToString(" · ")
    }

/** "Explorer · 1 digit · 5 numbers · 1200 ms" for the admin's report (the English name, as on the iPhone). */
val L3FlashDifficulty.reportLevel: String
    get() {
        val name = when (labelRes) {
            R.string.l3_diff_starter -> "Starter"
            R.string.l3_diff_explorer -> "Explorer"
            R.string.l3_diff_expert -> "Expert"
            else -> "Master"
        }
        return listOf(name, l3DigitsText(digits), "$terms numbers", "$flashMs ms").joinToString(" · ")
    }

/** The sum as text: "3+4-2". */
fun L3Session.reportText(): String = terms.joinToString("") { (if (it.sign == "−") "-" else it.sign) + it.value }

private fun l3DigitsText(digits: Int) = if (digits == 1) "1 digit" else "$digits digits"
