package com.memorialo.app.feature.home

import android.app.Activity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memorialo.app.AppContainer
import com.memorialo.app.R
import com.memorialo.app.domain.AccessDecision
import com.memorialo.app.domain.DisciplineStreakSummary
import com.memorialo.app.domain.Habit
import com.memorialo.app.domain.HabitDailyLog
import com.memorialo.app.domain.HabitDomainEngine
import com.memorialo.app.domain.IntensityType
import com.memorialo.app.domain.MonetizationPolicy
import com.memorialo.app.domain.RewardedActionType
import com.memorialo.app.ui.components.MemorialoBrandMark
import com.memorialo.app.ui.components.MemorialoIcons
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
    val allLogs by container.repository.observeAllLogs().collectAsStateWithLifecycle(initialValue = emptyList())
    val weekLogs by container.repository
        .observeLogsBetween(today.minusDays(6), today)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val disciplineStreak = remember(habits, allLogs, today) {
        HabitDomainEngine.computeDisciplineStreak(habits, allLogs, today)
    }

    var pendingAdGate by remember { mutableStateOf<RewardedActionType?>(null) }
    var pendingPastDate by remember { mutableStateOf<LocalDate?>(null) }

    val weekDates = remember(today) { (6L downTo 0L).map { today.minusDays(it) } }
    val logsForSelectedDay = remember(weekLogs, selectedDate) {
        weekLogs.filter { it.logDate == selectedDate }.associateBy { it.habitId }
    }
    val activeDatesInWeek = remember(weekLogs) {
        weekLogs.filter { it.loggedIntensity > 0 }.map { it.logDate }.toSet()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MemorialoBrandMark(size = 26.dp)
                        Column {
                            Text(stringResource(R.string.home_title), style = MaterialTheme.typography.titleLarge)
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
                                maxLines = 1,
                                modifier = Modifier.clickable {
                                    if (isLoggedIn) onOpenSettings() else onOpenRegister()
                                },
                            )
                        }
                    }
                },
                actions = {
                    val isPro = appState?.let {
                        MonetizationPolicy.isProActive(it, container.timeProvider.nowEpochMs())
                    } == true
                    if (com.memorialo.app.BuildConfig.PRO_PLANS_ENABLED && !isPro) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .clickable(onClick = onOpenPaywall),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = MemorialoIcons.Sparkles,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = stringResource(R.string.action_pro),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = MemorialoIcons.Settings,
                            contentDescription = stringResource(R.string.action_settings),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    val state = appState ?: return@ExtendedFloatingActionButton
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
                        AccessDecision.RequiresProSubscription -> {
                            if (com.memorialo.app.BuildConfig.PRO_PLANS_ENABLED) onOpenPaywall()
                        }
                    }
                },
                icon = {
                    Icon(
                        imageVector = MemorialoIcons.Add,
                        contentDescription = null,
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.action_new_habit),
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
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
                    val hasActivity = date in activeDatesInWeek
                    val bg = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                    val fg = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(bg)
                            .border(
                                width = 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(12.dp),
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
                                        AccessDecision.RequiresProSubscription -> {
                                            if (com.memorialo.app.BuildConfig.PRO_PLANS_ENABLED) onOpenPaywall()
                                        }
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
                        Spacer(Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        hasActivity && isSelected -> MaterialTheme.colorScheme.onPrimary
                                        hasActivity -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                                    },
                                ),
                        )
                    }
                }
            }

            if (habits.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            MemorialoBrandMark(size = 44.dp)
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.home_empty_title),
                                style = MaterialTheme.typography.headlineSmall,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.home_empty_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = {
                                    val state = appState ?: return@Button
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
                                        AccessDecision.RequiresProSubscription -> {
                                            if (com.memorialo.app.BuildConfig.PRO_PLANS_ENABLED) onOpenPaywall()
                                        }
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = MemorialoIcons.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.action_new_habit))
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(key = "discipline_streak_banner") {
                        DisciplineStreakCard(summary = disciplineStreak)
                    }
                    items(habits, key = { it.id }) { habit ->
                        val log = logsForSelectedDay[habit.id]
                        HabitHomeCard(
                            habit = habit,
                            log = log,
                            onCardClick = { onOpenHabitDetail(habit.id, selectedDate.toString()) },
                        )
                    }
                    item { Spacer(Modifier.height(88.dp)) }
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
            RewardedActionType.VIEW_STATS -> R.string.ad_gate_stats_title
            RewardedActionType.FIRST_DAILY_LOG -> R.string.ad_gate_first_log_title
        }
        val bodyRes = when (activeGate) {
            RewardedActionType.CREATE_EXTRA_HABIT -> R.string.ad_gate_extra_habit_body
            RewardedActionType.UNLOCK_WEEK_LOGS -> R.string.ad_gate_week_body
            RewardedActionType.FREEZE_STREAK -> R.string.ad_gate_freeze_body
            RewardedActionType.VIEW_STATS -> R.string.ad_gate_stats_body
            RewardedActionType.FIRST_DAILY_LOG -> R.string.ad_gate_first_log_body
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
                if (com.memorialo.app.BuildConfig.PRO_PLANS_ENABLED) {
                    TextButton(
                        onClick = {
                            pendingAdGate = null
                            pendingPastDate = null
                            onOpenPaywall()
                        },
                    ) {
                        Text(stringResource(R.string.go_pro_cta))
                    }
                } else {
                    TextButton(
                        onClick = {
                            pendingAdGate = null
                            pendingPastDate = null
                        },
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            },
        )
    }
}

