package com.jigar.me.ui.view.home.screens.competition

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.jigar.me.R
import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.data.pref.PreferencesHelper
import com.jigar.me.ui.view.home.HomeActivity
import com.jigar.me.utils.AppConstants
import com.jigar.me.utils.Constants
import com.jigar.me.utils.fcm.NotificationRouter
import com.jigar.me.utils.inAppLanguage
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

/*
 * Owner 2026-12-28: "we don't want to lose data any time". Every part a child plays has a record here from the moment it starts
 * until the server has its answers: the answers themselves stay in the preferences (CompetitionStore.saveAnswers), this keeps
 * which parts still have to go, when their clock ends and how long the child took. A part is sent when the child finishes it
 * (3 tries), and else later: when the app opens, when the internet comes back (WorkManager), or with "Send now" on the event
 * page. After 3 failed tries a notification tells the parent. A part still running is never sent early. As iOS CompetitionOutbox.
 */

/** One part still to be sent. [endsAtDeviceMs]: the part's clock end on this phone's clock; [usedMs]: the time the child took. */
data class CPPending(
    val eventId: String,
    val part: Int,
    val count: Int,
    val endsAtDeviceMs: Long,
    val usedMs: Int? = null,
    val finished: Boolean = false,
    val childName: String = "",
    /** The child left during the paper: sent with "leave", the server closes the paper (owner 2026-12-28). */
    val leave: Boolean = false,
) {
    /** May go now: the child finished it, or its time is up (a closed app). */
    fun ready(nowMs: Long = System.currentTimeMillis()) = finished || nowMs >= endsAtDeviceMs
}

object CompetitionOutbox {
    private const val KEY = "competition_outbox"
    private const val WORK = "competition_send"
    private const val CHANNEL = "competition"
    private const val NOTIFICATION_ID = 9301
    private val gson = Gson()

    fun all(prefs: PreferencesHelper): List<CPPending> =
        runCatching { gson.fromJson<List<CPPending>>(prefs.getCustomParam(KEY, "[]"), object : TypeToken<List<CPPending>>() {}.type) }
            .getOrNull().orEmpty()

    private fun save(prefs: PreferencesHelper, list: List<CPPending>) = prefs.setCustomParam(KEY, gson.toJson(list))

    fun get(prefs: PreferencesHelper, eventId: String, part: Int) = all(prefs).firstOrNull { it.eventId == eventId && it.part == part }

    /** The first part of [eventId] that is ready to go and not sent yet (the event page's "Send now"). */
    fun readyFor(prefs: PreferencesHelper, eventId: String): CPPending? = all(prefs).filter { it.eventId == eventId && it.ready() }.minByOrNull { it.part }

    fun put(prefs: PreferencesHelper, p: CPPending) = save(prefs, all(prefs).filterNot { it.eventId == p.eventId && it.part == p.part } + p)

    fun remove(prefs: PreferencesHelper, eventId: String, part: Int) = save(prefs, all(prefs).filterNot { it.eventId == eventId && it.part == part })

    /**
     * Sends one part: up to [tries] times, waiting a little longer each time, for errors worth trying again (no internet, a
     * timeout, the server busy). The answers are dropped ONLY when the server has them (sent, or already there) or can never take
     * them (not joined, event gone, part never started); any other answer keeps them for a later try (never lose a child's work).
     */
    suspend fun send(context: Context, prefs: PreferencesHelper, p: CPPending, tries: Int = 3): CPCall<CPSubmitResult> {
        var last: CPCall<CPSubmitResult> = CPCall.Err("network")
        repeat(tries) { attempt ->
            if (attempt > 0) delay(2_000L * attempt)
            val answers = CompetitionStore.savedAnswers(prefs, p.eventId, p.part, p.count)
            val abacus = CompetitionStore.savedAbacus(prefs, p.eventId, p.part, p.count)
            last = CompetitionStore.submitPart(context, p.eventId, p.part, answers, abacus, p.usedMs, p.leave)
            when (val r = last) {
                is CPCall.Ok -> { done(context, prefs, p); return r }
                is CPCall.Err -> when {
                    r.code == "part_done" -> { done(context, prefs, p); return CPCall.Ok(CPSubmitResult(saved = true)) }
                    r.code in NEVER -> { done(context, prefs, p); return r }
                    !retryable(r.code) -> return r
                }
            }
        }
        return last
    }

    private fun done(context: Context, prefs: PreferencesHelper, p: CPPending) {
        CompetitionStore.clearAnswers(prefs, p.eventId, p.part)
        remove(prefs, p.eventId, p.part)
        if (all(prefs).none { it.ready() }) NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    fun retryable(code: String) = code == "network"

    /** The answers are still on the phone after this error (everything except "the server can never take them"). */
    fun keeps(code: String) = code !in NEVER

    /** The server can never take these answers: dropped, so the phone does not ask forever. */
    private val NEVER = setOf("not_joined", "event_not_found", "part_not_started", "part_order")

    /** Every ready part, one try each (the app opening, the background job). True = nothing ready is left. */
    suspend fun sendReady(context: Context, prefs: PreferencesHelper): Boolean {
        for (p in all(prefs).filter { it.ready() }.sortedBy { it.part }) {
            val r = send(context, prefs, p, tries = 1)
            // anything but sent / dropped: keep it and try again later (the background job backs off)
            if (r is CPCall.Err && r.code !in NEVER) return false
        }
        return all(prefs).none { it.ready() }
    }

    /** Sends the ready parts as soon as the phone is online, even with the app closed (Android retries with a growing wait). */
    fun scheduleBackground(context: Context) {
        val request = OneTimeWorkRequestBuilder<CompetitionSendWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, request)
    }

    /** "Championship answers not sent: tap to send them" — opens the championship, where the parent finds "Send now". */
    fun notifyNotSent(context: Context, childName: String) {
        val app = context.applicationContext
        val texts = app.inAppLanguage()
        val manager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, texts.getString(R.string.competition_notif_channel), NotificationManager.IMPORTANCE_HIGH))
        }
        val intent = Intent(app, HomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(NotificationRouter.EXTRA_FROM_NOTIFICATION, "1")
            putExtra("type", Constants.notificationTypeCompetition)
        }
        val tap = PendingIntent.getActivity(app, NOTIFICATION_ID, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val text = texts.getString(R.string.competition_notif_text, childName.ifBlank { "—" })
        val notification = NotificationCompat.Builder(app, CHANNEL)
            .setSmallIcon(R.drawable.logo_small)
            .setContentTitle(texts.getString(R.string.competition_notif_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(tap)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        runCatching { manager.notify(NOTIFICATION_ID, notification) }
    }
}

/** The background send: every ready part, once the phone is online; tries again later (with a growing wait) while any is left. */
@HiltWorker
class CompetitionSendWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val prefs = AppPreferencesHelper(appContext, AppConstants.PREF_NAME)
        if (CompetitionOutbox.all(prefs).none { it.ready() }) return Result.success()
        return if (CompetitionOutbox.sendReady(appContext, prefs)) Result.success()
        else if (runAttemptCount < 20) Result.retry() else Result.success()
    }
}
