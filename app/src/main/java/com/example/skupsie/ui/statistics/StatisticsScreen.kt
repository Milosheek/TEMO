package com.example.skupsie.ui.statistics

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.tooling.preview.Preview
import com.example.skupsie.data.*
import com.example.skupsie.ui.*
import com.example.skupsie.ui.components.*
import com.example.skupsie.ui.theme.SkupSieTheme
import java.time.LocalDate

@Composable
fun StatisticsScreen() {
    val sessions = LocalAccountData.current.sessions
    val demo = false
    var selected by rememberSaveable { mutableStateOf(LocalDate.now(FocusDates.zone).toString()) }
    val stats = remember(sessions, demo) { calculateStatistics(sessions, demo) }
    val date = LocalDate.parse(selected)
    val day = stats.days[date] ?: DayFocus()
    UiPage("Twoja aktywność", "Każdy spokojny dzień ma znaczenie.") {
        UiCard {
            ValueRow("Łączny czas nauki", "${stats.minutes} min")
            ValueRow("Ukończone sesje", stats.sessions.toString())
            ValueRow("Wykryte rozproszenia", stats.distractions?.toString() ?: "Brak pomiaru")
            Text("Suma obejmuje tylko zdarzenia zarejestrowane podczas monitorowania.")
            ValueRow("Obecna seria", "${stats.current} dni")
            ValueRow("Najdłuższa seria", "${stats.longest} dni")
        }
        FocusCalendar(stats.days, date) { selected = it.toString() }
        UiCard {
            Text(dayLabel(selected), style = MaterialTheme.typography.titleLarge)
            ValueRow("Czas skupienia", "${day.minutes} min")
            ValueRow("Ukończone sesje", day.sessions.toString())
        }
        Text("Dzień zaliczony: minimum 1 ukończona sesja. Kilka sesji to jeden dzień serii. " +
            "Seria zakończona wczoraj nadal trwa. Strefa: Europe/Warsaw.", style = MaterialTheme.typography.bodySmall)
    }
}
@Preview(showBackground = true, widthDp = 320, heightDp = 800)
@Composable
private fun StatisticsPreview() { SkupSieTheme { StatisticsScreen() } }
