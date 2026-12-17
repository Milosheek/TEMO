package com.example.skupsie.ui.tasks
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import com.example.skupsie.ui.LocalAccountData
import com.example.skupsie.ui.OperationState
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.skupsie.ui.components.*
import com.example.skupsie.ui.theme.SkupSieTheme

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

@Composable
fun TasksScreen(onAdd: () -> Unit = {}, onEdit: (String) -> Unit = {}, onDetails: (String) -> Unit = {},
    onDelete: (String) -> Unit = {}, operation: OperationState = OperationState()) {
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    deleting?.let { id ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Usunąć zadanie?") },
            text = { Text("Historia sesji zostanie zachowana i odłączona od zadania.") },
            confirmButton = { TextButton({ onDelete(id); deleting = null }, enabled = !operation.busy) { Text("Usuń") } },
            dismissButton = { TextButton({ deleting = null }) { Text("Anuluj") } })
    }
    UiPage("Twoje zadania", "Małe kroki prowadzą do dużych efektów.") {
        PrimaryAction("+  Dodaj zadanie", onAdd)
        if (LocalAccountData.current.tasks.isEmpty()) Text("Nie masz jeszcze zadań. Dodaj pierwsze zadanie.")
        operation.message?.let { Text(it) }
        LocalAccountData.current.tasks.forEach { task ->
            val name = task.name
            val info = "${task.status.label} • ${task.defaultMinutes} min"
            UiCard {
                Text(name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (task.isDemo) Text("Dane demonstracyjne", color = MaterialTheme.colorScheme.primary)
                Text(info, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton({ onDetails(task.id) }, Modifier.weight(1f)) { Text("Szczegóły") }
                    IconButton(onClick = { onEdit(task.id) }, modifier = Modifier.semantics { contentDescription = "Edytuj: $name" }) {
                        EditDeleteIcon(false)
                    }
                    IconButton(onClick = { deleting = task.id }, enabled = !operation.busy, modifier = Modifier.semantics { contentDescription = "Usuń: $name" }) {
                        EditDeleteIcon(true)
                    }
                }
            }
        }
    }
}
@Preview(showBackground = true)
@Composable
private fun TasksPreview() { SkupSieTheme { TasksScreen() } }
