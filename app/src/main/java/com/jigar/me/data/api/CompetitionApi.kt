package com.jigar.me.data.api

import com.jigar.me.data.model.MainAPIResponse
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/**
 * The Vedaavi Abacus Championship (2026-12-28; backend routes /application/v2/competition…). Base: BuildConfig.NEW_MODULE.
 * Guests read the events from `competition/public`.
 */
interface CompetitionApi {
    @GET("competition")
    suspend fun events(): MainAPIResponse

    @GET("competition/public")
    suspend fun publicEvents(): MainAPIResponse

    /** Test logins only (owner 2026-12-31): a whole paper to play as a preview, never saved. */
    @GET("competition/{id}/preview/{paper}")
    suspend fun preview(@Path("id") id: String, @Path("paper") paper: String): MainAPIResponse

    /** After the entry-fee store purchase (owner 2027-01-01): the server finds it in RevenueCat and keeps it for this event. */
    @POST("competition/{id}/payment")
    suspend fun payment(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any> = emptyMap()): MainAPIResponse

    @POST("competition/{id}/register")
    suspend fun register(@Path("id") id: String, @Body body: Map<String, @JvmSuppressWildcards Any>): MainAPIResponse

    @POST("competition/{id}/part/{part}/start")
    suspend fun startPart(@Path("id") id: String, @Path("part") part: Int, @Body body: Map<String, @JvmSuppressWildcards Any> = emptyMap()): MainAPIResponse

    @POST("competition/{id}/part/{part}/submit")
    suspend fun submitPart(@Path("id") id: String, @Path("part") part: Int, @Body body: Map<String, @JvmSuppressWildcards Any?>): MainAPIResponse

    @GET("competition/{id}/result")
    suspend fun result(@Path("id") id: String): MainAPIResponse

    /** The child's past championships with a result (My championships). */
    @GET("competition/mine")
    suspend fun mine(): MainAPIResponse
}
