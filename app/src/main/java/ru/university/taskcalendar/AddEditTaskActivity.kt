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
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.time.LocalDate
import java.time.LocalTime

class AddEditTaskActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TASK_DATE = "extra_task_date"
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
    private lateinit var doneSwitch: MaterialSwitch
    private lateinit var deleteButton: Button

    private var taskId: Long = NO_ID
    private val isEditMode: Boolean get() = taskId != NO_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_edit_task)

        taskId = intent.getLongExtra(EXTRA_TASK_ID, NO_ID)
        val presetDateIso = intent.getStringExtra(EXTRA_TASK_DATE)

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
        doneSwitch = findViewById(R.id.doneSwitch)
        val saveButton = findViewById<Button>(R.id.saveButton)
        deleteButton = findViewById(R.id.deleteButton)

        deleteButton.visibility = if (isEditMode) View.VISIBLE else View.GONE
        deleteButton.setOnClickListener { confirmDelete() }

        // Новая задача: дата из календаря (или сегодня), время текущее, статус — не выполнен.
        if (!isEditMode && savedInstanceState == null) {
            val dateToShow = presetDateIso?.let { DateFormats.dbToDisplay(it) }
                ?: DateFormats.toDisplayDate(LocalDate.now())
            dateEdit.setText(dateToShow)
            timeEdit.setText(DateFormats.formatTime(LocalTime.now()))
            doneSwitch.isChecked = false
            Log.d(tag, "presetDateIso=$presetDateIso → date=$dateToShow")
        }

        titleEdit.doAfterTextChanged { titleLayout.error = null }

        dateEdit.setOnClickListener { showDatePicker() }
        timeEdit.setOnClickListener { showTimePicker() }

        if (isEditMode) {
            viewModel.loadTask(taskId)
            viewModel.selectedTask.observe(this) { task ->
                if (task != null && !viewModel.formPrefilled) {
                    viewModel.formPrefilled = true
                    prefill(task)
                }
            }
        }

        viewModel.taskSaved.observe(this) { saved ->
            if (saved == true) {
                Toast.makeText(this, R.string.task_saved, Toast.LENGTH_SHORT).show()
                finish()
            }
        }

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

    private fun prefill(task: Task) {
        titleEdit.setText(task.title)
        descriptionEdit.setText(task.description)
        dateEdit.setText(DateFormats.dbToDisplay(task.date))
        timeEdit.setText(task.time)
        doneSwitch.isChecked = task.isDone
        Log.d(tag, "prefill: id=${task.id}, date=${task.date}, isDone=${task.isDone}")
    }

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
            current.monthValue - 1,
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
            true
        ).show()
    }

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

        val parsedDate = DateFormats.parseDisplayDate(dateEdit.text?.toString())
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
        val isDone = doneSwitch.isChecked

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
                    time = time,
                    isDone = isDone
                )
            )
            Log.d(tag, "saveTask: обновление id=${original.id}, isDone=$isDone")
        } else {
            viewModel.addTask(
                Task(
                    title = title,
                    description = description,
                    date = dbDate,
                    time = time,
                    isDone = isDone
                )
            )
            Log.d(tag, "saveTask: создание новой задачи, isDone=$isDone")
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}