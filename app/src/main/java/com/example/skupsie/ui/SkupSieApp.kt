package com.example.skupsie.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.*
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.skupsie.data.*
import com.example.skupsie.ui.auth.*
import com.example.skupsie.ui.quote.QuoteViewModel
import com.example.skupsie.ui.theme.SkupSieTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class AppearanceViewModel(private val repository: SettingsRepository) : ViewModel() {
    val dark = repository.darkTheme.catch { emit(true) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    private val mutableError = MutableStateFlow<String?>(null)
    val error = mutableError.asStateFlow()
    fun change(value: Boolean) {
        viewModelScope.launch {
            try { repository.setDarkTheme(value); mutableError.value = null }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutableError.value = "Nie udało się zapisać motywu." }
        }
    }
}

@Composable
fun SkupSieApp(dependencies: AppDependencies, onTheme: (Boolean) -> Unit = {}) {
    val appearance: AppearanceViewModel = viewModel(factory = viewModelFactory { initializer { AppearanceViewModel(dependencies.settings) } })
    val dark by appearance.dark.collectAsStateWithLifecycle()
    val themeError by appearance.error.collectAsStateWithLifecycle()
    val auth: AuthViewModel = viewModel(factory = viewModelFactory { initializer { AuthViewModel(dependencies.auth, dependencies.network::isOnline) } })
    val account by auth.account.collectAsStateWithLifecycle()
    val authState by auth.state.collectAsStateWithLifecycle()
    val online by dependencies.network.online.collectAsStateWithLifecycle(initialValue = dependencies.network.isOnline())
    val stores: AccountStoreViewModel = viewModel()
    val owner = stores.select(account?.uid)
    SideEffect { onTheme(dark) }
    SkupSieTheme(darkTheme = dark) {
        Surface(Modifier.fillMaxSize()) {
            if (account == null) {
                var register by rememberSaveable { mutableStateOf(false) }
                BackHandler(register && !authState.busy) { register = false; auth.clearMessage() }
                Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                    if (!online) Text("Brak internetu — logowanie wymaga połączenia.")
                    if (register) RegisterScreen(authState, auth.configured,
                        onCreate = { email, pass, repeat -> auth.submit(email, pass, repeat, register = true) },
                        onLogin = { register = false; auth.clearMessage() })
                    else LoginScreen(authState, auth.configured,
                        onLogin = { email, pass -> auth.submit(email, pass) },
                        onRegister = { register = true; auth.clearMessage() },
                        onReset = { email -> auth.submit(email, "", reset = true) })
                }
            } else {
                val uid = account!!.uid
                key(uid) {
                    CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                        AccountContent(dependencies, uid, dark, appearance::change, online, themeError, auth::logout)
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountContent(dependencies: AppDependencies, uid: String, dark: Boolean,
    onDark: (Boolean) -> Unit, online: Boolean, themeError: String?, onLogout: () -> Unit) {
    val repository = remember(uid) { dependencies.account(uid) }
    val model: AccountDataViewModel = viewModel(factory = viewModelFactory { initializer { AccountDataViewModel(repository, dependencies.demo) } })
    val settingsModel: SettingsViewModel = viewModel(factory = viewModelFactory {
        initializer { SettingsViewModel(dependencies.settings, uid) { dependencies.auth.account.value?.uid } }
    })
    val quotes: QuoteViewModel = viewModel(factory = viewModelFactory { initializer { QuoteViewModel(dependencies.quotes) } })
    val data by model.state.collectAsStateWithLifecycle()
    val operation by model.operation.collectAsStateWithLifecycle()
    val settings by settingsModel.settings.collectAsStateWithLifecycle()
    val settingsOperation by settingsModel.operation.collectAsStateWithLifecycle()
    val quote by quotes.state.collectAsStateWithLifecycle()
    if (data.loading || settings.loading) {
        Column(Modifier.safeDrawingPadding()) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("Wczytywanie danych konta…")
            TextButton(onLogout) { Text("Wyloguj się") }
        }
    } else {
        CompositionLocalProvider(LocalAccountData provides data.data) {
            UiShowcase(darkTheme = dark, onDarkThemeChange = onDark,
                quoteState = quote, onOpenFocus = quotes::ensureLoaded, onOtherQuote = quotes::refresh, onRetryQuote = quotes::retry,
                repository = repository, sessions = dependencies.sessions, settings = settings.value, onSaveSettings = settingsModel::save,
                settingsOperation = settingsOperation, onLogout = onLogout,
                onDeleteTask = model::deleteTask, onImportDemo = model::importDemo, operation = operation,
                dataStatus = {
                    if (!online) Text("Tryb offline • dane lokalne dostępne", style = MaterialTheme.typography.labelSmall)
                    data.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    settings.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    themeError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                })
        }
    }
}
