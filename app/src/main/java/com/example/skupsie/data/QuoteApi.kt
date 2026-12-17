package com.example.skupsie.data

import com.google.gson.annotations.SerializedName
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

// DTO nie są modelami UI. Pole h z ZenQuotes jest celowo pominięte.
data class ZenQuoteDto(val q: String? = null, val a: String? = null)
data class TranslationRequest(
    val text: List<String>,
    @SerializedName("source_lang") val sourceLang: String = "EN",
    @SerializedName("target_lang") val targetLang: String = "PL"
)
data class TranslationDto(val text: String? = null)
data class TranslationResponse(val translations: List<TranslationDto?>? = null)

interface ZenQuotesApi {
    @GET("api/random") suspend fun random(): List<ZenQuoteDto?>?
}
interface DeepLApi {
    @POST("v2/translate")
    suspend fun translate(@Header("Authorization") authorization: String,
        @Body request: TranslationRequest): TranslationResponse?
}

object QuoteApis {
    // Dwa oddzielne klienty, bez loggerów i bez automatycznych ponowień.
    fun client(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS).retryOnConnectionFailure(false)
        .followRedirects(false).followSslRedirects(false).build()

    fun zen(baseUrl: String = "https://zenquotes.io/", client: OkHttpClient = client()): ZenQuotesApi =
        Retrofit.Builder().baseUrl(baseUrl).client(client).addConverterFactory(GsonConverterFactory.create())
            .build().create(ZenQuotesApi::class.java)

    fun deepL(baseUrl: String, client: OkHttpClient = client()): DeepLApi =
        Retrofit.Builder().baseUrl(baseUrl).client(client).addConverterFactory(GsonConverterFactory.create())
            .build().create(DeepLApi::class.java)
}
