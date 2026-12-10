package com.jigar.me.data.api

import com.jigar.me.data.model.MainAPIResponse
import com.jigar.me.data.model.data.SubmitAllExamDataRequest
import com.jigar.me.utils.AppConstants
import retrofit2.http.*

interface ExamApi {
    @POST("adhoc-question-result")
    suspend fun submitAllExam(@Body request : SubmitAllExamDataRequest): MainAPIResponse

    @GET("adhoc-question-result")
    suspend fun getAllExam(@Query("type") type : String? = null,@Query("from_date") from_date : String? = null,@Query("to_date") to_date : String? = null,
                           @Query("from") from : Int = 0,@Query("rows") rows : Int = AppConstants.PAGINATION_RECORDS): MainAPIResponse

    // results after the cursor from the last answer (or from a day, the first time), oldest first: { data, next_since, has_more }
    // with_levels=1: Level 3 / Level 4 rounds too (an older server ignores it; without it the server leaves them out)
    // with_grades=1: Grade Test rounds too (type "grade"; same: an older server ignores it)
    @GET("adhoc-question-result")
    suspend fun getExamSince(@Query("since") since: String?, @Query("since_date") sinceDate: String?, @Query("rows") rows: Int = 200,
                             @Query("with_levels") withLevels: Int = 1, @Query("with_grades") withGrades: Int = 1): MainAPIResponse

    @GET("statistics")
    suspend fun getStatistics(): MainAPIResponse
}