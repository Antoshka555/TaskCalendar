package ru.university.taskcalendar

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.floatingactionbutton.FloatingActionButton
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

class CalendarActivity : AppCompatActivity() {

    private val tag = "CalendarActivity"
    private val viewModel: TaskViewModel by viewModels()

    private lateinit var calendarAdapter: CalendarAdapter
    private lateinit var dayTasksAdapter: TaskAdapter
    private lateinit var monthTitle: TextView
    private lateinit var selectedDateLabel: TextView
    private lateinit var emptyDayLabel: TextView

    private val monthFormatter =
        DateTimeFormatter.ofPattern("LLLL yyyy", Locale.forLanguageTag("ru"))

    /**
     * Задание 34. Лаунчер запроса разрешения POST_NOTIFICATIONS.
     */
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            Log.d(tag, "POST_NOTIFICATIONS granted=$granted")
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_calendar)
        Log.d(tag, "onCreate: экран календаря создан")

        // Задание 34: просим разрешение на уведомления (Android 13+)
        requestNotificationPermissionIfNeeded()

        monthTitle = findViewById(R.id.monthTitle)
        selectedDateLabel = findViewById(R.id.selectedDateLabel)
        emptyDayLabel = findViewById(R.id.emptyDayLabel)

        // --- сетка календаря: 7 столбцов ---
        val calendarRecyclerView = findViewById<RecyclerView>(R.id.calendarRecyclerView)
        calendarRecyclerView.layoutManager = GridLayoutManager(this, 7)
        calendarAdapter = CalendarAdapter { isoDate ->
            viewModel.selectDate(isoDate)
        }
        calendarRecyclerView.adapter = calendarAdapter

        // --- список задач выбранного дня ---
        val dayTasksRecyclerView = findViewById<RecyclerView>(R.id.dayTasksRecyclerView)
        dayTasksRecyclerView.layoutManager = LinearLayoutManager(this)
        dayTasksAdapter = TaskAdapter { task ->
            val intent = Intent(this, AddEditTaskActivity::class.java)
            intent.putExtra(AddEditTaskActivity.EXTRA_TASK_ID, task.id)
            startActivity(intent)
        }
        dayTasksRecyclerView.adapter = dayTasksAdapter

        // --- переключение месяцев ---
        findViewById<MaterialButton>(R.id.prevMonthButton).setOnClickListener {
            viewModel.showPreviousMonth()
        }
        findViewById<MaterialButton>(R.id.nextMonthButton).setOnClickListener {
            viewModel.showNextMonth()
        }

        // --- подписки на LiveData ---
        viewModel.displayedMonth.observe(this) { month ->
            monthTitle.text = formatMonth(month)
        }

        viewModel.selectedDate.observe(this) { isoDate ->
            selectedDateLabel.text = getString(
                R.string.selected_date_label,
                DateFormats.dbToDisplay(isoDate)
            )
        }

        viewModel.calendarCells.observe(this) { cells ->
            calendarAdapter.submitList(cells)
        }

        viewModel.tasksForDay.observe(this) { tasks ->
            dayTasksAdapter.submitList(tasks)
            emptyDayLabel.visibility = if (tasks.isEmpty()) View.VISIBLE else View.GONE
            Log.d(tag, "tasksForDay: ${tasks.size} задач")
        }

        // --- FAB: новая задача на выбранную дату ---
        findViewById<FloatingActionButton>(R.id.addTaskFab).setOnClickListener {
            val selectedDate = viewModel.selectedDate.value
                ?: DateFormats.toDbDate(LocalDate.now())
            val intent = Intent(this, AddEditTaskActivity::class.java)
            intent.putExtra(AddEditTaskActivity.EXTRA_TASK_DATE, selectedDate)
            startActivity(intent)
        }

        viewModel.seedIfEmptyOnce()
        viewModel.startCalendar()
    }

    /**
     * Задание 34: запрос разрешения POST_NOTIFICATIONS на Android 13+.
     *
     * ВАЖНО: checkSelfPermission возвращает Int (PERMISSION_GRANTED /
     * PERMISSION_DENIED), поэтому его ОБЯЗАТЕЛЬНО сравниваем с константой.
     * Без сравнения получится if (Int) — ошибка компиляции
     * "Condition type mismatch: inferred type is 'Int' but 'Boolean' was expected".
     */
    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            // На Android 12 и ниже разрешение не требуется —
            // уведомления работают «из коробки».
            return
        }

        val permission = Manifest.permission.POST_NOTIFICATIONS
        val granted = ContextCompat.checkSelfPermission(this, permission) ==
                PackageManager.PERMISSION_GRANTED

        if (granted) {
            Log.d(tag, "разрешение POST_NOTIFICATIONS уже есть")
            return
        }

        Log.d(tag, "запрашиваем разрешение POST_NOTIFICATIONS")
        notificationPermissionLauncher.launch(permission)
    }

    /** YearMonth → «Май 2026» (русская локаль, первая буква заглавная). */
    private fun formatMonth(month: YearMonth): String {
        val raw = month.format(monthFormatter)
        return raw.replaceFirstChar { it.titlecase(Locale.forLanguageTag("ru")) }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_calendar, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.action_today -> {
            viewModel.goToToday()
            true
        }
        R.id.action_all_tasks -> {
            startActivity(Intent(this, MainActivity::class.java))
            true
        }
        else -> super.onOptionsItemSelected(item)
    }
}