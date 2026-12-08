package com.jigar.me.data.api.connections

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonParser
import com.jigar.me.BuildConfig
import com.jigar.me.data.model.ErrorData
import com.jigar.me.data.model.MainAPIResponse
import com.jigar.me.data.model.MainAPIResponseArray
import com.jigar.me.data.pref.AppPreferencesHelper
import com.jigar.me.ui.view.home.HomeActivity
import com.jigar.me.utils.ApiErrors
import com.jigar.me.utils.AppConstants
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import retrofit2.Retrofit
import retrofit2.adapter.rxjava2.RxJava2CallAdapterFactory
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.net.ssl.SSLException

class RemoteDataSource @Inject constructor() {
    companion object {
        // when the last 401 logged out: requests that fail together must not restart Home again and again
        @Volatile private var lastForbiddenAt = 0L

        /** The app's own error answer, made when there is no usable reply (no answer, or not our JSON). */
        internal fun emptyReply(request: Request, errorCode: String?, status: Int = 500): Response {
            // no sentence: the app writes the text itself from the code (ApiErrors)
            val mainAPIResponse = MainAPIResponse(null, AppConstants.APIStatus.ERROR, error = ErrorData(null, errorCode), statusCode = status)
            return Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(status)
                .message("Something went wrong, Please try after sometime")
                .body(Gson().toJson(mainAPIResponse).toResponseBody("application/json".toMediaType()))
                .build()
        }

        /**
         * A reply that is not our JSON (a web page). It stays a 500 server error, except a page with 404: the old server's
         * "Cannot GET" page for an address it does not have yet keeps its 404, so a new call can tell "not on this server yet"
         * from a broken server (the progress check, ChildData.kt SavedProgress). The text shown is the same (CLIENT_SERVER).
         */
        internal fun unreadableReply(request: Request, httpCode: Int): Response =
            emptyReply(request, ApiErrors.CODE_SERVER, if (httpCode == 404) 404 else 500)
    }

    lateinit var prefManager : AppPreferencesHelper
    private var client: OkHttpClient? = null
    private var retrofit: Retrofit? = null

    fun <Api> buildApi(api: Class<Api>,context: Context,baseUrl: String): Api {
        prefManager = AppPreferencesHelper(context, AppConstants.PREF_NAME)
        return getClient(context, baseUrl)?.create(api)!!
    }

    private fun getClient(context: Context,baseUrl: String): Retrofit? {
        client = OkHttpClient.Builder()
            .addInterceptor(AuthHeaderInterceptor(prefManager))
            .addInterceptor(Interceptor { chain ->
                forwardNext(context, chain)
            })
            .readTimeout(1, TimeUnit.MINUTES)
            .connectTimeout(1, TimeUnit.MINUTES)
            .build()

        retrofit = client?.let {
            Retrofit.Builder()
                .baseUrl(baseUrl)
                .addCallAdapterFactory(RxJava2CallAdapterFactory.create())
                .addConverterFactory(GsonConverterFactory.create())
                .client(it)
                .build()
        }

        return retrofit
    }


    @Throws(IOException::class)
    fun forwardNext(context: Context, chain: Interceptor.Chain): Response {
        val request: Request = chain.request()
        Log.e("post_request", request.url.toString() + "")
        val oldBody = request.body
        val buffer = Buffer()
        oldBody?.writeTo(buffer)

        val strNewBody = buffer.readUtf8()
        Log.e("post_request_new_body", "Without encryption enabled body $strNewBody")
        Log.e("post_request_new_body", "headers ${request.headers}")
        var httpCode = 0
        try {
            val response: Response = chain.proceed(request) // get the API response
            httpCode = response.code

            Log.e("post_response_main", "Response from direct API $response")
            val rawResponseBody = response.body!!
            val contentType = rawResponseBody.contentType()
            val bodyString = rawResponseBody.string() // consumes the stream
            val jsonObject = JSONObject(bodyString)
            val decryptedString = jsonObject.toString()

            //remove null keys from the json object
            val gson = GsonBuilder().setPrettyPrinting().create()
            val je = JsonParser.parseString(decryptedString)
            val prettyJsonString = gson.toJson(je)
            Log.e("post_response","Remove all NULL keys from JSON Object$prettyJsonString")
            Log.e("post_response","creating the main response to send it to APIs for" + request.url)
            if (request.url.toString().contains("getImages")){
                val mainAPIResponse = gson.fromJson(prettyJsonString, MainAPIResponseArray::class.java)
                return response.newBuilder().body(
                    Gson().toJson(mainAPIResponse).toResponseBody(response.body?.contentType())
                ).build()
            }else{
                val mainAPIResponse = gson.fromJson(prettyJsonString, MainAPIResponse::class.java)
                if (mainAPIResponse.statusCode == 401){
                    handleForbiddenResponse(context)
                    return createEmptyResponse(chain, null)
                }else{
                    return response.newBuilder().body(
                        Gson().toJson(mainAPIResponse).toResponseBody(contentType)
                    ).build()
                }
            }

                //create response body with decrypted value and pass it to the respositories

        } catch (e: Exception) {
            Log.e("post_response_Issue with response of API ", request.url.toString())
            return handleException(chain, e, httpCode)
        }
    }

    // The server no longer accepts this login (401). Several requests can get it at the same moment: only the first
    // logs out and restarts Home; Home then finishes the log out (LocalLogout) and tells the user once.
    private fun handleForbiddenResponse(context: Context) {
        val now = System.currentTimeMillis()
        synchronized(RemoteDataSource::class.java) {
            if (now - lastForbiddenAt < 10_000L) return
            lastForbiddenAt = now
        }
        if (!prefManager.isUserLoggedIn()) return   // already a guest: nothing to log out
        // what this child has not sent yet waits for their own next login (owner 2026-12-07), before the phone is cleared
        com.jigar.me.utils.progress.ProgressSyncManager.keepForNextLogin()
        prefManager.clearPref()
        prefManager.setCustomParam(com.jigar.me.utils.LocalLogout.KEY_SESSION_EXPIRED, "1")
        HomeActivity.getInstance(context)
    }


    private fun handleException(
        chain: Interceptor.Chain,
        e: Exception,
        httpCode: Int,
    ): Response {
        Log.e("post_response_message", e.message + " " + e.javaClass.canonicalName)
        //logout user while facing error related to JWT
        return when (e) {
            is SocketTimeoutException, is UnknownHostException -> {
                Log.e("response_create_post", e.message + "")
                createEmptyResponse(chain, ApiErrors.CODE_NETWORK)
            }

            is SSLException -> {
                createEmptyResponse(chain, ApiErrors.CODE_SERVER)
            }

            else -> {
                //in case content/error dose not fount in json
                unreadableReply(chain.request(), httpCode)
            }
        }
    }

    private fun createEmptyResponse(chain: Interceptor.Chain, errorCode: String?): Response = emptyReply(chain.request(), errorCode)


}