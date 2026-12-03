package com.memorialo.app.feature.timer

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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memorialo.app.AppContainer
import com.memorialo.app.R
import com.memorialo.app.domain.ActiveTimerStatus
import com.memorialo.app.domain.TimerEngine
import com.memorialo.app.ui.theme.MemorialoColors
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
    val scope = rememberCoroutineScope()
    val habit by container.repository.observeHabit(habitId).collectAsStateWithLifecycle(initialValue = null)
    val timerSnap by container.repository.observeActiveTimer().collectAsStateWithLifecycle(initialValue = null)
    var displaySeconds by remember { mutableIntStateOf(0) }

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
    val targetSec = currentHabit?.targetIntensity?.coerceAtLeast(1) ?: 3600
    val progress = (displaySeconds.toFloat() / targetSec.toFloat()).coerceIn(0f, 1f)
    val isRunning = timerSnap?.status == ActiveTimerStatus.RUNNING && timerSnap?.habitId == habitId

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(currentHabit?.title ?: stringResource(R.string.action_start_timer), fontWeight = FontWeight.Bold) },
                navigationIcon = { TextButton(onClick = onSavedAndExit) { Text("←") } },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (currentHabit != null) {
                Text(
                    text = currentHabit.desire.uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MemorialoColors.ForestPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(24.dp))
            }

            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(220.dp)) {
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.size(220.dp),
                    strokeWidth = 10.dp,
                    color = MemorialoColors.ForestPrimary,
                    trackColor = MemorialoColors.Heat0,
                )
                Text(
                    text = TimerEngine.formatDurationHms(displaySeconds),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(Modifier.height(32.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = {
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
                    Text(stringResource(if (isRunning) R.string.timer_pause else R.string.timer_resume))
                }

                Button(
                    onClick = {
                        HabitTimerForegroundService.finishAndSave(context, habitId)
                        scope.launch {
                            delay(150L)
                            onSavedAndExit()
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.timer_finish_save))
                }
            }
        }
    }
}
