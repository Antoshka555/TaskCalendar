package ru.university.taskcalendar

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SearchView
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.FloatingActionButton

/**
 * Экран «Все задачи»: поиск (задание 38), сортировка (39),
 * пустое состояние (40), свайп-удаление, переход к форме.
 */
class MainActivity : AppCompatActivity() {

    private val tag = "MainActivityLifecycle"
    private val viewModel: TaskViewModel by viewModels()
    private lateinit var adapter: TaskAdapter
    private lateinit var emptyStateLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        Log.d(tag, "onCreate: Activity создана")

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = getString(R.string.all_tasks_title)

        emptyStateLabel = findViewById(R.id.emptyStateLabel)

        val recyclerView: RecyclerView = findViewById(R.id.taskRecyclerView)
        recyclerView.layoutManager = LinearLayoutManager(this)

        adapter = TaskAdapter(
            onClick = { task -> openForm(task.id) },
            onToggleDone = { task -> viewModel.toggleDone(task) }
        )
        recyclerView.adapter = adapter

        // Задание 38: поиск по названию в реальном времени
        val search = findViewById<SearchView>(R.id.searchView)
        search.queryHint = getString(R.string.search_hint)
        search.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                viewModel.setSearchQuery(query.orEmpty())
                search.clearFocus()
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                viewModel.setSearchQuery(newText.orEmpty())
                return true
            }
        })
        // Восстанавливаем текст поиска после поворота экрана
        viewModel.searchQuery.value?.let { if (it.isNotEmpty()) search.setQuery(it, false) }

        // Отфильтрованный и отсортированный список + пустое состояние
        viewModel.filteredTasks.observe(this) { tasks ->
            Log.d(tag, "observe: показано ${tasks.size} задач")
            adapter.submitList(tasks)
            updateEmptyState(tasks.isEmpty())
        }

        attachSwipeToDelete(recyclerView)
        viewModel.seedIfEmptyOnce()

        val fab: FloatingActionButton = findViewById(R.id.addTaskFab)
        fab.setOnClickListener { openForm(null) }
    }

    /** Задание 40: понятное пустое состояние. */
    private fun updateEmptyState(isEmpty: Boolean) {
        if (!isEmpty) {
            emptyStateLabel.visibility = View.GONE
            return
        }
        val query = viewModel.searchQuery.value.orEmpty().trim()
        emptyStateLabel.text = if (query.isEmpty()) {
            getString(R.string.empty_tasks)
        } else {
            getString(R.string.empty_search, query)
        }
        emptyStateLabel.visibility = View.VISIBLE
    }

    /** taskId == null → создание новой; taskId != null → редактирование. */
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
            ): Boolean = false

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
                adapter.notifyItemChanged(position)
            }
            .setOnCancelListener {
                adapter.notifyItemChanged(position)
            }
            .show()
    }

    // ================= Меню: сортировка + настройки =================

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        val mode = SettingsManager.getSortMode()
        menu.findItem(R.id.action_sort_date)?.isChecked = mode == SortMode.DATE
        menu.findItem(R.id.action_sort_title)?.isChecked = mode == SortMode.TITLE
        menu.findItem(R.id.action_sort_unfinished)?.isChecked = mode == SortMode.UNFINISHED_FIRST
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.action_sort_date -> {
            SettingsManager.setSortMode(SortMode.DATE)
            true
        }
        R.id.action_sort_title -> {
            SettingsManager.setSortMode(SortMode.TITLE)
            true
        }
        R.id.action_sort_unfinished -> {
            SettingsManager.setSortMode(SortMode.UNFINISHED_FIRST)
            true
        }
        R.id.action_settings -> {
            startActivity(Intent(this, SettingsActivity::class.java))
            true
        }
        else -> super.onOptionsItemSelected(item)
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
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