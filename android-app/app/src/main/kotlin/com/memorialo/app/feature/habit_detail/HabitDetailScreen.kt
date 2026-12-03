package com.memorialo.app.feature.habit_detail

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memorialo.app.AppContainer
import com.memorialo.app.R
import com.memorialo.app.domain.AccessDecision
import com.memorialo.app.domain.IntensityType
import com.memorialo.app.domain.MonetizationPolicy
import com.memorialo.app.domain.RewardedActionType
import com.memorialo.app.feature.timer.HabitTimerForegroundService
import com.memorialo.app.ui.components.Consolidation21DaysGrid
import com.memorialo.app.ui.components.GitHubYearHeatmap
import com.memorialo.app.ui.theme.MemorialoColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitDetailScreen(
    habitId: String,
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

    val habit by container.repository.observeHabit(habitId).collectAsStateWithLifecycle(initialValue = null)
    val logs by container.repository.observeLogsForHabit(habitId).collectAsStateWithLifecycle(initialValue = emptyList())
    val appState by container.repository.observeAppState().collectAsStateWithLifecycle(initialValue = null)

    var showFreezePrompt by remember { mutableStateOf(false) }

    val currentHabit = habit ?: return
    val todayLog = logs.firstOrNull { it.logDate == today }
    var sliderIntensity by remember(todayLog, currentHabit.targetIntensity) {
        mutableFloatStateOf((todayLog?.manualIntensity ?: 0).toFloat())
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
            Card(colors = CardDefaults.cardColors(containerColor = MemorialoColors.SurfaceWhite)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = currentHabit.desire.uppercase(),
                        color = MemorialoColors.ForestPrimary,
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

            Card(colors = CardDefaults.cardColors(containerColor = MemorialoColors.SurfaceWhite)) {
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
                        color = MemorialoColors.ForestPrimary,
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

            Card(colors = CardDefaults.cardColors(containerColor = MemorialoColors.SurfaceWhite)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    if (currentHabit.intensityType == IntensityType.TIME) {
                        Button(
                            onClick = {
                                HabitTimerForegroundService.startOrResume(context, currentHabit.id, currentHabit.title)
                                onOpenTimer()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.action_start_timer))
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    Text("${sliderIntensity.toInt()} / ${currentHabit.targetIntensity} (${currentHabit.intensityUnit})")
                    Slider(
                        value = sliderIntensity,
                        onValueChange = { sliderIntensity = it },
                        valueRange = 0f..currentHabit.targetIntensity.toFloat(),
                        onValueChangeFinished = {
                            scope.launch {
                                container.repository.logDailyIntensity(
                                    habitId = currentHabit.id,
                                    logDate = today,
                                    manualIntensity = sliderIntensity.toInt(),
                                )
                            }
                        },
                    )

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
