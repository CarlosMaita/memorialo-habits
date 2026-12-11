package com.memorialo.app.feature.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.memorialo.app.MainActivity
import com.memorialo.app.R
import com.memorialo.app.core.database.MemorialoDatabase
import com.memorialo.app.core.database.toDomain
import com.memorialo.app.core.i18n.AndroidLocaleApplier
import com.memorialo.app.domain.DailyLogStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

class HabitReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val habitId = intent.getStringExtra(HabitReminderScheduler.EXTRA_HABIT_ID) ?: return
        val isTestAlarm = intent.getBooleanExtra(HabitReminderScheduler.EXTRA_IS_TEST_ALARM, false)
        val pendingResult = goAsync()

        val pm = context.getSystemService(PowerManager::class.java)
        val wakeLock = pm?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "memorialo:HabitAlarmWakeLock",
        )
        wakeLock?.acquire(10_000L)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = MemorialoDatabase.getInstance(context.applicationContext)
                val entity = db.habitDao().getById(habitId) ?: return@launch
                if (entity.deletedAtMs != null || entity.isArchived == 1) {
                    return@launch
                }
                if (!isTestAlarm && entity.reminderEnabled == 0) {
                    return@launch
                }

                val habit = entity.toDomain()
                val todayLog = if (!isTestAlarm) {
                    db.dailyLogDao().getLog(habit.id, LocalDate.now().toString())
                } else {
                    null
                }
                val alreadyCompletedToday = !isTestAlarm && todayLog != null && (
                    todayLog.loggedIntensity >= habit.targetIntensity ||
                        todayLog.status == DailyLogStatus.COMPLETED.name ||
                        todayLog.status == DailyLogStatus.FROZEN.name
                    )

                val canNotify = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED
                } else {
                    NotificationManagerCompat.from(context).areNotificationsEnabled()
                }

                if (canNotify && !alreadyCompletedToday) {
                    val dbLocale = db.appStateDao().getState()?.preferredLocale
                    val localizedCtx = AndroidLocaleApplier.createLocalizedContext(context, dbLocale)
                    HabitReminderScheduler.ensureChannel(localizedCtx)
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

                    val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                        ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    val bodyText = localizedCtx.getString(R.string.reminder_notification_body, habit.desire)
                    val notification = NotificationCompat.Builder(
                        context,
                        HabitReminderScheduler.REMINDER_CHANNEL_ID,
                    )
                        .setSmallIcon(R.drawable.ic_notification_memorialo)
                        .setColor(NotificationBrandHelper.CLASSIC_ACCENT_COLOR)
                        .setLargeIcon(NotificationBrandHelper.createClassicLogoBitmap())
                        .setContentTitle(habit.title)
                        .setContentText(bodyText)
                        .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
                        .setCategory(NotificationCompat.CATEGORY_ALARM)
                        .setPriority(NotificationCompat.PRIORITY_MAX)
                        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                        .setSound(alarmSound)
                        .setVibrate(longArrayOf(0, 400, 200, 400, 200, 500))
                        .setAutoCancel(true)
                        .setContentIntent(contentPendingIntent)
                        .setFullScreenIntent(contentPendingIntent, true)
                        .build()

                    NotificationManagerCompat.from(context).notify(habit.id.hashCode(), notification)
                }

                if (!isTestAlarm && habit.reminderEnabled) {
                    HabitReminderScheduler.schedule(context.applicationContext, habit)
                }
            } finally {
                if (wakeLock?.isHeld == true) {
                    wakeLock.release()
                }
                pendingResult.finish()
            }
        }
    }
}
