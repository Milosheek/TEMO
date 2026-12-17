package com.example.skupsie.ui.tasks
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
fun TaskDetailsScreen(onStudy: () -> Unit = {}, onEdit: () -> Unit = {}, onSession: (String) -> Unit = {}) {
    val data = LocalAccountData.current
    val task = data.task(LocalSelectedTask.current)
    val sessions = data.sessions.filter { task != null && it.taskId == task.id }
    UiPage(task?.name ?: "Szczegóły zadania", task?.status?.label) {
        if (task == null) Text("Brak danych zadania.") else {
            UiCard {
                if (task.isDemo) Text("Dane demonstracyjne")
                Text(task.description)
                ValueRow("Domyślna sesja", "${task.defaultMinutes} min")
                ValueRow("Utworzono", dayLabel(task.createdAt))
                ValueRow("Czas nauki (rzeczywisty)", "${sessions.filter { !it.isDemo }.sumOf { it.actualMinutes.toLong() }} min")
            }
            PrimaryAction("Rozpocznij naukę", onStudy)
            OutlinedButton(onEdit, Modifier.fillMaxWidth()) { Text("Edytuj zadanie") }
            Text("Ostatnie sesje", style = MaterialTheme.typography.titleLarge)
            sessions.forEach { session ->
                UiCard {
                    ValueRow(dayLabel(session.startedAt) + " • " + timeLabel(session.startedAt), session.durationLabel)
                    Text("${session.result.label} • Rozproszenia: ${session.distractionLabel}")
                    if (session.isDemo) Text("Dane demonstracyjne")
                    TextButton({ onSession(session.id) }) { Text("Szczegóły sesji") }
                }
            }
        }
    }
}
@Preview(showBackground = true)
@Composable
private fun TaskDetailsPreview() { SkupSieTheme { TaskDetailsScreen() } }
