package com.jigar.me.ui.view.home.screens.competition

import android.content.Context
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.jigar.me.R
import com.jigar.me.data.api.CompetitionApi
import com.jigar.me.data.model.MainAPIResponse
import com.jigar.me.data.pref.PreferencesHelper
import com.jigar.me.utils.ApiErrors
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import retrofit2.HttpException

/*
 * The championship calls and the events for Home (loaded when Home opens, at most once a minute). Every call returns the
 * server's data or a [CPCall.Err] whose code is the server's short code (login_needed, not_open, paper_not_allowed,
 * already_joined, part_done, contest_over, …) or "network". The answers of a part not sent yet are kept in the preferences
 * until the server has them (a closed app or no network loses nothing). Same as iOS CompetitionAPI / CompetitionStore.
 */

@EntryPoint
@InstallIn(SingletonComponent::class)
interface CompetitionEntryPoint {
    fun competitionApi(): CompetitionApi
}

sealed class CPCall<out T> {
    data class Ok<T>(val value: T) : CPCall<T>()
    data class Err(val code: String) : CPCall<Nothing>()
}

/** The words for an error code. */
fun cpErrorText(code: String): Int = when (code) {
    "login_needed" -> R.string.competition_err_login
    "not_open", "contest_over" -> R.string.competition_err_closed
    "already_joined" -> R.string.competition_err_joined
    "paper_not_allowed" -> R.string.competition_err_paper
    "bad_name" -> R.string.competition_err_name
    "event_not_found" -> R.string.competition_err_gone
    "network" -> R.string.competition_err_network
    // a paid championship (owner 2027-01-01)
    "payment_needed" -> R.string.competition_err_payment
    "payment_not_found", "payment_check_failed" -> R.string.competition_fee_pending
    else -> R.string.competition_err_other
}

object CompetitionStore {
    private val gson = Gson()
    private val _events = MutableStateFlow<List<CPEvent>>(emptyList())
    val events: StateFlow<List<CPEvent>> = _events
    private var loadedAt = 0L
    @Volatile private var loading = false

    /** A test login: "Preview paper" on the event page (owner 2026-12-31). */
    private val _canPreview = MutableStateFlow(false)
    val canPreview: StateFlow<Boolean> = _canPreview

    /** Debug previews: a made-up guest. */
    @Volatile var previewGuest = false

    fun api(context: Context): CompetitionApi =
        EntryPointAccessors.fromApplication(context.applicationContext, CompetitionEntryPoint::class.java).competitionApi()

    fun isLoggedIn(prefs: PreferencesHelper): Boolean =
        !previewGuest && prefs.isUserLoggedIn() && !prefs.getAccessToken().isNullOrEmpty()

    /** The event Home shows: running first, then open for joining, then soon, then results. Same stage: the soonest coming
     *  one, but the NEWEST one with results (Trial 4 test 2026-12-30: two with results showed the older one). */
    fun homeEvent(list: List<CPEvent>): CPEvent? {
        val order = listOf("contest", "register", "soon", "results", "closed")
        fun rank(e: CPEvent) = order.indexOf(e.stage).let { i -> if (i < 0) 9 else i }
        fun past(e: CPEvent) = e.stage == "results" || e.stage == "closed"
        return list.filter { it.stage != null }.sortedWith(
            compareBy<CPEvent> { rank(it) }.thenBy { CompetitionRules.isoMs(it.contestStartsAt).let { t -> if (past(it)) -t else t } },
        ).firstOrNull()
    }

    suspend fun refresh(context: Context, prefs: PreferencesHelper, force: Boolean = false) {
        if (loading || (!force && System.currentTimeMillis() - loadedAt < 60_000)) return
        loading = true
        try {
            // answers that are still on this phone go first (owner 2026-12-28: never lose a child's answers)
            if (isLoggedIn(prefs) && CompetitionOutbox.all(prefs).any { it.ready() }) {
                if (!CompetitionOutbox.sendReady(context, prefs)) CompetitionOutbox.scheduleBackground(context)
            }
            val api = api(context)
            val reply = call(CPEventList::class.java) { if (isLoggedIn(prefs)) api.events() else api.publicEvents() }
            if (reply is CPCall.Ok) {
                _events.value = reply.value.events
                _canPreview.value = isLoggedIn(prefs) && reply.value.canPreview
                loadedAt = System.currentTimeMillis()
            }
        } finally {
            loading = false
        }
    }

    fun replace(event: CPEvent) {
        val list = _events.value.toMutableList()
        val i = list.indexOfFirst { it.id == event.id }
        if (i >= 0) list[i] = event else list.add(event)
        _events.value = list
    }

    fun setPreview(list: List<CPEvent>) {
        _events.value = list
        loadedAt = System.currentTimeMillis()
    }

