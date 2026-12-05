package com.jigar.me

import com.jigar.me.data.api.ExamApi
import com.jigar.me.data.api.LocationApi
import com.jigar.me.data.api.StudentApi
import com.jigar.me.data.api.UserApi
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
}
