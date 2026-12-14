package ru.university.taskcalendar

import android.app.Application

/**
 * Задание 31.
 *
 * Класс Application живёт столько же, сколько процесс приложения.
 * Здесь создаём канал уведомлений один раз при запуске — это правильное
 * место по документации Android (канал должен существовать раньше,
 * чем будет показано первое уведомление).
 */
class TaskApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createChannel(this)
    }
}