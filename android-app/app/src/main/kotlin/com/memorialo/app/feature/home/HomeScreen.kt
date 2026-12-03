package com.memorialo.app.feature.home

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memorialo.app.AppContainer
import com.memorialo.app.R
import com.memorialo.app.domain.AccessDecision
import com.memorialo.app.domain.Habit
import com.memorialo.app.domain.HabitDailyLog
import com.memorialo.app.domain.IntensityType
import com.memorialo.app.domain.MonetizationPolicy
import com.memorialo.app.domain.RewardedActionType
import com.memorialo.app.domain.UnlockSource
import com.memorialo.app.feature.timer.HabitTimerForegroundService
import com.memorialo.app.ui.theme.MemorialoColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    container: AppContainer,
    onCreateHabit: () -> Unit,
    onOpenHabitDetail: (String) -> Unit,
    onOpenHabitStats: (String) -> Unit,
    onOpenTimer: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPaywall: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val today = remember { container.timeProvider.todayLocalDate() }
    var selectedDate by remember { mutableStateOf(today) }

    val appState by container.repository.observeAppState().collectAsStateWithLifecycle(initialValue = null)
    val habits by container.repository.observeActiveHabits().collectAsStateWithLifecycle(initialValue = emptyList())
    val weekLogs by container.repository
        .observeLogsBetween(today.minusDays(6), today)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var pendingAdGate by remember { mutableStateOf<RewardedActionType?>(null) }
    var pendingPastDate by remember { mutableStateOf<LocalDate?>(null) }

    val weekDates = remember(today) { (6L downTo 0L).map { today.minusDays(it) } }
    val logsForSelectedDay = remember(weekLogs, selectedDate) {
        weekLogs.filter { it.logDate == selectedDate }.associateBy { it.habitId }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.home_title), fontWeight = FontWeight.Bold)
                        val subtitleRes = if (appState?.loggedInUserId != null) {
                            R.string.home_subtitle_synced
                        } else {
                            R.string.home_subtitle_offline
                        }
                        Text(
                            text = stringResource(subtitleRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MemorialoColors.InkSecondary,
                        )
                    }
                },
                actions = {
                    val isPro = appState?.let {
                        MonetizationPolicy.isProActive(it, container.timeProvider.nowEpochMs())
                    } == true
                    if (!isPro) {
                        TextButton(onClick = onOpenPaywall) {
                            Text(stringResource(R.string.action_pro), fontWeight = FontWeight.Bold)
                        }
                    }
                    TextButton(onClick = onOpenSettings) {
                        Text(stringResource(R.string.action_settings))
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    val state = appState ?: return@FloatingActionButton
                    val decision = MonetizationPolicy.evaluateCreateHabit(
                        habits.size,
                        state,
                        container.timeProvider.nowEpochMs(),
                    )
                    when (decision) {
                        is AccessDecision.AllowedFree,
                        is AccessDecision.AllowedPro,
                        is AccessDecision.AllowedWithCredit,
                        -> onCreateHabit()
                        is AccessDecision.RequiresRewardedAd -> pendingAdGate = decision.actionType
                        AccessDecision.RequiresProSubscription -> onOpenPaywall()
                    }
                },
                containerColor = MemorialoColors.ForestPrimary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Text(
                    text = "+ ${stringResource(R.string.action_new_habit)}",
                    modifier = Modifier.padding(horizontal = 16.dp),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
        ) {
            // 7-day strip (enforces UNLOCK_WEEK_LOGS for past days on free plan)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                weekDates.forEach { date ->
                    val isSelected = date == selectedDate
                    val bg = if (isSelected) MemorialoColors.ForestPrimary else MemorialoColors.SurfaceWhite
                    val fg = if (isSelected) MaterialTheme.colorScheme.onPrimary else MemorialoColors.InkPrimary
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(bg)
                            .border(
                                width = 1.dp,
                                color = if (isSelected) MemorialoColors.ForestPrimary else MemorialoColors.Heat0,
                                shape = RoundedCornerShape(10.dp),
                            )
                            .clickable {
                                val state = appState
                                if (state == null || date == today) {
                                    selectedDate = date
                                } else {
                                    when (
                                        val dec = MonetizationPolicy.evaluateEditDateLog(
                                            date,
                                            today,
                                            state,
                                            container.timeProvider.nowEpochMs(),
                                        )
                                    ) {
                                        AccessDecision.AllowedFree,
                                        AccessDecision.AllowedPro,
                                        is AccessDecision.AllowedWithCredit,
                                        -> selectedDate = date
                                        is AccessDecision.RequiresRewardedAd -> {
                                            pendingPastDate = date
                                            pendingAdGate = dec.actionType
                                        }
                                        AccessDecision.RequiresProSubscription -> onOpenPaywall()
                                    }
                                }
                            }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(2),
                            style = MaterialTheme.typography.labelSmall,
                            color = fg,
                        )
                        Text(
                            text = date.dayOfMonth.toString(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = fg,
                        )
                    }
                }
            }

            if (habits.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.home_empty_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.home_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MemorialoColors.InkSecondary,
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(habits, key = { it.id }) { habit ->
                        val log = logsForSelectedDay[habit.id]
                        val isPastDay = selectedDate.isBefore(today)
                        HabitHomeCard(
                            habit = habit,
                            log = log,
                            isPastDay = isPastDay,
                            onCardClick = { onOpenHabitDetail(habit.id) },
                            onStatsClick = { onOpenHabitStats(habit.id) },
                            onCompleteTarget = {
                                scope.launch {
                                    val source = if (isPastDay) {
                                        if (appState?.isProCached == true) UnlockSource.PRO_EDIT else UnlockSource.REWARDED_AD_WEEK
                                    } else {
                                        UnlockSource.LIVE
                                    }
                                    container.repository.logDailyIntensity(
                                        habitId = habit.id,
                                        logDate = selectedDate,
                                        manualIntensity = habit.targetIntensity,
                                        unlockSource = source,
                                    )
                                }
                            },
                            onStartTimer = {
                                HabitTimerForegroundService.startOrResume(context, habit.id, habit.title)
                                onOpenTimer(habit.id)
                            },
                        )
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }

    val activeGate = pendingAdGate
    if (activeGate != null) {
        val titleRes = when (activeGate) {
            RewardedActionType.CREATE_EXTRA_HABIT -> R.string.ad_gate_extra_habit_title
            RewardedActionType.UNLOCK_WEEK_LOGS -> R.string.ad_gate_week_title
            RewardedActionType.FREEZE_STREAK -> R.string.ad_gate_freeze_title
        }
        val bodyRes = when (activeGate) {
            RewardedActionType.CREATE_EXTRA_HABIT -> R.string.ad_gate_extra_habit_body
            RewardedActionType.UNLOCK_WEEK_LOGS -> R.string.ad_gate_week_body
            RewardedActionType.FREEZE_STREAK -> R.string.ad_gate_freeze_body
        }
        AlertDialog(
            onDismissRequest = {
                pendingAdGate = null
                pendingPastDate = null
            },
            title = { Text(stringResource(titleRes), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(bodyRes)) },
            confirmButton = {
                Button(
                    onClick = {
                        val state = appState
                        if (activity != null && state != null) {
                            container.adMobManager.showRewardedVideo(
                                activity = activity,
                                actionType = activeGate,
                                userId = state.loggedInUserId,
                                deviceId = state.localDeviceId,
                                onEarned = {
                                    scope.launch {
                                        container.repository.grantRewardedAdUnlock(activeGate)
                                        pendingAdGate = null
                                        if (activeGate == RewardedActionType.CREATE_EXTRA_HABIT) {
                                            onCreateHabit()
                                        } else if (activeGate == RewardedActionType.UNLOCK_WEEK_LOGS && pendingPastDate != null) {
                                            selectedDate = pendingPastDate!!
                                            pendingPastDate = null
                                        }
                                    }
                                },
                                onDismissedWithoutReward = {
                                    pendingAdGate = null
                                    pendingPastDate = null
                                },
                            )
                        } else {
                            pendingAdGate = null
                        }
                    },
                ) {
                    Text(stringResource(R.string.watch_rewarded_video))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingAdGate = null
                        pendingPastDate = null
                        onOpenPaywall()
                    },
                ) {
                    Text(stringResource(R.string.go_pro_cta))
                }
            },
        )
    }
}

