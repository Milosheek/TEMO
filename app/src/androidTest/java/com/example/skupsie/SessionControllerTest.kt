package com.example.skupsie

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.skupsie.data.*
import com.example.skupsie.data.local.*
import com.example.skupsie.session.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.*
import org.junit.Assert.*
import java.util.concurrent.atomic.AtomicLong

class SessionControllerTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: FocusDatabase
    private lateinit var deps: AppDependencies
    private lateinit var controller: SessionController
    private val time = AtomicLong(10000)
    private var callback: ((DetectionReading) -> Unit)? = null
    private var available = true
    private var stopped = false
    private class Auth : AuthSource {
        override val account = MutableStateFlow<Account?>(Account("a", null))
        override val configured = true
        override suspend fun login(email: String, password: String) = Unit
        override suspend fun register(email: String, password: String) = Unit
        override suspend fun reset(email: String) = Unit
        override fun logout() { account.value = null }
    }
    private lateinit var auth: Auth
    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(context, FocusDatabase::class.java).build()
        auth = Auth()
        deps = AppDependencies(context, auth, db)
        controller = SessionController(context, deps, db.dao(), clock = time::get,
            motionFactory = { _, cb ->
                callback = cb
                object : MotionSource {
                    override val available get() = this@SessionControllerTest.available
                    override val lastSampleMs get() = time.get()
                    override fun start() = available
                    override fun stop() { stopped = true }
                }
            })
    }
    @After fun cleanup() = runBlocking {
        withContext(Dispatchers.Main) { controller.stop() }
        db.close()
    }
    private suspend fun begin(strict: Boolean = false) = withContext(Dispatchers.Main) {
        controller.begin("a", null, 1, strict, false, "request")
    }
    private suspend fun emit(phase: DetectionPhase, lift: Boolean = false, gap: Boolean = false) {
        withContext(Dispatchers.Main) { callback!!(DetectionReading(phase, lift, gap)) }
    }
    private suspend fun awaitState(predicate: (RunningSession) -> Boolean) =
        withTimeout(5000) { controller.state.first(predicate) }

    @Test fun gentleCountsOnceAndCompletionWinsOverLateMovement() = runBlocking {
        begin()
        time.set(17000)
        emit(DetectionPhase.ARMED)
        awaitState { it.count == 0 }
        emit(DetectionPhase.LIFTED, true)
        awaitState { it.count == 1 }
        assertFalse(controller.state.value.finished)
        time.set(70000)
        emit(DetectionPhase.LIFTED, true)
        awaitState { it.finished }
        controller.stop()
        val rows = db.dao().observe("a").first().sessions
        assertEquals(1, rows.size)
        assertEquals("COMPLETED", rows.single().result)
        assertEquals(60L, rows.single().actualSeconds)
        assertEquals(1, rows.single().distractions)
        assertTrue(stopped)
    }
    @Test fun strictFailsAndDoesNotAcceptSecondFinish() = runBlocking {
        begin(true)
        time.set(17000); emit(DetectionPhase.ARMED)
        awaitState { it.count == 0 }
        time.set(19000); emit(DetectionPhase.LIFTED, true)
        awaitState { it.finished }
        controller.stop()
        val row = db.dao().observe("a").first().sessions.single()
        assertEquals("FAILED", row.result)
        assertEquals(1, row.distractions)
        assertEquals(9L, row.actualSeconds)
        assertEquals("COMPLETE", row.monitoring)
    }
    @Test fun missingSensorKeepsUnknownCountAndTimerWorks() = runBlocking {
        available = false
        begin(true)
        assertEquals("UNAVAILABLE", controller.state.value.monitoring)
        time.set(70000)
        awaitState { it.finished }
        val row = db.dao().observe("a").first().sessions.single()
        assertEquals(-1, row.distractions)
        assertEquals("COMPLETED", row.result)
        assertEquals(0L, row.monitoredSeconds)
    }
    @Test fun accountChangeStopsResourcesAndKeepsOwner() = runBlocking {
        begin()
        time.set(17000); emit(DetectionPhase.ARMED)
        awaitState { it.count == 0 }
        auth.account.value = Account("b", null)
        awaitState { it.finished }
        assertTrue(stopped)
        assertEquals("INTERRUPTED", db.dao().observe("a").first().sessions.single().result)
        assertTrue(db.dao().observe("b").first().sessions.isEmpty())
    }
    @Test fun interruptedMonitoringDoesNotPretendCompleteCoverage() = runBlocking {
        begin()
        time.set(17000); emit(DetectionPhase.ARMED)
        awaitState { it.count == 0 }
        time.set(20000); emit(DetectionPhase.SETTLING, gap = true)
        awaitState { it.monitoring == "PARTIAL" }
        assertTrue(stopped)
        time.set(70000)
        awaitState { it.finished }
        assertEquals("PARTIAL", db.dao().observe("a").first().sessions.single().monitoring)
    }
    @Test fun recoveryUsesCheckpointInsteadOfElapsedWallTime() = runBlocking {
        val row = SessionEntity("lost", "a", null, "2026-11-30T10:00:00Z",
            25, 1, 2, "ACTIVE", "STRICT", "", actualSeconds = 75,
            monitoring = "ACTIVE", monitoredSeconds = 68)
        db.dao().insertSession(row)
        controller.recover()
        val saved = db.dao().session("a", "lost")!!
        assertEquals("INTERRUPTED", saved.result)
        assertEquals("INTERRUPTED", saved.monitoring)
        assertEquals(75L, saved.actualSeconds)
        assertEquals(2, saved.distractions)
    }
    @Test fun repeatedStartKeepsOneSession() = runBlocking {
        begin()
        begin()
        assertEquals(1, db.dao().observe("a").first().sessions.size)
    }
}
