package com.example.skupsie.data

import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class QuoteRepositoryTest {
    private lateinit var zenServer: MockWebServer
    private lateinit var translationServer: MockWebServer
    private var clock = 100_000L
    private var connected = true
    private val cache = object : QuoteCache {
        var value: Quote? = null
        override suspend fun read() = value
        override suspend fun write(quote: Quote): Boolean { value = quote; return true }
    }
    @Before fun start() { zenServer = MockWebServer(); zenServer.start(); translationServer = MockWebServer(); translationServer.start() }
    @After fun stop() { zenServer.shutdown(); translationServer.shutdown() }
    private fun repo(key: String = "test-key") = QuoteRepository(
        QuoteApis.zen(zenServer.url("/").toString()),
        QuoteApis.deepL(translationServer.url("/").toString()),
        key, { connected }, cache, { clock }
    )
    private fun quoteResponse(body: String = """[{"q":"Focus on today.","a":"Author","h":"<b>ignored</b>"}]""") =
        MockResponse().setHeader("Content-Type", "application/json").setBody(body)

    @Test fun translatesOnlyTextAndNeverLeaksHeaderToZen() = runBlocking {
        zenServer.enqueue(quoteResponse())
        translationServer.enqueue(quoteResponse("""{"translations":[{"text":"Skup się na dzisiaj."}]}"""))
        val repository = repo()
        val original = repository.fetch()
        val result = repository.translate(original)
        assertEquals("Skup się na dzisiaj.", result.polish)
        assertEquals("Author", result.author)
        val zenRequest = zenServer.takeRequest()
        assertEquals("/api/random", zenRequest.path)
        assertNull(zenRequest.getHeader("Authorization"))
        val request = translationServer.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/v2/translate", request.path)
        assertEquals("DeepL-Auth-Key test-key", request.getHeader("Authorization"))
        val json = JsonParser.parseString(request.body.readUtf8()).asJsonObject
        assertEquals("EN", json["source_lang"].asString)
        assertEquals("PL", json["target_lang"].asString)
        assertEquals(1, json["text"].asJsonArray.size())
        assertEquals("Focus on today.", json["text"].asJsonArray[0].asString)
    }

    @Test fun badZenResponsesAreRejected() = runBlocking {
        for (body in listOf("[]", "[{}]", "[null]", """[{"q":"","a":"X"}]""", """[{"q":"X"}]""", "{")) {
            zenServer.enqueue(quoteResponse(body))
            val reason = try { repo().fetch(); null } catch (e: Exception) { e.quoteFailure() }
            assertEquals(QuoteFailure.INVALID, reason)
        }
    }

    @Test fun missingKeyDoesNotCallDeepL() = runBlocking {
        val reason = try { repo("").translate(Quote("Text", author = "A")); null }
            catch (e: Exception) { e.quoteFailure() }
        assertEquals(QuoteFailure.NO_KEY, reason)
        assertEquals(0, translationServer.requestCount)
    }

    @Test fun deepLHttpErrorsAndBadBody() = runBlocking {
        for ((code, expected) in listOf(403 to QuoteFailure.AUTH, 456 to QuoteFailure.QUOTA,
            429 to QuoteFailure.RATE_LIMIT, 529 to QuoteFailure.RATE_LIMIT, 503 to QuoteFailure.SERVER)) {
            translationServer.enqueue(MockResponse().setResponseCode(code))
            val reason = try { repo().translate(Quote("Text", author = "A")); null }
                catch (e: Exception) { e.quoteFailure() }
            assertEquals(expected, reason)
        }
        translationServer.enqueue(quoteResponse("""{"translations":[]}"""))
        val reason = try { repo().translate(Quote("Text", author = "A")); null }
            catch (e: Exception) { e.quoteFailure() }
        assertEquals(QuoteFailure.INVALID, reason)
    }

    @Test fun rateLimitHonorsRetryAfterWithoutAutomaticRetries() = runBlocking {
        zenServer.enqueue(MockResponse().setResponseCode(429).setHeader("Retry-After", "60"))
        val repository = repo()
        val first = try { repository.fetch(); null } catch (e: QuoteException) { e }
        assertEquals(60_000L, first?.retryAfterMillis)
        clock += 31_000
        try { repository.fetch(); fail() } catch (e: QuoteException) { assertEquals(QuoteFailure.RATE_LIMIT, e.reason) }
        assertEquals(1, zenServer.requestCount)
    }

    @Test fun offlineAndSavedTranslationNeedNoNetwork() = runBlocking {
        val quote = Quote("Text", "Tekst", "A")
        cache.write(quote)
        connected = false
        val repository = repo()
        assertEquals(quote, repository.cached())
        assertEquals("Tekst", repository.translate(quote.copy(polish = null)).polish)
        try { repository.fetch(); fail() } catch (e: QuoteException) { assertEquals(QuoteFailure.OFFLINE, e.reason) }
        assertEquals(0, zenServer.requestCount)
        assertEquals(0, translationServer.requestCount)
    }

    @Test fun timeoutIsControlledAndNotRetried() = runBlocking {
        zenServer.enqueue(quoteResponse().setHeadersDelay(500, TimeUnit.MILLISECONDS))
        val client = QuoteApis.client().newBuilder().readTimeout(100, TimeUnit.MILLISECONDS).build()
        val repository = QuoteRepository(QuoteApis.zen(zenServer.url("/").toString(), client),
            null, "", { true }, cache)
        val reason = try { repository.fetch(); null } catch (e: Exception) { e.quoteFailure() }
        assertEquals(QuoteFailure.TIMEOUT, reason)
        assertEquals(1, zenServer.requestCount)
    }
}
