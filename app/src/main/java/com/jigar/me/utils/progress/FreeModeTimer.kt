package com.jigar.me.utils.progress

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.ui.view.home.common_ui.LocalPreferencesHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Time on the Free Mode screen, per day, for the admin's student report. It counts while the screen is on top and the app
 * is in the front ([TrackFreeModeTime]: the screen's ON_START / ON_STOP), so another screen on top, the home button or a
 * call stop it and save the stretch. Days are kept as `{ "yyyy-MM-dd": seconds }` under [KEY], the last [KEEP_DAYS] only
 * (rules in MinuteLog). Same as the iPhone's FreeModeTimer. Nothing is shown in the app.
 */
object FreeModeTimer {
    private const val KEY = "free_mode_seconds"
    private const val KEEP_DAYS = 30

    @Volatile private var startedAt = 0L

    // a stretch already running keeps going (it is never restarted without being saved)
    fun start() {
        if (startedAt == 0L) startedAt = System.currentTimeMillis()
    }

    fun stop(prefs: AppPreferencesHelper) {
        val from = startedAt
        startedAt = 0L
        if (from <= 0L) return
        val seconds = (System.currentTimeMillis() - from) / 1000L
        val days = MinuteLog.adding(seconds, day(0), day(KEEP_DAYS - 1), MinuteLog.decode(prefs.getCustomParam(KEY, "")))
        prefs.setCustomParam(KEY, MinuteLog.encode(days))
    }

    /** Minutes per day for the last [count] days. */
    fun minutes(prefs: AppPreferencesHelper, count: Int = 14): Map<String, Int> =
        MinuteLog.minutes(MinuteLog.decode(prefs.getCustomParam(KEY, "")), day(count - 1))

    private fun day(offset: Int): String {
        val c = Calendar.getInstance()
        c.add(Calendar.DAY_OF_YEAR, -offset)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.time)
    }
}

/** Put once in the Free Mode screen: counts its time while it is shown; leaving it asks for a (throttled) progress check. */
@Composable
fun TrackFreeModeTime() {
    val prefs = LocalPreferencesHelper.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> FreeModeTimer.start()
                Lifecycle.Event.ON_STOP -> FreeModeTimer.stop(prefs)
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            FreeModeTimer.stop(prefs)
            ProgressSyncManager.ask()
        }
    }
}