@Composable
private fun HabitHomeCard(
    habit: Habit,
    log: HabitDailyLog?,
    isPastDay: Boolean,
    onCardClick: () -> Unit,
    onStatsClick: () -> Unit,
    onCompleteTarget: () -> Unit,
    onStartTimer: () -> Unit,
) {
    val logged = log?.loggedIntensity ?: 0
    val progress = (logged.toFloat() / habit.targetIntensity.toFloat()).coerceIn(0f, 1f)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCardClick),
        colors = CardDefaults.cardColors(containerColor = MemorialoColors.SurfaceWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = habit.desire.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MemorialoColors.ForestPrimary,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = habit.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = MemorialoColors.ForestPrimary,
                trackColor = MemorialoColors.Heat0,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.consolidation_progress, habit.consolidatedDaysCount.coerceAtMost(21)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MemorialoColors.InkSecondary,
                )
                Text(
                    text = stringResource(R.string.streak_label, habit.currentStreak),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MemorialoColors.ForestPrimary,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (habit.intensityType == IntensityType.TIME && !isPastDay) {
                    Button(
                        onClick = onStartTimer,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.action_start_timer))
                    }
                } else {
                    Button(
                        onClick = onCompleteTarget,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.action_complete_day))
                    }
                }
                OutlinedButton(onClick = onStatsClick) {
                    Text(stringResource(R.string.action_stats))
                }
            }
        }
    }
}
