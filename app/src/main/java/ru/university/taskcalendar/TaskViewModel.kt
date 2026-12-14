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
import java.time.LocalDate
import java.time.YearMonth

/**
 * ViewModel — слой логики экранов.
 * Activity не знает ни про TaskDao, ни про AppDatabase — только про ViewModel.
 */
class TaskViewModel(application: Application) : AndroidViewModel(application) {

    private val tag = "TaskViewModel"

    private val repository = TaskRepository(
        AppDatabase.getInstance(application).taskDao()
    )

    // ================= СПИСОК ВСЕХ ЗАДАЧ (экран «Все задачи») =================

    /** Flow из Room → LiveData. UI сам получает обновления при любом изменении БД. */
    val tasks: LiveData<List<Task>> = repository.tasks.asLiveData()

    // ================= ФОРМА (создание / редактирование) =================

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

    /** Задача, которая сейчас редактируется (нужна для сохранения isDone). */
    var editingTask: Task? = null

    /** Флаг: поля формы уже заполнены данными задачи (защита от повторного prefill). */
    var formPrefilled: Boolean = false

    // ================= КАЛЕНДАРЬ (этап 6) =================

    /** Отображаемый месяц (первое число месяца — YearMonth). */
    private val _displayedMonth = MutableLiveData(YearMonth.now())
    val displayedMonth: LiveData<YearMonth> = _displayedMonth

    /** Выбранный день в ISO "yyyy-MM-dd". */
    private val _selectedDate = MutableLiveData(DateFormats.toDbDate(LocalDate.now()))
    val selectedDate: LiveData<String> = _selectedDate

    /** ISO-даты месяца, в которых есть задачи (для точек под числами). */
    private val _datesWithTasks = MutableLiveData<Set<String>>(emptySet())
    val datesWithTasks: LiveData<Set<String>> = _datesWithTasks

    /** Ячейки календаря (7 столбцов) для RecyclerView. */
    private val _calendarCells = MutableLiveData<List<CalendarDay>>(emptyList())
    val calendarCells: LiveData<List<CalendarDay>> = _calendarCells

    /** Задачи выбранного дня. */
    private val _tasksForDay = MutableLiveData<List<Task>>(emptyList())
    val tasksForDay: LiveData<List<Task>> = _tasksForDay

    private var calendarStarted = false

    init {
        // Любое изменение таблицы tasks (insert/update/delete) → пересчёт календаря.
        // Flow из Room эмитит сразу при подписке и при каждом изменении таблицы.
        viewModelScope.launch {
            repository.tasks.collect { all ->
                if (calendarStarted) {
                    Log.d(tag, "collect: БД изменилась (${all.size} задач) → пересчёт календаря")
                    refreshCalendarInternal()
                }
            }
        }
    }

    // ================= CRUD =================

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

    fun deleteTask(task: Task) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.deleteTask(task) }
            Log.d(tag, "deleteTask: удалена задача id=${task.id} title='${task.title}'")
            if (editingTask?.id == task.id) editingTask = null
        }
    }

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

    // ================= Задание 29: методы для календаря =================

    /** Задачи конкретного дня. date — ISO "yyyy-MM-dd". */
    suspend fun getTasksByDate(date: String): List<Task> =
        withContext(Dispatchers.IO) { repository.getByDate(date) }

    /** ISO-даты в диапазоне [startDate; endDate], в которых есть задачи. */
    suspend fun getDatesWithTasks(startDate: String, endDate: String): List<String> =
        withContext(Dispatchers.IO) { repository.getDatesWithTasks(startDate, endDate) }

    // ================= Управление календарём =================

    /** Вызывается один раз из CalendarActivity при первом создании экрана. */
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

        // Если выбранный день не попадает в новый месяц — выбираем
        // сегодня (если это текущий месяц) или первое число месяца.
        val selected = _selectedDate.value?.let { DateFormats.parseDbDate(it) }
        if (selected == null || YearMonth.from(selected) != newMonth) {
            val newDate =
                if (newMonth == YearMonth.now()) LocalDate.now() else newMonth.atDay(1)
            _selectedDate.value = DateFormats.toDbDate(newDate)
        }
        refreshCalendar()
    }

    /**
     * Пересчитывает всё календарное состояние:
     *  - даты месяца с задачами (getDatesWithTasks)
     *  - задачи выбранного дня (getTasksByDate)
     *  - ячейки сетки (buildCalendarCells)
     */
    private suspend fun refreshCalendarInternal() {
        val month = _displayedMonth.value ?: return
        val date = _selectedDate.value ?: return

        val start = DateFormats.toDbDate(month.atDay(1))
        val end = DateFormats.toDbDate(month.atEndOfMonth())

        val dates = getDatesWithTasks(start, end).toSet()
        val dayTasks = getTasksByDate(date)

        _datesWithTasks.value = dates
        _tasksForDay.value = dayTasks
        buildCalendarCells()

        Log.d(
            tag,
            "refreshCalendar: month=$month, date=$date, marked=${dates.size}, dayTasks=${dayTasks.size}"
        )
    }

    /** Строит 7-столбцовую сетку: пустые ячейки + дни месяца. */
    private fun buildCalendarCells() {
        val month = _displayedMonth.value ?: return
        val selected = _selectedDate.value
        val marked = _datesWithTasks.value ?: emptySet()
        val todayIso = DateFormats.toDbDate(LocalDate.now())

        // Понедельник — первый столбец. dayOfWeek.value: Пн=1 ... Вс=7.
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