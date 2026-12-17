package com.example.skupsie.ui.history

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.example.skupsie.data.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import com.example.skupsie.ui.*
import com.example.skupsie.ui.components.*
import com.example.skupsie.ui.theme.SkupSieTheme

@Composable
fun SessionDetailsScreen(operation: OperationState = OperationState(), onNote: (String) -> Unit = {},
    onDelete: () -> Unit = {}, onClose: () -> Unit = {}) {
    val data = LocalAccountData.current
    val session = data.session(LocalSelectedSession.current)
    var note by rememberSaveable(session?.id) { mutableStateOf(session?.note.orEmpty()) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(operation.success) { if (operation.success) onClose() }
    if (deleting) AlertDialog(onDismissRequest = { deleting = false }, title = { Text("Usunąć sesję?") },
        text = { Text("Sesja zniknie z historii, statystyk i kalendarza.") },
        confirmButton = { TextButton({ deleting = false; onDelete() }, enabled = !operation.busy) { Text("Usuń") } },
        dismissButton = { TextButton({ deleting = false }) { Text("Anuluj") } })
    UiPage("Szczegóły sesji", session?.let { dayLabel(it.startedAt) + " • " + timeLabel(it.startedAt) }) {
        if (session == null) Text("Sesja nie istnieje.") else {
            UiCard {
                Text(data.task(session.taskId)?.name ?: "Bez zadania", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (session.isDemo) Text("Dane demonstracyjne", color = MaterialTheme.colorScheme.primary)
                Text(session.result.label, color = MaterialTheme.colorScheme.primary)
                ValueRow("Planowany czas", "${session.plannedMinutes} min")
                ValueRow("Rzeczywisty czas", session.durationLabel)
                ValueRow("Rozproszenia", session.distractionLabel)
                Text(monitoringLabel(session.monitoring))
                Text("Czas monitorowania: ${session.monitoredSeconds} s")
                Text(session.endReason)
                ValueRow("Tryb", session.mode.label)
            }
            UiCard {
                Text("Notatka", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), minLines = 3,
                    enabled = !operation.busy, label = { Text("Notatka do sesji") })
                Button({ onNote(note) }, enabled = !operation.busy) { Text("Zapisz notatkę") }
            }
            operation.message?.let { Text(it) }
            if (operation.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            OutlinedButton({ deleting = true }, enabled = !operation.busy) { Text("Usuń sesję") }
        }
    }
}
@Preview(showBackground = true)
@Composable
private fun SessionDetailsPreview() { SkupSieTheme { SessionDetailsScreen() } }
