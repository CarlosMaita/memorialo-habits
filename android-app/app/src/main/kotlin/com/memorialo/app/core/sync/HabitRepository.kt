package com.memorialo.app.core.sync

import android.content.Context
import androidx.room.withTransaction
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.memorialo.app.core.database.ActiveTimerStateEntity
import com.memorialo.app.core.database.HabitDailyLogEntity
import com.memorialo.app.core.database.HabitEntity
import com.memorialo.app.core.database.HabitTimerSessionEntity
import com.memorialo.app.core.database.LocalAppStateEntity
import com.memorialo.app.core.database.MemorialoDatabase
import com.memorialo.app.core.database.StreakFreezeEventEntity
import com.memorialo.app.core.database.SyncOutboxEntity
import com.memorialo.app.core.database.UuidV7
import com.memorialo.app.core.database.toDomain
import com.memorialo.app.core.i18n.LocaleApplier
import com.memorialo.app.core.i18n.SupportedLocale
import com.memorialo.app.core.network.AuthResponseDto
import com.memorialo.app.core.network.LoginEmailRequestDto
import com.memorialo.app.core.network.MemorialoApiClient
import com.memorialo.app.core.network.RegisterEmailRequestDto
import com.memorialo.app.core.network.SyncMutationDto
import com.memorialo.app.core.network.SyncPushRequestDto
import com.memorialo.app.core.time.TimeProvider
import com.memorialo.app.domain.ActiveTimerSnapshot
import com.memorialo.app.domain.ActiveTimerStatus
import com.memorialo.app.domain.AppThemeStyle
import com.memorialo.app.domain.DailyLogStatus
import com.memorialo.app.domain.FrequencyType
import com.memorialo.app.domain.Habit
import com.memorialo.app.domain.HabitDailyLog
import com.memorialo.app.domain.HabitDomainEngine
import com.memorialo.app.domain.IntensityType
import com.memorialo.app.domain.LocalAppState
import com.memorialo.app.domain.MonetizationPolicy
import com.memorialo.app.domain.RewardedActionType
import com.memorialo.app.domain.TimerEngine
import com.memorialo.app.domain.UnlockSource
import com.memorialo.app.feature.notifications.HabitReminderScheduler
import com.memorialo.app.feature.widget.HabitWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class HabitRepository(
    private val context: Context,
    private val db: MemorialoDatabase,
    private val apiClient: MemorialoApiClient,
    private val timeProvider: TimeProvider,
    private val localeApplier: LocaleApplier,
) {
    private val appStateDao = db.appStateDao()
    private val habitDao = db.habitDao()
    private val dailyLogDao = db.dailyLogDao()
    private val timerDao = db.timerDao()
    private val freezeDao = db.streakFreezeDao()
    private val outboxDao = db.outboxDao()

    suspend fun ensureAppState(): LocalAppState {
        val existing = appStateDao.getState()
        if (existing != null) return existing.toDomain()

        val initial = LocalAppStateEntity(
            id = 1,
            localDeviceId = UuidV7.nextString(timeProvider.nowEpochMs()),
            preferredLocale = SupportedLocale.fromSystemLocale().code,
            updatedAtMs = timeProvider.nowEpochMs(),
        )
        appStateDao.upsert(initial)
        return initial.toDomain()
    }

    fun observeAppState(): Flow<LocalAppState?> = appStateDao.observeState().map { it?.toDomain() }

    fun observeActiveHabits(): Flow<List<Habit>> =
        habitDao.observeActiveHabits().map { list -> list.map { it.toDomain() } }

    fun observeArchivedHabits(): Flow<List<Habit>> =
        habitDao.observeArchivedHabits().map { list -> list.map { it.toDomain() } }

    fun observeHabit(habitId: String): Flow<Habit?> =
        habitDao.observeById(habitId).map { it?.toDomain() }

    fun observeLogsForHabit(habitId: String): Flow<List<HabitDailyLog>> =
        dailyLogDao.observeLogsForHabit(habitId).map { list -> list.map { it.toDomain() } }

    fun observeLogsBetween(start: LocalDate, end: LocalDate): Flow<List<HabitDailyLog>> =
        dailyLogDao.observeLogsBetweenDates(start.toString(), end.toString())
            .map { list -> list.map { it.toDomain() } }

    fun observeAllLogs(): Flow<List<HabitDailyLog>> =
        dailyLogDao.observeAllLogs().map { list -> list.map { it.toDomain() } }

    fun observeActiveTimer(): Flow<ActiveTimerSnapshot?> =
        timerDao.observeAnyActiveTimer().map { it?.toDomain() }

    fun observePendingSyncCount(): Flow<Int> = outboxDao.observePendingCount()

    suspend fun getActiveHabitCount(): Int = habitDao.getActiveHabitCount()

    suspend fun createHabit(
        desire: String,
        title: String,
        intensityType: IntensityType,
        targetIntensity: Int,
        intensityUnit: String,
        frequencyType: FrequencyType,
        frequencyValue: Int,
        consumeExtraCreditIfNeeded: Boolean = false,
        reminderEnabled: Boolean = false,
        reminderHour: Int? = null,
        reminderMinute: Int? = null,
    ): Habit {
        val state = ensureAppState()
        val nowMs = timeProvider.nowEpochMs()
        val today = timeProvider.todayLocalDate()
        val habitId = UuidV7.nextString(nowMs)

        val entity = HabitEntity(
            id = habitId,
            userId = state.loggedInUserId,
            desire = desire.trim(),
            title = title.trim(),
            intensityType = intensityType.name,
            targetIntensity = targetIntensity,
            intensityUnit = intensityUnit.trim(),
            frequencyType = frequencyType.name,
            frequencyValue = frequencyValue,
            startedOn = today.toString(),
            reminderEnabled = if (reminderEnabled && reminderHour != null && reminderMinute != null) 1 else 0,
            reminderHour = if (reminderEnabled) reminderHour else null,
            reminderMinute = if (reminderEnabled) reminderMinute else null,
            clientUpdatedAtMs = nowMs,
        )

        val payload = buildJsonObject {
            put("desire", entity.desire)
            put("title", entity.title)
            put("intensityType", entity.intensityType)
            put("targetIntensity", entity.targetIntensity)
            put("intensityUnit", entity.intensityUnit)
            put("frequencyType", entity.frequencyType)
            put("frequencyValue", entity.frequencyValue)
            put("startedOn", entity.startedOn)
            put("colorHex", entity.colorHex)
            put("isArchived", false)
        }

        db.withTransaction {
            if (consumeExtraCreditIfNeeded && state.extraHabitCredits > 0) {
                val curr = appStateDao.getState()!!
                appStateDao.upsert(
                    curr.copy(
                        extraHabitCredits = (curr.extraHabitCredits - 1).coerceAtLeast(0),
                        updatedAtMs = nowMs,
                    ),
                )
            }
            habitDao.upsert(entity)
            outboxDao.enqueue(
                SyncOutboxEntity(
                    mutationId = UuidV7.nextString(nowMs),
                    entityType = "HABIT",
                    entityId = habitId,
                    operation = "UPSERT",
                    payloadJson = payload.toString(),
                    createdAtMs = nowMs,
                ),
            )
        }
        val domainHabit = entity.toDomain()
        if (domainHabit.reminderEnabled) {
            HabitReminderScheduler.schedule(context, domainHabit)
        }
        triggerImmediateSyncIfLoggedIn()
        return domainHabit
    }

    suspend fun updateHabitReminder(
        habitId: String,
        enabled: Boolean,
        hour: Int?,
        minute: Int?,
    ) {
        val existing = habitDao.getById(habitId) ?: return
        val nowMs = timeProvider.nowEpochMs()
        val updated = existing.copy(
            reminderEnabled = if (enabled && hour != null && minute != null) 1 else 0,
            reminderHour = hour ?: existing.reminderHour,
            reminderMinute = minute ?: existing.reminderMinute,
            clientUpdatedAtMs = nowMs,
        )
        habitDao.upsert(updated)
        val domainHabit = updated.toDomain()
        if (domainHabit.reminderEnabled && !domainHabit.isArchived) {
            HabitReminderScheduler.schedule(context, domainHabit)
        } else {
            HabitReminderScheduler.cancel(context, habitId)
        }
    }

    suspend fun updateHabit(
        habitId: String,
        desire: String,
        title: String,
        intensityType: IntensityType,
        targetIntensity: Int,
        intensityUnit: String,
        frequencyType: FrequencyType,
        frequencyValue: Int,
        reminderEnabled: Boolean,
        reminderHour: Int?,
        reminderMinute: Int?,
    ): Habit? {
        val existing = habitDao.getById(habitId) ?: return null
        val nowMs = timeProvider.nowEpochMs()
        val updated = existing.copy(
            desire = desire.trim(),
            title = title.trim(),
            intensityType = intensityType.name,
            targetIntensity = targetIntensity,
            intensityUnit = intensityUnit.trim(),
            frequencyType = frequencyType.name,
            frequencyValue = frequencyValue,
            reminderEnabled = if (reminderEnabled && reminderHour != null && reminderMinute != null) 1 else 0,
            reminderHour = if (reminderEnabled) reminderHour else null,
            reminderMinute = if (reminderEnabled) reminderMinute else null,
            clientUpdatedAtMs = nowMs,
        )

        val payload = buildJsonObject {
            put("desire", updated.desire)
            put("title", updated.title)
            put("intensityType", updated.intensityType)
            put("targetIntensity", updated.targetIntensity)
            put("intensityUnit", updated.intensityUnit)
            put("frequencyType", updated.frequencyType)
            put("frequencyValue", updated.frequencyValue)
            put("startedOn", updated.startedOn)
            put("colorHex", updated.colorHex)
            put("isArchived", updated.isArchived == 1)
        }

        db.withTransaction {
            habitDao.upsert(updated)
            outboxDao.enqueue(
                SyncOutboxEntity(
                    mutationId = UuidV7.nextString(nowMs),
                    entityType = "HABIT",
                    entityId = habitId,
                    operation = "UPSERT",
                    payloadJson = payload.toString(),
                    createdAtMs = nowMs,
                ),
            )
        }

        val domainHabit = updated.toDomain()
        if (domainHabit.reminderEnabled && !domainHabit.isArchived) {
            HabitReminderScheduler.schedule(context, domainHabit)
        } else {
            HabitReminderScheduler.cancel(context, habitId)
        }
        triggerImmediateSyncIfLoggedIn()
        return domainHabit
    }

    suspend fun setHabitArchived(habitId: String, archived: Boolean) {
        val existing = habitDao.getById(habitId) ?: return
        val nowMs = timeProvider.nowEpochMs()
        val updated = existing.copy(
            isArchived = if (archived) 1 else 0,
            clientUpdatedAtMs = nowMs,
        )

        val payload = buildJsonObject {
            put("desire", updated.desire)
            put("title", updated.title)
            put("intensityType", updated.intensityType)
            put("targetIntensity", updated.targetIntensity)
            put("intensityUnit", updated.intensityUnit)
            put("frequencyType", updated.frequencyType)
            put("frequencyValue", updated.frequencyValue)
            put("startedOn", updated.startedOn)
            put("colorHex", updated.colorHex)
            put("isArchived", archived)
        }

        db.withTransaction {
            habitDao.upsert(updated)
            outboxDao.enqueue(
                SyncOutboxEntity(
                    mutationId = UuidV7.nextString(nowMs),
                    entityType = "HABIT",
                    entityId = habitId,
                    operation = "UPSERT",
                    payloadJson = payload.toString(),
                    createdAtMs = nowMs,
                ),
            )
        }

        val domainHabit = updated.toDomain()
        if (archived || !domainHabit.reminderEnabled) {
            HabitReminderScheduler.cancel(context, habitId)
        } else {
            HabitReminderScheduler.schedule(context, domainHabit)
        }
        triggerImmediateSyncIfLoggedIn()
    }

    suspend fun updateThemeStyle(style: AppThemeStyle) {
        ensureAppState()
        val curr = appStateDao.getState() ?: return
        appStateDao.upsert(
            curr.copy(
                themeStyle = style.code,
                updatedAtMs = timeProvider.nowEpochMs(),
            ),
        )
    }

    suspend fun markOnboardingCompleted() {
        ensureAppState()
        val curr = appStateDao.getState() ?: return
        if (curr.onboardingCompleted == 1) return
        appStateDao.upsert(
            curr.copy(
                onboardingCompleted = 1,
                updatedAtMs = timeProvider.nowEpochMs(),
            ),
        )
    }

    suspend fun deleteAccount() {
        apiClient.deleteAccount()
        val allHabits = habitDao.getAllNonDeleted()
        allHabits.forEach { HabitReminderScheduler.cancel(context, it.id) }

        val nowMs = timeProvider.nowEpochMs()
        db.withTransaction {
            outboxDao.deleteAll()
            freezeDao.deleteAll()
            timerDao.deleteAllActiveTimers()
            timerDao.deleteAllSessions()
            dailyLogDao.deleteAll()
            habitDao.deleteAll()
            val curr = appStateDao.getState()
            if (curr != null) {
                appStateDao.upsert(
                    curr.copy(
                        loggedInUserId = null,
                        loggedInEmail = null,
                        lastPullServerVersion = 0,
                        isProCached = 0,
                        proEntitlementUntilMs = null,
                        proMonthlyFreezesRemaining = 0,
                        extraHabitCredits = 0,
                        weekEditUnlockedUntilMs = 0,
                        onboardingCompleted = 0,
                        updatedAtMs = nowMs,
                    ),
                )
            }
        }
        HabitWidgetProvider.requestUpdate(context)
    }

    suspend fun setDailyAchievement(
        habitId: String,
        logDate: LocalDate,
        totalIntensity: Int,
        unlockSource: UnlockSource = UnlockSource.LIVE,
        notes: String? = null,
    ): Boolean {
        val existingLog = dailyLogDao.getLog(habitId, logDate.toString())
        val timerSeconds = existingLog?.timerIntensitySeconds ?: 0
        val manualIntensity = (totalIntensity - timerSeconds).coerceAtLeast(0)
        return logDailyIntensity(
            habitId = habitId,
            logDate = logDate,
            manualIntensity = manualIntensity,
            unlockSource = unlockSource,
            notes = notes,
        )
    }

    suspend fun addManualIntensity(
        habitId: String,
        logDate: LocalDate,
        deltaIntensity: Int,
        unlockSource: UnlockSource = UnlockSource.LIVE,
    ): Boolean {
        if (deltaIntensity <= 0) return false
        val existingLog = dailyLogDao.getLog(habitId, logDate.toString())
        val updatedManual = (existingLog?.manualIntensity ?: 0) + deltaIntensity
        return logDailyIntensity(
            habitId = habitId,
            logDate = logDate,
            manualIntensity = updatedManual,
            unlockSource = unlockSource,
        )
    }

    suspend fun logDailyIntensity(
        habitId: String,
        logDate: LocalDate,
        manualIntensity: Int,
        unlockSource: UnlockSource = UnlockSource.LIVE,
        notes: String? = null,
    ): Boolean {
        val state = ensureAppState()
        val nowMs = timeProvider.nowEpochMs()
        val habit = habitDao.getById(habitId) ?: return false
        val existingLog = dailyLogDao.getLog(habitId, logDate.toString())
        val freeze = freezeDao.getFreeze(habitId, logDate.toString())

        val timerSeconds = existingLog?.timerIntensitySeconds ?: 0
        val loggedIntensity = (manualIntensity.coerceAtLeast(0)) + timerSeconds
        val targetSnapshot = existingLog?.targetSnapshot ?: habit.targetIntensity
        val isFrozen = freeze != null && loggedIntensity == 0
        val level = HabitDomainEngine.computeIntensityLevel(loggedIntensity, targetSnapshot)
        val status = HabitDomainEngine.computeStatus(loggedIntensity, targetSnapshot, isFrozen)
        val logId = existingLog?.id ?: UuidV7.nextString(nowMs)

        val logEntity = HabitDailyLogEntity(
            id = logId,
            habitId = habitId,
            userId = state.loggedInUserId,
            logDate = logDate.toString(),
            loggedIntensity = loggedIntensity,
            manualIntensity = manualIntensity.coerceAtLeast(0),
            timerIntensitySeconds = timerSeconds,
            targetSnapshot = targetSnapshot,
            intensityLevel = level,
            status = status.name,
            unlockSource = unlockSource.name,
            notes = notes ?: existingLog?.notes,
            clientUpdatedAtMs = nowMs,
        )

        val payload = buildJsonObject {
            put("habitId", habitId)
            put("logDate", logDate.toString())
            put("manualIntensity", logEntity.manualIntensity)
            put("targetSnapshot", targetSnapshot)
            put("unlockSource", unlockSource.name)
            if (logEntity.notes != null) put("notes", logEntity.notes)
        }

        db.withTransaction {
            dailyLogDao.upsert(logEntity)
            recomputeAndPersistHabitStatsTx(habitId, nowMs)
            outboxDao.enqueue(
                SyncOutboxEntity(
                    mutationId = UuidV7.nextString(nowMs),
                    entityType = "DAILY_LOG",
                    entityId = logId,
                    operation = "UPSERT",
                    payloadJson = payload.toString(),
                    createdAtMs = nowMs,
                ),
            )
        }
        return triggerImmediateSyncIfLoggedIn()
    }

    suspend fun startOrResumeTimer(habitId: String) {
        val nowMs = timeProvider.nowEpochMs()
        val elapsedMs = timeProvider.elapsedRealtimeMs()
        val existing = timerDao.getActiveTimer(habitId)

        val updated = if (existing == null) {
            ActiveTimerStateEntity(
                habitId = habitId,
                state = ActiveTimerStatus.RUNNING.name,
                startedWallClockMs = nowMs,
                startedElapsedRealtimeMs = elapsedMs,
                accumulatedSecondsBeforePause = 0,
                updatedAtMs = nowMs,
            )
        } else {
            existing.copy(
                state = ActiveTimerStatus.RUNNING.name,
                startedWallClockMs = nowMs,
                startedElapsedRealtimeMs = elapsedMs,
                updatedAtMs = nowMs,
            )
        }
        timerDao.upsertActiveTimer(updated)
    }

    suspend fun pauseTimer(habitId: String) {
        val existing = timerDao.getActiveTimer(habitId) ?: return
        val nowMs = timeProvider.nowEpochMs()
        val elapsedMs = timeProvider.elapsedRealtimeMs()
        val totalSeconds = TimerEngine.computeCurrentElapsedSeconds(
            existing.toDomain(),
            elapsedMs,
            nowMs,
        )
        timerDao.upsertActiveTimer(
            existing.copy(
                state = ActiveTimerStatus.PAUSED.name,
                accumulatedSecondsBeforePause = totalSeconds,
                updatedAtMs = nowMs,
            ),
        )
    }

    suspend fun finishAndSaveTimer(habitId: String): Int {
        val active = timerDao.getActiveTimer(habitId) ?: return 0
        val nowMs = timeProvider.nowEpochMs()
        val elapsedMs = timeProvider.elapsedRealtimeMs()
        val durationSeconds = TimerEngine.computeCurrentElapsedSeconds(
            active.toDomain(),
            elapsedMs,
            nowMs,
        )
        if (durationSeconds <= 0) {
            timerDao.deleteActiveTimer(habitId)
            return 0
        }

        val state = ensureAppState()
        val habit = habitDao.getById(habitId) ?: return 0
        val logDate = timeProvider.todayLocalDate()
        val sessionId = UuidV7.nextString(nowMs)
        val startedMs = (nowMs - durationSeconds * 1000L).coerceAtMost(nowMs)

        val sessionEntity = HabitTimerSessionEntity(
            id = sessionId,
            habitId = habitId,
            userId = state.loggedInUserId,
            logDate = logDate.toString(),
            startedAtMs = startedMs,
            endedAtMs = nowMs,
            durationSeconds = durationSeconds,
            clientUpdatedAtMs = nowMs,
        )

        val payload = buildJsonObject {
            put("habitId", habitId)
            put("logDate", logDate.toString())
            put("startedAt", Instant.ofEpochMilli(startedMs).toString())
            put("endedAt", Instant.ofEpochMilli(nowMs).toString())
            put("durationSeconds", durationSeconds)
            put("targetSnapshot", habit.targetIntensity)
        }

        db.withTransaction {
            timerDao.deleteActiveTimer(habitId)
            timerDao.insertSession(sessionEntity)
            val totalTimer = timerDao.sumDurationForHabitDate(habitId, logDate.toString())
            val existingLog = dailyLogDao.getLog(habitId, logDate.toString())
            val manual = existingLog?.manualIntensity ?: 0
            val targetSnapshot = existingLog?.targetSnapshot ?: habit.targetIntensity
            val logged = manual + totalTimer
            val level = HabitDomainEngine.computeIntensityLevel(logged, targetSnapshot)
            val status = HabitDomainEngine.computeStatus(logged, targetSnapshot, isFrozen = false)

            dailyLogDao.upsert(
                HabitDailyLogEntity(
                    id = existingLog?.id ?: UuidV7.nextString(nowMs),
                    habitId = habitId,
                    userId = state.loggedInUserId,
                    logDate = logDate.toString(),
                    loggedIntensity = logged,
                    manualIntensity = manual,
                    timerIntensitySeconds = totalTimer,
                    targetSnapshot = targetSnapshot,
                    intensityLevel = level,
                    status = status.name,
                    unlockSource = existingLog?.unlockSource ?: UnlockSource.LIVE.name,
                    notes = existingLog?.notes,
                    clientUpdatedAtMs = nowMs,
                ),
            )
            recomputeAndPersistHabitStatsTx(habitId, nowMs)
            outboxDao.enqueue(
                SyncOutboxEntity(
                    mutationId = UuidV7.nextString(nowMs),
                    entityType = "TIMER_SESSION",
                    entityId = sessionId,
                    operation = "INSERT",
                    payloadJson = payload.toString(),
                    createdAtMs = nowMs,
                ),
            )
        }
        triggerImmediateSyncIfLoggedIn()
        return durationSeconds
    }

    suspend fun freezeStreak(
        habitId: String,
        frozenDate: LocalDate,
        fundingSource: String,
        adNonce: String? = null,
    ) {
        val state = ensureAppState()
        val habit = habitDao.getById(habitId) ?: return
        val nowMs = timeProvider.nowEpochMs()
        val freezeId = UuidV7.nextString(nowMs)

        val payload = buildJsonObject {
            put("habitId", habitId)
            put("frozenDate", frozenDate.toString())
            put("fundingSource", fundingSource)
            if (adNonce != null) put("clientNonce", adNonce)
        }

        db.withTransaction {
            freezeDao.insert(
                StreakFreezeEventEntity(
                    id = freezeId,
                    habitId = habitId,
                    userId = state.loggedInUserId,
                    frozenDate = frozenDate.toString(),
                    fundingSource = fundingSource,
                    adNonce = adNonce,
                    clientUpdatedAtMs = nowMs,
                ),
            )

            val existingLog = dailyLogDao.getLog(habitId, frozenDate.toString())
            if (existingLog == null) {
                dailyLogDao.upsert(
                    HabitDailyLogEntity(
                        id = UuidV7.nextString(nowMs),
                        habitId = habitId,
                        userId = state.loggedInUserId,
                        logDate = frozenDate.toString(),
                        loggedIntensity = 0,
                        manualIntensity = 0,
                        timerIntensitySeconds = 0,
                        targetSnapshot = habit.targetIntensity,
                        intensityLevel = 0,
                        status = DailyLogStatus.FROZEN.name,
                        unlockSource = UnlockSource.LIVE.name,
                        clientUpdatedAtMs = nowMs,
                    ),
                )
            } else if (existingLog.loggedIntensity == 0) {
                dailyLogDao.upsert(
                    existingLog.copy(
                        status = DailyLogStatus.FROZEN.name,
                        intensityLevel = 0,
                        clientUpdatedAtMs = nowMs,
                    ),
                )
            }

            if (fundingSource == "PRO_QUOTA") {
                val curr = appStateDao.getState()!!
                appStateDao.upsert(
                    curr.copy(
                        proMonthlyFreezesRemaining = (curr.proMonthlyFreezesRemaining - 1).coerceAtLeast(0),
                        updatedAtMs = nowMs,
                    ),
                )
            }

            recomputeAndPersistHabitStatsTx(habitId, nowMs)
            outboxDao.enqueue(
                SyncOutboxEntity(
                    mutationId = UuidV7.nextString(nowMs),
                    entityType = "STREAK_FREEZE",
                    entityId = freezeId,
                    operation = "INSERT",
                    payloadJson = payload.toString(),
                    createdAtMs = nowMs,
                ),
            )
        }
        triggerImmediateSyncIfLoggedIn()
    }

    suspend fun grantRewardedAdUnlock(actionType: RewardedActionType) {
        val state = ensureAppState()
        val nowMs = timeProvider.nowEpochMs()
        val curr = appStateDao.getState()!!
        val updated = when (actionType) {
            RewardedActionType.CREATE_EXTRA_HABIT ->
                curr.copy(extraHabitCredits = curr.extraHabitCredits + 1, updatedAtMs = nowMs)
            RewardedActionType.UNLOCK_WEEK_LOGS ->
                curr.copy(
                    weekEditUnlockedUntilMs = nowMs + MonetizationPolicy.WEEK_UNLOCK_DURATION_MS,
                    updatedAtMs = nowMs,
                )
            RewardedActionType.FREEZE_STREAK,
            RewardedActionType.VIEW_STATS,
            RewardedActionType.FIRST_DAILY_LOG,
            -> curr.copy(updatedAtMs = nowMs)
        }
        if (state.loggedInUserId != null || updated != curr) {
            appStateDao.upsert(updated)
        }
    }

    suspend fun activateProSubscription(basePlanId: String, purchaseToken: String) {
        val state = ensureAppState()
        val nowMs = timeProvider.nowEpochMs()
        val fallbackDuration = when (basePlanId) {
            "pro-lifetime" -> 36_500L
            "pro-yearly-30off" -> 365L
            else -> 30L
        }
        var proUntilMs = nowMs + fallbackDuration * 86_400_000L
        var freezes = 4

        if (state.loggedInUserId != null) {
            runCatching {
                val verified = apiClient.verifySubscription(basePlanId, purchaseToken)
                proUntilMs = Instant.parse(verified.proExpiresAt).toEpochMilli()
                freezes = verified.proMonthlyFreezesRemaining
            }
        }

        val curr = appStateDao.getState()!!
        appStateDao.upsert(
            curr.copy(
                isProCached = 1,
                proEntitlementUntilMs = proUntilMs,
                proMonthlyFreezesRemaining = freezes,
                updatedAtMs = nowMs,
            ),
        )
    }

    /**
     * First-time registration via Email + Password requiring explicit user language choice ('en'|'es'|'pt').
     * Applies locale immediately and merges all anonymous offline Room rows into the newly created account.
     */
    suspend fun registerByEmail(
        email: String,
        password: String,
        displayName: String,
        chosenLocale: SupportedLocale,
    ): AuthResponseDto {
        val state = ensureAppState()
        localeApplier.apply(chosenLocale)

        val response = apiClient.registerByEmail(
            RegisterEmailRequestDto(
                email = email.trim(),
                password = password,
                displayName = displayName.trim(),
                preferredLocale = chosenLocale.code,
                timezone = timeProvider.currentZoneId().id,
                deviceId = state.localDeviceId,
                deviceName = android.os.Build.MODEL ?: "Android Device",
            ),
        )
        mergeOfflineDataIntoAccount(
            userId = response.user.id,
            email = response.user.email,
            locale = SupportedLocale.fromCode(response.user.preferredLocale),
            isPro = response.user.isPro,
            proUntilMs = response.user.proExpiresAt?.let { Instant.parse(it).toEpochMilli() },
            freezesRemaining = response.user.proMonthlyFreezesRemaining,
        )
        triggerImmediateSyncIfLoggedIn()
        return response
    }

    suspend fun loginByEmail(email: String, password: String): AuthResponseDto {
        val state = ensureAppState()
        val response = apiClient.loginByEmail(
            LoginEmailRequestDto(
                email = email.trim(),
                password = password,
                deviceId = state.localDeviceId,
                deviceName = android.os.Build.MODEL ?: "Android Device",
            ),
        )
        val accountLocale = SupportedLocale.fromCode(response.user.preferredLocale)
        localeApplier.apply(accountLocale)

        mergeOfflineDataIntoAccount(
            userId = response.user.id,
            email = response.user.email,
            locale = accountLocale,
            isPro = response.user.isPro,
            proUntilMs = response.user.proExpiresAt?.let { Instant.parse(it).toEpochMilli() },
            freezesRemaining = response.user.proMonthlyFreezesRemaining,
        )
        triggerImmediateSyncIfLoggedIn()
        return response
    }

    suspend fun updatePreferredLocale(locale: SupportedLocale) {
        val state = ensureAppState()
        localeApplier.apply(locale)
        val curr = appStateDao.getState()!!
        appStateDao.upsert(
            curr.copy(
                preferredLocale = locale.code,
                localeConfirmedOnRegister = 1,
                updatedAtMs = timeProvider.nowEpochMs(),
            ),
        )
        if (state.loggedInUserId != null) {
            runCatching { apiClient.updatePreferredLocale(locale.code) }
        }
    }

    suspend fun logout() {
        apiClient.logout()
        val curr = appStateDao.getState() ?: return
        appStateDao.upsert(
            curr.copy(
                loggedInUserId = null,
                loggedInEmail = null,
                lastPullServerVersion = 0,
                updatedAtMs = timeProvider.nowEpochMs(),
            ),
        )
    }

    suspend fun syncNow(): Boolean {
        val state = ensureAppState()
        if (state.loggedInUserId == null) return false

        // 1. Push outbox batches
        while (true) {
            val batch = outboxDao.getPendingBatch(100)
            if (batch.isEmpty()) break
            val mutations = batch.map { item ->
                SyncMutationDto(
                    mutationId = item.mutationId,
                    entityType = item.entityType,
                    entityId = item.entityId,
                    operation = item.operation,
                    clientUpdatedAt = Instant.ofEpochMilli(item.createdAtMs).toString(),
                    payload = Json.decodeFromString(JsonObject.serializer(), item.payloadJson),
                )
            }
            val pushRes = apiClient.pushSync(
                SyncPushRequestDto(deviceId = state.localDeviceId, mutations = mutations),
            )
            if (pushRes.ackedMutationIds.isNotEmpty()) {
                outboxDao.deleteByIds(pushRes.ackedMutationIds)
            }
        }

        // 2. Pull remote deltas incrementally
        var cursor = appStateDao.getState()?.lastPullServerVersion ?: 0L
        while (true) {
            val pullRes = apiClient.pullSync(sinceVersion = cursor, limit = 250)
            db.withTransaction {
                if (pullRes.changes.habits.isNotEmpty()) {
                    val localById = habitDao.getAllNonDeleted().associateBy { it.id }
                    habitDao.upsertAll(
                        pullRes.changes.habits.map { h ->
                            val existingLocal = localById[h.id]
                            HabitEntity(
                                id = h.id,
                                userId = h.userId,
                                desire = h.desire,
                                title = h.title,
                                intensityType = h.intensityType,
                                targetIntensity = h.targetIntensity,
                                intensityUnit = h.intensityUnit,
                                frequencyType = h.frequencyType,
                                frequencyValue = h.frequencyValue,
                                startedOn = h.startedOn,
                                consolidationGoalDays = h.consolidationGoalDays,
                                consolidatedDaysCount = h.consolidatedDaysCount,
                                consolidatedAtMs = h.consolidatedAt?.let { Instant.parse(it).toEpochMilli() },
                                currentStreak = h.currentStreak,
                                bestStreak = h.bestStreak,
                                colorHex = h.colorHex,
                                isArchived = if (h.isArchived) 1 else 0,
                                reminderEnabled = existingLocal?.reminderEnabled ?: 0,
                                reminderHour = existingLocal?.reminderHour,
                                reminderMinute = existingLocal?.reminderMinute,
                                clientUpdatedAtMs = Instant.parse(h.clientUpdatedAt).toEpochMilli(),
                                serverVersion = h.serverVersion,
                                deletedAtMs = h.deletedAt?.let { Instant.parse(it).toEpochMilli() },
                            )
                        },
                    )
                }

                if (pullRes.changes.dailyLogs.isNotEmpty()) {
                    dailyLogDao.upsertAll(
                        pullRes.changes.dailyLogs.map { l ->
                            HabitDailyLogEntity(
                                id = l.id,
                                habitId = l.habitId,
                                userId = l.userId,
                                logDate = l.logDate,
                                loggedIntensity = l.loggedIntensity,
                                manualIntensity = l.manualIntensity,
                                timerIntensitySeconds = l.timerIntensitySeconds,
                                targetSnapshot = l.targetSnapshot,
                                intensityLevel = l.intensityLevel,
                                status = l.status,
                                unlockSource = l.unlockSource,
                                notes = l.notes,
                                clientUpdatedAtMs = Instant.parse(l.clientUpdatedAt).toEpochMilli(),
                                serverVersion = l.serverVersion,
                            )
                        },
                    )
                }

                if (pullRes.changes.timerSessions.isNotEmpty()) {
                    timerDao.insertSessions(
                        pullRes.changes.timerSessions.map { s ->
                            HabitTimerSessionEntity(
                                id = s.id,
                                habitId = s.habitId,
                                userId = s.userId,
                                logDate = s.logDate,
                                startedAtMs = Instant.parse(s.startedAt).toEpochMilli(),
                                endedAtMs = Instant.parse(s.endedAt).toEpochMilli(),
                                durationSeconds = s.durationSeconds,
                                clientUpdatedAtMs = Instant.parse(s.clientUpdatedAt).toEpochMilli(),
                                serverVersion = s.serverVersion,
                            )
                        },
                    )
                }

                if (pullRes.changes.streakFreezes.isNotEmpty()) {
                    freezeDao.insertAll(
                        pullRes.changes.streakFreezes.map { f ->
                            StreakFreezeEventEntity(
                                id = f.id,
                                habitId = f.habitId,
                                userId = f.userId,
                                frozenDate = f.frozenDate,
                                fundingSource = f.fundingSource,
                                clientUpdatedAtMs = Instant.parse(f.clientUpdatedAt).toEpochMilli(),
                                serverVersion = f.serverVersion,
                            )
                        },
                    )
                }

                val curr = appStateDao.getState()!!
                val prof = pullRes.userProfile
                appStateDao.upsert(
                    curr.copy(
                        lastPullServerVersion = pullRes.nextVersion,
                        isProCached = if (prof?.isPro == true) 1 else curr.isProCached,
                        proEntitlementUntilMs = prof?.proExpiresAt?.let { Instant.parse(it).toEpochMilli() }
                            ?: curr.proEntitlementUntilMs,
                        proMonthlyFreezesRemaining = prof?.proMonthlyFreezesRemaining
                            ?: curr.proMonthlyFreezesRemaining,
                        updatedAtMs = timeProvider.nowEpochMs(),
                    ),
                )
            }
            cursor = pullRes.nextVersion
            if (!pullRes.hasMore) break
        }
        HabitWidgetProvider.requestUpdate(context)
        return true
    }

    private suspend fun mergeOfflineDataIntoAccount(
        userId: String,
        email: String,
        locale: SupportedLocale,
        isPro: Boolean,
        proUntilMs: Long?,
        freezesRemaining: Int,
    ) {
        val nowMs = timeProvider.nowEpochMs()
        db.withTransaction {
            habitDao.claimAnonymousHabits(userId)
            dailyLogDao.claimAnonymousLogs(userId)
            timerDao.claimAnonymousSessions(userId)
            freezeDao.claimAnonymousFreezes(userId)

            val curr = appStateDao.getState()!!
            appStateDao.upsert(
                curr.copy(
                    loggedInUserId = userId,
                    loggedInEmail = email,
                    preferredLocale = locale.code,
                    localeConfirmedOnRegister = 1,
                    isProCached = if (isPro || curr.isProCached == 1) 1 else 0,
                    proEntitlementUntilMs = proUntilMs ?: curr.proEntitlementUntilMs,
                    proMonthlyFreezesRemaining = freezesRemaining,
                    updatedAtMs = nowMs,
                ),
            )
        }
    }

    private suspend fun recomputeAndPersistHabitStatsTx(habitId: String, nowMs: Long) {
        val habit = habitDao.getById(habitId) ?: return
        val logs = dailyLogDao.getLogsForHabit(habitId).map { it.toDomain() }
        val metrics = HabitDomainEngine.recomputeMetrics(
            frequencyType = FrequencyType.valueOf(habit.frequencyType),
            frequencyValue = habit.frequencyValue,
            logs = logs,
            today = timeProvider.todayLocalDate(),
        )
        val alreadyConsolidated = habit.consolidatedAtMs != null
        habitDao.upsert(
            habit.copy(
                consolidatedDaysCount = if (alreadyConsolidated) HabitDomainEngine.CONSOLIDATION_GOAL_DAYS else metrics.consolidatedDaysCount,
                consolidatedAtMs = habit.consolidatedAtMs ?: if (metrics.shouldMarkConsolidated) nowMs else null,
                currentStreak = metrics.currentStreak,
                bestStreak = maxOf(habit.bestStreak, metrics.bestStreak),
                clientUpdatedAtMs = nowMs,
            ),
        )
    }

    private suspend fun triggerImmediateSyncIfLoggedIn(): Boolean {
        HabitWidgetProvider.requestUpdate(context)
        enqueueBackgroundSync()
        val state = appStateDao.getState() ?: return false
        if (state.loggedInUserId == null) return false
        return withContext(Dispatchers.IO) {
            runCatching { syncNow() }.getOrDefault(false)
        }
    }

    fun enqueueBackgroundSync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "memorialo_delta_sync",
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }
}
