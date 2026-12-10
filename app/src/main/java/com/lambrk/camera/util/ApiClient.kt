package com.lambrk.camera.util

import android.content.Context
import com.chuckerteam.chucker.api.ChuckerCollector
import com.chuckerteam.chucker.api.ChuckerInterceptor
import com.chuckerteam.chucker.api.RetentionManager
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Shared OkHttp client for all backend calls.
 * In debug builds every request/response is recorded by Chucker (notification + Settings → Network inspector).
 * In release builds Chucker is the no-op artifact, so nothing is recorded.
 */
object ApiClient {
    @Volatile private var client: OkHttpClient? = null

    fun get(context: Context): OkHttpClient =
        client ?: synchronized(this) {
            client ?: build(context.applicationContext).also { client = it }
        }

    private fun build(context: Context): OkHttpClient {
        val collector = ChuckerCollector(
            context = context,
            showNotification = true,
            retentionPeriod = RetentionManager.Period.ONE_DAY
        )
        val chucker = ChuckerInterceptor.Builder(context)
            .collector(collector)
            .maxContentLength(250_000L)       // keep logged bodies small (photos are binary anyway)
            .alwaysReadResponseBody(true)     // show the OK/NG JSON even if the call fails midway
            .build()
        return OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .addInterceptor(chucker)
            .build()
    }
}
