package com.example.skupsie.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.skupsie.data.*
import com.example.skupsie.ui.quote.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QuoteViewModelTest {
    private class Fake : QuoteSource {
        var stored: Quote? = null
        var fetches = 0
        var translations = 0
        var fetchError: QuoteFailure? = null
        var translationError: QuoteFailure? = null
        var fetchGate: CompletableDeferred<Unit>? = null
        var translationGate: CompletableDeferred<Unit>? = null
        override suspend fun cached() = stored
        override suspend fun save(quote: Quote): Boolean { stored = quote; return true }
        override suspend fun fetch(): Quote {
            fetches++
            fetchGate?.await()
            fetchError?.let { throw QuoteException(it) }
            return Quote("Text", author = "A")
        }
        override suspend fun translate(quote: Quote): Quote {
            translations++
            translationGate?.await()
            translationError?.let { throw QuoteException(it) }
            return quote.copy(polish = "Tekst")
        }
    }

    @Test fun loadingTranslationAndMultipleClicks() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val source = Fake().apply { fetchGate = CompletableDeferred(); translationGate = CompletableDeferred() }
            val vm = QuoteViewModel(source)
            vm.ensureLoaded()
            repeat(5) { vm.ensureLoaded(); vm.refresh(); vm.retry() }
            runCurrent()
            assertEquals(1, source.fetches)
            assertEquals(QuotePhase.FETCHING, vm.state.value.phase)
            source.fetchGate!!.complete(Unit); runCurrent()
            assertEquals(QuotePhase.TRANSLATING, vm.state.value.phase)
            assertEquals("Text", vm.state.value.quote?.original)
            source.translationGate!!.complete(Unit); runCurrent()
            assertEquals(QuotePhase.READY, vm.state.value.phase)
            assertEquals("Tekst", vm.state.value.quote?.polish)
            vm.refresh(); runCurrent()
            assertEquals(1, source.fetches)
            advanceUntilIdle()
        } finally { Dispatchers.resetMain() }
    }

    @Test fun translationRetryDoesNotFetchAndRefreshErrorKeepsQuote() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val source = Fake().apply { translationError = QuoteFailure.AUTH }
            val vm = QuoteViewModel(source)
            vm.ensureLoaded(); advanceUntilIdle()
            assertEquals(QuotePhase.ORIGINAL, vm.state.value.phase)
            assertEquals(RetryAction.TRANSLATE, vm.state.value.retry)
            source.translationError = null
            vm.retry(); advanceUntilIdle()
            assertEquals(1, source.fetches)
            assertEquals(2, source.translations)
            source.fetchError = QuoteFailure.TIMEOUT
            vm.refresh(); advanceUntilIdle()
            assertEquals(QuotePhase.ERROR, vm.state.value.phase)
            assertEquals("Tekst", vm.state.value.quote?.polish)
        } finally { Dispatchers.resetMain() }
    }

    @Test fun failedTranslationPreservesLastTranslationAfterOfflineRestart() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val previous = Quote("Old", "Poprzedni", "A")
            val source = Fake().apply { stored = previous; translationError = QuoteFailure.TIMEOUT }
            QuoteViewModel(source).ensureLoaded()
            advanceUntilIdle()
            source.fetchError = QuoteFailure.OFFLINE
            val restarted = QuoteViewModel(source)
            restarted.ensureLoaded()
            advanceUntilIdle()
            assertEquals(previous, restarted.state.value.quote)
        } finally { Dispatchers.resetMain() }
    }

    @Test fun offlineWithAndWithoutCache() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            for (cached in listOf(null, Quote("Text", "Tekst", "A"))) {
                val source = Fake().apply { stored = cached; fetchError = QuoteFailure.OFFLINE }
                val vm = QuoteViewModel(source)
                vm.ensureLoaded(); advanceUntilIdle()
                assertEquals(cached, vm.state.value.quote)
                assertEquals(QuotePhase.ERROR, vm.state.value.phase)
                assertTrue(vm.state.value.message!!.contains("Brak połączenia"))
                assertEquals(0, source.translations)
            }
        } finally { Dispatchers.resetMain() }
    }

    @Test fun retainedStoreAndRepeatedScreenOpenDoNotFetchAgain() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val store = ViewModelStore()
        try {
            val source = Fake()
            val factory = viewModelFactory { initializer { QuoteViewModel(source) } }
            fun owner() = object : ViewModelStoreOwner { override val viewModelStore = store }
            val before = ViewModelProvider(owner(), factory)[QuoteViewModel::class.java]
            before.ensureLoaded(); advanceUntilIdle()
            // Modeluje zachowany ViewModelStore aktywności po zmianie konfiguracji.
            val after = ViewModelProvider(owner(), factory)[QuoteViewModel::class.java]
            repeat(5) { after.ensureLoaded() }
            advanceUntilIdle()
            assertSame(before, after)
            assertEquals(1, source.fetches)
        } finally { store.clear(); Dispatchers.resetMain() }
    }
}