    suspend fun join(context: Context, eventId: String, name: String, age: Int, paper: String): CPCall<CPJoinResult> =
        call(CPJoinResult::class.java) { api(context).register(eventId, mapOf("child_name" to name, "age" to age, "paper" to paper)) }

    /** After the entry-fee store purchase: the server confirms it with RevenueCat (owner 2027-01-01). */
    suspend fun claimPayment(context: Context, eventId: String): CPCall<CPPaymentResult> =
        call(CPPaymentResult::class.java) { api(context).payment(eventId) }

    /** A whole paper to play as a preview (test logins only); never saved. */
    suspend fun previewPaper(context: Context, eventId: String, paper: String): CPCall<CPPaperPreview> =
        call(CPPaperPreview::class.java) { api(context).preview(eventId, paper) }

    suspend fun startPart(context: Context, eventId: String, part: Int): CPCall<CPPart> =
        call(CPPart::class.java) { api(context).startPart(eventId, part) }

    /** Answers as typed (null = not answered); always plain digits. */
    /** [abacus]: for each answer, true = given on the abacus (owner 2026-12-28), shown per question in the admin panel. */
    /** [usedMs]: the time the child took, measured on the phone: a send that arrives late (no internet) still counts if in time. */
    /** [leave]: the child left during the paper: the server counts these answers and closes the paper. */
    suspend fun submitPart(context: Context, eventId: String, part: Int, answers: List<String?>, abacus: List<Boolean>, usedMs: Int? = null, leave: Boolean = false): CPCall<CPSubmitResult> =
        call(CPSubmitResult::class.java) {
            api(context).submitPart(eventId, part, buildMap {
                put("answers", answers); put("abacus", abacus); if (usedMs != null) put("used_ms", usedMs); if (leave) put("leave", true)
            })
        }

    suspend fun result(context: Context, eventId: String): CPCall<CPResult> =
        call(CPResult::class.java) { api(context).result(eventId) }

    suspend fun mine(context: Context): CPCall<CPMineList> =
        call(CPMineList::class.java) { api(context).mine() }

    private suspend fun <T> call(type: Class<T>, block: suspend () -> MainAPIResponse): CPCall<T> = withContext(Dispatchers.IO) {
        try {
            val reply = block()
            if (reply.status == "SUCCESS" && reply.data != null) CPCall.Ok(gson.fromJson(reply.data as JsonObject, type))
            else CPCall.Err(reply.error?.message ?: "other")
        } catch (e: HttpException) {
            val body = runCatching { gson.fromJson(e.response()?.errorBody()?.string(), MainAPIResponse::class.java) }.getOrNull()
            when {
                body?.error?.error_code == ApiErrors.CODE_NETWORK -> CPCall.Err("network")
                body?.statusCode == 401 || e.code() == 401 -> CPCall.Err("login_needed")
                // the server busy or a gateway timeout: worth trying again (answers are never dropped for these)
                e.code() >= 500 || e.code() == 408 || e.code() == 429 -> CPCall.Err("network")
                else -> CPCall.Err(body?.error?.message ?: "other")
            }
        } catch (e: Exception) {
            CPCall.Err("network")
        }
    }

    // ── answers waiting to be sent ──

    private fun key(eventId: String, part: Int) = "competition_answers_${eventId}_$part"

    fun savedAnswers(prefs: PreferencesHelper, eventId: String, part: Int, count: Int): MutableList<String?> {
        val raw = prefs.getCustomParam(key(eventId, part), "").split('|')
        return MutableList(count) { i -> raw.getOrNull(i)?.takeIf { it.isNotEmpty() } }
    }

    fun saveAnswers(prefs: PreferencesHelper, eventId: String, part: Int, answers: List<String?>) {
        prefs.setCustomParam(key(eventId, part), answers.joinToString("|") { it.orEmpty() })
    }

    fun clearAnswers(prefs: PreferencesHelper, eventId: String, part: Int) {
        prefs.setCustomParam(key(eventId, part), "")
        prefs.setCustomParam(abacusKey(eventId, part), "")
    }

    // which answers were given on the abacus ("1" / "0", kept with the answers)
    private fun abacusKey(eventId: String, part: Int) = "competition_abacus_${eventId}_$part"

    fun savedAbacus(prefs: PreferencesHelper, eventId: String, part: Int, count: Int): MutableList<Boolean> {
        val raw = prefs.getCustomParam(abacusKey(eventId, part), "")
        return MutableList(count) { i -> raw.getOrNull(i) == '1' }
    }

    fun saveAbacus(prefs: PreferencesHelper, eventId: String, part: Int, flags: List<Boolean>) {
        prefs.setCustomParam(abacusKey(eventId, part), flags.joinToString("") { if (it) "1" else "0" })
    }
}
