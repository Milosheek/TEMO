package com.example.skupsie.data

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime

// Tylko odczyt. JSON w assets nie jest bazą danych.
class DemoRepository(private val readAsset: (String) -> String) {
    suspend fun load(): Result<DemoData> = withContext(Dispatchers.IO) {
        try {
            val tasks = JsonParser.parseString(readAsset("tasks.json")).asJsonArray.map {
                val o = it.asJsonObject
                StudyTask(o.required("id"), o.required("userId"), o.required("name"),
                    o.required("description"), o.get("defaultMinutes").asInt.also { n -> require(n > 0) },
                    TaskStatus.valueOf(o.required("status")),
                    o.required("createdAt").also { date -> LocalDate.parse(date) })
            }
            val sessions = JsonParser.parseString(readAsset("sessions.json")).asJsonArray.map {
                val o = it.asJsonObject
                FocusSession(o.required("id"), o.required("userId"),
                    o.get("taskId")?.takeUnless { value -> value.isJsonNull }?.asString,
                    o.required("startedAt").also { date -> LocalDateTime.parse(date) },
                    o.get("plannedMinutes").asInt.also { n -> require(n > 0) },
                    o.get("actualMinutes").asInt.also { n -> require(n >= 0) },
                    o.get("distractions").asInt.also { n -> require(n >= 0) },
                    SessionResult.valueOf(o.required("result")), FocusMode.valueOf(o.required("mode")),
                    o.get("note")?.asString.orEmpty())
            }
            require(tasks.map { it.id }.distinct().size == tasks.size)
            require(sessions.map { it.id }.distinct().size == sessions.size)
            require(sessions.all { s -> s.taskId == null || tasks.any { it.id == s.taskId && it.userId == s.userId } })
            Result.success(DemoData(tasks, sessions))
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { Result.failure(IllegalStateException("Nie udało się odczytać danych przykładowych.")) }
    }
}
private fun JsonObject.required(name: String): String =
    get(name)?.takeUnless { it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
        ?: error("Invalid demo data")
