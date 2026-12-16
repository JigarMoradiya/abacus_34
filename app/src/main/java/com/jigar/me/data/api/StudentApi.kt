package com.jigar.me.data.api

import com.jigar.me.data.model.MainAPIResponse
import com.jigar.me.data.model.data.FcmTokenRequest
import com.jigar.me.data.model.data.InstallRequest
import com.jigar.me.data.model.data.ProgressRequest
import com.jigar.me.data.model.data.FetchAbacusDataRequest
import com.jigar.me.data.model.data.LoginRequest
import com.jigar.me.data.model.data.SignupV2Request
import com.jigar.me.data.model.data.SocialLoginRequest
import com.jigar.me.data.model.data.VerifyEmailRequest
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.*

interface StudentApi {
    @POST("student/signup")
    suspend fun signup(@Body request : SignupV2Request): MainAPIResponse
    @POST("student/verification")
    suspend fun verification(@Body request : VerifyEmailRequest): MainAPIResponse
    @POST("student/google-login-signup")
    suspend fun socialLogin(@Body request : SocialLoginRequest): MainAPIResponse
    @POST("student/login")
    suspend fun login(@Body request : LoginRequest): MainAPIResponse
    // the progress summary (learning path, streak, Game Zone, minutes per day) for the admin's student report
    @PUT("student/progress")
    suspend fun saveProgress(@Body request : ProgressRequest): MainAPIResponse
    // the logged-in student's saved progress, brought back to the phone at login: { progress: {...} | null }
    @GET("student/progress")
    suspend fun getProgress(): MainAPIResponse
    // where this install came from: a guest (no login) sends it here, a logged-in student to student/install (links the student)
    @POST("install")
    suspend fun saveInstall(@Body request : InstallRequest): MainAPIResponse
    @PUT("student/install")
    suspend fun saveStudentInstall(@Body request : InstallRequest): MainAPIResponse
    // the phone's push token, platform, app country, app language and paid status
    // tokenOverride lets logout clear the token after local prefs (and the auth header source) are wiped
    @PUT("student/device-info")
    suspend fun updateFcmToken(@Body request : FcmTokenRequest, @Header("access-token") tokenOverride: String? = null): MainAPIResponse
    // the parent's report in the app (History > Report): the logged-in student only; times with the phone's offset
    @GET("student/report")
    suspend fun getReport(@Query("start_at") startAt: String, @Query("end_at") endAt: String, @Query("tz") tz: String): MainAPIResponse
    @GET("student/app-reviews-list")
    suspend fun appReviewsList(): MainAPIResponse
    @POST("student/get-abacus-set-pages-categories-levels-data")
    suspend fun getAbacusData(@Body request : FetchAbacusDataRequest): MainAPIResponse
    @POST("student/get-abacus-set-pages-categories-levels-data-public")
    suspend fun getAbacusDataPublic(@Body request : FetchAbacusDataRequest): MainAPIResponse
    @Multipart
    @POST("app-reviews")
    suspend fun submitReview(
        @Part("plan_id") plan_id : RequestBody,
        @Part("description") description : RequestBody,
        @Part image_1: MultipartBody.Part?
    ): MainAPIResponse

}