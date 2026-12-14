package ru.university.taskcalendar

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Задания 31, 32.
 *
 * Всё, что связано с уведомлениями, собрано здесь:
 *  - создание канала (Android 8+);
 *  - сборка и показ уведомления;
 *  - проверка разрешения POST_NOTIFICATIONS (Android 13+).
 */
object NotificationHelper {

    private const val TAG = "NotificationHelper"

    /** ID канала. Должен быть неизменным между версиями приложения. */
    const val CHANNEL_ID = "task_reminders"

    /**
     * Задание 31. Создаёт канал уведомлений.
     * Повторный вызов безопасен: если канал уже есть — ничего не делает
     * (важность канала после создания изменить нельзя, только удалить канал).
     */
    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) {
            Log.d(TAG, "createChannel: канал '$CHANNEL_ID' уже существует")
            return
        }

        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.reminder_channel_description)
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
        Log.d(TAG, "createChannel: канал '$CHANNEL_ID' создан")
    }

    /**
     * Задание 32. Показывает уведомление о задаче.
     *
     * @param taskId используется как id уведомления, чтобы повторное
     *        напоминание по той же задаче заменяло предыдущее, а не плодило.
     */
    fun showTaskReminder(
        context: Context,
        taskId: Long,
        title: String,
        description: String
    ) {
        createChannel(context)

        // Android 13+: без разрешения POST_NOTIFICATIONS уведомление не покажется
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "showTaskReminder: нет разрешения POST_NOTIFICATIONS — уведомление не показано")
            return
        }

        // Тап по уведомлению открывает форму редактирования этой задачи
        val openIntent = Intent(context, AddEditTaskActivity::class.java).apply {
            putExtra(AddEditTaskActivity.EXTRA_TASK_ID, taskId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            taskId.toInt(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val text = description.ifBlank { context.getString(R.string.reminder_default_text) }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        NotificationManagerCompat.from(context).notify(taskId.toInt(), notification)
        Log.d(TAG, "showTaskReminder: уведомление показано (id=$taskId, title='$title')")
    }
}