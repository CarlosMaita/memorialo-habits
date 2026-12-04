package com.memorialo.app.feature.habit_editor

import android.Manifest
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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memorialo.app.AppContainer
import com.memorialo.app.R
import com.memorialo.app.domain.FrequencyType
import com.memorialo.app.domain.IntensityType
import com.memorialo.app.ui.components.MemorialoIcons
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitEditorScreen(
    container: AppContainer,
    editHabitId: String? = null,
    onSaved: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isEditing = editHabitId != null

    val existingHabit by if (editHabitId != null) {
        container.repository.observeHabit(editHabitId).collectAsStateWithLifecycle(initialValue = null)
    } else {
        remember { mutableStateOf(null) }
    }

    var initializedFromExisting by remember(editHabitId) { mutableStateOf(false) }
    var desire by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var intensityType by remember { mutableStateOf(IntensityType.TIME) }
    var targetValueText by remember { mutableStateOf("120") }
    var quantityUnit by remember { mutableStateOf("pages") }
    var frequencyType by remember { mutableStateOf(FrequencyType.DAILY) }
    var weekdayMask by remember { mutableIntStateOf(127) }
    var timesPerWeek by remember { mutableIntStateOf(5) }
    var reminderEnabled by remember { mutableStateOf(false) }
    var reminderHour by remember { mutableIntStateOf(8) }
    var reminderMinute by remember { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(existingHabit) {
        val h = existingHabit ?: return@LaunchedEffect
        if (initializedFromExisting) return@LaunchedEffect
        initializedFromExisting = true
        desire = h.desire
        title = h.title
        intensityType = h.intensityType
        targetValueText = if (h.intensityType == IntensityType.TIME) {
            (h.targetIntensity / 60).coerceAtLeast(1).toString()
        } else {
            h.targetIntensity.toString()
        }
        if (h.intensityType == IntensityType.QUANTITY) {
            quantityUnit = h.intensityUnit
        }
        frequencyType = h.frequencyType
        when (h.frequencyType) {
            FrequencyType.DAILY -> weekdayMask = 127
            FrequencyType.SPECIFIC_DAYS -> weekdayMask = h.frequencyValue.coerceIn(1, 127)
            FrequencyType.TIMES_PER_WEEK -> timesPerWeek = h.frequencyValue.coerceIn(1, 6)
        }
        reminderEnabled = h.reminderEnabled
        reminderHour = h.reminderHour ?: 8
        reminderMinute = h.reminderMinute ?: 0
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            reminderEnabled = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(if (isEditing) R.string.editor_title_edit else R.string.editor_title_new),
                        fontWeight = FontWeight.Bold,
                    )
                },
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(stringResource(R.string.pillar_desire_label), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = desire,
                onValueChange = { desire = it },
                placeholder = { Text(stringResource(R.string.pillar_desire_hint)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            Text(stringResource(R.string.pillar_habit_label), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text(stringResource(R.string.pillar_habit_hint)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            Text(stringResource(R.string.pillar_intensity_label), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = intensityType == IntensityType.TIME,
                    onClick = {
                        intensityType = IntensityType.TIME
                        if (!isEditing) targetValueText = "120"
                    },
                    label = { Text(stringResource(R.string.intensity_time)) },
                )
                FilterChip(
                    selected = intensityType == IntensityType.QUANTITY,
                    onClick = {
                        intensityType = IntensityType.QUANTITY
                        if (!isEditing) targetValueText = "20"
                    },
                    label = { Text(stringResource(R.string.intensity_quantity)) },
                )
            }

            OutlinedTextField(
                value = targetValueText,
                onValueChange = { targetValueText = it.filter { ch -> ch.isDigit() } },
                label = {
                    Text(
                        stringResource(
                            if (intensityType == IntensityType.TIME) {
                                R.string.target_minutes_label
                            } else {
                                R.string.target_quantity_label
                            },
                        ),
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            if (intensityType == IntensityType.QUANTITY) {
                OutlinedTextField(
                    value = quantityUnit,
                    onValueChange = { quantityUnit = it },
                    label = { Text(stringResource(R.string.unit_label)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }

            Text(stringResource(R.string.pillar_frequency_label), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = frequencyType == FrequencyType.DAILY,
                    onClick = { frequencyType = FrequencyType.DAILY },
                    label = { Text(stringResource(R.string.freq_daily)) },
                )
                FilterChip(
                    selected = frequencyType == FrequencyType.SPECIFIC_DAYS,
                    onClick = { frequencyType = FrequencyType.SPECIFIC_DAYS },
                    label = { Text(stringResource(R.string.freq_specific_days)) },
                )
                FilterChip(
                    selected = frequencyType == FrequencyType.TIMES_PER_WEEK,
                    onClick = { frequencyType = FrequencyType.TIMES_PER_WEEK },
                    label = { Text(stringResource(R.string.freq_times_per_week)) },
                )
            }

            if (frequencyType == FrequencyType.SPECIFIC_DAYS) {
                val days = listOf("L", "M", "X", "J", "V", "S", "D")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    days.forEachIndexed { idx, label ->
                        val bit = 1 shl idx
                        val active = (weekdayMask and bit) != 0
                        FilterChip(
                            selected = active,
                            onClick = {
                                val toggled = weekdayMask xor bit
                                if (toggled != 0) weekdayMask = toggled
                            },
                            label = { Text(label) },
                        )
                    }
                }
            } else if (frequencyType == FrequencyType.TIMES_PER_WEEK) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..6).forEach { count ->
                        FilterChip(
                            selected = timesPerWeek == count,
                            onClick = { timesPerWeek = count },
                            label = { Text("${count}x") },
                        )
                    }
                }
            }

            Text(stringResource(R.string.reminder_section_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.reminder_toggle_label), style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = reminderEnabled,
                    onCheckedChange = { checked ->
                        if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!granted) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                return@Switch
                            }
                        }
                        reminderEnabled = checked
                    },
                )
            }
            if (reminderEnabled) {
                val formattedTime = String.format(Locale.US, "%02d:%02d", reminderHour, reminderMinute)
                OutlinedButton(
                    onClick = {
                        TimePickerDialog(
                            context,
                            { _, h, m ->
                                reminderHour = h
                                reminderMinute = m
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

            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val rawTarget = targetValueText.toIntOrNull()?.coerceAtLeast(1) ?: return@Button
                    val targetStored = if (intensityType == IntensityType.TIME) rawTarget * 60 else rawTarget
                    val unitStored = if (intensityType == IntensityType.TIME) "min" else quantityUnit.ifBlank { "units" }
                    val freqValue = when (frequencyType) {
                        FrequencyType.DAILY -> 127
                        FrequencyType.SPECIFIC_DAYS -> weekdayMask.coerceIn(1, 127)
                        FrequencyType.TIMES_PER_WEEK -> timesPerWeek.coerceIn(1, 6)
                    }

                    saving = true
                    scope.launch {
                        if (editHabitId != null) {
                            container.repository.updateHabit(
                                habitId = editHabitId,
                                desire = desire,
                                title = title,
                                intensityType = intensityType,
                                targetIntensity = targetStored,
                                intensityUnit = unitStored,
                                frequencyType = frequencyType,
                                frequencyValue = freqValue,
                                reminderEnabled = reminderEnabled,
                                reminderHour = if (reminderEnabled) reminderHour else null,
                                reminderMinute = if (reminderEnabled) reminderMinute else null,
                            )
                        } else {
                            val activeCount = container.repository.getActiveHabitCount()
                            container.repository.createHabit(
                                desire = desire,
                                title = title,
                                intensityType = intensityType,
                                targetIntensity = targetStored,
                                intensityUnit = unitStored,
                                frequencyType = frequencyType,
                                frequencyValue = freqValue,
                                consumeExtraCreditIfNeeded = activeCount >= 2,
                                reminderEnabled = reminderEnabled,
                                reminderHour = if (reminderEnabled) reminderHour else null,
                                reminderMinute = if (reminderEnabled) reminderMinute else null,
                            )
                        }
                        saving = false
                        onSaved()
                    }
                },
                enabled = !saving && desire.isNotBlank() && title.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.save_habit))
            }
        }
    }
}
