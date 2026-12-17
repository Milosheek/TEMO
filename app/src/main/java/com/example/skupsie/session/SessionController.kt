package com.example.skupsie.session

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.example.skupsie.data.*
import com.example.skupsie.data.local.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.util.UUID

data class RunningSession(
    val row: SessionEntity? = null, val remainingMs: Long = 0, val seconds: Long = 0,
    val monitoredSeconds: Long = 0, val count: Int = -1, val monitoring: String = "NONE",
    val warning: Boolean = false, val finished: Boolean = false, val saving: Boolean = false,
    val error: String? = null, val requestKey: String = ""
)
private data class PendingEnd(val result: String, val reason: String, val snapshot: RunningSession)

/** One process-wide owner. Only this controller mutates a running measurement. */
class SessionController(
    private val context: Context, private val dependencies: AppDependencies, private val dao: FocusDao,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
    private val motionFactory: (Context, (DetectionReading) -> Unit) -> MotionSource = { c, callback -> MotionMonitor(c, callback) }
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutex = Mutex()
    private val mutable = MutableStateFlow(RunningSession())
    val state = mutable.asStateFlow()
    private var startMs = 0L
    private var monitoredFrom: Long? = null
    private var monitor: MotionSource? = null
    private var monitorStarted = false
    private var pending: PendingEnd? = null
    private var tick: Job? = null
    private var sound = false
    private var recovered = false

    init {
        scope.launch {
            dependencies.auth.account.collect { account ->
                val row = state.value.row
                if (row != null && !state.value.finished && row.userId != account?.uid)
                    stop("Zmiana konta lub wylogowanie")
            }
        }
    }

    suspend fun recover() = mutex.withLock {
        if (recovered) return@withLock
        // Process death: persist only the last checkpoint, never extrapolate unobserved time.
        for (row in dao.activeSessions()) {
            if (row.id != state.value.row?.id) {
                dao.finishMeasured(row.userId, row.id, "INTERRUPTED",
                row.actualSeconds, row.actualMinutes, row.distractions,
                if (row.monitoring in setOf("ACTIVE", "PARTIAL", "PREPARING")) "INTERRUPTED" else row.monitoring,
                row.monitoredSeconds, "Proces lub monitorowanie przerwane. Czas z ostatniego zapisu (co 5 s).")
                if (row.userId == dependencies.auth.account.value?.uid) mutable.value = RunningSession(row = row, finished = true)
            }
        }
        recovered = true
    }

    fun requestStart(uid: String, taskId: String?, minutes: Int, strict: Boolean, sound: Boolean, requestKey: String) {
        if (dependencies.auth.account.value?.uid != uid) return
        if (state.value.requestKey == requestKey && state.value.row != null) return
        try {
            ContextCompat.startForegroundService(context, Intent(context, FocusSessionService::class.java)
                .putExtra("requestKey", requestKey).putExtra("uid", uid).putExtra("task", taskId).putExtra("minutes", minutes)
                .putExtra("strict", strict).putExtra("sound", sound))
        } catch (_: Exception) {
            mutable.value = RunningSession(error = "Nie można uruchomić sesji w tle. Wróć do aplikacji i spróbuj ponownie.")
        }
    }

    suspend fun begin(uid: String, taskId: String?, minutes: Int, strict: Boolean, playSound: Boolean, requestKey: String) {
        recover()
        mutex.withLock {
            check(dependencies.auth.account.value?.uid == uid)
            require(minutes in 1..1440)
            if (state.value.row != null && (!state.value.finished || state.value.requestKey == requestKey)) return@withLock
            val task = taskId?.takeIf { dao.task(uid, it) != null }
            val row = dao.begin(SessionEntity(UUID.randomUUID().toString(), uid, task, Instant.now().toString(),
                minutes, 0, -1, "ACTIVE", if (strict) "STRICT" else "GENTLE", "", monitoring = "PREPARING"))
            if (dependencies.auth.account.value?.uid != uid) {
                dao.finishMeasured(uid, row.id, "INTERRUPTED", 0, 0, -1, "NONE", 0, "Konto zmienione podczas uruchamiania")
                context.stopService(Intent(context, FocusSessionService::class.java))
                return@withLock
            }
            startMs = clock()
            monitoredFrom = null; pending = null; monitorStarted = false; sound = playSound
            monitor = try { motionFactory(context) { reading -> scope.launch { handle(row.id, reading) } } }
                catch (_: RuntimeException) { null }
            mutable.value = RunningSession(row, minutes * 60000L,
                monitoring = if (monitor?.available == true) "PREPARING" else "UNAVAILABLE", requestKey = requestKey)
            tick?.cancel()
            tick = scope.launch {
                var checkpoint = 0L
                while (isActive && !state.value.finished) {
                    mutex.withLock {
                        if (pending != null) persistEnd()
                        else {
                            updateTime()
                            if (state.value.row?.userId != dependencies.auth.account.value?.uid)
                                endLocked("INTERRUPTED", "Zmiana konta")
                            else if (state.value.remainingMs == 0L) endLocked("COMPLETED", "Odliczanie zakończone")
                            else {
                                val now = clock()
                                if (!monitorStarted && now - startMs >= DetectionParameters().preparationMs &&
                                    state.value.monitoring == "PREPARING") {
                                    monitorStarted = true
                                    if (monitor?.start() != true) {
                                        monitor?.stop()
                                        mutable.value = state.value.copy(monitoring = "UNAVAILABLE")
                                    }
                                }
                                if (monitorStarted && state.value.monitoring in setOf("PREPARING", "ACTIVE") &&
                                    now - (monitor?.lastSampleMs ?: now) > DetectionParameters().maxSampleGapMs) {
                                    interruptMonitoring()
                                }
                                if (now - checkpoint >= 5000) {
                                    checkpoint = now
                                    saveCheckpoint()
                                }
                            }
                        }
                    }
                    delay(250)
                }
            }
        }
    }

    private fun updateTime() {
        val s = state.value
        val duration = (s.row?.plannedMinutes ?: return) * 60000L
        val now = clock()
        val elapsed = (now - startMs).coerceIn(0, duration)
        mutable.value = s.copy(remainingMs = duration - elapsed, seconds = elapsed / 1000,
            monitoredSeconds = monitoredFrom?.let { ((now - it) / 1000).coerceAtMost(elapsed / 1000) } ?: s.monitoredSeconds)
    }
    private suspend fun handle(sessionId: String, reading: DetectionReading) = mutex.withLock {
        if (pending != null || state.value.finished || state.value.row?.id != sessionId) return@withLock
        updateTime()
        if (state.value.row?.userId != dependencies.auth.account.value?.uid) {
            endLocked("INTERRUPTED", "Zmiana konta"); return@withLock
        }
        if (state.value.remainingMs == 0L) { endLocked("COMPLETED", "Odliczanie zakończone"); return@withLock }
        if (reading.gap) { interruptMonitoring(); saveCheckpoint(); return@withLock }
        if (state.value.monitoring !in setOf("ACTIVE", "PREPARING")) return@withLock
        if (reading.phase == DetectionPhase.ARMED && monitoredFrom == null) {
            monitoredFrom = clock()
            mutable.value = state.value.copy(monitoring = "ACTIVE", count = 0)
        }
        mutable.value = state.value.copy(warning = reading.phase == DetectionPhase.LIFTED)
        if (reading.lifted) {
            mutable.value = state.value.copy(count = state.value.count.coerceAtLeast(0) + 1)
            if (sound) beep()
            if (state.value.row?.mode == "STRICT") endLocked("FAILED", "Prawdopodobne podniesienie telefonu")
            else saveCheckpoint()
        }
    }
    private fun interruptMonitoring() {
        monitor?.stop()
        monitoredFrom = null
        mutable.value = state.value.copy(monitoring = "PARTIAL", warning = false)
    }
    private suspend fun saveCheckpoint() {
        val s = state.value; val row = s.row ?: return
        try {
            dao.checkpoint(row.userId, row.id, s.seconds, (s.seconds / 60).toInt(),
                s.count, s.monitoring, s.monitoredSeconds)
            mutable.value = state.value.copy(error = null)
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { mutable.value = state.value.copy(error = "Błąd zapisu lokalnego. Ponawiam zapis.") }
    }
    suspend fun stop(reason: String = "Przerwano ręcznie") = mutex.withLock {
        if (state.value.row == null || state.value.finished) return@withLock
        if (pending == null) {
            updateTime()
            if (state.value.remainingMs == 0L) endLocked("COMPLETED", "Odliczanie zakończone")
            else endLocked("INTERRUPTED", reason)
        } else persistEnd()
    }
    private suspend fun endLocked(result: String, reason: String) {
        if (pending == null) {
            monitor?.stop()
            val s = state.value
            val monitoring = when (s.monitoring) {
                "ACTIVE" -> "COMPLETE"
                "PREPARING" -> "NONE"
                else -> s.monitoring
            }
            pending = PendingEnd(result, reason, s.copy(monitoring = monitoring, warning = false, saving = true))
            mutable.value = pending!!.snapshot
        }
        persistEnd()
    }
    private suspend fun persistEnd() {
        val end = pending ?: return; val s = end.snapshot; val row = s.row ?: return
        try {
            dao.finishMeasured(row.userId, row.id, end.result, s.seconds, (s.seconds / 60).toInt(),
                s.count, s.monitoring, s.monitoredSeconds, end.reason)
            pending = null
            mutable.value = s.copy(finished = true, saving = false, error = null)
            if (sound && end.result == "COMPLETED") beep()
            context.stopService(Intent(context, FocusSessionService::class.java))
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { mutable.value = s.copy(error = "Nie zapisano wyniku. Ponawiam zapis.") }
    }
    fun startupFailed() {
        mutable.value = state.value.copy(error = "Nie udało się uruchomić sesji. Sprawdź uprawnienia aplikacji i spróbuj ponownie.")
    }
    fun serviceStopped() {
        monitor?.stop()
        if (state.value.row != null && !state.value.finished) {
            scope.launch {
                mutex.withLock {
                    if (pending == null && !state.value.finished) {
                        updateTime()
                        mutable.value = state.value.copy(monitoring = "INTERRUPTED")
                        endLocked("INTERRUPTED", "Usługa monitorowania została zatrzymana")
                    }
                }
            }
        }
    }
    private fun beep() {
        try {
            val tone = android.media.ToneGenerator(android.media.AudioManager.STREAM_NOTIFICATION, 70)
            tone.startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 200)
            scope.launch { delay(300); tone.release() }
        } catch (_: RuntimeException) { /* Audio unavailable must not stop the session. */ }
    }
}
