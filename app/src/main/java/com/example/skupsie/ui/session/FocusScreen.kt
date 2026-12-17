package com.example.skupsie.ui.session
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import com.example.skupsie.ui.*
import com.example.skupsie.ui.components.*
import com.example.skupsie.ui.theme.SkupSieTheme

import com.example.skupsie.ui.quote.*

@Composable
fun FocusScreen(quoteState: QuoteUiState = QuoteUiState(), onOtherQuote: () -> Unit = {},
    onRetryQuote: () -> Unit = {}, onFinish: () -> Unit = {}) {
    val data = LocalAccountData.current
    val draft = LocalSessionDraft.current
    val task = data.task(draft.taskId)
    Surface(Modifier.fillMaxSize()) {
        UiPage("Sesja skupienia", task?.name ?: "Bez zadania") {
            Text("Podgląd • sensory i timer nie są aktywne")
            Text("●  Telefon nieruchomy", color = MaterialTheme.colorScheme.primary)
            StaticTimer("18:42")
            QuoteCard(quoteState, onOtherQuote, onRetryQuote)
            Text("Daj sobie czas na skupienie.")
            UiCard {
                ValueRow("Plan", "${draft.studyMinutes} min")
                ValueRow("Rozproszenia", "0")
                ValueRow("Tryb", if (draft.strict) "Rygorystyczny" else "Łagodny")
            }
            PrimaryAction("Zakończ sesję", onFinish)
        }
    }
}
@Preview(showBackground = true, widthDp = 320, heightDp = 740)
@Composable
private fun FocusPreview() { SkupSieTheme { FocusScreen(QuoteUiState(phase = QuotePhase.FETCHING)) } }
