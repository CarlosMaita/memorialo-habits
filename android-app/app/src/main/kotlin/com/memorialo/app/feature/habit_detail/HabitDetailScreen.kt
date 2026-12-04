package com.memorialo.app.feature.habit_detail

import android.Manifest
import android.app.Activity
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.memorialo.app.ui.components.Consolidation21DaysGrid
import com.memorialo.app.ui.components.GitHubYearHeatmap
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitDetailScreen(
    habitId: String,
    selectedDateIso: String? = null,
    container: AppContainer,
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
    var syncStatusRes by remember { mutableStateOf<Int?>(null) }

    val currentHabit = habit ?: return
    val dayLog = logs.firstOrNull { it.logDate == targetDate }

    val isTimeHabit = currentHabit.intensityType == IntensityType.TIME
    val displayUnit = if (isTimeHabit) "min" else currentHabit.intensityUnit
    val maxDisplay = if (isTimeHabit) (currentHabit.targetIntensity / 60).coerceAtLeast(1) else currentHabit.targetIntensity.coerceAtLeast(1)
    val loggedDisplay = if (isTimeHabit) (dayLog?.loggedIntensity ?: 0) / 60 else (dayLog?.loggedIntensity ?: 0)
    val timerMinutesToday = (dayLog?.timerIntensitySeconds ?: 0) / 60

    var inputText by remember(dayLog?.loggedIntensity, currentHabit.id) {
        mutableStateOf(loggedDisplay.toString())
    }
    var sliderDisplay by remember(dayLog?.loggedIntensity, currentHabit.id) {
        mutableFloatStateOf(loggedDisplay.toFloat().coerceIn(0f, maxDisplay.toFloat()))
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(currentHabit.title, maxLines = 1, fontWeight = FontWeight.Bold) },
                navigationIcon = { TextButton(onClick = onBack) { Text("←") } },
                actions = {
                    TextButton(onClick = onOpenStats) {
                        Text(stringResource(R.string.action_stats))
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
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = currentHabit.desire.uppercase(),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(stringResource(R.string.streak_label, currentHabit.currentStreak), fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.best_streak_label, currentHabit.bestStreak))
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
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
                    )
                    Spacer(Modifier.height(12.dp))
                    if (currentHabit.isConsolidated) {
                        GitHubYearHeatmap(
                            startedOn = currentHabit.startedOn,
                            today = today,
                            logs = logs,
                        )
                    } else {
                        Consolidation21DaysGrid(
                            startedOn = currentHabit.startedOn,
                            logs = logs,
                        )
                    }
                }
            }

            // Daily achievement setter & action buttons
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = if (isPastDay) {
                            stringResource(R.string.detail_daily_achievement_date_title, targetDate.toString())
                        } else {
                            stringResource(R.string.detail_daily_achievement_title)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )

                    Text(
                        text = "${inputText.toIntOrNull() ?: loggedDisplay} / $maxDisplay $displayUnit",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )

                    if (isTimeHabit && timerMinutesToday > 0) {
                        Text(
                            text = stringResource(R.string.detail_timer_logged, timerMinutesToday),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Slider(
                        value = sliderDisplay.coerceIn(0f, maxDisplay.toFloat()),
                        onValueChange = {
                            sliderDisplay = it
                            inputText = it.toInt().toString()
                        },
                        valueRange = 0f..maxDisplay.toFloat(),
                    )

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { raw ->
                            val filtered = raw.filter { it.isDigit() }
                            inputText = filtered
                            val num = filtered.toIntOrNull() ?: 0
                            sliderDisplay = num.toFloat().coerceIn(0f, maxDisplay.toFloat())
                        },
                        label = { Text("${stringResource(R.string.detail_daily_achievement_title)} ($displayUnit)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                val entered = inputText.toIntOrNull()?.coerceAtLeast(0) ?: 0
                                val totalToStore = if (isTimeHabit) entered * 60 else entered
                                scope.launch {
                                    val synced = container.repository.setDailyAchievement(
                                        habitId = currentHabit.id,
                                        logDate = targetDate,
                                        totalIntensity = totalToStore,
                                        unlockSource = unlockSource,
                                    )
                                    syncStatusRes = if (synced) R.string.detail_saved_synced else R.string.detail_saved_offline
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.detail_save_log))
                        }

                        OutlinedButton(
                            onClick = {
                                inputText = maxDisplay.toString()
                                sliderDisplay = maxDisplay.toFloat()
                                scope.launch {
                                    val synced = container.repository.setDailyAchievement(
                                        habitId = currentHabit.id,
                                        logDate = targetDate,
                                        totalIntensity = currentHabit.targetIntensity,
                                        unlockSource = unlockSource,
                                    )
                                    syncStatusRes = if (synced) R.string.detail_saved_synced else R.string.detail_saved_offline
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.action_complete_day))
                        }
                    }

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
                            Text(stringResource(R.string.action_start_timer))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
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
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.action_freeze_streak))
                        }
                        OutlinedButton(
                            onClick = onOpenStats,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.action_stats))
                        }
                    }
                }
            }

            // Optional push reminder card
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.reminder_card_title), fontWeight = FontWeight.Bold)
                            Text(
                                text = stringResource(R.string.reminder_toggle_label),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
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
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.reminder_time_label, formattedTime))
                        }
                    }
                }
            }
        }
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
                TextButton(
                    onClick = {
                        showFreezePrompt = false
                        onOpenPaywall()
                    },
                ) {
                    Text(stringResource(R.string.go_pro_cta))
                }
            },
        )
    }
}
