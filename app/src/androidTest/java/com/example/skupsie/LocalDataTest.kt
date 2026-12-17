package com.example.skupsie

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.skupsie.data.*
import com.example.skupsie.data.local.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class LocalDataTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: FocusDatabase
    private lateinit var name: String
    @Before fun setup() {
        name = "test-" + UUID.randomUUID() + ".db"
        db = Room.databaseBuilder(context, FocusDatabase::class.java, name).build()
    }
    @After fun cleanup() { db.close(); context.deleteDatabase(name) }
    private fun task(uid: String, id: String = "same") = TaskEntity(id, uid, "SQL", "", 25, "TODO",
        "2026-11-19T10:00:00Z", "2026-11-19T10:00:00Z")
    private fun session(uid: String, taskId: String? = "same") = SessionEntity("s", uid, taskId,
        "2026-11-19T10:00:00Z", 25, 25, 0, "COMPLETED", "GENTLE", "")
    @Test fun crudPersistsAndEveryQueryIsScoped() = runBlocking {
        val a = LocalRepository(db.dao(), "a") { "a" }
        val b = LocalRepository(db.dao(), "b") { "b" }
        a.saveTask(null, TaskInput("Nauka", "Opis", "35", TaskStatus.TODO))
        val id = a.observe().first().tasks.single().id
        assertTrue(b.observe().first().tasks.isEmpty())
        a.saveTask(id, TaskInput("Nowa nazwa", "Zmieniony", "45", TaskStatus.ACTIVE))
        assertEquals("Nowa nazwa", a.observe().first().task(id)?.name)
        assertEquals(0, db.dao().editTask("b", id, "atak", "", 1, "DONE", "now"))
        assertNull(db.dao().task("b", id))
        assertEquals(0, db.dao().deleteTask("b", id))
        db.close()
        db = Room.databaseBuilder(context, FocusDatabase::class.java, name).build()
        assertEquals(45, db.dao().task("a", id)?.defaultMinutes)
        assertEquals(1, db.dao().deleteTask("a", id))
        assertTrue(db.dao().observe("a").first().tasks.isEmpty())
    }
    @Test fun deleteDetachesSessionsAndCompositeForeignKeyProtectsAccounts() = runBlocking {
        db.dao().insertTask(task("a")); db.dao().insertTask(task("b"))
        db.dao().insertSession(session("a")); db.dao().insertSession(session("b"))
        db.dao().deleteTask("a", "same")
        assertNull(db.dao().session("a", "s")!!.taskId)
        assertEquals("same", db.dao().session("b", "s")!!.taskId)
        assertEquals(0, db.dao().editNote("c", "s", "wrong"))
        db.dao().editNote("a", "s", "notatka")
        assertEquals("notatka", db.dao().session("a", "s")?.note)
        assertEquals(0, db.dao().deleteSession("c", "s"))
        db.dao().deleteSession("a", "s")
        assertNotNull(db.dao().session("b", "s"))
        try {
            db.dao().insertSession(session("c"))
            fail("Foreign key should reject cross-account task")
        } catch (_: android.database.sqlite.SQLiteConstraintException) { }
    }
    @Test fun importIsAtomicAndOnceEvenAfterRowsAreRemoved() = runBlocking {
        val tasks = listOf(task("a").copy(isDemo = true))
        val sessions = listOf(session("a").copy(isDemo = true))
        assertTrue(db.dao().importOnce("a", tasks, sessions))
        assertFalse(db.dao().importOnce("a", tasks, sessions))
        db.dao().deleteSession("a", "s"); db.dao().deleteTask("a", "same")
        assertFalse(db.dao().importOnce("a", tasks, sessions))
        assertTrue(db.dao().observe("a").first().sessions.isEmpty())
        assertTrue(db.dao().importOnce("b", listOf(task("b").copy(isDemo = true)), listOf(session("b").copy(isDemo = true))))
        db.close(); db = Room.databaseBuilder(context, FocusDatabase::class.java, name).build()
        assertTrue(db.dao().wasImported("a"))
    }
    @Test fun twoObserversSeeSameChangeAndLogoutRejectsOldRepository() = runBlocking {
        var uid: String? = "a"
        val repository = LocalRepository(db.dao(), "a") { uid }
        val first = async { withTimeout(5000) { repository.observe().first { it.tasks.isNotEmpty() } } }
        val second = async { withTimeout(5000) { repository.observe().first { it.tasks.isNotEmpty() } } }
        repository.saveTask(null, TaskInput("Offline", "", "25", TaskStatus.TODO))
        assertEquals(first.await().tasks, second.await().tasks)
        uid = null
        try { repository.saveTask(null, TaskInput("No", "", "25", TaskStatus.TODO)); fail("logged out") }
        catch (_: IllegalStateException) { }
        assertEquals(1, db.dao().observe("a").first().tasks.size)
    }
    @Test fun datastorePersistsPreferencesPerUid() = runBlocking {
        val a = UUID.randomUUID().toString(); val b = UUID.randomUUID().toString()
        val repository = SettingsRepository(context)
        val settings = AppSettings(45, 10, true, false)
        repository.save(a, settings)
        assertEquals(settings, SettingsRepository(context).observe(a).first())
        assertEquals(AppSettings(), repository.observe(b).first())
    }
    @Test fun activeSessionAndCompletionAreIdempotent() = runBlocking {
        val repository = LocalRepository(db.dao(), "a") { "a" }
        val first = repository.beginSession(null, 1)
        val duplicate = repository.beginSession(null, 10)
        assertEquals(first.id, duplicate.id)
        db.close()
        db = Room.databaseBuilder(context, FocusDatabase::class.java, name).build()
        val restored = LocalRepository(db.dao(), "a") { "a" }
        assertEquals(first.id, restored.activeSession()?.id)
        restored.finishSession(first, true, 60)
        restored.finishSession(first, false, 15)
        val rows = restored.observe().first().sessions
        assertEquals(1, rows.size)
        assertEquals(SessionResult.COMPLETED, rows.single().result)
        assertEquals(1, rows.single().actualMinutes)
        assertNull(restored.activeSession())
    }
}
