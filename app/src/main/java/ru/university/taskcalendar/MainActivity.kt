package ru.university.taskcalendar

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.FloatingActionButton

class MainActivity : AppCompatActivity() {

    private val tag = "MainActivityLifecycle"

    private val viewModel: TaskViewModel by viewModels()
    private lateinit var adapter: TaskAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        Log.d(tag, "onCreate: Activity создана")

        val recyclerView: RecyclerView = findViewById(R.id.taskRecyclerView)
        recyclerView.layoutManager = LinearLayoutManager(this)

        adapter = TaskAdapter { task ->
            // Задание 24: клик по карточке открывает ту же форму в режиме редактирования
            openForm(task.id)
        }
        recyclerView.adapter = adapter

        viewModel.tasks.observe(this) { tasks ->
            Log.d(tag, "observe: получено ${tasks.size} задач")
            adapter.submitList(tasks)
        }

        // Задание 25: свайп влево/вправо — удаление с подтверждением
        attachSwipeToDelete(recyclerView)

        viewModel.seedIfEmptyOnce()

        val fab: FloatingActionButton = findViewById(R.id.addTaskFab)
        fab.setOnClickListener {
            // Задание 23: FAB открывает форму в режиме создания
            openForm(null)
        }
    }

    /** taskId == null → создание новой; taskId != null → редактирование существующей. */
    private fun openForm(taskId: Long?) {
        val intent = Intent(this, AddEditTaskActivity::class.java)
        if (taskId != null) {
            intent.putExtra(AddEditTaskActivity.EXTRA_TASK_ID, taskId)
        }
        startActivity(intent)
    }

    private fun attachSwipeToDelete(recyclerView: RecyclerView) {
        val callback = object : ItemTouchHelper.SimpleCallback(
            0,
            ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT
        ) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean = false   // перемещение элементов не нужно — только свайп

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.bindingAdapterPosition
                if (position == RecyclerView.NO_POSITION) return
                val task = adapter.currentList.getOrNull(position) ?: return
                Log.d(tag, "onSwiped: id=${task.id} title='${task.title}' direction=$direction")
                confirmDelete(task, position)
            }
        }
        ItemTouchHelper(callback).attachToRecyclerView(recyclerView)
    }

    private fun confirmDelete(task: Task, position: Int) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_task_title)
            .setMessage(getString(R.string.delete_task_message, task.title))
            .setPositiveButton(R.string.delete_task) { _, _ ->
                viewModel.deleteTask(task)
                Toast.makeText(this, R.string.task_deleted, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.cancel) { _, _ ->
                // отмена — возвращаем карточку на место
                adapter.notifyItemChanged(position)
            }
            .setOnCancelListener {
                // закрытие диалога тапом снаружи / кнопкой «назад»
                adapter.notifyItemChanged(position)
            }
            .show()
    }

    override fun onStart() {
        super.onStart()
        Log.d(tag, "onStart: Activity становится видимой")
    }

    override fun onResume() {
        super.onResume()
        Log.d(tag, "onResume: Activity доступна для взаимодействия")
    }

    override fun onPause() {
        super.onPause()
        Log.d(tag, "onPause: Activity теряет фокус")
    }

    override fun onStop() {
        super.onStop()
        Log.d(tag, "onStop: Activity больше не видна")
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(tag, "onDestroy: Activity уничтожена")
    }
}