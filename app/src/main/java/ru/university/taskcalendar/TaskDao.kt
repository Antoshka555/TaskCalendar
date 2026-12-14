package ru.university.taskcalendar

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    // --- CREATE ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: Task): Long

    @Insert
    suspend fun insertAll(tasks: List<Task>)

    // --- UPDATE ---
    @Update
    suspend fun update(task: Task)

    // --- DELETE ---
    @Delete
    suspend fun delete(task: Task)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteById(id: Long)

    // --- READ ---
    @Query("SELECT * FROM tasks ORDER BY date ASC, time ASC")
    suspend fun getAll(): List<Task>

    @Query("SELECT * FROM tasks ORDER BY date ASC, time ASC")
    fun observeAll(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): Task?

    // ================= ЭТАП 8: сортировки на уровне SQL (задание 39) =================

    @Query("SELECT * FROM tasks ORDER BY date ASC, time ASC")
    fun observeAllSortedByDate(): Flow<List<Task>>

    @Query("SELECT * FROM tasks ORDER BY title COLLATE NOCASE ASC, date ASC, time ASC")
    fun observeAllSortedByTitle(): Flow<List<Task>>

    @Query("SELECT * FROM tasks ORDER BY isDone ASC, date ASC, time ASC")
    fun observeAllUnfinishedFirst(): Flow<List<Task>>

    // ================= ЭТАП 6: выборки для календаря (задание 29) =================

    @Query("SELECT * FROM tasks WHERE date = :date ORDER BY time ASC")
    suspend fun getByDate(date: String): List<Task>

    @Query("SELECT * FROM tasks WHERE date = :date ORDER BY time ASC")
    fun observeByDate(date: String): Flow<List<Task>>

    @Query("SELECT DISTINCT date FROM tasks WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC")
    suspend fun getDatesWithTasks(startDate: String, endDate: String): List<String>

    @Query("SELECT DISTINCT date FROM tasks WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC")
    fun observeDatesWithTasks(startDate: String, endDate: String): Flow<List<String>>
}