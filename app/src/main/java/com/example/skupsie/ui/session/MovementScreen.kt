package com.example.skupsie.ui.session
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.skupsie.ui.components.*
import com.example.skupsie.ui.theme.SkupSieTheme

import androidx.compose.ui.unit.sp

@Composable
fun MovementScreen(onReturn: () -> Unit = {}) {
    UiPage("Sesja skupienia") {
        Text("📳", fontSize = 80.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        Text("Telefon podniesiony", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Odłóż go i wróć do nauki.")
        UiCard {
            Text("18:35", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            ValueRow("Rozproszenia", "1")
            ValueRow("Tryb", "Łagodny")
        }
        Text("Czas nadal płynie.", color = MaterialTheme.colorScheme.primary)
        PrimaryAction("Wracam do nauki", onReturn)
    }
}
@Preview(showBackground = true)
@Composable
private fun MovementPreview() { SkupSieTheme { MovementScreen() } }
