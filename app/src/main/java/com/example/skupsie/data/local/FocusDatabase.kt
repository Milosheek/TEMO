package com.example.skupsie.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "tasks", primaryKeys = ["userId", "id"],
    indices = [Index(value = ["userId", "modifiedAt"])])
data class TaskEntity(
    val id: String, val userId: String, val name: String, val description: String,
    val defaultMinutes: Int, val status: String, val createdAt: String,
    val modifiedAt: String, val isDemo: Boolean = false
)

@Entity(tableName = "sessions", primaryKeys = ["userId", "id"],
    foreignKeys = [ForeignKey(entity = TaskEntity::class,
        parentColumns = ["userId", "id"], childColumns = ["userId", "taskId"],
        onDelete = ForeignKey.NO_ACTION)],
    indices = [Index(value = ["userId", "taskId"]), Index(value = ["userId", "startedAt"])])
data class SessionEntity(
    val id: String, val userId: String, val taskId: String?, val startedAt: String,
    val plannedMinutes: Int, val actualMinutes: Int, val distractions: Int,
    val result: String, val mode: String, val note: String, val isDemo: Boolean = false,
    @ColumnInfo(defaultValue = "0") val actualSeconds: Long = 0,
    @ColumnInfo(defaultValue = "'NONE'") val monitoring: String = "NONE",
    @ColumnInfo(defaultValue = "0") val monitoredSeconds: Long = 0,
    @ColumnInfo(defaultValue = "''") val endReason: String = ""
)

@Entity(tableName = "demo_imports")
data class DemoImportEntity(@PrimaryKey val userId: String)

data class AccountRows(
    val userId: String,
    @Relation(parentColumn = "userId", entityColumn = "userId") val tasks: List<TaskEntity>,
    @Relation(parentColumn = "userId", entityColumn = "userId") val sessions: List<SessionEntity>
)

@Dao
abstract class FocusDao {
    // Jedna transakcyjna migawka obu tabel, także dla pustego konta.
    @Transaction
    @Query("SELECT :uid AS userId")
    abstract fun observe(uid: String): Flow<AccountRows>

    @Query("SELECT * FROM tasks WHERE userId = :uid AND id = :id")
    abstract suspend fun task(uid: String, id: String): TaskEntity?
    @Query("SELECT * FROM sessions WHERE userId = :uid AND id = :id")
    abstract suspend fun session(uid: String, id: String): SessionEntity?
    @Insert
    abstract suspend fun insertTask(task: TaskEntity)
    @Insert
    abstract suspend fun insertSession(session: SessionEntity)
    @Query("SELECT * FROM sessions WHERE userId = :uid AND result = 'ACTIVE' LIMIT 1")
    abstract suspend fun active(uid: String): SessionEntity?
    @Query("UPDATE sessions SET result = :result, actualMinutes = :minutes, note = :note WHERE userId = :uid AND id = :id AND result = 'ACTIVE'")
    abstract suspend fun finish(uid: String, id: String, result: String, minutes: Int, note: String): Int
    @Query("SELECT * FROM sessions WHERE result = 'ACTIVE'")
    abstract suspend fun activeSessions(): List<SessionEntity>
    @Query("""UPDATE sessions SET actualSeconds = :seconds, actualMinutes = :minutes,
        distractions = :count, monitoring = :monitoring, monitoredSeconds = :monitored
        WHERE userId = :uid AND id = :id AND result = 'ACTIVE'""")
    abstract suspend fun checkpoint(uid: String, id: String, seconds: Long, minutes: Int,
        count: Int, monitoring: String, monitored: Long): Int
    @Query("""UPDATE sessions SET result = :result, actualSeconds = :seconds, actualMinutes = :minutes,
        distractions = :count, monitoring = :monitoring, monitoredSeconds = :monitored, endReason = :reason
        WHERE userId = :uid AND id = :id AND result = 'ACTIVE'""")
    abstract suspend fun finishMeasured(uid: String, id: String, result: String, seconds: Long,
        minutes: Int, count: Int, monitoring: String, monitored: Long, reason: String): Int
    @Transaction
    open suspend fun begin(row: SessionEntity): SessionEntity {
        return active(row.userId) ?: row.also { insertSession(it) }
    }
    @Query("""UPDATE tasks SET name = :name, description = :description,
        defaultMinutes = :minutes, status = :status, modifiedAt = :modified
        WHERE userId = :uid AND id = :id""")
    abstract suspend fun editTask(uid: String, id: String, name: String, description: String,
        minutes: Int, status: String, modified: String): Int
    @Query("UPDATE sessions SET taskId = NULL WHERE userId = :uid AND taskId = :id")
    protected abstract suspend fun detach(uid: String, id: String)
    @Query("DELETE FROM tasks WHERE userId = :uid AND id = :id")
    protected abstract suspend fun deleteTaskRow(uid: String, id: String): Int
    @Transaction
    open suspend fun deleteTask(uid: String, id: String): Int {
        // SET_NULL na kluczu złożonym wyzerowałoby również obowiązkowe UID.
        detach(uid, id)
        return deleteTaskRow(uid, id)
    }
    @Query("UPDATE sessions SET note = :note WHERE userId = :uid AND id = :id AND result != 'ACTIVE'")
    abstract suspend fun editNote(uid: String, id: String, note: String): Int
    @Query("DELETE FROM sessions WHERE userId = :uid AND id = :id AND result != 'ACTIVE'")
    abstract suspend fun deleteSession(uid: String, id: String): Int
    @Query("SELECT EXISTS(SELECT 1 FROM demo_imports WHERE userId = :uid)")
    abstract suspend fun wasImported(uid: String): Boolean
    @Insert
    abstract suspend fun markImported(marker: DemoImportEntity)
    @Transaction
    open suspend fun importOnce(uid: String, tasks: List<TaskEntity>, sessions: List<SessionEntity>): Boolean {
        require(tasks.all { it.userId == uid && it.isDemo } && sessions.all { it.userId == uid && it.isDemo })
        if (wasImported(uid)) return false
        tasks.forEach { insertTask(it) }
        sessions.forEach { insertSession(it) }
        markImported(DemoImportEntity(uid))
        return true
    }
}

@Database(entities = [TaskEntity::class, SessionEntity::class, DemoImportEntity::class],
    version = 2, exportSchema = true)
abstract class FocusDatabase : RoomDatabase() {
    abstract fun dao(): FocusDao
    companion object {
        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sessions ADD COLUMN actualSeconds INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sessions ADD COLUMN monitoring TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE sessions ADD COLUMN monitoredSeconds INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sessions ADD COLUMN endReason TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE sessions SET actualSeconds = actualMinutes * 60")
            }
        }
    }
}
