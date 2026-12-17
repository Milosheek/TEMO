package com.example.skupsie.ui.tasks

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.skupsie.data.*
import com.example.skupsie.ui.*
import com.example.skupsie.ui.components.*
import com.example.skupsie.ui.theme.SkupSieTheme

@Composable
fun TaskFormScreen(editing: Boolean = false, onClose: () -> Unit = {},
    operation: OperationState = OperationState(), onSave: (TaskInput) -> Unit = {},
    defaultMinutes: Int = 25) {
    val task = LocalAccountData.current.task(LocalSelectedTask.current)
    var name by rememberSaveable { mutableStateOf(if (editing) task?.name.orEmpty() else "") }
    var description by rememberSaveable { mutableStateOf(if (editing) task?.description.orEmpty() else "") }
    var minutes by rememberSaveable { mutableStateOf((if (editing) task?.defaultMinutes ?: defaultMinutes else defaultMinutes).toString()) }
    var status by rememberSaveable { mutableStateOf(if (editing) task?.status ?: TaskStatus.TODO else TaskStatus.TODO) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val input = TaskInput(name, description, minutes, status)
    val errors = if (submitted) validateTask(input) else TaskErrors()
    LaunchedEffect(operation.success) { if (operation.success) onClose() }
    UiPage(if (editing) "Edytuj zadanie" else "Nowe zadanie") {
        if (editing && task == null) {
            Text("Zadanie już nie istnieje.")
            OutlinedButton(onClose) { Text("Wróć") }
        } else {
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Nazwa") },
                singleLine = true, enabled = !operation.busy, isError = errors.name != null,
                supportingText = errors.name?.let { { Text(it) } })
            OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth(), label = { Text("Opis") },
                minLines = 3, enabled = !operation.busy)
            OutlinedTextField(minutes, { minutes = it }, Modifier.fillMaxWidth(), label = { Text("Czas nauki (min)") },
                singleLine = true, enabled = !operation.busy, isError = errors.minutes != null,
                supportingText = errors.minutes?.let { { Text(it) } }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Text("Status", style = MaterialTheme.typography.titleMedium)
            TaskStatus.entries.forEach { value ->
                FilterChip(status == value, { status = value }, label = { Text(value.label) }, enabled = !operation.busy)
            }
            operation.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (operation.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Button({ submitted = true; if (validateTask(input).valid) onSave(input) },
                Modifier.fillMaxWidth().heightIn(min = 56.dp), enabled = !operation.busy && !operation.success) { Text("Zapisz") }
            OutlinedButton(onClose, Modifier.fillMaxWidth(), enabled = !operation.busy) { Text("Anuluj") }
        }
    }
}
@Preview(showBackground = true)
@Composable
private fun AddTaskPreview() { SkupSieTheme { TaskFormScreen() } }
@Preview(showBackground = true)
@Composable
private fun EditTaskPreview() { SkupSieTheme { TaskFormScreen(editing = true) } }
