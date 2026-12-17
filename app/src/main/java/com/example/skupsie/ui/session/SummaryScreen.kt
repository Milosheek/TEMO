package com.example.skupsie.ui.session
import androidx.compose.runtime.*
import com.example.skupsie.data.*
import androidx.compose.material3.*
import com.example.skupsie.ui.*
import com.example.skupsie.ui.components.*
@Composable
fun SummaryScreen(onBreak: () -> Unit = {}, onHome: () -> Unit = {}) {
    val session = LocalAccountData.current.session(LocalSelectedSession.current)
    UiPage("Podsumowanie") {
        if (session != null) {
            Text(session.result.label)
            Text(session.endReason)
            Text("Rozproszenia: ${session.distractionLabel}")
            Text(monitoringLabel(session.monitoring))
            Text("Czas monitorowania: ${session.monitoredSeconds} s")
            Text(session.note)
            Text("Czas skupienia: ${session.durationLabel}")
        } else Text("Wczytywanie zapisanego wyniku…")
        PrimaryAction("Rozpocznij przerwę", onBreak)
        TextButton(onHome) { Text("Wróć do strony głównej") }
    }
}