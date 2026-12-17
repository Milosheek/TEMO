package com.example.skupsie.ui.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.skupsie.ui.components.UiPage
import com.example.skupsie.ui.theme.SkupSieTheme

@Composable
fun AccountField(label: String, value: String, onChange: (String) -> Unit,
    password: Boolean = false, error: String? = null, enabled: Boolean = true) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(label) },
        singleLine = true, shape = RoundedCornerShape(16.dp), enabled = enabled,
        isError = error != null, supportingText = error?.let { { Text(it) } },
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else KeyboardType.Email))
}
@Composable
fun LoginScreen(state: AuthUiState = AuthUiState(), configured: Boolean = true,
    onLogin: (String, String) -> Unit = { _, _ -> }, onRegister: () -> Unit = {},
    onReset: (String) -> Unit = {}) {
    var email by rememberSaveable { mutableStateOf("") }
    // Hasło wyłącznie w pamięci tego formularza, nigdy w savedInstanceState ani w bazie.
    var password by remember { mutableStateOf("") }
    UiPage("🌱 SkupSię", "Twój czas. Twoje skupienie.") {
        Spacer(Modifier.height(16.dp))
        Text("Witaj ponownie", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Zrób dzisiaj miejsce na skupienie.")
        if (!configured) Text("Brak konfiguracji Firebase. Dodaj app/google-services.json, włącz Email/Password i przebuduj aplikację.",
            color = MaterialTheme.colorScheme.error)
        AccountField("E-mail", email, { email = it }, error = state.emailError, enabled = !state.busy)
        AccountField("Hasło", password, { password = it }, true, state.passwordError, !state.busy)
        state.message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Button({ onLogin(email, password) }, Modifier.fillMaxWidth().heightIn(min = 56.dp),
            enabled = !state.busy && configured) { Text("Zaloguj się") }
        TextButton({ onReset(email) }, enabled = !state.busy && configured) { Text("Nie pamiętam hasła") }
        TextButton(onRegister, Modifier.fillMaxWidth(), enabled = !state.busy) { Text("Nie masz konta? Zarejestruj się") }
    }
}
@Preview(showBackground = true, widthDp = 320)
@Composable
private fun LoginPreview() { SkupSieTheme { LoginScreen() } }
