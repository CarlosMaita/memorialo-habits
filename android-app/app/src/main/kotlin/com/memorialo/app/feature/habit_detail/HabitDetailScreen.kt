package com.memorialo.app.feature.habit_detail

import android.Manifest
import android.app.Activity
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memorialo.app.AppContainer
import com.memorialo.app.R
import com.memorialo.app.domain.AccessDecision
import com.memorialo.app.domain.IntensityType
import com.memorialo.app.domain.MonetizationPolicy
import com.memorialo.app.domain.RewardedActionType
import com.memorialo.app.domain.UnlockSource
import com.memorialo.app.feature.notifications.HabitReminderScheduler
import com.memorialo.app.ui.components.CelebrationConfettiOverlay
import com.memorialo.app.ui.components.Consolidation21DaysGrid
import com.memorialo.app.ui.components.GitHubYearHeatmap
import com.memorialo.app.ui.components.MemorialoIcons
import com.memorialo.app.ui.components.SlideToFillProgressBar
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitDetailScreen(
    habitId: String,
    selectedDateIso: String? = null,
    container: AppContainer,
    onEditHabit: () -> Unit,
    onArchived: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenTimer: () -> Unit,
    onOpenPaywall: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val today = remember { container.timeProvider.todayLocalDate() }
    val targetDate = remember(selectedDateIso, today) {
        selectedDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: today
    }
    val isPastDay = targetDate.isBefore(today)

    val habit by container.repository.observeHabit(habitId).collectAsStateWithLifecycle(initialValue = null)
    val logs by container.repository.observeLogsForHabit(habitId).collectAsStateWithLifecycle(initialValue = emptyList())
    val appState by container.repository.observeAppState().collectAsStateWithLifecycle(initialValue = null)

    var showFreezePrompt by remember { mutableStateOf(false) }
    var showStatsAdPrompt by remember { mutableStateOf(false) }
    var pendingFirstLogValue by remember { mutableStateOf<Int?>(null) }
    var showArchiveConfirm by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }
    var syncStatusRes by remember { mutableStateOf<Int?>(null) }
    var reminderNoticeRes by remember { mutableStateOf<Int?>(null) }
    var celebrationKey by remember { mutableIntStateOf(0) }

    val currentHabit = habit ?: return
    val dayLog = logs.firstOrNull { it.logDate == targetDate }

    val isTimeHabit = currentHabit.intensityType == IntensityType.TIME
    val displayUnit = if (isTimeHabit) "min" else currentHabit.intensityUnit
    val maxDisplay = if (isTimeHabit) {
        (currentHabit.targetIntensity / 60).coerceAtLeast(1)
    } else {
        currentHabit.targetIntensity.coerceAtLeast(1)
    }
    val loggedDisplay = if (isTimeHabit) (dayLog?.loggedIntensity ?: 0) / 60 else (dayLog?.loggedIntensity ?: 0)
    val timerMinutesToday = (dayLog?.timerIntensitySeconds ?: 0) / 60

    var previewDisplay by remember(dayLog?.loggedIntensity, currentHabit.id) {
        mutableIntStateOf(loggedDisplay)
    }
    var manualDialogText by remember(showManualDialog) {
        mutableStateOf(previewDisplay.toString())
    }

    var reminderHour by remember(currentHabit.reminderHour) {
        mutableIntStateOf(currentHabit.reminderHour ?: 8)
    }
    var reminderMinute by remember(currentHabit.reminderMinute) {
        mutableIntStateOf(currentHabit.reminderMinute ?: 0)
    }
    var pendingEnableReminder by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted && pendingEnableReminder) {
            pendingEnableReminder = false
            scope.launch {
                container.repository.updateHabitReminder(
                    habitId = currentHabit.id,
                    enabled = true,
                    hour = reminderHour,
                    minute = reminderMinute,
                )
            }
        } else {
            pendingEnableReminder = false
        }
    }

    val unlockSource = if (isPastDay) {
        if (appState?.isProCached == true) UnlockSource.PRO_EDIT else UnlockSource.REWARDED_AD_WEEK
    } else {
        UnlockSource.LIVE
    }

    fun performCommitAchievement(newValue: Int) {
        val clamped = newValue.coerceAtLeast(0)
        val totalToStore = if (isTimeHabit) clamped * 60 else clamped
        val reachedGoal = clamped >= maxDisplay && loggedDisplay < maxDisplay
        previewDisplay = clamped
        scope.launch {
            val synced = container.repository.setDailyAchievement(
                habitId = currentHabit.id,
                logDate = targetDate,
                totalIntensity = totalToStore,
                unlockSource = unlockSource,
            )
            syncStatusRes = if (synced) R.string.detail_saved_synced else R.string.detail_saved_offline
            if (reachedGoal || clamped >= maxDisplay) {
                celebrationKey += 1
            }
        }
    }

    fun commitDisplayAchievement(newValue: Int) {
        val clamped = newValue.coerceAtLeast(0)
        val state = appState
        if (clamped > 0 && !isPastDay && state != null) {
            val alreadyWatched = container.adMobManager.hasWatchedFirstDailyLogAdToday(today.toString())
            val decision = MonetizationPolicy.evaluateFirstDailyLog(
                alreadyWatchedToday = alreadyWatched,
                state = state,
                nowEpochMs = container.timeProvider.nowEpochMs(),
            )
            if (decision is AccessDecision.RequiresRewardedAd) {
                previewDisplay = loggedDisplay
                pendingFirstLogValue = clamped
                return
            }
        }
        performCommitAchievement(clamped)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(currentHabit.title, maxLines = 1, fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(imageVector = MemorialoIcons.ArrowBack, contentDescription = null)
                        }
                    },
                    actions = {
                        IconButton(onClick = onEditHabit) {
                            Icon(
                                imageVector = MemorialoIcons.Edit,
                                contentDescription = stringResource(R.string.action_edit),
                            )
                        }
                        IconButton(onClick = { showArchiveConfirm = true }) {
                            Icon(
                                imageVector = MemorialoIcons.Archive,
                                contentDescription = stringResource(R.string.action_archive),
                            )
                        }
                    },
                )
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = currentHabit.desire.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val isSuperStreak = currentHabit.currentStreak > 21
                            val streakColor = if (isSuperStreak) {
                                androidx.compose.ui.graphics.Color(0xFFEAB308)
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = MemorialoIcons.Flame,
                                    contentDescription = null,
                                    tint = streakColor,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "${currentHabit.currentStreak}",
                                    fontWeight = FontWeight.Bold,
                                    color = streakColor,
                                )
                            }
                            Text(
                                text = stringResource(R.string.best_streak_label, currentHabit.bestStreak),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (currentHabit.isConsolidated) {
                                stringResource(R.string.consolidation_unlocked)
                            } else {
                                stringResource(R.string.consolidation_title)
                            },
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(
                                R.string.consolidation_progress,
                                currentHabit.consolidatedDaysCount.coerceAtMost(21),
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(12.dp))
                        if (currentHabit.isConsolidated) {
                            GitHubYearHeatmap(
                                startedOn = currentHabit.startedOn,
                                today = today,
                                logs = logs,
                            )
                        } else {
                            val consolidationWindowStart = com.memorialo.app.domain.HabitDomainEngine
                                .computeConsolidationWindowStart(
                                    frequencyType = currentHabit.frequencyType,
                                    frequencyValue = currentHabit.frequencyValue,
                                    logs = logs,
                                    today = today,
                                    fallbackStart = currentHabit.startedOn,
                                )
                            Consolidation21DaysGrid(
                                startedOn = consolidationWindowStart,
                                logs = logs,
                            )
                        }
                    }
                }

                // Minimalist finger-slide achievement card
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (isPastDay) {
                                    stringResource(R.string.detail_daily_achievement_date_title, targetDate.toString())
                                } else {
                                    stringResource(R.string.detail_daily_achievement_title)
                                },
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.clickable { showManualDialog = true },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Text(
                                        text = "$previewDisplay / $maxDisplay $displayUnit",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Icon(
                                        imageVector = MemorialoIcons.Edit,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            }
                        }

                        if (isTimeHabit && timerMinutesToday > 0) {
                            Text(
                                text = stringResource(R.string.detail_timer_logged, timerMinutesToday),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        SlideToFillProgressBar(
                            value = previewDisplay,
                            maxValue = maxDisplay,
                            unitLabel = displayUnit,
                            completedLabel = stringResource(R.string.goal_completed_badge),
                            dragHint = stringResource(R.string.slide_to_complete_hint),
                            onValuePreview = { previewDisplay = it },
                            onValueCommit = { commitDisplayAchievement(it) },
                        )

                        syncStatusRes?.let { resId ->
                            Text(
                                text = stringResource(resId),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                            )
                        }

                        if (isTimeHabit && !isPastDay) {
                            Button(
                                onClick = onOpenTimer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    imageVector = MemorialoIcons.Stopwatch,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.action_start_timer))
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                val state = appState
                                if (state == null) {
                                    onOpenStats()
                                    return@OutlinedButton
                                }
                                when (
                                    MonetizationPolicy.evaluateViewStats(
                                        state,
                                        container.timeProvider.nowEpochMs(),
                                    )
                                ) {
                                    AccessDecision.AllowedPro,
                                    AccessDecision.AllowedFree,
                                    is AccessDecision.AllowedWithCredit,
                                    -> onOpenStats()
                                    is AccessDecision.RequiresRewardedAd -> showStatsAdPrompt = true
                                    AccessDecision.RequiresProSubscription -> {
                                        if (com.memorialo.app.BuildConfig.PRO_PLANS_ENABLED) onOpenPaywall()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = MemorialoIcons.BarChart,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_stats))
                        }
                    }
                }

                // Dedicated Streak Protection (Freeze Streak) container
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = MemorialoIcons.Snowflake,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.streak_protection_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = stringResource(R.string.streak_protection_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = {
                                val state = appState ?: return@OutlinedButton
                                when (
                                    MonetizationPolicy.evaluateFreezeStreak(
                                        state,
                                        container.timeProvider.nowEpochMs(),
                                    )
                                ) {
                                    AccessDecision.AllowedPro -> {
                                        scope.launch {
                                            container.repository.freezeStreak(
                                                habitId = currentHabit.id,
                                                frozenDate = today,
                                                fundingSource = "PRO_QUOTA",
                                            )
                                        }
                                    }
                                    is AccessDecision.RequiresRewardedAd -> showFreezePrompt = true
                                    else -> showFreezePrompt = true
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = MemorialoIcons.Snowflake,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_freeze_streak))
                        }
                    }
                }

                // Alarm reminder card
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = MemorialoIcons.Alarm,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column {
                                    Text(stringResource(R.string.reminder_card_title), fontWeight = FontWeight.Bold)
                                    Text(
                                        text = stringResource(R.string.reminder_toggle_label),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Switch(
                                checked = currentHabit.reminderEnabled,
                                onCheckedChange = { checked ->
                                    if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.POST_NOTIFICATIONS,
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (!granted) {
                                            pendingEnableReminder = true
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            return@Switch
                                        }
                                    }
                                    scope.launch {
                                        container.repository.updateHabitReminder(
                                            habitId = currentHabit.id,
                                            enabled = checked,
                                            hour = reminderHour,
                                            minute = reminderMinute,
                                        )
                                    }
                                },
                            )
                        }

                        if (currentHabit.reminderEnabled) {
                            val formattedTime = String.format(Locale.US, "%02d:%02d", reminderHour, reminderMinute)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        TimePickerDialog(
                                            context,
                                            { _, h, m ->
                                                reminderHour = h
                                                reminderMinute = m
                                                scope.launch {
                                                    container.repository.updateHabitReminder(
                                                        habitId = currentHabit.id,
                                                        enabled = true,
                                                        hour = h,
                                                        minute = m,
                                                    )
                                                }
                                            },
                                            reminderHour,
                                            reminderMinute,
                                            true,
                                        ).show()
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(stringResource(R.string.reminder_time_label, formattedTime))
                                }

                                TextButton(
                                    onClick = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.POST_NOTIFICATIONS,
                                            ) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            return@TextButton
                                        }
                                        HabitReminderScheduler.scheduleTestAlarmIn5Seconds(context, currentHabit)
                                        reminderNoticeRes = R.string.reminder_test_scheduled
                                    },
                                ) {
                                    Text(stringResource(R.string.reminder_test_btn))
                                }
                            }

                            if (!HabitReminderScheduler.canScheduleExactAlarms(context) &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                            ) {
                                TextButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM),
                                            )
                                        }
                                    },
                                ) {
                                    Text(stringResource(R.string.reminder_exact_alarm_btn))
                                }
                            }

                            reminderNoticeRes?.let { resId ->
                                Text(
                                    text = stringResource(resId),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }

        CelebrationConfettiOverlay(
            triggerKey = celebrationKey,
            message = stringResource(R.string.celebration_goal_reached),
        )
    }

    if (showManualDialog) {
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            title = { Text(stringResource(R.string.manual_edit_dialog_title, displayUnit), fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = manualDialogText,
                    onValueChange = { raw -> manualDialogText = raw.filter { it.isDigit() } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val entered = manualDialogText.toIntOrNull()?.coerceAtLeast(0) ?: 0
                        showManualDialog = false
                        commitDisplayAchievement(entered)
                    },
                ) {
                    Text(stringResource(R.string.detail_save_log))
                }
            },
            dismissButton = {
                IconButton(onClick = { showManualDialog = false }) {
                    Icon(imageVector = MemorialoIcons.Close, contentDescription = null)
                }
            },
        )
    }

    if (showArchiveConfirm) {
        AlertDialog(
            onDismissRequest = { showArchiveConfirm = false },
            title = { Text(stringResource(R.string.archive_confirm_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.archive_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showArchiveConfirm = false
                        scope.launch {
                            container.repository.setHabitArchived(currentHabit.id, archived = true)
                            onArchived()
                        }
                    },
                ) {
                    Text(stringResource(R.string.action_archive))
                }
            },
            dismissButton = {
                IconButton(onClick = { showArchiveConfirm = false }) {
                    Icon(imageVector = MemorialoIcons.Close, contentDescription = null)
                }
            },
        )
    }

    if (showFreezePrompt) {
        AlertDialog(
            onDismissRequest = { showFreezePrompt = false },
            title = { Text(stringResource(R.string.ad_gate_freeze_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.ad_gate_freeze_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        val state = appState
                        if (activity != null && state != null) {
                            container.adMobManager.showRewardedVideo(
                                activity = activity,
                                actionType = RewardedActionType.FREEZE_STREAK,
                                userId = state.loggedInUserId,
                                deviceId = state.localDeviceId,
                                onEarned = { nonce ->
                                    scope.launch {
                                        container.repository.freezeStreak(
                                            habitId = currentHabit.id,
                                            frozenDate = today,
                                            fundingSource = "REWARDED_AD",
                                            adNonce = nonce,
                                        )
                                        showFreezePrompt = false
                                    }
                                },
                                onDismissedWithoutReward = { showFreezePrompt = false },
                            )
                        } else {
                            showFreezePrompt = false
                        }
                    },
                ) {
                    Text(stringResource(R.string.watch_rewarded_video))
                }
            },
            dismissButton = {
                if (com.memorialo.app.BuildConfig.PRO_PLANS_ENABLED) {
                    TextButton(
                        onClick = {
                            showFreezePrompt = false
                            onOpenPaywall()
                        },
                    ) {
                        Text(stringResource(R.string.go_pro_cta))
                    }
                } else {
                    TextButton(
                        onClick = { showFreezePrompt = false },
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            },
        )
    }

    if (showStatsAdPrompt) {
        AlertDialog(
            onDismissRequest = { showStatsAdPrompt = false },
            title = { Text(stringResource(R.string.ad_gate_stats_title)) },
            text = { Text(stringResource(R.string.ad_gate_stats_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        val state = appState
                        if (activity != null && state != null) {
                            container.adMobManager.showRewardedVideo(
                                activity = activity,
                                actionType = RewardedActionType.VIEW_STATS,
                                userId = state.loggedInUserId,
                                deviceId = state.localDeviceId,
                                onEarned = {
                                    showStatsAdPrompt = false
                                    onOpenStats()
                                },
                                onDismissedWithoutReward = { showStatsAdPrompt = false },
                            )
                        } else {
                            showStatsAdPrompt = false
                        }
                    },
                ) {
                    Text(stringResource(R.string.watch_rewarded_video))
                }
            },
            dismissButton = {
                TextButton(onClick = { showStatsAdPrompt = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    val pendingValue = pendingFirstLogValue
    if (pendingValue != null) {
        AlertDialog(
            onDismissRequest = { pendingFirstLogValue = null },
            title = { Text(stringResource(R.string.ad_gate_first_log_title)) },
            text = { Text(stringResource(R.string.ad_gate_first_log_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        val state = appState
                        if (activity != null && state != null) {
                            container.adMobManager.showRewardedVideo(
                                activity = activity,
                                actionType = RewardedActionType.FIRST_DAILY_LOG,
                                userId = state.loggedInUserId,
                                deviceId = state.localDeviceId,
                                onEarned = {
                                    container.adMobManager.markFirstDailyLogAdWatched(today.toString())
                                    pendingFirstLogValue = null
                                    performCommitAchievement(pendingValue)
                                },
                                onDismissedWithoutReward = { pendingFirstLogValue = null },
                            )
                        } else {
                            pendingFirstLogValue = null
                        }
                    },
                ) {
                    Text(stringResource(R.string.watch_rewarded_video))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingFirstLogValue = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
