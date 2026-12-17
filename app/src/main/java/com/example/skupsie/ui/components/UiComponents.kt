package com.example.skupsie.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp

@Composable
fun UiPage(title: String, subtitle: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        subtitle?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        content()
    }
}

@Composable
fun UiCard(content: @Composable ColumnScope.() -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
fun PrimaryAction(label: String, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(16.dp)) {
        Text(label)
    }
}

@Composable
fun ValueRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun DemoField(label: String, initial: String = "", multiline: Boolean = false) {
    var value by rememberSaveable(initial) { mutableStateOf(initial) }
    OutlinedTextField(value, { value = it }, Modifier.fillMaxWidth(),
        label = { Text(label) }, singleLine = !multiline, minLines = if (multiline) 3 else 1,
        shape = RoundedCornerShape(16.dp))
}

@Composable
fun StreakCard() {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("🔥  7 dni z rzędu!", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Dzisiaj też znalazłeś czas.")
        }
    }
}

@Composable
fun StaticTimer(time: String, dark: Boolean = false, remainingFraction: Float = 1f) {
    val fraction = remainingFraction.coerceIn(0f, 1f)
    val animatedFraction by androidx.compose.animation.core.animateFloatAsState(
        targetValue = fraction,
        animationSpec = androidx.compose.animation.core.tween(
            durationMillis = 250,
            easing = androidx.compose.animation.core.LinearEasing
        ),
        label = "Timer remaining time"
    )
    val ink = MaterialTheme.colorScheme.primary
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.widthIn(max = 280.dp).fillMaxWidth().aspectRatio(1f),
            contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize().padding(8.dp).semantics {
                contentDescription = "Pozostały czas sesji"
                progressBarRangeInfo = androidx.compose.ui.semantics.ProgressBarRangeInfo(fraction, 0f..1f)
            }) {
                drawArc(ink.copy(alpha = .2f), 0f, 360f, false, style = Stroke(8.dp.toPx()))
                drawArc(ink, -90f, 360f * animatedFraction, false, style = Stroke(8.dp.toPx()))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(time, fontSize = 52.sp, fontWeight = FontWeight.Bold)
                Text("pozostało")
            }
        }
    }
}

@Composable
fun EditDeleteIcon(delete: Boolean) {
    val color = LocalContentColor.current
    Canvas(Modifier.size(24.dp)) {
        val u = size.width / 24
        val s = 2.dp.toPx()
        if (delete) {
            drawRect(color, Offset(6*u, 7*u), Size(12*u, 14*u), style = Stroke(s))
            drawLine(color, Offset(3*u, 5*u), Offset(21*u, 5*u), s)
            drawLine(color, Offset(9*u, 2*u), Offset(15*u, 2*u), s)
        } else {
            drawLine(color, Offset(5*u, 19*u), Offset(19*u, 5*u), 5.dp.toPx())
            drawLine(color, Offset(4*u, 22*u), Offset(21*u, 22*u), s)
        }
    }
}
