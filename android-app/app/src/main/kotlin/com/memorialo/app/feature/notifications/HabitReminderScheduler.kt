package com.memorialo.app.feature.notifications

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import com.memorialo.app.MainActivity
import com.memorialo.app.R
import com.memorialo.app.core.i18n.AndroidLocaleApplier
import com.memorialo.app.domain.FrequencyType
import com.memorialo.app.domain.Habit
import java.time.ZonedDateTime

object HabitReminderScheduler {
    const val REMINDER_CHANNEL_ID = "memorialo_habit_alarms_v2"
    const val EXTRA_HABIT_ID = "extra_reminder_habit_id"
    const val EXTRA_HABIT_TITLE = "extra_reminder_habit_title"
    const val EXTRA_HABIT_DESIRE = "extra_reminder_habit_desire"
    const val EXTRA_IS_TEST_ALARM = "extra_reminder_is_test"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val existing = nm.getNotificationChannel(REMINDER_CHANNEL_ID)
            if (existing == null) {
                val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val audioAttrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val localizedCtx = AndroidLocaleApplier.createLocalizedContext(context)
                val channel = NotificationChannel(
                    REMINDER_CHANNEL_ID,
                    localizedCtx.getString(R.string.reminder_channel_name),
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 400, 200, 400, 200, 500)
                    enableLights(true)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    setSound(alarmSound, audioAttrs)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return false
        return alarmManager.canScheduleExactAlarms()
    }

    fun schedule(context: Context, habit: Habit) {
        val hour = habit.reminderHour
        val minute = habit.reminderMinute
        if (!habit.reminderEnabled || habit.isArchived || habit.deletedAtMs != null || hour == null || minute == null) {
            cancel(context, habit.id)
            return
        }

        ensureChannel(context)
        val triggerMs = computeNextTriggerEpochMs(
            hour = hour,
            minute = minute,
            frequencyType = habit.frequencyType,
            frequencyValue = habit.frequencyValue,
            now = ZonedDateTime.now(),
        )

        scheduleTriggerAt(
            context = context,
            habitId = habit.id,
            title = habit.title,
            desire = habit.desire,
            triggerMs = triggerMs,
            isTestAlarm = false,
            requestCode = habit.id.hashCode(),
        )
    }

    fun scheduleTestAlarmIn5Seconds(context: Context, habit: Habit) {
        ensureChannel(context)
        val triggerMs = System.currentTimeMillis() + 5_000L
        scheduleTriggerAt(
            context = context,
            habitId = habit.id,
            title = habit.title,
            desire = habit.desire,
            triggerMs = triggerMs,
            isTestAlarm = true,
            requestCode = (habit.id + "_test").hashCode(),
        )
    }

    private fun scheduleTriggerAt(
        context: Context,
        habitId: String,
        title: String,
        desire: String,
        triggerMs: Long,
        isTestAlarm: Boolean,
        requestCode: Int,
    ) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = buildPendingIntent(
            context = context,
            habitId = habitId,
            title = title,
            desire = desire,
            isTestAlarm = isTestAlarm,
            requestCode = requestCode,
        )

        if (canScheduleExactAlarms(context)) {
            val showIntent = PendingIntent.getActivity(
                context,
                requestCode,
                Intent(context, MainActivity::class.java).apply {
                    putExtra(MainActivity.EXTRA_OPEN_HABIT_ID, habitId)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            alarmManager.setAlarmClock(
                AlarmManager.AlarmClockInfo(triggerMs, showIntent),
                pendingIntent,
            )
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pendingIntent)
        }
    }

    fun cancel(context: Context, habitId: String) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = buildPendingIntent(
            context = context,
            habitId = habitId,
            title = "",
            desire = "",
            isTestAlarm = false,
            requestCode = habitId.hashCode(),
        )
        alarmManager.cancel(pendingIntent)
    }

    fun rescheduleAll(context: Context, habits: List<Habit>) {
        habits.forEach { schedule(context, it) }
    }

    internal fun computeNextTriggerEpochMs(
        hour: Int,
        minute: Int,
        frequencyType: FrequencyType,
        frequencyValue: Int,
        now: ZonedDateTime,
    ): Long {
        var candidate = now
            .withHour(hour.coerceIn(0, 23))
            .withMinute(minute.coerceIn(0, 59))
            .withSecond(0)
            .withNano(0)

        if (!candidate.isAfter(now)) {
            candidate = candidate.plusDays(1)
        }

        if (frequencyType == FrequencyType.SPECIFIC_DAYS) {
            for (offset in 0 until 7) {
                val testDate = candidate.plusDays(offset.toLong())
                val bit = 1 shl (testDate.dayOfWeek.value - 1)
                if ((frequencyValue and bit) != 0) {
                    candidate = testDate
                    break
                }
            }
        }

        return candidate.toInstant().toEpochMilli()
    }

    private fun buildPendingIntent(
        context: Context,
        habitId: String,
        title: String,
        desire: String,
        isTestAlarm: Boolean,
        requestCode: Int,
    ): PendingIntent {
        val intent = Intent(context, HabitReminderReceiver::class.java).apply {
            putExtra(EXTRA_HABIT_ID, habitId)
            putExtra(EXTRA_HABIT_TITLE, title)
            putExtra(EXTRA_HABIT_DESIRE, desire)
            putExtra(EXTRA_IS_TEST_ALARM, isTestAlarm)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
