package ru.university.taskcalendar

import android.app.Application

/**
 * Живёт столько же, сколько процесс приложения.
 * Здесь: настройки + тема + канал уведомлений — всё до первого экрана.
 */
class TaskApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        // 1) Настройки из SharedPreferences (тема, сортировка)
        SettingsManager.init(this)

        // 2) Применяем сохранённую тему (этап 8)
        SettingsManager.applyStoredTheme()

        // 3) Канал уведомлений (этап 7)
        NotificationHelper.createChannel(this)
    }
}