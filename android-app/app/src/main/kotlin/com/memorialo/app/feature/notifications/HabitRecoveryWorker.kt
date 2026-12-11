package com.memorialo.app.feature.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.memorialo.app.MainActivity
import com.memorialo.app.R
import com.memorialo.app.core.database.MemorialoDatabase
import com.memorialo.app.core.database.toDomain
import com.memorialo.app.core.i18n.AndroidLocaleApplier
import com.memorialo.app.domain.HabitRecoveryEngine
import com.memorialo.app.domain.RecoveryStage
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.TimeUnit

object HabitRecoveryScheduler {
    const val CHANNEL_ID = "memorialo_habit_recovery_v1"
    private const val WORK_NAME = "memorialo_smart_recovery_worker"
    private const val PREFS_NAME = "memorialo_recovery_prefs"
    private const val KEY_ENABLED = "recovery_enabled"
    private const val KEY_LAST_NOTIFIED_DATE = "last_notified_date"
    private const val KEY_SENT_KEYS = "sent_dedupe_keys"

    fun isEnabled(context: Context): Boolean {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, true)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
        if (enabled) {
            ensureScheduled(context)
        } else {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) != null) return
            val localizedCtx = AndroidLocaleApplier.createLocalizedContext(context)
            val channel = NotificationChannel(
                CHANNEL_ID,
                localizedCtx.getString(R.string.recovery_channel_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = localizedCtx.getString(R.string.recovery_channel_desc)
                enableVibration(true)
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun ensureScheduled(context: Context) {
        ensureChannel(context)
        if (!isEnabled(context)) return
        val request = PeriodicWorkRequestBuilder<HabitRecoveryWorker>(
            3,
            TimeUnit.HOURS,
        ).build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    internal fun getLastNotifiedDate(context: Context): String? {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_NOTIFIED_DATE, null)
    }

    internal fun getSentDedupeKeys(context: Context): Set<String> {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_SENT_KEYS, emptySet())
            ?.toSet()
            ?: emptySet()
    }

    internal fun recordNotificationSent(context: Context, todayIso: String, dedupeKey: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = (prefs.getStringSet(KEY_SENT_KEYS, emptySet()) ?: emptySet())
            .toMutableSet()
            .apply {
                add(dedupeKey)
                // Keep storage bounded to last 60 keys
                if (size > 60) {
                    val trimmed = toList().takeLast(60)
                    clear()
                    addAll(trimmed)
                }
            }
        prefs.edit()
            .putString(KEY_LAST_NOTIFIED_DATE, todayIso)
            .putStringSet(KEY_SENT_KEYS, updated)
            .apply()
    }
}

class HabitRecoveryWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!HabitRecoveryScheduler.isEnabled(applicationContext)) {
            return Result.success()
        }

        val canNotify = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()
        }
        if (!canNotify) return Result.success()

        val db = MemorialoDatabase.getInstance(applicationContext)
        val habits = db.habitDao().getActiveHabitsOnce().map { it.toDomain() }
        if (habits.isEmpty()) return Result.success()

        val logsByHabit = habits.associate { habit ->
            habit.id to db.dailyLogDao().getLogsForHabit(habit.id).map { it.toDomain() }
        }

        val today = LocalDate.now()
        val currentHour = LocalTime.now().hour
        val alreadyToday = HabitRecoveryScheduler.getLastNotifiedDate(applicationContext) == today.toString()
        val sentKeys = HabitRecoveryScheduler.getSentDedupeKeys(applicationContext)

        val candidate = HabitRecoveryEngine.evaluateBestCandidate(
            habits = habits,
            logsByHabit = logsByHabit,
            today = today,
            currentHour = currentHour,
            alreadyNotifiedToday = alreadyToday,
            sentDedupeKeys = sentKeys,
        ) ?: return Result.success()

        val dbLocale = db.appStateDao().getState()?.preferredLocale
        val localizedCtx = AndroidLocaleApplier.createLocalizedContext(applicationContext, dbLocale)
        HabitRecoveryScheduler.ensureChannel(localizedCtx)

        val habit = candidate.habit
        val (title, body) = when (candidate.stage) {
            RecoveryStage.PREVENTIVE_EVENING -> Pair(
                localizedCtx.getString(R.string.recovery_preventive_title, candidate.previousStreak),
                localizedCtx.getString(R.string.recovery_preventive_body, habit.title, habit.desire),
            )
            RecoveryStage.DAY_1_RESCUE -> Pair(
                localizedCtx.getString(R.string.recovery_day1_title, habit.title),
                localizedCtx.getString(R.string.recovery_day1_body, habit.desire),
            )
            RecoveryStage.DAY_3_TINY_STEP -> Pair(
                localizedCtx.getString(R.string.recovery_day3_title, habit.title),
                localizedCtx.getString(R.string.recovery_day3_body, habit.desire),
            )
            RecoveryStage.DAY_7_IDENTITY -> Pair(
                localizedCtx.getString(R.string.recovery_day7_title),
                localizedCtx.getString(R.string.recovery_day7_body, habit.desire, habit.title),
            )
        }

        val resumeIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_HABIT_ID, habit.id)
        }
        val resumePending = PendingIntent.getActivity(
            applicationContext,
            (habit.id.hashCode() * 31) + 1,
            resumeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(applicationContext, HabitRecoveryScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_memorialo)
            .setColor(NotificationBrandHelper.CLASSIC_ACCENT_COLOR)
            .setLargeIcon(NotificationBrandHelper.createClassicLogoBitmap())
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(resumePending)
            .addAction(
                0,
                localizedCtx.getString(R.string.recovery_action_resume),
                resumePending,
            )

        if (candidate.stage == RecoveryStage.DAY_1_RESCUE) {
            val freezeIntent = Intent(applicationContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_OPEN_HABIT_ID, habit.id)
                putExtra(MainActivity.EXTRA_OPEN_HABIT_DATE, today.minusDays(1).toString())
            }
            val freezePending = PendingIntent.getActivity(
                applicationContext,
                (habit.id.hashCode() * 31) + 2,
                freezeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(
                0,
                localizedCtx.getString(R.string.recovery_action_freeze_yesterday),
                freezePending,
            )
        }

        NotificationManagerCompat.from(applicationContext).notify(
            NOTIFICATION_ID_BASE + (habit.id.hashCode() and 0x0FFF),
            builder.build(),
        )
        HabitRecoveryScheduler.recordNotificationSent(
            context = applicationContext,
            todayIso = today.toString(),
            dedupeKey = candidate.dedupeKey,
        )

        return Result.success()
    }

    companion object {
        private const val NOTIFICATION_ID_BASE = 5200
    }
}
