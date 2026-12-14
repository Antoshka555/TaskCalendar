package ru.university.taskcalendar

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.time.LocalDate
import java.time.LocalTime

/**
 * Задания 20–24.
 *
 * Один экран работает в двух режимах:
 *  - EXTRA_TASK_ID нет  → создание новой задачи (addTask)
 *  - EXTRA_TASK_ID есть → редактирование существующей (updateTask + удаление)
 *
 * Дата на экране отображается как ДД.ММ.ГГГГ,
 * а в базу сохраняется как ГГГГ-ММ-ДД (для корректной сортировки).
 */
class AddEditTaskActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_TASK_ID = "extra_task_id"
        private const val NO_ID = -1L
    }

    private val tag = "AddEditTaskActivity"
    private val viewModel: TaskViewModel by viewModels()

    private lateinit var titleLayout: TextInputLayout
    private lateinit var titleEdit: TextInputEditText
    private lateinit var descriptionEdit: TextInputEditText
    private lateinit var dateLayout: TextInputLayout
    private lateinit var dateEdit: TextInputEditText
    private lateinit var timeLayout: TextInputLayout
    private lateinit var timeEdit: TextInputEditText
    private lateinit var deleteButton: Button

    private var taskId: Long = NO_ID
    private val isEditMode: Boolean get() = taskId != NO_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_edit_task)

        taskId = intent.getLongExtra(EXTRA_TASK_ID, NO_ID)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = getString(
            if (isEditMode) R.string.edit_task_title else R.string.add_task_title
        )

        titleLayout = findViewById(R.id.titleLayout)
        titleEdit = findViewById(R.id.titleEdit)
        descriptionEdit = findViewById(R.id.descriptionEdit)
        dateLayout = findViewById(R.id.dateLayout)
        dateEdit = findViewById(R.id.dateEdit)
        timeLayout = findViewById(R.id.timeLayout)
        timeEdit = findViewById(R.id.timeEdit)
        val saveButton = findViewById<Button>(R.id.saveButton)
        deleteButton = findViewById(R.id.deleteButton)

        // Кнопка удаления есть только в режиме редактирования.
        // Для новой задачи удалять нечего.
        deleteButton.visibility = if (isEditMode) View.VISIBLE else View.GONE
        deleteButton.setOnClickListener { confirmDelete() }

        // Новая задача: подставляем сегодняшнюю дату (в формате экрана) и текущее время.
        // savedInstanceState != null → поворот экрана, значения уже восстановлены системой.
        if (!isEditMode && savedInstanceState == null) {
            dateEdit.setText(DateFormats.toDisplayDate(LocalDate.now()))
            timeEdit.setText(DateFormats.formatTime(LocalTime.now()))
        }

        // Ошибка под заголовком исчезает при вводе
        titleEdit.doAfterTextChanged { titleLayout.error = null }

        // Задание 21: диалоги выбора
        dateEdit.setOnClickListener { showDatePicker() }
        timeEdit.setOnClickListener { showTimePicker() }

        // Задание 24: редактирование — грузим задачу и заполняем поля
        if (isEditMode) {
            viewModel.loadTask(taskId)
            viewModel.selectedTask.observe(this) { task ->
                if (task != null && !viewModel.formPrefilled) {
                    viewModel.formPrefilled = true
                    prefill(task)
                }
            }
        }

        // Задание 23: закрываем экран только после реального сохранения в БД
        viewModel.taskSaved.observe(this) { saved ->
            if (saved == true) {
                Toast.makeText(this, R.string.task_saved, Toast.LENGTH_SHORT).show()
                finish()
            }
        }

        // Удаление из формы редактирования
        viewModel.taskDeleted.observe(this) { deleted ->
            if (deleted == true) {
                Toast.makeText(this, R.string.task_deleted, Toast.LENGTH_SHORT).show()
                finish()
            }
        }

        viewModel.closeScreen.observe(this) { close ->
            if (close == true) {
                Toast.makeText(this, R.string.task_not_found, Toast.LENGTH_SHORT).show()
                finish()
            }
        }

        saveButton.setOnClickListener { saveTask() }
    }

    // ---------- Удаление из формы ----------

    private fun confirmDelete() {
        val task = viewModel.editingTask ?: return
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_task_title)
            .setMessage(getString(R.string.delete_task_message, task.title))
            .setPositiveButton(R.string.delete_task) { _, _ ->
                viewModel.deleteEditingTask()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    // ---------- Заполнение полей в режиме редактирования ----------

    private fun prefill(task: Task) {
        titleEdit.setText(task.title)
        descriptionEdit.setText(task.description)
        // Дата из БД (ГГГГ-ММ-ДД) → на экран в формате ДД.ММ.ГГГГ
        dateEdit.setText(DateFormats.dbToDisplay(task.date))
        timeEdit.setText(task.time)
        Log.d(tag, "prefill: поля заполнены, id=${task.id}, date=${task.date}")
    }

    // ---------- Диалоги выбора даты и времени ----------

    private fun showDatePicker() {
        val current = DateFormats.parseDisplayDate(dateEdit.text?.toString())
            ?: LocalDate.now()

        DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                val picked = LocalDate.of(year, month + 1, dayOfMonth)
                dateEdit.setText(DateFormats.toDisplayDate(picked))
                dateLayout.error = null
            },
            current.year,
            current.monthValue - 1,   // месяцы в DatePickerDialog с нуля
            current.dayOfMonth
        ).show()
    }

    private fun showTimePicker() {
        val current = DateFormats.parseTime(timeEdit.text?.toString())
            ?: LocalTime.now()

        TimePickerDialog(
            this,
            { _, hourOfDay, minute ->
                timeEdit.setText(String.format("%02d:%02d", hourOfDay, minute))
                timeLayout.error = null
            },
            current.hour,
            current.minute,
            true                      // 24-часовой формат
        ).show()
    }

    // ---------- Валидация и сохранение ----------

    private fun saveTask() {
        val title = titleEdit.text?.toString()?.trim().orEmpty()
        if (title.isEmpty()) {
            titleLayout.error = getString(R.string.error_empty_title)
            titleEdit.requestFocus()
            return
        }
        if (title.length > 100) {
            titleLayout.error = getString(R.string.error_title_too_long)
            titleEdit.requestFocus()
            return
        }
        titleLayout.error = null

        val displayDate = dateEdit.text?.toString()?.trim().orEmpty()
        val parsedDate = DateFormats.parseDisplayDate(displayDate)
        if (parsedDate == null) {
            dateLayout.error = getString(R.string.error_invalid_date)
            return
        }
        dateLayout.error = null
        val dbDate = DateFormats.toDbDate(parsedDate)

        val time = timeEdit.text?.toString()?.trim().orEmpty()
        if (DateFormats.parseTime(time) == null) {
            timeLayout.error = getString(R.string.error_invalid_time)
            return
        }
        timeLayout.error = null

        val description = descriptionEdit.text?.toString()?.trim().orEmpty()

        if (isEditMode) {
            val original = viewModel.editingTask
            if (original == null) {
                Toast.makeText(this, R.string.task_not_found, Toast.LENGTH_SHORT).show()
                return
            }
            viewModel.updateTask(
                original.copy(
                    title = title,
                    description = description,
                    date = dbDate,
                    time = time
                )
            )
            Log.d(tag, "saveTask: обновление id=${original.id}, date=$dbDate")
        } else {
            viewModel.addTask(
                Task(
                    title = title,
                    description = description,
                    date = dbDate,
                    time = time
                )
            )
            Log.d(tag, "saveTask: создание новой задачи, date=$dbDate")
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}