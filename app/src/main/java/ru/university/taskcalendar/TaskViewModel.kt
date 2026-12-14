package ru.university.taskcalendar

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * ViewModel — слой логики экранов.
 * Activity не знает ни про TaskDao, ни про AppDatabase — только про ViewModel.
 */
class TaskViewModel(application: Application) : AndroidViewModel(application) {

    private val tag = "TaskViewModel"

    private val repository = TaskRepository(
        AppDatabase.getInstance(application).taskDao()
    )

    // ---------- СПИСОК ЗАДАЧ (главный экран) ----------

    /** Flow из Room → LiveData. UI сам получает обновления при любом изменении БД. */
    val tasks: LiveData<List<Task>> = repository.tasks.asLiveData()

    // ---------- ФОРМА (создание / редактирование) ----------

    private val _selectedTask = MutableLiveData<Task?>()
    val selectedTask: LiveData<Task?> = _selectedTask

    /** Сигнал: задача сохранена (создана или обновлена), форму можно закрывать. */
    private val _taskSaved = MutableLiveData<Boolean>()
    val taskSaved: LiveData<Boolean> = _taskSaved

    /** Сигнал: задача удалена из формы редактирования. */
    private val _taskDeleted = MutableLiveData<Boolean>()
    val taskDeleted: LiveData<Boolean> = _taskDeleted

    /** Сигнал: задача не найдена (например, уже удалена), экран закрываем. */
    private val _closeScreen = MutableLiveData<Boolean>()
    val closeScreen: LiveData<Boolean> = _closeScreen

    /**
     * Задача, которая сейчас редактируется.
     * Нужна, чтобы при сохранении через updateTask не потерять её isDone.
     * Живёт в ViewModel — значит, переживает поворот экрана.
     */
    var editingTask: Task? = null

    /**
     * Флаг: поля формы уже заполнены данными задачи.
     * Защищает от повторной «перезаписи» полей при повороте экрана,
     * когда LiveData ещё раз отдаёт последнее значение.
     */
    var formPrefilled: Boolean = false

    // ---------- CRUD ----------

    fun addTask(task: Task) {
        viewModelScope.launch {
            val id = withContext(Dispatchers.IO) { repository.addTask(task) }
            Log.d(tag, "addTask: вставлена задача id=$id title='${task.title}'")
            _taskSaved.value = true
        }
    }

    fun updateTask(task: Task) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.updateTask(task) }
            Log.d(tag, "updateTask: обновлена задача id=${task.id} title='${task.title}'")
            editingTask = task
            _selectedTask.value = task
            _taskSaved.value = true
        }
    }

    /** Удаление задачи (со свайпа в списке). */
    fun deleteTask(task: Task) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.deleteTask(task) }
            Log.d(tag, "deleteTask: удалена задача id=${task.id} title='${task.title}'")
            if (editingTask?.id == task.id) editingTask = null
        }
    }

    /**
     * Удаление из формы редактирования:
     * удаляем, чистим состояние и сообщаем экрану, что можно закрываться.
     */
    fun deleteEditingTask() {
        val task = editingTask ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.deleteById(task.id) }
            Log.d(tag, "deleteEditingTask: удалена задача id=${task.id} title='${task.title}'")
            editingTask = null
            formPrefilled = false
            _taskDeleted.value = true
        }
    }

    /** Загружает задачу по id для заполнения формы в режиме редактирования. */
    fun loadTask(id: Long) {
        viewModelScope.launch {
            val task = withContext(Dispatchers.IO) { repository.getById(id) }
            Log.d(tag, "loadTask: id=$id, найдена=${task != null}")
            if (task == null) {
                _closeScreen.value = true
            } else {
                editingTask = task
                _selectedTask.value = task
            }
        }
    }

    // ---------- Наполнение БД при первом запуске ----------

    private var seedStarted = false

    fun seedIfEmptyOnce() {
        if (seedStarted) {
            Log.d(tag, "seedIfEmptyOnce: уже выполнялось, пропускаем")
            return
        }
        seedStarted = true

        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val existing = repository.getAll()
                Log.d(tag, "Проверка БД: найдено ${existing.size} задач")

                if (existing.isEmpty()) {
                    val app = getApplication<Application>()
                    val seed = listOf(
                        Task(
                            title = app.getString(R.string.task_1_title),
                            description = app.getString(R.string.task_1_desc),
                            date = "2026-05-01", time = "09:00"
                        ),
                        Task(
                            title = app.getString(R.string.task_2_title),
                            description = app.getString(R.string.task_2_desc),
                            date = "2026-05-02", time = "07:30", isDone = true
                        ),
                        Task(
                            title = app.getString(R.string.task_3_title),
                            description = app.getString(R.string.task_3_desc),
                            date = "2026-05-03", time = "19:00"
                        ),
                        Task(
                            title = app.getString(R.string.task_4_title),
                            description = app.getString(R.string.task_4_desc),
                            date = "2026-05-04", time = "20:00", isDone = true
                        ),
                        Task(
                            title = app.getString(R.string.task_5_title),
                            description = app.getString(R.string.task_5_desc),
                            date = "2026-05-05", time = "12:00"
                        )
                    )
                    repository.addAll(seed)
                    Log.d(tag, "Вставлено ${seed.size} стартовых задач")
                }
            }
        }
    }
}