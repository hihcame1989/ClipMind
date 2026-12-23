package com.example.network

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class ChargilyCheckoutRequest(
    val userId: String,
    val amountDzd: Long = 1500L,
    val paymentMethod: String,
    val locale: String
)

@JsonClass(generateAdapter = true)
data class ChargilyCheckoutResponse(
    val checkoutId: String,
    val checkoutUrl: String
)

@JsonClass(generateAdapter = true)
data class ExternalVideoJobRequest(
    val userId: String,
    val projectId: String,
    val clipId: String,
    val sourceUrl: String,
    val startTimeSec: Long,
    val endTimeSec: Long
)

@JsonClass(generateAdapter = true)
data class ExternalVideoJobResponse(
    val jobId: String,
    val status: String
)

interface ClipMindBackendApi {
    @POST("api/payments/chargily/checkout")
    suspend fun createChargilyCheckout(
        @Body request: ChargilyCheckoutRequest
    ): ChargilyCheckoutResponse

    @POST("api/video/render-job")
    suspend fun enqueueRenderJob(
        @Body request: ExternalVideoJobRequest
    ): ExternalVideoJobResponse
}

object ExternalBackendClient {
    fun create(baseUrl: String): ClipMindBackendApi {
        val normalized = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
        val logger = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .addInterceptor(logger)
            .build()
        return Retrofit.Builder()
            .baseUrl(normalized)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(ClipMindBackendApi::class.java)
    }
}
