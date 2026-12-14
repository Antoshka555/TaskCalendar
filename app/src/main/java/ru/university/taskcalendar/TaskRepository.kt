package ru.university.taskcalendar

import kotlinx.coroutines.flow.Flow

/**
 * Единственное место, где приложение общается с TaskDao.
 */
class TaskRepository(private val taskDao: TaskDao) {

    /** «Живой» список всех задач. */
    val tasks: Flow<List<Task>> = taskDao.observeAll()

    // --- CREATE ---
    suspend fun addTask(task: Task): Long = taskDao.insert(task)

    suspend fun addAll(tasks: List<Task>) = taskDao.insertAll(tasks)

    // --- UPDATE ---
    suspend fun updateTask(task: Task) = taskDao.update(task)

    // --- DELETE ---
    suspend fun deleteTask(task: Task) = taskDao.delete(task)

    suspend fun deleteById(id: Long) = taskDao.deleteById(id)

    // --- READ ---
    suspend fun getAll(): List<Task> = taskDao.getAll()

    suspend fun getById(id: Long): Task? = taskDao.getById(id)

    // --- READ для календаря ---
    suspend fun getByDate(date: String): List<Task> = taskDao.getByDate(date)

    fun observeByDate(date: String): Flow<List<Task>> = taskDao.observeByDate(date)

    suspend fun getDatesWithTasks(startDate: String, endDate: String): List<String> =
        taskDao.getDatesWithTasks(startDate, endDate)

    fun observeDatesWithTasks(startDate: String, endDate: String): Flow<List<String>> =
        taskDao.observeDatesWithTasks(startDate, endDate)

    // --- Этап 8: выборка с нужной сортировкой (задание 39) ---
    fun observeSorted(mode: SortMode): Flow<List<Task>> = when (mode) {
        SortMode.DATE -> taskDao.observeAllSortedByDate()
        SortMode.TITLE -> taskDao.observeAllSortedByTitle()
        SortMode.UNFINISHED_FIRST -> taskDao.observeAllUnfinishedFirst()
    }
}