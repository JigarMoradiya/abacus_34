package com.jigar.me

import com.jigar.me.data.api.ExamApi
import com.jigar.me.data.api.LocationApi
import com.jigar.me.data.api.StudentApi
import com.jigar.me.data.api.UserApi
import com.jigar.me.data.api.connections.RemoteDataSource
import com.jigar.me.data.model.MainAPIResponse
import com.jigar.me.utils.ApiErrors
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.adapter.rxjava2.RxJava2CallAdapterFactory
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Every API call the app declares must be one Retrofit can use. A broken one (for example a leftover `@POST` line from a
 * deleted call that ends up on the next call, which made the progress call fail in 16.0.8 build 185) fails only when the
 * call is first used, and the app hides that error. Building with validateEagerly checks every call here instead.
 */
class ApiInterfacesTest {
    private val retrofit = Retrofit.Builder()
        .baseUrl("https://example.invalid/")
        .addCallAdapterFactory(RxJava2CallAdapterFactory.create())
        .addConverterFactory(GsonConverterFactory.create())
        .validateEagerly(true)
        .build()

    @Test fun `StudentApi calls are valid`() { retrofit.create(StudentApi::class.java) }
    @Test fun `ExamApi calls are valid`() { retrofit.create(ExamApi::class.java) }
    @Test fun `UserApi calls are valid`() { retrofit.create(UserApi::class.java) }
    @Test fun `LocationApi calls are valid`() { retrofit.create(LocationApi::class.java) }

    // The parent report's times carry their offset ("+05:30"): a bare "+" in a query is read as a space by the server, so it
    // must go as %2B. The call is answered here, nothing leaves the test.
    // An answer that is not our JSON (a web page) becomes the app's own error answer. The old server's "Cannot GET" page
    // keeps its 404 (the progress check reads it as "a server from before this address"); any other page stays a 500.
    @Test fun `a page instead of our JSON keeps 404 and is 500 otherwise`() {
        val request = okhttp3.Request.Builder().url("https://example.invalid/application/v2/student/progress").build()
        val page = RemoteDataSource.unreadableReply(request, httpCode = 404)
        assertEquals(404, page.code)
        val body = com.google.gson.Gson().fromJson(page.body!!.string(), MainAPIResponse::class.java)
        assertEquals(404, body.statusCode)
        assertEquals(ApiErrors.CODE_SERVER, body.error?.error_code)
        assertEquals(500, RemoteDataSource.unreadableReply(request, httpCode = 502).code)
        assertEquals(500, RemoteDataSource.unreadableReply(request, httpCode = 200).code)
    }

    @Test fun `the report call sends the time offset's plus encoded`() {
        var sent: okhttp3.HttpUrl? = null
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            sent = chain.request().url
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body("""{"status":"SUCCESS","statusCode":200,"data":{}}""".toResponseBody("application/json".toMediaType()))
                .build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://example.invalid/application/v2/").client(client)
            .addConverterFactory(GsonConverterFactory.create()).build().create(StudentApi::class.java)
        runBlocking { api.getReport("2026-12-01T00:00:00+05:30", "2026-12-05T23:59:59+05:30", "Asia/Kolkata") }
        val url = sent!!
        assertEquals("/application/v2/student/report", url.encodedPath)
        // no bare "+" on the wire, and the server reads back exactly what was sent
        assertFalse(url.encodedQuery.orEmpty().contains("+"))
        assertEquals("2026-12-01T00:00:00+05:30", url.queryParameter("start_at"))
        assertEquals("2026-12-05T23:59:59+05:30", url.queryParameter("end_at"))
        assertEquals("Asia/Kolkata", url.queryParameter("tz"))
    }
}
