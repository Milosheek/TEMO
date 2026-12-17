package com.example.skupsie.data

import java.io.InterruptedIOException
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

enum class QuoteFailure(val label: String) {
    OFFLINE("Brak połączenia z internetem."),
    TIMEOUT("Serwer odpowiada zbyt długo. Spróbuj później."),
    RATE_LIMIT("Limit zapytań. Odczekaj chwilę."),
    AUTH("Tłumaczenie niedostępne. Sprawdź konfigurację klucza DeepL API."),
    QUOTA("Wykorzystano limit tłumaczeń DeepL."),
    NO_KEY("Tłumaczenie niedostępne"),
    CONFIG("Tłumaczenie niedostępne. Sprawdź konfigurację usługi."),
    INVALID("Usługa zwróciła niepoprawną odpowiedź."),
    NETWORK("Nie udało się połączyć z usługą."),
    SERVER("Usługa jest chwilowo niedostępna.")
}
class QuoteException(val reason: QuoteFailure, val retryAfterMillis: Long = 0) : Exception()
fun Throwable.quoteFailure(): QuoteFailure = when (this) {
    is QuoteException -> reason
    is SocketTimeoutException -> QuoteFailure.TIMEOUT
    is InterruptedIOException -> QuoteFailure.TIMEOUT
    is UnknownHostException -> QuoteFailure.OFFLINE
    is com.google.gson.JsonParseException -> QuoteFailure.INVALID
    is IOException -> QuoteFailure.NETWORK
    else -> QuoteFailure.INVALID
}

interface QuoteSource {
    suspend fun cached(): Quote?
    suspend fun fetch(): Quote
    suspend fun translate(quote: Quote): Quote
    suspend fun save(quote: Quote): Boolean
}

class QuoteRepository(
    private val zen: ZenQuotesApi, private val deepL: DeepLApi?,
    private val apiKey: String, private val online: () -> Boolean,
    private val cache: QuoteCache, private val now: () -> Long = System::currentTimeMillis
) : QuoteSource {
    private var saved: Quote? = null
    private var nextZenAt = 0L
    private var nextTranslationAt = 0L
    private val translations = mutableMapOf<String, String>()

    override suspend fun cached(): Quote? {
        saved = cache.read()
        saved?.let { q -> q.polish?.let { translations[q.original] = it } }
        return saved
    }

    override suspend fun fetch(): Quote {
        if (!online()) throw QuoteException(QuoteFailure.OFFLINE)
        if (now() < nextZenAt) throw QuoteException(QuoteFailure.RATE_LIMIT, nextZenAt - now())
        nextZenAt = now() + 30_000
        try {
            val dto = zen.random()?.firstOrNull() ?: throw QuoteException(QuoteFailure.INVALID)
            val text = dto.q?.trim()?.takeIf { it.isNotBlank() && it.length <= 10_000 }
                ?: throw QuoteException(QuoteFailure.INVALID)
            val author = dto.a?.trim()?.takeIf { it.isNotBlank() }
                ?: throw QuoteException(QuoteFailure.INVALID)
            return Quote(text, translations[text], author, fetchedAt = now())
        } catch (e: HttpException) {
            val delay = retryDelay(e)
            nextZenAt = maxOf(nextZenAt, now() + delay)
            throw httpError(e, delay)
        }
    }

    override suspend fun translate(quote: Quote): Quote {
        if (!quote.polish.isNullOrBlank()) return quote
        translations[quote.original]?.let { return quote.copy(polish = it) }
        if (apiKey.isBlank()) throw QuoteException(QuoteFailure.NO_KEY)
        val api = deepL ?: throw QuoteException(QuoteFailure.CONFIG)
        if (!online()) throw QuoteException(QuoteFailure.OFFLINE)
        if (now() < nextTranslationAt) throw QuoteException(QuoteFailure.RATE_LIMIT, nextTranslationAt - now())
        try {
            val response = api.translate("DeepL-Auth-Key $apiKey", TranslationRequest(listOf(quote.original)))
            val translated = response?.translations?.singleOrNull()?.text?.trim()?.takeIf { it.isNotBlank() }
                ?: throw QuoteException(QuoteFailure.INVALID)
            translations[quote.original] = translated
            return quote.copy(polish = translated)
        } catch (e: HttpException) {
            val delay = retryDelay(e)
            nextTranslationAt = now() + delay
            throw httpError(e, delay)
        }
    }

    override suspend fun save(quote: Quote): Boolean {
        saved = quote
        quote.polish?.let { translations[quote.original] = it }
        return cache.write(quote)
    }

    private fun retryDelay(e: HttpException): Long {
        val header = e.response()?.headers()?.get("Retry-After")
        val seconds = header?.toLongOrNull()?.coerceIn(0, 86_400)?.times(1000)
        val date = try { header?.let { ZonedDateTime.parse(it, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() - now() } }
            catch (_: Exception) { null }
        return maxOf(if (e.code() == 429 || e.code() == 529) 30_000L else 0L,
            seconds ?: date?.coerceIn(0, 86_400_000) ?: 0L)
    }

    private fun httpError(e: HttpException, delay: Long) = QuoteException(when (e.code()) {
        401, 403 -> QuoteFailure.AUTH
        429, 529 -> QuoteFailure.RATE_LIMIT
        456 -> QuoteFailure.QUOTA
        in 500..599 -> QuoteFailure.SERVER
        else -> QuoteFailure.INVALID
    }, delay)
}
