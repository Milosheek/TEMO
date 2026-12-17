package com.example.skupsie.ui.quote

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.skupsie.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class QuotePhase { IDLE, FETCHING, TRANSLATING, READY, ORIGINAL, ERROR }
enum class RetryAction { FETCH, TRANSLATE }
data class QuoteUiState(
    val phase: QuotePhase = QuotePhase.IDLE, val quote: Quote? = null,
    val message: String? = null, val retry: RetryAction? = null,
    val coolingDown: Boolean = false, val cacheWarning: Boolean = false
) {
    val busy get() = phase == QuotePhase.FETCHING || phase == QuotePhase.TRANSLATING
}

class QuoteViewModel(private val source: QuoteSource) : ViewModel() {
    private val mutableState = MutableStateFlow(QuoteUiState())
    val state = mutableState.asStateFlow()
    private var started = false
    private var cooldown: Job? = null

    // Wywoływane przez ekran, lecz tylko raz na czas życia ViewModel aktywności.
    fun ensureLoaded() {
        if (started) return
        started = true
        mutableState.value = mutableState.value.copy(phase = QuotePhase.FETCHING)
        viewModelScope.launch {
            val saved = try { source.cached() } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
            mutableState.value = mutableState.value.copy(quote = saved)
            fetch()
        }
    }

    fun refresh() {
        if (state.value.busy || state.value.coolingDown) return
        mutableState.value = state.value.copy(phase = QuotePhase.FETCHING, message = null, retry = null)
        viewModelScope.launch { fetch() }
    }

    fun retry() {
        if (state.value.busy || state.value.coolingDown) return
        when (state.value.retry) {
            RetryAction.FETCH -> refresh()
            RetryAction.TRANSLATE -> state.value.quote?.let { quote ->
                mutableState.value = state.value.copy(phase = QuotePhase.TRANSLATING, message = null, retry = null)
                viewModelScope.launch { translate(quote) }
            }
            null -> Unit
        }
    }

    private suspend fun fetch() {
        try {
            val quote = source.fetch()
            coolDown(30_000)
            mutableState.value = state.value.copy(quote = quote, phase = QuotePhase.TRANSLATING, message = null, retry = null)
            translate(quote)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            val reason = e.quoteFailure()
            if (reason != QuoteFailure.OFFLINE) coolDown(maxOf(30_000, (e as? QuoteException)?.retryAfterMillis ?: 0))
            mutableState.value = state.value.copy(phase = QuotePhase.ERROR,
                message = reason.label + if (state.value.quote != null) " Wyświetlam ostatni dostępny cytat." else "",
                retry = RetryAction.FETCH)
        }
    }

    private suspend fun translate(quote: Quote) {
        try {
            val translated = source.translate(quote)
            save(translated)
            mutableState.value = state.value.copy(phase = QuotePhase.READY, quote = translated, message = null, retry = null)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            if (e is QuoteException && e.retryAfterMillis > 0) coolDown(maxOf(30_000, e.retryAfterMillis))
            mutableState.value = state.value.copy(phase = QuotePhase.ORIGINAL, quote = quote,
                message = e.quoteFailure().label, retry = RetryAction.TRANSLATE)
        }
    }

    private suspend fun save(quote: Quote) {
        val success = try { source.save(quote) } catch (e: CancellationException) { throw e } catch (_: Exception) { false }
        mutableState.value = state.value.copy(cacheWarning = !success)
    }

    private fun coolDown(milliseconds: Long) {
        cooldown?.cancel()
        mutableState.value = state.value.copy(coolingDown = true)
        cooldown = viewModelScope.launch {
            delay(milliseconds)
            mutableState.value = state.value.copy(coolingDown = false)
        }
    }
}
