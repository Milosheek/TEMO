package com.example.skupsie.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import com.example.skupsie.data.AppSettings
import com.example.skupsie.ui.OperationState
import com.example.skupsie.ui.components.*
import com.example.skupsie.ui.theme.SkupSieTheme

@Composable
fun SettingsScreen(onLogout: () -> Unit = {}, darkTheme: Boolean = true,
    onDarkThemeChange: (Boolean) -> Unit = {}, settings: AppSettings = AppSettings(),
    operation: OperationState = OperationState(), onSave: (AppSettings) -> Unit = {}) {
    var study by rememberSaveable { mutableStateOf(settings.studyMinutes.toString()) }
    var pause by rememberSaveable { mutableStateOf(settings.breakMinutes.toString()) }
    var savedStudy by rememberSaveable { mutableIntStateOf(settings.studyMinutes) }
    var savedPause by rememberSaveable { mutableIntStateOf(settings.breakMinutes) }
    var sound by rememberSaveable { mutableStateOf(settings.sound) }
    fun save() {
        onSave(settings.copy(studyMinutes = savedStudy, breakMinutes = savedPause, sound = sound))
    }
    val studyValid = study.toIntOrNull()?.let { it in 1..1440 } == true
    val pauseValid = pause.toIntOrNull()?.let { it in 0..1440 } == true
    UiPage("Ustawienia", "Twój rytm skupienia") {
        UiCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ciemny motyw", Modifier.weight(1f))
                Switch(darkTheme, onDarkThemeChange, modifier = Modifier.semantics { contentDescription = "Ciemny motyw" })
            }
        }
        OutlinedTextField(study, { value ->
            study = value
            value.toIntOrNull()?.takeIf { it in 1..1440 }?.let {
                savedStudy = it
                save()
            }
        }, Modifier.fillMaxWidth(), label = { Text("Domyślny czas nauki (min)") },
            singleLine = true, isError = !studyValid,
            supportingText = { if (!studyValid) Text("Podaj od 1 do 1440 minut.") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        OutlinedTextField(pause, { value ->
            pause = value
            value.toIntOrNull()?.takeIf { it in 0..1440 }?.let {
                savedPause = it
                save()
            }
        }, Modifier.fillMaxWidth(), label = { Text("Domyślny czas przerwy (min)") },
            singleLine = true, isError = !pauseValid,
            supportingText = { if (!pauseValid) Text("Podaj od 0 do 1440 minut.") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Dźwięk ostrzeżenia i zakończenia", Modifier.weight(1f))
            Switch(sound, { sound = it; save() }, modifier = Modifier.semantics {
                contentDescription = "Dźwięk ostrzeżenia i zakończenia"
            })
        }
        operation.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Text("Dane tego konta są zapisane na tym urządzeniu. Nie są synchronizowane między telefonami.",
            style = MaterialTheme.typography.bodySmall)
        PrimaryAction("Wyloguj się", onLogout)
    }
}
@Preview(name = "Ciemny motyw", showBackground = true)
@Composable
private fun SettingsPreview() { SkupSieTheme { SettingsScreen() } }
@Preview(name = "Jasny motyw", showBackground = true)
@Composable
private fun SettingsLightPreview() { SkupSieTheme(darkTheme = false) { SettingsScreen(darkTheme = false) } }
