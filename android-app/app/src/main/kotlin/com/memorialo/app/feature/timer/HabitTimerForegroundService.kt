package com.memorialo.app.feature.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.memorialo.app.MainActivity
import com.memorialo.app.MemorialoApp
import com.memorialo.app.R
import com.memorialo.app.core.i18n.AndroidLocaleApplier
import com.memorialo.app.domain.ActiveTimerStatus
import com.memorialo.app.domain.TimerEngine
import com.memorialo.app.feature.notifications.NotificationBrandHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class HabitTimerForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val victorySoundPlayer = VictorySoundPlayer()
    private var tickerJob: Job? = null
    private var activeHabitId: String? = null
    private var activeHabitTitle: String = ""
    private var activeTargetSeconds: Int = 0
    private var goalVictoryPlayed: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = applicationContext as MemorialoApp
        val repo = app.container.repository
        val timeProvider = app.container.timeProvider

        when (intent?.action) {
            ACTION_START_OR_RESUME -> {
                val habitId = intent.getStringExtra(EXTRA_HABIT_ID) ?: return START_NOT_STICKY
                val isDifferentHabit = activeHabitId != habitId
                activeHabitId = habitId
                activeHabitTitle = intent.getStringExtra(EXTRA_HABIT_TITLE) ?: getString(R.string.app_name)
                scope.launch {
                    val habit = app.container.database.habitDao().getById(habitId)
                    val dailyTarget = habit?.targetIntensity?.coerceAtLeast(0) ?: 0
                    val todayIso = timeProvider.todayLocalDate().toString()
                    val alreadyLoggedToday = app.container.database.dailyLogDao()
                        .getLog(habitId, todayIso)?.loggedIntensity?.coerceAtLeast(0) ?: 0
                    activeTargetSeconds = TimerEngine.computeRemainingTargetSeconds(
                        dailyTargetSeconds = dailyTarget,
                        alreadyLoggedTodaySeconds = alreadyLoggedToday,
                    )
                    val priorSnap = app.container.database.timerDao().getActiveTimer(habitId)
                    val initialElapsed = priorSnap?.accumulatedSecondsBeforePause ?: 0
                    if (activeTargetSeconds <= 0) {
                        // Daily goal was already met before this session started
                        goalVictoryPlayed = true
                    } else if (isDifferentHabit || priorSnap == null || initialElapsed < activeTargetSeconds) {
                        goalVictoryPlayed = false
                    } else if (initialElapsed >= activeTargetSeconds) {
                        goalVictoryPlayed = true
                    }
                    repo.startOrResumeTimer(habitId)
                    startForeground(NOTIFICATION_ID, buildNotification(initialElapsed, isPaused = false))
                    startTicker()
                }
            }
            ACTION_PAUSE -> {
                val habitId = activeHabitId ?: intent.getStringExtra(EXTRA_HABIT_ID) ?: return START_NOT_STICKY
                scope.launch {
                    repo.pauseTimer(habitId)
                    tickerJob?.cancel()
                    val snap = app.container.database.timerDao().getActiveTimer(habitId)
                    val secs = snap?.accumulatedSecondsBeforePause ?: 0
                    val nm = getSystemService(NotificationManager::class.java)
                    nm.notify(NOTIFICATION_ID, buildNotification(secs, isPaused = true))
                }
            }
            ACTION_FINISH_SAVE -> {
                val habitId = activeHabitId ?: intent.getStringExtra(EXTRA_HABIT_ID) ?: return START_NOT_STICKY
                scope.launch {
                    tickerJob?.cancel()
                    victorySoundPlayer.stop()
                    goalVictoryPlayed = false
                    activeTargetSeconds = 0
                    repo.finishAndSaveTimer(habitId)
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
            else -> {
                scope.launch {
                    val existing = app.container.database.timerDao().getAnyActiveTimer()
                    if (existing == null) {
                        stopSelf()
                    } else {
                        val habitEntity = app.container.database.habitDao().getById(existing.habitId)
                        activeHabitId = existing.habitId
                        activeHabitTitle = habitEntity?.title ?: getString(R.string.app_name)
                        val dailyTarget = habitEntity?.targetIntensity?.coerceAtLeast(0) ?: 0
                        val todayIso = timeProvider.todayLocalDate().toString()
                        val alreadyLoggedToday = app.container.database.dailyLogDao()
                            .getLog(existing.habitId, todayIso)?.loggedIntensity?.coerceAtLeast(0) ?: 0
                        activeTargetSeconds = TimerEngine.computeRemainingTargetSeconds(
                            dailyTargetSeconds = dailyTarget,
                            alreadyLoggedTodaySeconds = alreadyLoggedToday,
                        )
                        val secs = TimerEngine.computeCurrentElapsedSeconds(
                            com.memorialo.app.domain.ActiveTimerSnapshot(
                                habitId = existing.habitId,
                                status = ActiveTimerStatus.valueOf(existing.state),
                                startedWallClockMs = existing.startedWallClockMs,
                                startedElapsedRealtimeMs = existing.startedElapsedRealtimeMs,
                                accumulatedSecondsBeforePause = existing.accumulatedSecondsBeforePause,
                                updatedAtMs = existing.updatedAtMs,
                            ),
                            timeProvider.elapsedRealtimeMs(),
                            timeProvider.nowEpochMs(),
                        )
                        goalVictoryPlayed = activeTargetSeconds <= 0 || secs >= activeTargetSeconds
                        startForeground(
                            NOTIFICATION_ID,
                            buildNotification(secs, isPaused = existing.state == ActiveTimerStatus.PAUSED.name),
                        )
                        if (existing.state == ActiveTimerStatus.RUNNING.name) {
                            startTicker()
                        }
                    }
                }
            }
        }
        return START_STICKY
    }

    private fun startTicker() {
        tickerJob?.cancel()
        val app = applicationContext as MemorialoApp
        val timeProvider = app.container.timeProvider
        val nm = getSystemService(NotificationManager::class.java)

        tickerJob = scope.launch {
            while (isActive) {
                val id = activeHabitId ?: break
                val snap = app.container.database.timerDao().getActiveTimer(id) ?: break
                val elapsed = TimerEngine.computeCurrentElapsedSeconds(
                    com.memorialo.app.domain.ActiveTimerSnapshot(
                        habitId = snap.habitId,
                        status = ActiveTimerStatus.valueOf(snap.state),
                        startedWallClockMs = snap.startedWallClockMs,
                        startedElapsedRealtimeMs = snap.startedElapsedRealtimeMs,
                        accumulatedSecondsBeforePause = snap.accumulatedSecondsBeforePause,
                        updatedAtMs = snap.updatedAtMs,
                    ),
                    timeProvider.elapsedRealtimeMs(),
                    timeProvider.nowEpochMs(),
                )
                if (TimerEngine.shouldTriggerGoalVictory(elapsed, activeTargetSeconds, goalVictoryPlayed)) {
                    goalVictoryPlayed = true
                    victorySoundPlayer.playVictoryFanfare()
                }
                nm.notify(
                    NOTIFICATION_ID,
                    buildNotification(elapsed, isPaused = snap.state == ActiveTimerStatus.PAUSED.name),
                )
                delay(1000L)
            }
        }
    }

    private fun buildNotification(elapsedSeconds: Int, isPaused: Boolean): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val habitId = activeHabitId.orEmpty()
        val toggleIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, HabitTimerForegroundService::class.java).apply {
                action = if (isPaused) ACTION_START_OR_RESUME else ACTION_PAUSE
                putExtra(EXTRA_HABIT_ID, habitId)
                putExtra(EXTRA_HABIT_TITLE, activeHabitTitle)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val saveIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, HabitTimerForegroundService::class.java).apply {
                action = ACTION_FINISH_SAVE
                putExtra(EXTRA_HABIT_ID, habitId)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val localizedCtx = AndroidLocaleApplier.createLocalizedContext(this)
        val title = if (isPaused) {
            localizedCtx.getString(R.string.timer_paused_title, activeHabitTitle)
        } else {
            localizedCtx.getString(R.string.timer_running_title, activeHabitTitle)
        }

        val formattedTime = TimerEngine.formatDurationHms(elapsedSeconds)
        val contentText = if (activeTargetSeconds > 0 && elapsedSeconds >= activeTargetSeconds) {
            "$formattedTime · ${localizedCtx.getString(R.string.goal_completed_badge)}"
        } else {
            formattedTime
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_memorialo)
            .setColor(NotificationBrandHelper.CLASSIC_ACCENT_COLOR)
            .setLargeIcon(NotificationBrandHelper.createClassicLogoBitmap())
            .setContentTitle(title)
            .setContentText(contentText)
            .setOngoing(!isPaused)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(
                0,
                localizedCtx.getString(if (isPaused) R.string.timer_resume else R.string.timer_pause),
                toggleIntent,
            )
            .addAction(0, localizedCtx.getString(R.string.timer_finish_save), saveIntent)
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val localizedCtx = AndroidLocaleApplier.createLocalizedContext(this)
            val channel = NotificationChannel(
                CHANNEL_ID,
                localizedCtx.getString(R.string.timer_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            )
            nm.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        victorySoundPlayer.stop()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "memorialo_habit_timer"
        private const val NOTIFICATION_ID = 4102
        const val EXTRA_HABIT_ID = "extra_habit_id"
        const val EXTRA_HABIT_TITLE = "extra_habit_title"
        const val ACTION_START_OR_RESUME = "com.memorialo.app.timer.START_OR_RESUME"
        const val ACTION_PAUSE = "com.memorialo.app.timer.PAUSE"
        const val ACTION_FINISH_SAVE = "com.memorialo.app.timer.FINISH_SAVE"

        fun startOrResume(context: Context, habitId: String, habitTitle: String) {
            val intent = Intent(context, HabitTimerForegroundService::class.java).apply {
                action = ACTION_START_OR_RESUME
                putExtra(EXTRA_HABIT_ID, habitId)
                putExtra(EXTRA_HABIT_TITLE, habitTitle)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun pause(context: Context, habitId: String) {
            context.startService(
                Intent(context, HabitTimerForegroundService::class.java).apply {
                    action = ACTION_PAUSE
                    putExtra(EXTRA_HABIT_ID, habitId)
                },
            )
        }

        fun finishAndSave(context: Context, habitId: String) {
            context.startService(
                Intent(context, HabitTimerForegroundService::class.java).apply {
                    action = ACTION_FINISH_SAVE
                    putExtra(EXTRA_HABIT_ID, habitId)
                },
            )
        }
    }
}
