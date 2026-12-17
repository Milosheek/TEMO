package com.example.skupsie.ui
import com.example.skupsie.data.*
import com.example.skupsie.ui.auth.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import androidx.lifecycle.*
import androidx.lifecycle.viewmodel.*

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {
    class Tracked : ViewModel() { var cleared = false; override fun onCleared() { cleared = true } }
    class Fake : AuthSource {
        override val account = MutableStateFlow<Account?>(null)
        override var configured = true
        var calls = 0
        var failure = false
        var gate: CompletableDeferred<Unit>? = null
        override suspend fun login(email: String, password: String) {
            calls++; gate?.await()
            if (failure) error("sensitive technical error")
            account.value = Account("u", email)
        }
        override suspend fun register(email: String, password: String) = login(email, password)
        override suspend fun reset(email: String) { calls++ }
        override fun logout() { account.value = null }
    }
    @Test fun validationOfflineAndMissingConfigurationNeverCallServer() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val fake = Fake()
            val vm = AuthViewModel(fake) { false }
            vm.submit("bad", "", "x", register = true)
            assertNotNull(vm.state.value.emailError)
            assertNotNull(vm.state.value.passwordError)
            assertNotNull(vm.state.value.repeatError)
            vm.submit("a@example.com", "secret")
            assertTrue(vm.state.value.message!!.contains("internetu"))
            assertEquals(0, fake.calls)
            fake.configured = false
            val missing = AuthViewModel(fake) { true }
            missing.submit("a@example.com", "secret")
            assertTrue(missing.state.value.message!!.contains("google-services"))
        } finally { Dispatchers.resetMain() }
    }
    @Test fun loadingDuplicateClicksErrorsResetAndLogout() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val fake = Fake().apply { gate = CompletableDeferred() }
            val vm = AuthViewModel(fake) { true }
            repeat(4) { vm.submit("a@example.com", "secret") }
            runCurrent(); assertEquals(1, fake.calls); assertTrue(vm.state.value.busy)
            fake.gate!!.complete(Unit); advanceUntilIdle()
            assertNotNull(vm.account.value)
            vm.logout(); assertNull(vm.account.value)
            fake.failure = true
            vm.submit("a@example.com", "secret"); advanceUntilIdle()
            assertFalse(vm.state.value.busy)
            assertFalse(vm.state.value.message!!.contains("sensitive"))
            vm.submit("a@example.com", "", reset = true); advanceUntilIdle()
            assertTrue(vm.state.value.message!!.contains("e-mail"))
        } finally { Dispatchers.resetMain() }
    }
    @Test fun accountStoreSurvivesRotationButClearsOnLogoutAndAccountSwitch() {
        val model = AccountStoreViewModel()
        val factory = viewModelFactory { initializer { Tracked() } }
        val a = ViewModelProvider(model.select("a"), factory)[Tracked::class.java]
        assertSame(a, ViewModelProvider(model.select("a"), factory)[Tracked::class.java])
        model.select(null); assertTrue(a.cleared)
        val b = ViewModelProvider(model.select("b"), factory)[Tracked::class.java]
        assertNotSame(a, b)
        model.select("a"); assertTrue(b.cleared)
    }
}
