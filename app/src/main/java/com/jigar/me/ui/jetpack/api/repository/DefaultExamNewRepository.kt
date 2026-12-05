package com.jigar.me.ui.jetpack.api.repository

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.jigar.me.data.api.ExamApi
import com.jigar.me.data.api.connections.SafeApiCall
import com.jigar.me.data.local.ReportHistoryStore
import com.jigar.me.data.local.db.abacus_all_data.AbacusAllDataDB
import com.jigar.me.data.model.MainAPIResponse
import com.jigar.me.data.model.data.AllExamData
import com.jigar.me.data.model.data.FetchReportHistoryRequest
import com.jigar.me.data.model.data.FetchReportHistoryResponse
import com.jigar.me.data.model.data.Statistics
import com.jigar.me.data.model.data.SubmitAllExamDataRequest
import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.ui.jetpack.api.ResultUploadGuard
import com.jigar.me.ui.jetpack.core.miscs.emitFlow
import com.jigar.me.utils.AppConstants
import com.jigar.me.utils.WeeklySummaryManager
import com.jigar.me.utils.ApiErrors
import com.jigar.me.utils.ApiException
import com.jigar.me.utils.Resource
import kotlinx.coroutines.flow.Flow
import java.io.IOException
import javax.inject.Inject

class DefaultExamNewRepository @Inject constructor(
    private val remote: ExamApi,
    private val abacusAllDataDB: AbacusAllDataDB,
    private val prefs: AppPreferencesHelper,
    private val historyStore: ReportHistoryStore,
) : ExamNewRepository, SafeApiCall {

    // network directory
    override fun submitExamData(params: SubmitAllExamDataRequest): Flow<Unit> = emitFlow {
        // once per result: a second call with the same content (extra taps) is not sent again, see ResultUploadGuard
        val key = params.toString()
        if (!ResultUploadGuard.begin(key)) return@emitFlow
        var saved = false
        try {
            val result = submitExamDataApi(params)
            when (result) {
                is Resource.Success -> {
                    val response = result.value
                    if (response.status == AppConstants.APIStatus.SUCCESS){
                        saved = true
                        return@emitFlow submitExamDataSuccess(response,params)
                    } else {
                        throw ApiException(ApiErrors.text(response))
                    }
                }

                is Resource.Failure -> throw when {
                    result.isNetworkError -> IOException(result.errorBody)
                    else -> ApiException(result.errorBody ?: ApiErrors.text(null, null, null))
                }

                else -> throw ApiException(ApiErrors.text(null, null, null))
            }
        } finally {
            // also when this upload was cancelled (screen closed): else the result stays "on its way" and a resend waits for ever
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { ResultUploadGuard.finish(key, saved) }
        }
    }

    private suspend fun submitExamDataApi(request: SubmitAllExamDataRequest) = safeApiCall {
        // Count the problems the child just worked through, for the weekly parent
        // summary — same hook point as iOS (DataProgressManager.submitAnswerSheetCommon).
        WeeklySummaryManager.record(prefs, request.no_of_questions ?: request.questions?.size ?: 0)
        remote.submitAllExam(request)
    }

    private suspend fun submitExamDataSuccess(response: MainAPIResponse, request: SubmitAllExamDataRequest) {
        if (response.status == AppConstants.APIStatus.SUCCESS){
            // the History screen fetches the new result on its next visit
            historyStore.markDirty()
            if (request.type == AppConstants.apiParams.answerFormalExam){
                request.set_id?.let{
                    abacusAllDataDB.removeUserAnswer(it)
                }
            }
        }
    }

    override fun getStatistics(): Flow<Statistics> = emitFlow {
        val result = getStatisticsApi()
        when (result) {
            is Resource.Success -> {
                val response = result.value
                if (response.status == AppConstants.APIStatus.SUCCESS){
                    val statistics =  Gson().fromJson(response.data, Statistics::class.java)
                    return@emitFlow statistics
                } else {
                    throw ApiException(ApiErrors.text(response))
                }
            }

            is Resource.Failure -> throw when {
                result.isNetworkError -> IOException(result.errorBody)
                else -> ApiException(result.errorBody ?: ApiErrors.text(null, null, null))
            }

            else -> throw ApiException(ApiErrors.text(null, null, null))
        }
    }

    private suspend fun getStatisticsApi() = safeApiCall {
        remote.getStatistics()
    }


    // The History screen's list: read from the copy kept on the phone (ReportHistoryStore fetches only new results, when
    // due), then filtered by type and day and cut into pages here, the same way the server did (no day range = the last 30
    // days, days compared by the result's UTC date).
    override fun getReportHistory(params : FetchReportHistoryRequest): Flow<FetchReportHistoryResponse> = emitFlow {
        val all = historyStore.results(studentId()) { since, sinceDate -> fetchSince(since, sinceDate) }
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        val fromDate = params.from_date ?: java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            .format(java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -30) }.time)
        val toDate = params.to_date ?: today
        val matching = all.filter { item ->
            val day = item.created_at?.take(10).orEmpty()
            (params.type == null || item.type.equals(params.type, ignoreCase = true)) && day >= fromDate && day <= toDate
        }
        val page = matching.drop(params.from).take(params.rows)
        page.forEach { item ->
            if (item.type == AppConstants.apiParams.answerFormalExam) {
                item.set_id?.let { item.level = abacusAllDataDB.getParentLevelOfSet(it) }
            }
        }
        return@emitFlow FetchReportHistoryResponse(matching.size, page)
    }

    private suspend fun fetchSince(since: String?, sinceDate: String?): ReportHistoryStore.Page {
        val result = safeApiCall { remote.getExamSince(since, sinceDate) }
        when (result) {
            is Resource.Success -> {
                val response = result.value
                if (response.status != AppConstants.APIStatus.SUCCESS) throw ApiException(ApiErrors.text(response))
                val data = response.data
                val items: List<AllExamData> = if (data?.has("data") == true) {
                    Gson().fromJson(data.getAsJsonArray("data"), object : TypeToken<ArrayList<AllExamData>>() {}.type)
                } else emptyList()
                // a Level 3 / Level 4 round is shown at the time it was played (it reaches the server later)
                items.forEach { item -> item.played_at?.takeIf { it.isNotEmpty() }?.let { item.created_at = it } }
                return ReportHistoryStore.Page(
                    items = items,
                    nextSince = data?.get("next_since")?.takeIf { !it.isJsonNull }?.asString.orEmpty(),
                    hasMore = data?.get("has_more")?.takeIf { !it.isJsonNull }?.asBoolean == true,
                )
            }
            is Resource.Failure -> throw when {
                result.isNetworkError -> IOException(result.errorBody)
                else -> ApiException(result.errorBody ?: ApiErrors.text(null, null, null))
            }
            else -> throw ApiException(ApiErrors.text(null, null, null))
        }
    }

    private fun studentId(): String = try {
        Gson().fromJson(prefs.getLoginData(), com.jigar.me.data.model.data.LoginData::class.java)?.id.orEmpty()
    } catch (e: Exception) {
        ""
    }

}
