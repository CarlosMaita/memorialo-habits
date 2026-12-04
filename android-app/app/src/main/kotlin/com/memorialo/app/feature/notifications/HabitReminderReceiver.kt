package com.memorialo.app.feature.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.memorialo.app.MainActivity
import com.memorialo.app.R
import com.memorialo.app.core.database.MemorialoDatabase
import com.memorialo.app.core.database.toDomain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class HabitReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val habitId = intent.getStringExtra(HabitReminderScheduler.EXTRA_HABIT_ID) ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = MemorialoDatabase.getInstance(context.applicationContext)
                val entity = db.habitDao().getById(habitId) ?: return@launch
                if (entity.deletedAtMs != null || entity.isArchived == 1 || entity.reminderEnabled == 0) {
                    return@launch
                }

                val habit = entity.toDomain()
                val canNotify = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED
                } else {
                    NotificationManagerCompat.from(context).areNotificationsEnabled()
                }

                if (canNotify) {
                    HabitReminderScheduler.ensureChannel(context)
                    val openIntent = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra(MainActivity.EXTRA_OPEN_HABIT_ID, habit.id)
                    }
                    val contentPendingIntent = PendingIntent.getActivity(
                        context,
                        habit.id.hashCode(),
                        openIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )

                    val bodyText = context.getString(R.string.reminder_notification_body, habit.desire)
                    val notification = NotificationCompat.Builder(
                        context,
                        HabitReminderScheduler.REMINDER_CHANNEL_ID,
                    )
                        .setSmallIcon(R.drawable.ic_launcher_foreground)
                        .setContentTitle(habit.title)
                        .setContentText(bodyText)
                        .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setAutoCancel(true)
                        .setContentIntent(contentPendingIntent)
                        .build()

                    NotificationManagerCompat.from(context).notify(habit.id.hashCode(), notification)
                }

                HabitReminderScheduler.schedule(context.applicationContext, habit)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
