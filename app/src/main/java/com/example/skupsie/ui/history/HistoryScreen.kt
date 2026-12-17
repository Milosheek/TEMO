package com.example.skupsie.ui.history
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.example.skupsie.data.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import com.example.skupsie.ui.*
import com.example.skupsie.ui.components.*
import com.example.skupsie.ui.theme.SkupSieTheme

@Composable
fun HistoryScreen(onDetails: (String) -> Unit = {}) {
    val data = LocalAccountData.current
    UiPage("Historia", "Każda sesja to krok do przodu.") {
        if (data.sessions.isEmpty()) Text("Brak danych sesji.")
        data.sessions.groupBy { com.example.skupsie.data.FocusDates.day(it.startedAt).toString() }.toSortedMap(reverseOrder()).forEach { (day, sessions) ->
            Text(dayLabel(day), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            sessions.forEach { session ->
                UiCard {
                    Text((data.task(session.taskId)?.name ?: "Bez zadania") + " • " + timeLabel(session.startedAt),
                        style = MaterialTheme.typography.titleMedium)
                    if (session.isDemo) Text("Dane demonstracyjne", color = MaterialTheme.colorScheme.primary)
                    ValueRow(session.result.label, session.durationLabel)
                    Text("Rozproszenia: ${session.distractionLabel} • Tryb ${session.mode.label.lowercase()}")
                    Text(monitoringLabel(session.monitoring))
                    TextButton({ onDetails(session.id) }) { Text("Zobacz szczegóły") }
                }
            }
        }
    }
}
@Preview(showBackground = true)
@Composable
private fun HistoryPreview() { SkupSieTheme { HistoryScreen() } }
