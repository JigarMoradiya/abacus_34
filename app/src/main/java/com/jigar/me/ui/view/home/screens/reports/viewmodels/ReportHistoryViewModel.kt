package com.jigar.me.ui.view.home.screens.reports.viewmodels

import android.content.Context
import androidx.lifecycle.viewModelScope
import com.jigar.me.ui.view.base.abacus_base.AbacusTheme
import com.jigar.me.R
import com.jigar.me.data.model.data.AllExamData
import com.jigar.me.data.model.data.FetchReportHistoryRequest
import com.jigar.me.data.model.data.toSubmitRequest
import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.ui.jetpack.api.GetReportHistoryUseCase
import com.jigar.me.ui.jetpack.core.StatefulViewModel
import com.jigar.me.utils.AppConstants
import com.jigar.me.utils.DateTimeUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import com.google.gson.Gson
import com.jigar.me.data.model.data.LoginData
import com.jigar.me.utils.progress.ProgressSyncManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class ReportHistoryViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: AppPreferencesHelper,
    private val getReportHistory: GetReportHistoryUseCase,
) : StatefulViewModel<ReportHistoryUiState>() {

    override val TAG = "ReportHistoryViewModel"

    val list = arrayListOf<ReportFilterItem>().apply {
        add(ReportFilterItem(label = context.getString(R.string.select_report_type), apiValue = null))
        add(ReportFilterItem(label = context.getString(R.string.all_report), apiValue = null))
        add(ReportFilterItem(label = context.getString(R.string.exam), apiValue = AppConstants.EXAM.type_Exam))
        add(ReportFilterItem(label = context.getString(R.string.exercise), apiValue = AppConstants.EXAM.type_Exercise))
        add(ReportFilterItem(label = context.getString(R.string.custom_challenge_mode), apiValue = AppConstants.EXAM.type_CCM))
        add(ReportFilterItem(label = context.getString(R.string.practice_set), apiValue = AppConstants.apiParams.answerFormalExam))
        // Level 3 / Level 4 rounds (saved from 2026-12)
        add(ReportFilterItem(label = context.getString(R.string.level_name_speed_anzan), apiValue = "level3"))
        add(ReportFilterItem(label = context.getString(R.string.level_name_times_tables), apiValue = "level4"))
    }

    // get selected theme
    val dateFilterList = buildDateFilterList(context)
    override fun getInitialState() = ReportHistoryUiState(selectedTheme = AbacusTheme.active(prefs),filterList = list, selectedFilter = list[1], dateFilterList = dateFilterList, selectedDateFilter = dateFilterList.first())

    // the list load under way: a filter change cancels it first, so two loads never add the same items (the list's keys
    // must be unique, 2026-12-07)
    private var loadJob: Job? = null

    init {
        callApi()
    }

    fun onFilterClick() {
        updateState_ { copy(isDropdownExpanded = true) }
    }

    fun onFilterDismiss() {
        updateState_ { copy(isDropdownExpanded = false) }
    }

    // report type filter change
    fun onFilterSelected(item: ReportFilterItem) {
        // same logic as XML
        if (item.label != context.getString(R.string.select_report_type)) {
            loadJob?.cancel()
            updateState_ {
                copy(selectedFilter = item, isDropdownExpanded = false, from = 0, list = emptyList(), isPagingLoader = false)
            }
            callApi()
        }
    }

    fun onDateFilterClick() {
        updateState_ { copy(isDateDropdownExpanded = true) }
    }

    fun onDateFilterDismiss() {
        updateState_ { copy(isDateDropdownExpanded = false) }
    }

    fun onDateFilterSelected(item: ReportDateFilterItem) {
        val (fromDate, toDate) = DateTimeUtils.getDateRange(item.type)

        loadJob?.cancel()
        updateState_ {
            copy(selectedDateFilter = item, from_date = fromDate, to_date = toDate,
                from = 0, isDateDropdownExpanded = false, list = emptyList(), isPagingLoader = false)
        }

        callApi()
    }

    fun loadNextPage() {
        if (state().isPagingLoader) return
        if (state().list.size >= state().totalRecord) return

        updateState_ {
            copy(isPagingLoader = true, from = list.size)
        }

        callApi()
    }


    // Level 3 / Level 4 rounds still on the phone go first (at most 4 s, like the parent report), so a round just finished is
    // in the list; only when some are waiting, so opening Results adds no call otherwise, and once per visit (offline, a
    // filter change does not wait again). The send marks the History copy stale when the server saved them. Same as the
    // iPhone (2026-12-07).
    private var waitingRoundsTried = false

    private suspend fun sendWaitingRoundsFirst() {
        if (waitingRoundsTried) return
        val student = studentId().ifEmpty { return }
        if (!withContext(Dispatchers.IO) { ProgressSyncManager.hasWaitingRounds(student) }) return
        waitingRoundsTried = true
        updateState_ { copy(isLoading = true) }
        ProgressSyncManager.sendWaiting()
    }

    private fun studentId(): String = try {
        Gson().fromJson(prefs.getLoginData(), LoginData::class.java)?.id.orEmpty()
    } catch (e: Exception) {
        ""
    }

    private fun callApi() = viewModelScope.launch {
        val self = coroutineContext.job
        if (state().from == 0) sendWaitingRoundsFirst()
        val from = state().from
        val type = state().selectedFilter?.apiValue
        val fromDate = state().from_date
        val toDate = state().to_date
        getReportHistory(
            params = FetchReportHistoryRequest(type,fromDate,toDate,from),
            onStart = {
                if (from == 0){
                    updateState_ {
                        copy(isLoading = true)
                    }
                }
            },
            onEachEmit = { data ->
                // a load cancelled by a filter change adds nothing (this runs on the IO thread: checked inside the update)
                if (from == 0){
                    updateState_ {
                        if (!self.isActive) this else copy(isLoading = false)
                    }
                }
                updateState_ {
                    if (!self.isActive) this else copy(
                        totalRecord = data.totalRecord,
                        list = list + data.list,
                        isPagingLoader = false
                    )
                }
            },
            onError = onError@{
                // a load cancelled by a filter change: not an error
                if (!self.isActive) return@onError
                if (from == 0){
                    updateState_ {
                        copy(isLoading = false)
                    }
                }
                onFailure(it)
            }
        ).catch {}.collect()
    }.also { loadJob = it }

    fun showExerciseExamDialog(it: AllExamData) {
        updateState_ {
            copy(exerciseExamRequest = it.toSubmitRequest(),isShowExerciseExamPopup = true)
        }
    }

    fun closeExercise() {
        updateState_ {
            copy(exerciseExamRequest = null,isShowExerciseExamPopup = false)
        }
    }

    override fun onFailure(throwable: Throwable) {
        updateState_ {
            copy(error = localizeCommonFailure(throwable))
        }
    }


}