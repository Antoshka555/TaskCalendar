package ru.university.taskcalendar

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Задания 33 и 35.
 *
 * Планирует и отменяет напоминания через AlarmManager.
 *
 * Каждая задача получает свой будильник: requestCode PendingIntent = task.id.
 * Благодаря этому:
 *  - будильники задач не перетирают друг друга;
 *  - по id задачи будильник можно точно отменить (cancel).
 */
object ReminderScheduler {

    private const val TAG = "ReminderScheduler"

    private const val ACTION_REMIND = "ru.university.taskcalendar.action.REMIND"

    const val EXTRA_TASK_ID = "reminder_task_id"
    const val EXTRA_TASK_TITLE = "reminder_task_title"
    const val EXTRA_TASK_DESCRIPTION = "reminder_task_description"

    /**
     * Ставит напоминание на дату+время задачи.
     * Возвращает true, если будильник реально поставлен.
     *
     * Не ставится, если:
     *  - дата/время в прошлом;
     *  - задача уже выполнена;
     *  - у задачи ещё нет id (не сохранена в БД).
     */
    fun schedule(context: Context, task: Task): Boolean {
        if (task.id <= 0L) {
            Log.w(TAG, "schedule: у задачи нет id — напоминание не ставим")
            return false
        }

        val date = DateFormats.parseDbDate(task.date)
        val time = DateFormats.parseTime(task.time)
        if (date == null || time == null) {
            Log.w(TAG, "schedule: некорректные дата/время у id=${task.id}: '${task.date}' '${task.time}'")
            return false
        }

        // Сначала снимаем прежний будильник этой задачи (важно при изменении времени)
        cancel(context, task.id)

        val triggerAt = LocalDateTime.of(date, time)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        if (triggerAt <= System.currentTimeMillis()) {
            Log.d(TAG, "schedule: ${task.date} ${task.time} уже в прошлом — напоминание не ставим")
            return false
        }

        if (task.isDone) {
            Log.d(TAG, "schedule: задача id=${task.id} уже выполнена — напоминание не ставим")
            return false
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = buildPendingIntent(
            context, task, PendingIntent.FLAG_UPDATE_CURRENT
        )

        // На Android 12+ для точных будильников нужно разрешение.
        // Если его нет — ставим неточный будильник (сработает с задержкой,
        // но всё равно в пределах нескольких минут).
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent
            )
        } else {
            Log.w(TAG, "schedule: нет разрешения на точные будильники — используем неточный")
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent
            )
        }

        Log.d(TAG, "schedule: напоминание id=${task.id} на ${task.date} ${task.time} (exact=$canExact)")
        return true
    }

    /** Задание 35. Отменяет напоминание конкретной задачи. */
    fun cancel(context: Context, taskId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_REMIND
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            taskId.toInt(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return   // будильника и так не было

        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
        Log.d(TAG, "cancel: напоминание id=$taskId отменено")
    }

    private fun buildPendingIntent(context: Context, task: Task, flags: Int): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_REMIND
            putExtra(EXTRA_TASK_ID, task.id)
            putExtra(EXTRA_TASK_TITLE, task.title)
            putExtra(EXTRA_TASK_DESCRIPTION, task.description)
        }
        return PendingIntent.getBroadcast(
            context,
            task.id.toInt(),
            intent,
            flags or PendingIntent.FLAG_IMMUTABLE
        )
    }
}