package com.example.skupsie.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.skupsie.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class AuthUiState(val busy: Boolean = false, val message: String? = null,
    val emailError: String? = null, val passwordError: String? = null, val repeatError: String? = null)
class AuthViewModel(private val source: AuthSource, private val online: () -> Boolean) : ViewModel() {
    val account = source.account
    val configured = source.configured
    private val mutable = MutableStateFlow(AuthUiState())
    val state = mutable.asStateFlow()
    fun clearMessage() { if (!mutable.value.busy) mutable.value = AuthUiState() }
    fun submit(email: String, password: String, repeat: String = "", register: Boolean = false, reset: Boolean = false) {
        if (mutable.value.busy) return
        val errors = AuthUiState(emailError = emailError(email), passwordError =
            if (!reset && (password.isEmpty() || register && password.length < 6)) "Hasło musi mieć co najmniej 6 znaków." else null,
            repeatError = if (register && password != repeat) "Hasła muszą być identyczne." else null)
        mutable.value = errors
        if (errors.emailError != null || errors.passwordError != null || errors.repeatError != null) return
        if (!configured) { mutable.value = errors.copy(message = "Dodaj app/google-services.json i włącz Email/Password w Firebase."); return }
        if (!online()) { mutable.value = errors.copy(message = "Ta operacja wymaga internetu."); return }
        mutable.value = AuthUiState(busy = true)
        viewModelScope.launch {
            try {
                if (reset) source.reset(email.trim())
                else if (register) source.register(email.trim(), password) else source.login(email.trim(), password)
                mutable.value = AuthUiState(message = if (reset) "Jeśli konto istnieje, otrzymasz e-mail do zmiany hasła." else null)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { mutable.value = AuthUiState(message = authError(e)) }
        }
    }
    fun logout() { source.logout(); mutable.value = AuthUiState() }
}
