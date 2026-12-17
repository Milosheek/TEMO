package com.example.skupsie.ui.auth

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.example.skupsie.ui.components.UiPage
import com.example.skupsie.ui.theme.SkupSieTheme

@Composable
fun RegisterScreen(state: AuthUiState = AuthUiState(), configured: Boolean = true,
    onCreate: (String, String, String) -> Unit = { _, _, _ -> }, onLogin: () -> Unit = {}) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    UiPage("Utwórz konto", "Zacznij budować swój rytm nauki.") {
        if (!configured) Text("Brak konfiguracji Firebase.", color = MaterialTheme.colorScheme.error)
        AccountField("E-mail", email, { email = it }, error = state.emailError, enabled = !state.busy)
        AccountField("Hasło", password, { password = it }, true, state.passwordError, !state.busy)
        AccountField("Powtórz hasło", repeat, { repeat = it }, true, state.repeatError, !state.busy)
        state.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Button({ onCreate(email, password, repeat) }, Modifier.fillMaxWidth().heightIn(min = 56.dp),
            enabled = !state.busy && configured) { Text("Utwórz konto") }
        TextButton(onLogin, Modifier.fillMaxWidth(), enabled = !state.busy) { Text("Masz już konto? Zaloguj się") }
    }
}
@Preview(showBackground = true)
@Composable
private fun RegisterPreview() { SkupSieTheme { RegisterScreen() } }
