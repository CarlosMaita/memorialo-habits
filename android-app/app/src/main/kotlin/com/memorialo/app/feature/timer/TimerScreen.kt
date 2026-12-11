package com.memorialo.app.feature.timer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memorialo.app.AppContainer
import com.memorialo.app.R
import com.memorialo.app.domain.ActiveTimerStatus
import com.memorialo.app.domain.TimerEngine
import com.memorialo.app.ui.components.MemorialoIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerScreen(
    habitId: String,
    container: AppContainer,
    onSavedAndExit: () -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val today = remember { container.timeProvider.todayLocalDate() }
    val habit by container.repository.observeHabit(habitId).collectAsStateWithLifecycle(initialValue = null)
    val habitLogs by container.repository.observeLogsForHabit(habitId).collectAsStateWithLifecycle(initialValue = emptyList())
    val timerSnap by container.repository.observeActiveTimer().collectAsStateWithLifecycle(initialValue = null)
    var displaySeconds by remember { mutableIntStateOf(0) }

    var manualHoursText by remember { mutableStateOf("0") }
    var manualMinutesText by remember { mutableStateOf("0") }
    var savingManual by remember { mutableStateOf(false) }

    LaunchedEffect(timerSnap) {
        val snap = timerSnap
        if (snap == null || snap.habitId != habitId) {
            displaySeconds = 0
            return@LaunchedEffect
        }
        while (isActive) {
            displaySeconds = TimerEngine.computeCurrentElapsedSeconds(
                snap,
                container.timeProvider.elapsedRealtimeMs(),
                container.timeProvider.nowEpochMs(),
            )
            if (snap.status == ActiveTimerStatus.PAUSED) break
            delay(500L)
        }
    }

    val currentHabit = habit
    val dailyTargetSec = currentHabit?.targetIntensity?.coerceAtLeast(1) ?: 3600
    val alreadyLoggedTodaySec = habitLogs.firstOrNull { it.logDate == today }?.loggedIntensity?.coerceAtLeast(0) ?: 0
    val remainingTargetSec = TimerEngine.computeRemainingTargetSeconds(dailyTargetSec, alreadyLoggedTodaySec)
    val totalWithSessionSec = alreadyLoggedTodaySec + displaySeconds
    val goalReached = currentHabit != null && totalWithSessionSec >= dailyTargetSec
    val overtimeSeconds = (totalWithSessionSec - dailyTargetSec).coerceAtLeast(0)
    val targetProgress = (totalWithSessionSec.toFloat() / dailyTargetSec.toFloat()).coerceIn(0f, 1f)
    val progress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 300),
        label = "timerRingProgress",
    )
    val hasSessionForHabit = timerSnap?.habitId == habitId
    val isRunning = hasSessionForHabit && timerSnap?.status == ActiveTimerStatus.RUNNING
    val isPaused = hasSessionForHabit && timerSnap?.status == ActiveTimerStatus.PAUSED

    val manualHours = manualHoursText.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val manualMinutes = manualMinutesText.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val manualTotalSeconds = manualHours * 3600 + manualMinutes * 60

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(currentHabit?.title ?: stringResource(R.string.action_start_timer), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onSavedAndExit) {
                        Icon(imageVector = MemorialoIcons.ArrowBack, contentDescription = null)
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (currentHabit != null) {
                Text(
                    text = currentHabit.desire.uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }

            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(210.dp)) {
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.size(210.dp),
                    strokeWidth = 10.dp,
                    color = if (goalReached) {
                        androidx.compose.ui.graphics.Color(0xFFEAB308)
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = TimerEngine.formatDurationHms(displaySeconds),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    if (goalReached) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "+${TimerEngine.formatDurationHms(overtimeSeconds)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = androidx.compose.ui.graphics.Color(0xFFEAB308),
                        )
                    } else if (alreadyLoggedTodaySec > 0) {
                        Spacer(Modifier.height(4.dp))
                        val leftNow = (remainingTargetSec - displaySeconds).coerceAtLeast(0)
                        Text(
                            text = "-${TimerEngine.formatDurationHms(leftNow)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (goalReached) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = androidx.compose.ui.graphics.Color(0xFFEAB308).copy(alpha = 0.16f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = MemorialoIcons.Check,
                            contentDescription = null,
                            tint = androidx.compose.ui.graphics.Color(0xFFEAB308),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.timer_goal_reached_continuing),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = androidx.compose.ui.graphics.Color(0xFFB45309),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (isRunning) {
                            HabitTimerForegroundService.pause(context, habitId)
                        } else {
                            HabitTimerForegroundService.startOrResume(
                                context,
                                habitId,
                                currentHabit?.title ?: "",
                            )
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    val labelRes = when {
                        isRunning -> R.string.timer_pause
                        isPaused -> R.string.timer_resume
                        else -> R.string.timer_play
                    }
                    Icon(
                        imageVector = if (isRunning) MemorialoIcons.Pause else MemorialoIcons.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(labelRes))
                }

                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        HabitTimerForegroundService.finishAndSave(context, habitId)
                        scope.launch {
                            delay(200L)
                            onSavedAndExit()
                        }
                    },
                    enabled = displaySeconds > 0,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.timer_finish_save))
                }
            }

            Spacer(Modifier.height(4.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.timer_manual_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = manualHoursText,
                            onValueChange = { manualHoursText = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text(stringResource(R.string.timer_manual_hours)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = manualMinutesText,
                            onValueChange = { manualMinutesText = it.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text(stringResource(R.string.timer_manual_minutes)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Button(
                        onClick = {
                            if (manualTotalSeconds <= 0) return@Button
                            savingManual = true
                            scope.launch {
                                container.repository.addManualIntensity(
                                    habitId = habitId,
                                    logDate = today,
                                    deltaIntensity = manualTotalSeconds,
                                )
                                savingManual = false
                                onSavedAndExit()
                            }
                        },
                        enabled = !savingManual && manualTotalSeconds > 0,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.timer_manual_save))
                    }
                }
            }
        }
    }
}
