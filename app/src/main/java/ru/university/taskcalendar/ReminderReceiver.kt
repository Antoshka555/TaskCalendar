package ru.university.taskcalendar

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Задание 32.
 *
 * Получает будильник от AlarmManager и показывает уведомление.
 * Живёт в манифесте (exported = false), поэтому срабатывает,
 * даже если приложение свёрнуто или процесс был убит системой.
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(ReminderScheduler.EXTRA_TASK_ID, -1L)
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TASK_TITLE)
            ?: context.getString(R.string.reminder_default_title)
        val description = intent.getStringExtra(ReminderScheduler.EXTRA_TASK_DESCRIPTION).orEmpty()

        Log.d(
            "ReminderReceiver",
            "onReceive: сработало напоминание id=$taskId title='$title'"
        )

        NotificationHelper.showTaskReminder(context, taskId, title, description)
    }
}