package com.example.skupsie.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.tasks.await

data class Account(val uid: String, val email: String?)
interface AuthSource {
    val account: StateFlow<Account?>
    val configured: Boolean
    suspend fun login(email: String, password: String)
    suspend fun register(email: String, password: String)
    suspend fun reset(email: String)
    fun logout()
}
class AuthRepository(context: Context) : AuthSource {
    private val firebase = FirebaseApp.initializeApp(context.applicationContext)?.let(FirebaseAuth::getInstance)
    override val configured get() = firebase != null
    private fun current() = firebase?.currentUser?.let { Account(it.uid, it.email) }
    private val mutableAccount = MutableStateFlow(current())
    override val account: StateFlow<Account?> = mutableAccount
    private val listener = FirebaseAuth.AuthStateListener { mutableAccount.value = current() }
    init { firebase?.addAuthStateListener(listener); firebase?.setLanguageCode("pl") }
    private fun auth() = checkNotNull(firebase) { "Brak konfiguracji Firebase." }
    override suspend fun login(email: String, password: String) {
        auth().signInWithEmailAndPassword(email, password).await()
        mutableAccount.value = current()
    }
    override suspend fun register(email: String, password: String) {
        auth().createUserWithEmailAndPassword(email, password).await()
        mutableAccount.value = current()
    }
    override suspend fun reset(email: String) { auth().sendPasswordResetEmail(email).await() }
    override fun logout() { firebase?.signOut(); mutableAccount.value = null }
}
fun authError(error: Throwable): String = when (error) {
    is FirebaseNetworkException -> "Nie udało się połączyć. Sprawdź internet i spróbuj ponownie."
    is FirebaseTooManyRequestsException -> "Zbyt wiele prób. Spróbuj ponownie później."
    is FirebaseAuthWeakPasswordException -> "Hasło nie spełnia wymagań bezpieczeństwa."
    is FirebaseAuthUserCollisionException -> "Nie można utworzyć konta z tym adresem."
    is FirebaseAuthInvalidCredentialsException, is FirebaseAuthInvalidUserException ->
        "Nieprawidłowy e-mail lub hasło."
    else -> "Operacja nie powiodła się. Sprawdź konfigurację Firebase i spróbuj ponownie."
}
fun emailError(email: String): String? =
    if (Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(email.trim())) null else "Wpisz poprawny adres e-mail."
