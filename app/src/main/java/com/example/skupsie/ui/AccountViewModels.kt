package com.example.skupsie.ui

import androidx.lifecycle.*
import com.example.skupsie.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class AccountUiState(val data: AccountData = AccountData(), val loading: Boolean = true,
    val error: String? = null)
class AccountDataViewModel(private val repository: LocalRepository, private val demo: DemoRepository) : ViewModel() {
    val state = repository.observe().map { AccountUiState(it, false) }.catch {
        emit(AccountUiState(loading = false, error = "Nie udało się odczytać lokalnej bazy danych."))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccountUiState())
    private val mutable = MutableStateFlow(OperationState())
    val operation = mutable.asStateFlow()
    private fun execute(action: suspend () -> String?) {
        if (mutable.value.busy) return
        mutable.value = OperationState(busy = true)
        viewModelScope.launch {
            try { mutable.value = OperationState(message = action()) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.value = OperationState(message = "Nie udało się zapisać zmiany. Spróbuj ponownie.") }
        }
    }
    fun deleteTask(id: String) = execute { repository.deleteTask(id); "Zadanie usunięte. Historia została zachowana." }
    fun importDemo() = execute {
        if (repository.importDemo(demo)) "Wczytano dane demonstracyjne." else "Dane demonstracyjne były już importowane dla tego konta."
    }
}
data class OperationState(val busy: Boolean = false, val message: String? = null, val success: Boolean = false)
class TaskEditorViewModel(private val repository: LocalRepository) : ViewModel() {
    private val mutable = MutableStateFlow(OperationState())
    val state = mutable.asStateFlow()
    fun save(id: String?, input: TaskInput) {
        if (mutable.value.busy || mutable.value.success || !validateTask(input).valid) return
        mutable.value = OperationState(busy = true)
        viewModelScope.launch {
            try { repository.saveTask(id, input); mutable.value = OperationState(success = true) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.value = OperationState(message = "Nie udało się zapisać zadania. Sprawdź, czy nadal istnieje.") }
        }
    }
}
class SessionEditorViewModel(private val repository: LocalRepository) : ViewModel() {
    private val mutable = MutableStateFlow(OperationState())
    val state = mutable.asStateFlow()
    fun saveNote(id: String, note: String) = execute { repository.editNote(id, note) }
    fun delete(id: String) = execute(true) { repository.deleteSession(id) }
    private fun execute(close: Boolean = false, action: suspend () -> Unit) {
        if (mutable.value.busy) return
        mutable.value = OperationState(busy = true)
        viewModelScope.launch {
            try { action(); mutable.value = OperationState(message = "Zapisano.", success = close) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.value = OperationState(message = "Nie udało się zapisać zmiany.") }
        }
    }
}
data class SettingsUiState(val value: AppSettings = AppSettings(), val loading: Boolean = true, val error: String? = null)
class SettingsViewModel(private val repository: SettingsRepository, private val uid: String,
    private val currentUid: () -> String?) : ViewModel() {
    val settings = repository.observe(uid).map { SettingsUiState(it, loading = false) }.catch {
        emit(SettingsUiState(loading = false, error = "Nie udało się odczytać ustawień. Użyto wartości domyślnych."))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())
    private val mutable = MutableStateFlow(OperationState())
    val operation = mutable.asStateFlow()
    private val changes = kotlinx.coroutines.channels.Channel<AppSettings>(
        kotlinx.coroutines.channels.Channel.CONFLATED
    )

    init {
        viewModelScope.launch {
            for (value in changes) {
                try {
                    check(currentUid() == uid)
                    repository.save(uid, value)
                    mutable.value = OperationState()
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) {
                    mutable.value = OperationState(message = "Nie udało się zapisać ustawień. Zmień wartość, aby ponowić zapis.")
                }
            }
        }
    }

    fun save(value: AppSettings) {
        changes.trySend(value)
    }
}
// Jeden magazyn ViewModel na bieżące konto; czyszczenie anuluje obserwacje i operacje poprzedniego konta.
class AccountStoreViewModel : ViewModel() {
    private var uid: String? = null
    private var store = ViewModelStore()
    fun select(value: String?): ViewModelStoreOwner {
        if (uid != value) { store.clear(); store = ViewModelStore(); uid = value }
        return object : ViewModelStoreOwner { override val viewModelStore = store }
    }
    override fun onCleared() { store.clear() }
}
