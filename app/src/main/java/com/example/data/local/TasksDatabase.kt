package com.example.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "user_tasks")
data class TaskItemEntity(
    @PrimaryKey val id: String,
    val title: String,
    val notes: String = "",
    val isCompleted: Boolean = false,
    val priority: String = "MEDIUM",
    val dueDateIso: String? = null,
    val sortOrder: Int = 0,
    val pendingSync: Boolean = true,
    val isDeleted: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "task_boards")
data class BoardStateEntity(
    @PrimaryKey val boardKey: String = "default",
    val title: String = "Lousa Chispa",
    val payloadJson: String = "{\"strokes\":[],\"notes\":[]}",
    val pendingSync: Boolean = true,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

@Dao
interface TaskItemDao {
    @Query("SELECT * FROM user_tasks WHERE isDeleted = 0 ORDER BY isCompleted ASC, updatedAtMs DESC")
    fun observeActive(): Flow<List<TaskItemEntity>>

    @Query("SELECT * FROM user_tasks WHERE isDeleted = 0 ORDER BY isCompleted ASC, updatedAtMs DESC")
    suspend fun getActive(): List<TaskItemEntity>

    @Query("SELECT * FROM user_tasks")
    suspend fun getAllIncludingDeleted(): List<TaskItemEntity>

    @Query("SELECT * FROM user_tasks WHERE pendingSync = 1")
    suspend fun getPendingSync(): List<TaskItemEntity>

    @Query("SELECT * FROM user_tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TaskItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: TaskItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tasks: List<TaskItemEntity>)

    @Update
    suspend fun update(task: TaskItemEntity)

    @Query("DELETE FROM user_tasks WHERE id = :id")
    suspend fun hardDelete(id: String)

    @Query("UPDATE user_tasks SET pendingSync = 0 WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<String>)
}

@Dao
interface BoardStateDao {
    @Query("SELECT * FROM task_boards WHERE boardKey = :key LIMIT 1")
    fun observeBoard(key: String = "default"): Flow<BoardStateEntity?>

    @Query("SELECT * FROM task_boards WHERE boardKey = :key LIMIT 1")
    suspend fun getBoard(key: String = "default"): BoardStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(board: BoardStateEntity)
}
