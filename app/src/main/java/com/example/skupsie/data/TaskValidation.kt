package com.example.skupsie.data

data class TaskInput(val name: String, val description: String, val minutes: String, val status: TaskStatus)
data class TaskErrors(val name: String? = null, val minutes: String? = null) {
    val valid get() = name == null && minutes == null
}
fun validateTask(input: TaskInput) = TaskErrors(
    name = if (input.name.isBlank()) "Wpisz nazwę zadania." else null,
    minutes = if (input.minutes.toIntOrNull()?.let { it in 1..1440 } == true) null else "Podaj od 1 do 1440 minut."
)
