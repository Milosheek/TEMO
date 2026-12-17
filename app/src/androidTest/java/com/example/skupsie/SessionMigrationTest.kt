package com.example.skupsie

import android.content.Context
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.skupsie.data.local.FocusDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class SessionMigrationTest {
    @Test fun versionOnePreservesHistoryWithoutInventingMonitoring() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-" + UUID.randomUUID() + ".db"
        try {
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { old ->
                old.execSQL("CREATE TABLE IF NOT EXISTS `tasks` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `name` TEXT NOT NULL, `description` TEXT NOT NULL, `defaultMinutes` INTEGER NOT NULL, `status` TEXT NOT NULL, `createdAt` TEXT NOT NULL, `modifiedAt` TEXT NOT NULL, `isDemo` INTEGER NOT NULL, PRIMARY KEY(`userId`, `id`))")
                old.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_userId_modifiedAt` ON `tasks` (`userId`, `modifiedAt`)")
                old.execSQL("CREATE TABLE IF NOT EXISTS `sessions` (`id` TEXT NOT NULL, `userId` TEXT NOT NULL, `taskId` TEXT, `startedAt` TEXT NOT NULL, `plannedMinutes` INTEGER NOT NULL, `actualMinutes` INTEGER NOT NULL, `distractions` INTEGER NOT NULL, `result` TEXT NOT NULL, `mode` TEXT NOT NULL, `note` TEXT NOT NULL, `isDemo` INTEGER NOT NULL, PRIMARY KEY(`userId`, `id`), FOREIGN KEY(`userId`, `taskId`) REFERENCES `tasks`(`userId`, `id`) ON UPDATE NO ACTION ON DELETE NO ACTION )")
                old.execSQL("CREATE INDEX IF NOT EXISTS `index_sessions_userId_taskId` ON `sessions` (`userId`, `taskId`)")
                old.execSQL("CREATE INDEX IF NOT EXISTS `index_sessions_userId_startedAt` ON `sessions` (`userId`, `startedAt`)")
                old.execSQL("CREATE TABLE IF NOT EXISTS `demo_imports` (`userId` TEXT NOT NULL, PRIMARY KEY(`userId`))")
                old.execSQL("INSERT INTO tasks VALUES ('task', 'a', 'Nauka', '', 25, 'TODO', '2026-11-29T10:00:00Z', '2026-11-29T10:00:00Z', 0)")
                old.execSQL("INSERT INTO sessions VALUES ('session', 'a', 'task', '2026-11-29T10:00:00Z', 25, 25, 0, 'COMPLETED', 'GENTLE', 'Moja notatka', 0)")
                old.version = 1
            }
            val database = Room.databaseBuilder(context, FocusDatabase::class.java, name)
                .addMigrations(FocusDatabase.MIGRATION_1_2).build()
            try {
                val session = database.dao().session("a", "session")!!
                assertEquals(1500L, session.actualSeconds)
                assertEquals("NONE", session.monitoring)
                assertEquals(0L, session.monitoredSeconds)
                assertEquals("Moja notatka", session.note)
                assertNotNull(database.dao().task("a", "task"))
                database.dao().deleteTask("a", "task")
                assertNull(database.dao().session("a", "session")!!.taskId)
                assertNull(database.dao().session("b", "session"))
            } finally { database.close() }
        } finally { context.deleteDatabase(name) }
    }
}