@Composable
private fun DisciplineStreakCard(
    summary: DisciplineStreakSummary,
) {
    val yellowFlame = androidx.compose.ui.graphics.Color(0xFFFACC15)
    val yellowAccent = androidx.compose.ui.graphics.Color(0xFFEAB308)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (summary.completedToday) {
                yellowFlame.copy(alpha = 0.10f)
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (summary.completedToday) yellowAccent else MaterialTheme.colorScheme.outlineVariant,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(yellowFlame.copy(alpha = 0.20f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MemorialoIcons.Flame,
                        contentDescription = null,
                        tint = yellowFlame,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.discipline_streak_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (summary.completedToday) {
                            stringResource(R.string.discipline_streak_completed_today)
                        } else {
                            stringResource(
                                R.string.discipline_streak_progress,
                                summary.todayCompletedCount,
                                summary.todayTotalCount,
                            )
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = yellowFlame.copy(alpha = 0.22f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = MemorialoIcons.Flame,
                        contentDescription = null,
                        tint = yellowAccent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "${summary.currentStreak}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = yellowAccent,
                    )
                }
            }
        }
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
    val progressLabel = if (isTime) {
        val loggedMin = logged / 60
        val targetMin = (habit.targetIntensity / 60).coerceAtLeast(1)
        "$loggedMin / $targetMin min"
    } else {
        "$logged / ${habit.targetIntensity} ${habit.intensityUnit}"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCardClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isComplete) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = habit.desire.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                if (habit.reminderEnabled && habit.reminderHour != null && habit.reminderMinute != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = MemorialoIcons.Alarm,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = String.format(Locale.US, "%02d:%02d", habit.reminderHour, habit.reminderMinute),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = habit.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (isComplete) {
                        Icon(
                            imageVector = MemorialoIcons.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(
                        text = progressLabel,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isComplete) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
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
                val isSuperStreak = habit.currentStreak > 21
                val streakColor = if (isSuperStreak) {
                    androidx.compose.ui.graphics.Color(0xFFEAB308)
                } else {
                    MaterialTheme.colorScheme.primary
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isSuperStreak) {
                        androidx.compose.ui.graphics.Color(0xFFEAB308).copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = MemorialoIcons.Flame,
                            contentDescription = null,
                            tint = streakColor,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "${habit.currentStreak}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = streakColor,
                        )
                    }
                }
            }
        }
    }
}
