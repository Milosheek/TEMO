package com.example.skupsie.ui.session

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.skupsie.ui.theme.SkupSieTheme
import com.example.skupsie.ui.LocalAccountData
import com.example.skupsie.ui.SessionDraft

// Dane z Room; konfiguracja sesji należy do wspólnego stanu nawigacji.

@Composable
fun NewSessionScreen(
    modifier: Modifier = Modifier,
    onStart: () -> Unit = {},
    onTab: (Int) -> Unit = {},
    onSettings: () -> Unit = {},
    draft: SessionDraft = SessionDraft(),
    onDraftChange: (SessionDraft) -> Unit = {},
    streak: Int = 0
) {
    val tasks = LocalAccountData.current.tasks
    val studyMinutes = draft.studyMinutes
    val breakMinutes = draft.breakMinutes
    val selectedTask = tasks.firstOrNull { it.id == draft.taskId }?.name ?: "Bez zadania"
    val strictMode = draft.strict
    var taskMenuExpanded by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.background) {
                listOf("Sesja", "Zadania", "Historia", "Statystyki").forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = index == 0,
                        onClick = { onTab(index) },
                        icon = { NavigationIcon(index) },
                        label = { Text(label, maxLines = 1) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "🌱 SkupSię",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(onSettings) { Text("Ustawienia") }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "Czas na skupienie.",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    // Seria wyłącznie z rzeczywistych ukończonych sesji.
                    Text(
                        "🔥 $streak",
                        modifier = Modifier.clearAndSetSemantics {
                            contentDescription = "$streak dni z rzędu"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Text("Nowa sesja", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            SessionCard {
                Text("Czas nauki", style = MaterialTheme.typography.labelLarge)
                Text("$studyMinutes min", style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold)
                MinuteChoices(
                    values = listOf(1, 15, 25, 45, 60),
                    selected = studyMinutes,
                    onSelect = { onDraftChange(draft.copy(studyMinutes = it)) }
                )
            }

            SessionCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Przerwa", style = MaterialTheme.typography.labelLarge)
                    Text("$breakMinutes min", fontWeight = FontWeight.Bold)
                }
                MinuteChoices(
                    values = listOf(0, 5, 10, 15),
                    selected = breakMinutes,
                    onSelect = { onDraftChange(draft.copy(breakMinutes = it)) }
                )
            }


            Text("Tryb skupienia", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilterChip(!strictMode, { onDraftChange(draft.copy(strict = false)) }, label = { Text("Zwykły") })
                FilterChip(strictMode, { onDraftChange(draft.copy(strict = true)) }, label = { Text("Rygorystyczny") })
            }
            Text(if (strictMode) "Potwierdzone prawdopodobne podniesienie kończy sesję jako nieudaną."
                else "Prawdopodobne podniesienie zwiększa licznik; timer działa dalej.")
            Box {
                OutlinedCard(
                    onClick = { taskMenuExpanded = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Zadanie", style = MaterialTheme.typography.labelLarge)
                            Text(selectedTask, style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold)
                        }
                        Text("⌄", fontSize = 24.sp, color = MaterialTheme.colorScheme.primary)
                    }
                }
                DropdownMenu(expanded = taskMenuExpanded, onDismissRequest = { taskMenuExpanded = false }) {
                    DropdownMenuItem(text = { Text("Bez zadania") }, onClick = {
                        onDraftChange(draft.copy(taskId = null)); taskMenuExpanded = false
                    })
                    tasks.forEach { task ->
                        DropdownMenuItem(text = { Text(task.name + if (task.isDemo) " • DEMO" else "") }, onClick = {
                            onDraftChange(draft.copy(taskId = task.id, studyMinutes = task.defaultMinutes))
                            taskMenuExpanded = false
                        })
                    }
                }
            }

            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("▶  Rozpocznij sesję", style = MaterialTheme.typography.titleMedium)
            }
        }
    }

}

@Composable
private fun SessionCard(content: @Composable ColumnScope.() -> Unit) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

@Composable
private fun MinuteChoices(values: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEach { minutes ->
            FilterChip(
                selected = selected == minutes,
                onClick = { onSelect(minutes) },
                label = { Text("$minutes") },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            )
        }
    }
}

// Proste ikony wektorowe bez dodatkowej biblioteki ikon.
@Composable
internal fun NavigationIcon(index: Int) {
    val color = LocalContentColor.current
    Canvas(Modifier.size(24.dp)) {
        val unit = size.width / 24f
        fun point(x: Float, y: Float) = Offset(x * unit, y * unit)
        val stroke = 1.8.dp.toPx()
        when (index) {
            0 -> {
                val house = Path().apply {
                    moveTo(3 * unit, 11 * unit)
                    lineTo(12 * unit, 3 * unit)
                    lineTo(21 * unit, 11 * unit)
                    lineTo(19 * unit, 11 * unit)
                    lineTo(19 * unit, 21 * unit)
                    lineTo(14 * unit, 21 * unit)
                    lineTo(14 * unit, 15 * unit)
                    lineTo(10 * unit, 15 * unit)
                    lineTo(10 * unit, 21 * unit)
                    lineTo(5 * unit, 21 * unit)
                    lineTo(5 * unit, 11 * unit)
                    close()
                }
                drawPath(house, color, style = Stroke(stroke))
            }
            1 -> listOf(6f, 12f, 18f).forEach { y ->
                drawCircle(color, unit, point(4f, y))
                drawLine(color, point(9f, y), point(21f, y), stroke)
            }
            2 -> {
                drawCircle(color, 9 * unit, style = Stroke(stroke))
                drawLine(color, center, point(12f, 6f), stroke)
                drawLine(color, center, point(17f, 15f), stroke)
            }
            3 -> listOf(5f, 10f, 15f, 20f).forEachIndexed { i, x ->
                drawLine(color, point(x, 21f), point(x, 15f - i * 4), stroke)
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 393, heightDp = 900)
@Preview(name = "Mały telefon", showBackground = true, widthDp = 320, heightDp = 640)
@Composable
private fun NewSessionScreenPreview() {
    SkupSieTheme { NewSessionScreen() }
}
