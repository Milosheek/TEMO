package com.example.skupsie.ui.statistics

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.skupsie.data.*
import com.example.skupsie.ui.components.UiCard
import com.example.skupsie.ui.theme.SkupSieTheme
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

@Composable
fun FocusCalendar(days: Map<LocalDate, DayFocus> = emptyMap(), selectedDay: LocalDate = LocalDate.now(FocusDates.zone),
    onDay: (LocalDate) -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    val greens = listOf(colors.outlineVariant, colors.primary.copy(alpha = .25f),
        colors.primary.copy(alpha = .5f), colors.primary.copy(alpha = .75f), colors.primary)
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val today = LocalDate.now(FocusDates.zone)
    val lastWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(offset.toLong())
    val firstDay = lastWeek.minusWeeks(11)
    val monthFormat = DateTimeFormatter.ofPattern("LLL", Locale.forLanguageTag("pl"))
    UiCard {
        Text("Dni skupienia", style = MaterialTheme.typography.titleLarge)
        Text("12 tygodni • Europe/Warsaw")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton({ offset += 12 }) { Text("Wcześniej") }
            TextButton({ offset = (offset - 12).coerceAtLeast(0) }, enabled = offset > 0) { Text("Później") }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Spacer(Modifier.height(24.dp))
                listOf("Pon", "Wt", "Śr", "Czw", "Pt", "Sob", "Nd").forEach {
                    Text(it, Modifier.width(32.dp).height(24.dp), style = MaterialTheme.typography.labelSmall)
                }
            }
            repeat(12) { week ->
                val monday = firstDay.plusWeeks(week.toLong())
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (week == 0 || monday.month != monday.minusWeeks(1).month) monday.format(monthFormat) else "",
                        Modifier.width(24.dp).height(24.dp), style = MaterialTheme.typography.labelSmall)
                    repeat(7) { weekday ->
                        val date = monday.plusDays(weekday.toLong())
                        val minutes = days[date]?.minutes ?: 0
                        val level = when { minutes == 0L -> 0; minutes < 25 -> 1; minutes < 50 -> 2; minutes < 100 -> 3; else -> 4 }
                        val shape = RoundedCornerShape(4.dp)
                        Box(Modifier.size(24.dp)
                            .background(if (date == selectedDay) colors.onSurface else androidx.compose.ui.graphics.Color.Transparent, shape)
                            .padding(if (date == selectedDay) 2.dp else 0.dp)
                            .background(greens[level], shape)
                            .clickable(enabled = !date.isAfter(today)) { onDay(date) }
                            .semantics { contentDescription = "$date: $minutes minut skupienia" })
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Mniej", style = MaterialTheme.typography.labelSmall)
            greens.forEach { Box(Modifier.size(16.dp).background(it, RoundedCornerShape(3.dp))) }
            Text("Więcej", style = MaterialTheme.typography.labelSmall)
        }
        Text("0 • 1–24 • 25–49 • 50–99 • 100+ min", style = MaterialTheme.typography.bodySmall)
    }
}
@Preview(showBackground = true, widthDp = 320)
@Composable
private fun CalendarPreview() { SkupSieTheme { FocusCalendar() } }
