package com.memorialo.app.feature.home

import android.app.Activity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    container: AppContainer,
    onCreateHabit: () -> Unit,
    onOpenHabitDetail: (String, String) -> Unit,
    onOpenRegister: () -> Unit,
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
                        val isLoggedIn = appState?.loggedInUserId != null
                        val subtitleText = if (isLoggedIn) {
                            appState?.loggedInEmail ?: stringResource(R.string.home_subtitle_synced)
                        } else {
                            "${stringResource(R.string.home_subtitle_offline)} · ${stringResource(R.string.auth_register_title)}"
                        }
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isLoggedIn) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable {
                                if (isLoggedIn) onOpenSettings() else onOpenRegister()
                            },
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
                containerColor = MaterialTheme.colorScheme.primary,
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
                    val bg = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                    val fg = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(bg)
                            .border(
                                width = 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        HabitHomeCard(
                            habit = habit,
                            log = log,
                            onCardClick = { onOpenHabitDetail(habit.id, selectedDate.toString()) },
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
    onCardClick: () -> Unit,
) {
    val logged = log?.loggedIntensity ?: 0
    val targetProgress = (logged.toFloat() / habit.targetIntensity.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val progress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 350),
        label = "homeCardProgress",
    )
    val isComplete = logged >= habit.targetIntensity
    val isTime = habit.intensityType == IntensityType.TIME
    val rawLabel = if (isTime) {
        val loggedMin = logged / 60
        val targetMin = (habit.targetIntensity / 60).coerceAtLeast(1)
        "$loggedMin / $targetMin min"
    } else {
        "$logged / ${habit.targetIntensity} ${habit.intensityUnit}"
    }
    val progressLabel = if (isComplete) "✓ $rawLabel" else rawLabel

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCardClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = habit.desire.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (habit.reminderEnabled && habit.reminderHour != null && habit.reminderMinute != null) {
                    Text(
                        text = String.format(Locale.US, "⏰ %02d:%02d", habit.reminderHour, habit.reminderMinute),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = habit.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = progressLabel,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.streak_label, habit.currentStreak),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
