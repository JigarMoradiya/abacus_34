package com.jigar.me.ui.view.home.screens.reports.report

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jigar.me.BuildConfig
import com.jigar.me.data.repositories.StudentApiRepository
import com.jigar.me.utils.AppConstants
import com.jigar.me.utils.Resource
import com.jigar.me.utils.progress.ProgressSyncManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.TimeZone
import javax.inject.Inject

sealed interface ParentReportState {
    data object Idle : ParentReportState
    data object Loading : ParentReportState
    data class Loaded(val report: ParentReport) : ParentReportState
    data object Failed : ParentReportState
}

/**
 * Debug builds only, set by HomeActivity: `--ez ab_report_sample true` shows the sample report (the live server has no
 * report address until the release); `--ez ab_report_free true` also shows it the way a free parent sees it.
 */
object ParentReportDebug {
    @Volatile var sample = false
    @Volatile var forceFree = false
}

/**
 * Loads the parent's report for History > Report (GET application/v2/student/report). Same rules as the iPhone's
 * ParentReportModel:
 * - the first load first sends what is waiting in the progress queue (at most 4 s), so the report shows what the child just did
 * - one call per date choice; answers are kept while the screen is open (switching tabs makes no call)
 * - only the answer for the newest dates is shown (ReportRequestGate; a new choice also cancels the older call)
 * - an expired login (401) is handled for the whole app by RemoteDataSource; here it is only the error line
 */
@HiltViewModel
class ParentReportViewModel @Inject constructor(
    private val repo: StudentApiRepository,
) : ViewModel() {

    private val _state = MutableStateFlow<ParentReportState>(ParentReportState.Idle)
    val state: StateFlow<ParentReportState> = _state.asStateFlow()

    private val gate = ReportRequestGate()
    private val answers = HashMap<String, ParentReport>()
    private var lastDays: Pair<String, String>? = null
    private var call: Job? = null
    // the one send of what is waiting, shared by every load (a fast date change still waits for it, never sends twice)
    private var waiting: Job? = null

    /** The report for the parent's days [fromDay]..[toDay] ("2026-11-05" .. "2026-12-05"). */
    fun load(fromDay: String, toDay: String) {
        lastDays = fromDay to toDay
        val ask = gate.next()
        call?.cancel()
        if (BuildConfig.DEBUG && ParentReportDebug.sample) {
            _state.value = ParentReportState.Loaded(ReportMath.sample(toDay))
            return
        }
        val key = "$fromDay|$toDay"
        answers[key]?.let {
            _state.value = ParentReportState.Loaded(it)
            return
        }
        _state.value = ParentReportState.Loading
        val send = waiting ?: viewModelScope.launch { ProgressSyncManager.sendWaiting() }.also { waiting = it }
        call = viewModelScope.launch {
            send.join()
            val zone = TimeZone.getDefault()
            val (start, end) = ReportMath.instants(fromDay, toDay, zone)
            // at most 20 s (ReportMath.CALL_TIMEOUT_MS); a call that takes longer is cancelled and shows "Try again"
            val result = ReportMath.withinCallLimit { repo.getReport(start, end, zone.id) }
            if (!gate.isLatest(ask)) return@launch
            val answer = (result as? Resource.Success)?.value?.takeIf { it.status == AppConstants.APIStatus.SUCCESS }
            if (answer != null) {
                val report = ParentReportParser.parse(answer.data)
                answers[key] = report
                _state.value = ParentReportState.Loaded(report)
            } else {
                _state.value = ParentReportState.Failed
            }
        }
    }

    fun retry() {
        lastDays?.let { (from, to) -> load(from, to) }
    }
}
