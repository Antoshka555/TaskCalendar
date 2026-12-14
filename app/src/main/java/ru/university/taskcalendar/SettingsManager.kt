package ru.university.taskcalendar

import android.content.Context
import android.content.SharedPreferences
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData

/** Тема оформления приложения. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Режим сортировки списка задач. */
enum class SortMode { DATE, TITLE, UNFINISHED_FIRST }

/**
 * Задания 36–37.
 *
 * Настройки приложения в SharedPreferences + «живые» LiveData,
 * чтобы изменение темы/сортировки сразу подхватывалось всеми экранами.
 */
object SettingsManager {

    private const val PREFS_NAME = "task_calendar_settings"
    private const val KEY_THEME = "theme_mode"
    private const val KEY_SORT = "sort_mode"

    private lateinit var prefs: SharedPreferences

    private val _themeMode = MutableLiveData(ThemeMode.SYSTEM)
    val themeMode: LiveData<ThemeMode> = _themeMode

    private val _sortMode = MutableLiveData(SortMode.DATE)
    val sortMode: LiveData<SortMode> = _sortMode

    /** Вызывается один раз из TaskApplication.onCreate(). */
    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        _themeMode.value = readThemeMode()
        _sortMode.value = readSortMode()
    }

    private fun ensureInit() {
        check(::prefs.isInitialized) { "SettingsManager.init(context) не был вызван" }
    }

    private fun readThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name)
        return runCatching { ThemeMode.valueOf(raw ?: ThemeMode.SYSTEM.name) }
            .getOrDefault(ThemeMode.SYSTEM)
    }

    private fun readSortMode(): SortMode {
        val raw = prefs.getString(KEY_SORT, SortMode.DATE.name)
        return runCatching { SortMode.valueOf(raw ?: SortMode.DATE.name) }
            .getOrDefault(SortMode.DATE)
    }

    fun getThemeMode(): ThemeMode = _themeMode.value ?: ThemeMode.SYSTEM

    fun getSortMode(): SortMode = _sortMode.value ?: SortMode.DATE

    /** Меняет тему: сохраняет выбор и применяет его (Activity пересоздастся сама). */
    fun setThemeMode(mode: ThemeMode) {
        ensureInit()
        prefs.edit().putString(KEY_THEME, mode.name).apply()
        _themeMode.value = mode
        applyNightMode(mode)
    }

    fun setSortMode(mode: SortMode) {
        ensureInit()
        if (_sortMode.value == mode) return
        prefs.edit().putString(KEY_SORT, mode.name).apply()
        _sortMode.value = mode
    }

    /** Применяет сохранённую тему при старте приложения (задание 37). */
    fun applyStoredTheme() {
        applyNightMode(getThemeMode())
    }

    private fun applyNightMode(mode: ThemeMode) {
        val nightMode = when (mode) {
            ThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            ThemeMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
        }
        AppCompatDelegate.setDefaultNightMode(nightMode)
    }
}