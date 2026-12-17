package com.example.skupsie.ui.quote

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontStyle
import com.example.skupsie.ui.theme.SkupSieTheme

@Composable
fun QuoteCard(state: QuoteUiState, onRefresh: () -> Unit = {}, onRetry: () -> Unit = {}) {
    val uri = LocalUriHandler.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Myśl na chwilę skupienia", style = MaterialTheme.typography.titleMedium)
        state.quote?.let {
            Text("„" + (it.polish ?: it.original) + "”",
                style = MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic)
            Text("— " + it.author, style = MaterialTheme.typography.bodyMedium)
        }
        if (state.busy) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(if (state.phase == QuotePhase.TRANSLATING) "Tłumaczenie…" else "Pobieranie cytatu…")
        }
        state.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (state.cacheWarning) Text("Nie udało się zapisać kopii offline.", color = MaterialTheme.colorScheme.error)
        if (state.retry != null) {
            TextButton(onClick = onRetry, enabled = !state.busy && !state.coolingDown) { Text("Spróbuj ponownie") }
        }
        TextButton(onClick = onRefresh, enabled = !state.busy && !state.coolingDown) { Text("Inny cytat") }
        if (state.coolingDown) Text("Kolejna próba za chwilę — ograniczenie liczby zapytań.",
            style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { try { uri.openUri("https://zenquotes.io/") } catch (_: IllegalArgumentException) { } }) {
            Text("Źródło: ZenQuotes ↗")
        }
    }
}
@Preview(showBackground = true)
@Composable
private fun QuoteLoadingPreview() {
    SkupSieTheme { QuoteCard(QuoteUiState(phase = QuotePhase.FETCHING)) }
}
@Preview(showBackground = true)
@Composable
private fun QuoteErrorPreview() {
    SkupSieTheme { QuoteCard(QuoteUiState(phase = QuotePhase.ERROR, message = "Brak połączenia z internetem.", retry = RetryAction.FETCH)) }
}
