package ru.university.taskcalendar

import android.os.Bundle
import android.widget.RadioGroup
import androidx.appcompat.app.AppCompatActivity

/**
 * Задания 36 и 39.
 *
 * Экран настроек: тема (система/светлая/тёмная) и сортировка задач.
 * Выбор сразу сохраняется в SharedPreferences (SettingsManager).
 */
class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = getString(R.string.settings_title)

        val themeGroup = findViewById<RadioGroup>(R.id.themeGroup)
        val sortGroup = findViewById<RadioGroup>(R.id.sortGroup)

        // Начальное состояние переключателей — из сохранённых настроек
        when (SettingsManager.getThemeMode()) {
            ThemeMode.SYSTEM -> themeGroup.check(R.id.themeSystem)
            ThemeMode.LIGHT -> themeGroup.check(R.id.themeLight)
            ThemeMode.DARK -> themeGroup.check(R.id.themeDark)
        }

        when (SettingsManager.getSortMode()) {
            SortMode.DATE -> sortGroup.check(R.id.sortDate)
            SortMode.TITLE -> sortGroup.check(R.id.sortTitle)
            SortMode.UNFINISHED_FIRST -> sortGroup.check(R.id.sortUnfinished)
        }

        // Смена темы: сохраняем + применяем. AppCompat сам пересоздаст Activity.
        themeGroup.setOnCheckedChangeListener { _, checkedId ->
            val mode = when (checkedId) {
                R.id.themeSystem -> ThemeMode.SYSTEM
                R.id.themeLight -> ThemeMode.LIGHT
                R.id.themeDark -> ThemeMode.DARK
                else -> ThemeMode.SYSTEM
            }
            SettingsManager.setThemeMode(mode)
        }

        sortGroup.setOnCheckedChangeListener { _, checkedId ->
            val mode = when (checkedId) {
                R.id.sortDate -> SortMode.DATE
                R.id.sortTitle -> SortMode.TITLE
                R.id.sortUnfinished -> SortMode.UNFINISHED_FIRST
                else -> SortMode.DATE
            }
            SettingsManager.setSortMode(mode)
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}