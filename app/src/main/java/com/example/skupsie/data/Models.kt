package com.example.skupsie.data

enum class TaskStatus(val label: String) { TODO("Do zrobienia"), ACTIVE("W trakcie"), DONE("Ukończone") }
enum class SessionResult(val label: String) { COMPLETED("Ukończona"), FAILED("Nieudana"), INTERRUPTED("Przerwana"), ACTIVE("W trakcie") }
enum class FocusMode(val label: String) { GENTLE("Łagodny"), STRICT("Rygorystyczny") }

data class StudyTask(
    val id: String, val userId: String, val name: String, val description: String,
    val defaultMinutes: Int, val status: TaskStatus, val createdAt: String,
    val modifiedAt: String = createdAt, val isDemo: Boolean = false
)
data class FocusSession(
    val id: String, val userId: String, val taskId: String?, val startedAt: String,
    val plannedMinutes: Int, val actualMinutes: Int, val distractions: Int,
    val result: SessionResult, val mode: FocusMode, val note: String, val isDemo: Boolean = false,
    val actualSeconds: Long = actualMinutes * 60L, val monitoring: String = "NONE",
    val monitoredSeconds: Long = 0, val endReason: String = ""
)
data class Quote(
    val original: String, val polish: String? = null, val author: String,
    val source: String = "ZenQuotes", val sourceUrl: String = "https://zenquotes.io/",
    val fetchedAt: Long = System.currentTimeMillis()
)
data class AccountData(val tasks: List<StudyTask> = emptyList(), val sessions: List<FocusSession> = emptyList()) {
    fun task(id: String?) = tasks.firstOrNull { it.id == id }
    fun session(id: String?) = sessions.firstOrNull { it.id == id }
}

// Tylko importer starego formatu assets używa tej nazwy.
typealias DemoData = AccountData

val FocusSession.durationLabel: String get() = "${actualSeconds / 60} min ${actualSeconds % 60} s"
val FocusSession.hasMeasurement: Boolean get() =
    distractions >= 0 && monitoring in setOf("ACTIVE", "COMPLETE", "PARTIAL", "INTERRUPTED")
val FocusSession.distractionLabel: String get() =
    if (hasMeasurement)
        "$distractions" + if (monitoring in setOf("PARTIAL", "INTERRUPTED")) " (niepełny pomiar)" else ""
    else "Brak pomiaru"
fun monitoringLabel(value: String): String = when (value) {
    "PREPARING" -> "Odłóż telefon — oczekiwanie na stabilizację"
    "ACTIVE" -> "Monitorowanie aktywne"
    "COMPLETE" -> "Monitorowano po stabilizacji"
    "PARTIAL", "INTERRUPTED" -> "Monitorowanie przerwane — wynik niepełny"
    "UNAVAILABLE" -> "Brak sensora lub dostępu — tylko timer"
    else -> "Brak pomiaru"
}
