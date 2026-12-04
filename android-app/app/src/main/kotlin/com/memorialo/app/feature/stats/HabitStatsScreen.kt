package com.memorialo.app.feature.stats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memorialo.app.AppContainer
import com.memorialo.app.R
import com.memorialo.app.domain.HabitDomainEngine
import com.memorialo.app.domain.IntensityType
import com.memorialo.app.ui.components.MemorialoIcons
import com.memorialo.app.ui.components.WeekdayBarChart
import com.memorialo.app.ui.components.WeeklyTrendChart

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitStatsScreen(
    habitId: String,
    container: AppContainer,
    onBack: () -> Unit,
) {
    val today = remember { container.timeProvider.todayLocalDate() }
    val habit by container.repository.observeHabit(habitId).collectAsStateWithLifecycle(initialValue = null)
    val logs by container.repository.observeLogsForHabit(habitId).collectAsStateWithLifecycle(initialValue = emptyList())

    val currentHabit = habit ?: return
    val stats = remember(currentHabit, logs, today) {
        HabitDomainEngine.buildStatsSummary(currentHabit, logs, today)
    }

    val totalDisplay = if (currentHabit.intensityType == IntensityType.TIME) {
        val hours = stats.totalIntensityAccumulated / 3600.0
        String.format(java.util.Locale.US, "%.1f h", hours)
    } else {
        "${stats.totalIntensityAccumulated} ${currentHabit.intensityUnit}"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.stats_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
                    Text(
                        text = stringResource(R.string.stats_total_invested, currentHabit.desire),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = totalDisplay,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatKpiCard(
                    label = stringResource(R.string.streak_label, currentHabit.currentStreak),
                    value = "${currentHabit.currentStreak} d",
                    modifier = Modifier.weight(1f),
                )
                StatKpiCard(
                    label = stringResource(R.string.best_streak_label, currentHabit.bestStreak),
                    value = "${currentHabit.bestStreak} d",
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatKpiCard(
                    label = stringResource(R.string.consolidation_title),
                    value = "${stats.consolidationDaysCompleted} / 21",
                    modifier = Modifier.weight(1f),
                )
                StatKpiCard(
                    label = stringResource(R.string.stats_adherence_30d),
                    value = "${stats.adherence30DaysPercent}%",
                    modifier = Modifier.weight(1f),
                )
            }

            Card(
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.stats_weekday_title), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    WeekdayBarChart(averages = stats.weekdayAverages)
                }
            }

            Card(
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.stats_weekly_trend), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    WeeklyTrendChart(bars = stats.weeklyTrend8Weeks)
                }
            }
        }
    }
}

@Composable
private fun StatKpiCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(text = value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
