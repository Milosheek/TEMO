package com.example.skupsie.ui.session
import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.skupsie.ui.LocalSessionDraft
import com.example.skupsie.ui.components.*
import kotlinx.coroutines.delay
@Composable
fun BreakScreen(onSkip: () -> Unit = {}) {
    val minutes = LocalSessionDraft.current.breakMinutes
    val durationMillis = rememberSaveable { minutes * 60000L }
    val deadline = rememberSaveable { SystemClock.elapsedRealtime() + durationMillis }
    var remaining by remember { mutableLongStateOf(0) }
    var remainingFraction by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(deadline) {
        while (true) {
            val remainingMillis = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0)
            remaining = (remainingMillis + 999) / 1000
            remainingFraction = if (durationMillis > 0)
                (remainingMillis.toFloat() / durationMillis).coerceIn(0f, 1f) else 0f
            if (remaining == 0L) { onSkip(); break }
            delay(250)
        }
    }
    UiPage("Przerwa") {
        StaticTimer("%02d:%02d".format(remaining / 60, remaining % 60), remainingFraction = remainingFraction)
        PrimaryAction("Pomiń przerwę", onSkip)
    }
}