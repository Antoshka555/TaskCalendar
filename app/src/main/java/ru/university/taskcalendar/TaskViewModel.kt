package ru.university.taskcalendar

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.asFlow
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth

class TaskViewModel(application: Application) : AndroidViewModel(application) {

    private val tag = "TaskViewModel"

    private val repository = TaskRepository(
        AppDatabase.getInstance(application).taskDao()
    )

    // ================= СПИСОК ВСЕХ ЗАДАЧ: ПОИСК + СОРТИРОВКА (этап 8) =================

    /** Текст поиска (фильтрация в реальном времени по SearchView). */
    private val _searchQuery = MutableLiveData("")
    val searchQuery: LiveData<String> = _searchQuery

    /**
     * Итоговый список для экрана «Все задачи».
     *
     * Цепочка:
     *   SettingsManager.sortMode (LiveData)
     *     → flatMapLatest → repository.observeSorted(mode) → @Query с нужным ORDER BY
     *     → combine с текстом поиска → фильтрация по названию/описанию
     *     → asLiveData() → observe() в MainActivity
     *
     * Сортировка выполняется на уровне SQL (DAO), поиск — поверх результата.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val filteredTasks: LiveData<List<Task>> =
        SettingsManager.sortMode.asFlow()
            .flatMapLatest { mode ->
                Log.d(tag, "sortMode=$mode → запрос в DAO")
                repository.observeSorted(mode)
            }
            .combine(_searchQuery.asFlow()) { list, query ->
                filterByQuery(list, query)
            }
            .asLiveData()

    fun setSearchQuery(query: String) {
        if ((_searchQuery.value ?: "") != query) {
            _searchQuery.value = query
        }
    }

    private fun filterByQuery(list: List<Task>, query: String): List<Task> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return list
        return list.filter {
            it.title.lowercase().contains(q) || it.description.lowercase().contains(q)
        }
    }

    // ================= ФОРМА (создание / редактирование) =================

    private val _selectedTask = MutableLiveData<Task?>()
    val selectedTask: LiveData<Task?> = _selectedTask

    private val _taskSaved = MutableLiveData<Boolean>()
    val taskSaved: LiveData<Boolean> = _taskSaved

    private val _taskDeleted = MutableLiveData<Boolean>()
    val taskDeleted: LiveData<Boolean> = _taskDeleted

    private val _closeScreen = MutableLiveData<Boolean>()
    val closeScreen: LiveData<Boolean> = _closeScreen

    var editingTask: Task? = null
    var formPrefilled: Boolean = false

    // ================= КАЛЕНДАРЬ =================

    private val _displayedMonth = MutableLiveData(YearMonth.now())
    val displayedMonth: LiveData<YearMonth> = _displayedMonth

    private val _selectedDate = MutableLiveData(DateFormats.toDbDate(LocalDate.now()))
    val selectedDate: LiveData<String> = _selectedDate

    private val _datesWithTasks = MutableLiveData<Set<String>>(emptySet())
    val datesWithTasks: LiveData<Set<String>> = _datesWithTasks

    private val _calendarCells = MutableLiveData<List<CalendarDay>>(emptyList())
    val calendarCells: LiveData<List<CalendarDay>> = _calendarCells

    private val _tasksForDay = MutableLiveData<List<Task>>(emptyList())
    val tasksForDay: LiveData<List<Task>> = _tasksForDay

    private var calendarStarted = false
    private var currentSort: SortMode = SettingsManager.getSortMode()

    init {
        // Смена сортировки → пересчёт списка задач выбранного дня в календаре
        viewModelScope.launch {
            SettingsManager.sortMode.asFlow().collect { sort ->
                currentSort = sort
                if (calendarStarted) refreshCalendarInternal()
            }
        }

        // Любое изменение таблицы tasks → пересчёт календаря
        viewModelScope.launch {
            repository.tasks.collect { all ->
                if (calendarStarted) {
                    Log.d(tag, "collect: БД изменилась (${all.size} задач) → пересчёт календаря")
                    refreshCalendarInternal()
                }
            }
        }
    }

    // ================= CRUD + напоминания =================

    fun addTask(task: Task) {
        viewModelScope.launch {
            val id = withContext(Dispatchers.IO) { repository.addTask(task) }
            Log.d(tag, "addTask: вставлена задача id=$id title='${task.title}'")

            val saved = task.copy(id = id)
            val scheduled = ReminderScheduler.schedule(getApplication(), saved)
            Log.d(tag, "addTask: напоминание запланировано=$scheduled на ${saved.date} ${saved.time}")

            _taskSaved.value = true
        }
    }

    fun updateTask(task: Task) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.updateTask(task) }
            Log.d(tag, "updateTask: обновлена задача id=${task.id} title='${task.title}'")

            val scheduled = ReminderScheduler.schedule(getApplication(), task)
            Log.d(tag, "updateTask: напоминание переставлено=$scheduled на ${task.date} ${task.time}")

            editingTask = task
            _selectedTask.value = task
            _taskSaved.value = true
        }
    }
    /** Переключение статуса «выполнено / не выполнено» (из карточки в списке). */
    fun toggleDone(task: Task) {
        updateTask(task.copy(isDone = !task.isDone))
    }
    fun deleteTask(task: Task) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.deleteTask(task) }
            ReminderScheduler.cancel(getApplication(), task.id)
            Log.d(tag, "deleteTask: удалена задача id=${task.id}, напоминание отменено")
            if (editingTask?.id == task.id) editingTask = null
        }
    }

    fun deleteEditingTask() {
        val task = editingTask ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.deleteById(task.id) }
            ReminderScheduler.cancel(getApplication(), task.id)
            Log.d(tag, "deleteEditingTask: удалена задача id=${task.id}, напоминание отменено")
            editingTask = null
            formPrefilled = false
            _taskDeleted.value = true
        }
    }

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

    // ================= Методы для календаря =================

    suspend fun getTasksByDate(date: String): List<Task> =
        withContext(Dispatchers.IO) { repository.getByDate(date) }

    suspend fun getDatesWithTasks(startDate: String, endDate: String): List<String> =
        withContext(Dispatchers.IO) { repository.getDatesWithTasks(startDate, endDate) }

    fun startCalendar() {
        if (calendarStarted) return
        calendarStarted = true
        refreshCalendar()
    }

    fun refreshCalendar() {
        viewModelScope.launch { refreshCalendarInternal() }
    }

    fun selectDate(isoDate: String) {
        if (_selectedDate.value == isoDate) return
        _selectedDate.value = isoDate
        refreshCalendar()
    }

    fun showPreviousMonth() = shiftMonth(-1)

    fun showNextMonth() = shiftMonth(1)

    fun goToToday() {
        val today = LocalDate.now()
        _displayedMonth.value = YearMonth.from(today)
        _selectedDate.value = DateFormats.toDbDate(today)
        refreshCalendar()
    }

    private fun shiftMonth(delta: Long) {
        val currentMonth = _displayedMonth.value ?: YearMonth.now()
        val newMonth = currentMonth.plusMonths(delta)
        _displayedMonth.value = newMonth

        val selected = _selectedDate.value?.let { DateFormats.parseDbDate(it) }
        if (selected == null || YearMonth.from(selected) != newMonth) {
            val newDate =
                if (newMonth == YearMonth.now()) LocalDate.now() else newMonth.atDay(1)
            _selectedDate.value = DateFormats.toDbDate(newDate)
        }
        refreshCalendar()
    }

    private suspend fun refreshCalendarInternal() {
        val month = _displayedMonth.value ?: return
        val date = _selectedDate.value ?: return

        val start = DateFormats.toDbDate(month.atDay(1))
        val end = DateFormats.toDbDate(month.atEndOfMonth())

        val dates = getDatesWithTasks(start, end).toSet()
        // Задачи дня сортируем по выбранному режиму (дата/алфавит/невыполненные)
        val dayTasks = sortTasks(getTasksByDate(date), currentSort)

        _datesWithTasks.value = dates
        _tasksForDay.value = dayTasks
        buildCalendarCells()

        Log.d(
            tag,
            "refreshCalendar: month=$month, date=$date, marked=${dates.size}, dayTasks=${dayTasks.size}"
        )
    }

    /** Сортировка списка задач дня в памяти (небольшой объём данных). */
    private fun sortTasks(list: List<Task>, mode: SortMode): List<Task> = when (mode) {
        SortMode.DATE -> list.sortedWith(compareBy<Task> { it.date }.thenBy { it.time })
        SortMode.TITLE -> list.sortedBy { it.title.lowercase() }
        SortMode.UNFINISHED_FIRST -> list.sortedWith(
            compareBy<Task> { it.isDone }.thenBy { it.date }.thenBy { it.time }
        )
    }

    private fun buildCalendarCells() {
        val month = _displayedMonth.value ?: return
        val selected = _selectedDate.value
        val marked = _datesWithTasks.value ?: emptySet()
        val todayIso = DateFormats.toDbDate(LocalDate.now())

        val leading = month.atDay(1).dayOfWeek.value - 1
        val daysInMonth = month.lengthOfMonth()
        val totalCells = ((leading + daysInMonth + 6) / 7) * 7

        val cells = ArrayList<CalendarDay>(totalCells)
        for (i in 0 until totalCells) {
            val dayNumber = i - leading + 1
            if (dayNumber in 1..daysInMonth) {
                val iso = DateFormats.toDbDate(month.atDay(dayNumber))
                cells += CalendarDay(
                    date = iso,
                    dayOfMonth = dayNumber,
                    isToday = iso == todayIso,
                    isSelected = iso == selected,
                    hasTasks = iso in marked
                )
            } else {
                cells += CalendarDay(
                    date = null,
                    dayOfMonth = null,
                    isToday = false,
                    isSelected = false,
                    hasTasks = false
                )
            }
        }
        _calendarCells.value = cells
    }

    // ================= Наполнение БД при первом запуске =================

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