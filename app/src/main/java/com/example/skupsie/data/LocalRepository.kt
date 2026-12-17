package com.example.skupsie.data

import com.example.skupsie.BuildConfig
import com.example.skupsie.data.local.*
import kotlinx.coroutines.flow.map
import java.time.*
import java.util.UUID

class LocalRepository(private val dao: FocusDao, val uid: String, private val currentUid: () -> String?) {
    init { require(uid.isNotBlank()) }
    private fun authorize() { check(currentUid() == uid) { "Konto zostało zmienione." } }
    fun observe() = dao.observe(uid).map { rows ->
        authorize()
        AccountData(rows.tasks.filter { !it.isDemo }.map { it.model() }.sortedByDescending { it.modifiedAt },
            rows.sessions.filter { !it.isDemo }.map { it.model() }.sortedByDescending { it.startedAt })
    }
    suspend fun saveTask(id: String?, input: TaskInput) {
        authorize()
        require(validateTask(input).valid)
        val now = Instant.now().toString()
        if (id == null) dao.insertTask(TaskEntity(UUID.randomUUID().toString(), uid,
            input.name.trim(), input.description.trim(), input.minutes.toInt(), input.status.name, now, now))
        else check(dao.editTask(uid, id, input.name.trim(), input.description.trim(),
            input.minutes.toInt(), input.status.name, now) == 1) { "Zadanie już nie istnieje." }
    }
    suspend fun activeSession() = dao.active(uid).also { authorize() }
    suspend fun beginSession(taskId: String?, minutes: Int): SessionEntity {
        authorize()
        require(minutes in 1..1440)
        val elapsed = android.os.SystemClock.elapsedRealtime()
        val boot = java.lang.System.currentTimeMillis() - elapsed
        return dao.begin(SessionEntity(UUID.randomUUID().toString(), uid, taskId,
            Instant.now().toString(), minutes, 0, -1, "ACTIVE", "GENTLE", "$elapsed:$boot"))
    }
    suspend fun finishSession(row: SessionEntity, completed: Boolean, seconds: Long) {
        authorize()
        dao.finishMeasured(uid, row.id, if (completed) "COMPLETED" else "INTERRUPTED",
            seconds, (seconds / 60).toInt(), -1, "NONE", 0, "Sesja bez monitorowania")
    }
    suspend fun deleteTask(id: String) { authorize(); check(dao.deleteTask(uid, id) == 1) }
    suspend fun editNote(id: String, note: String) { authorize(); check(dao.editNote(uid, id, note) == 1) }
    suspend fun deleteSession(id: String) { authorize(); check(dao.deleteSession(uid, id) == 1) }
    suspend fun importDemo(demo: DemoRepository): Boolean {
        authorize()
        check(BuildConfig.DEBUG)
        val data = demo.load().getOrThrow()
        authorize()
        val ids = data.tasks.associate { it.id to UUID.randomUUID().toString() }
        val today = LocalDate.now(FocusDates.zone)
        val tasks = data.tasks.map { TaskEntity(ids.getValue(it.id), uid, it.name, it.description,
            it.defaultMinutes, it.status.name, Instant.now().toString(), Instant.now().toString(), true) }
        val sessions = data.sessions.mapIndexed { index, it ->
            val date = today.minusDays((index / 2).toLong()).atTime(10 + index % 2, 0)
                .atZone(FocusDates.zone).toInstant().toString()
            SessionEntity(UUID.randomUUID().toString(), uid, it.taskId?.let(ids::getValue), date,
                it.plannedMinutes, it.actualMinutes, it.distractions, it.result.name, it.mode.name, it.note, true)
        }
        return dao.importOnce(uid, tasks, sessions)
    }
}
fun TaskEntity.model() = StudyTask(id, userId, name, description, defaultMinutes.coerceIn(1, 1440),
    TaskStatus.valueOf(status), createdAt, modifiedAt, isDemo)
fun SessionEntity.model() = FocusSession(id, userId, taskId, startedAt, plannedMinutes,
    actualMinutes, distractions, SessionResult.valueOf(result), FocusMode.valueOf(mode), note, isDemo, actualSeconds, monitoring, monitoredSeconds, endReason)
