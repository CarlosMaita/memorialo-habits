package com.memorialo.app.feature.onboarding

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memorialo.app.AppContainer
import com.memorialo.app.R
import com.memorialo.app.domain.AppThemeStyle
import com.memorialo.app.domain.FrequencyType
import com.memorialo.app.domain.IntensityType
import com.memorialo.app.ui.components.MemorialoBrandMark
import com.memorialo.app.ui.components.MemorialoIcons
import kotlinx.coroutines.launch
import java.util.Locale

private data class OnboardingPreset(
    val desireRes: Int,
    val habitRes: Int,
    val intensityType: IntensityType,
    val targetValue: String,
    val unit: String,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    container: AppContainer,
    onFinished: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appState by container.repository.observeAppState().collectAsStateWithLifecycle(initialValue = null)
    val activeTheme = appState?.themeStyle ?: AppThemeStyle.CLASSIC

    var step by remember { mutableIntStateOf(0) }
    var desire by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var intensityType by remember { mutableStateOf(IntensityType.TIME) }
    var targetValueText by remember { mutableStateOf("60") }
    var quantityUnit by remember { mutableStateOf("pages") }
    var reminderEnabled by remember { mutableStateOf(false) }
    var reminderHour by remember { mutableIntStateOf(8) }
    var reminderMinute by remember { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }

    val presets = remember {
        listOf(
            OnboardingPreset(R.string.onboarding_preset_1_desire, R.string.onboarding_preset_1_habit, IntensityType.TIME, "60", "min"),
            OnboardingPreset(R.string.onboarding_preset_2_desire, R.string.onboarding_preset_2_habit, IntensityType.TIME, "30", "min"),
            OnboardingPreset(R.string.onboarding_preset_3_desire, R.string.onboarding_preset_3_habit, IntensityType.QUANTITY, "20", "pages"),
            OnboardingPreset(R.string.onboarding_preset_4_desire, R.string.onboarding_preset_4_habit, IntensityType.TIME, "30", "min"),
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) reminderEnabled = true
    }

    val stepProgress by animateFloatAsState(
        targetValue = (step + 1) / 3f,
        animationSpec = tween(durationMillis = 300),
        label = "onboardingProgress",
    )

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LinearProgressIndicator(
                    progress = { stepProgress },
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Spacer(Modifier.width(12.dp))
                TextButton(
                    onClick = {
                        scope.launch {
                            container.repository.markOnboardingCompleted()
                            onFinished()
                        }
                    },
                ) {
                    Text(stringResource(R.string.onboarding_skip))
                }
            }

            Spacer(Modifier.height(12.dp))

            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f),
                label = "onboardingSteps",
            ) { currentStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    when (currentStep) {
                        0 -> {
                            Spacer(Modifier.height(8.dp))
                            MemorialoBrandMark(size = 56.dp)
                            Text(
                                text = stringResource(R.string.onboarding_step1_title),
                                style = MaterialTheme.typography.headlineLarge,
                            )
                            Text(
                                text = stringResource(R.string.onboarding_step1_subtitle),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(
                                    stringResource(R.string.pillar_desire_label).removePrefix("1. "),
                                    stringResource(R.string.pillar_habit_label).removePrefix("2. "),
                                    stringResource(R.string.pillar_intensity_label).removePrefix("3. "),
                                    stringResource(R.string.onboarding_pillar_21d),
                                ).forEach { chipLabel ->
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                    ) {
                                        Text(
                                            text = chipLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.theme_section_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OnboardingThemeOption(
                                    label = stringResource(R.string.theme_classic),
                                    selected = activeTheme == AppThemeStyle.CLASSIC,
                                    colors = listOf(Color(0xFFFAF9F6), Color(0xFF047857), Color(0xFF10B981)),
                                    onClick = { scope.launch { container.repository.updateThemeStyle(AppThemeStyle.CLASSIC) } },
                                    modifier = Modifier.weight(1f),
                                )
                                OnboardingThemeOption(
                                    label = stringResource(R.string.theme_modern_noir),
                                    selected = activeTheme == AppThemeStyle.MODERN_NOIR,
                                    colors = listOf(Color(0xFF09090B), Color(0xFFF4F4F5), Color(0xFF818CF8)),
                                    onClick = { scope.launch { container.repository.updateThemeStyle(AppThemeStyle.MODERN_NOIR) } },
                                    modifier = Modifier.weight(1f),
                                )
                                OnboardingThemeOption(
                                    label = stringResource(R.string.theme_blossom),
                                    selected = activeTheme == AppThemeStyle.BLOSSOM,
                                    colors = listOf(Color(0xFFFFF7FA), Color(0xFFDB2777), Color(0xFFA855F7)),
                                    onClick = { scope.launch { container.repository.updateThemeStyle(AppThemeStyle.BLOSSOM) } },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        1 -> {
                            Text(
                                text = stringResource(R.string.onboarding_step2_title),
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Text(
                                text = stringResource(R.string.onboarding_step2_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                presets.forEach { preset ->
                                    val pDesire = stringResource(preset.desireRes)
                                    val pHabit = stringResource(preset.habitRes)
                                    val selected = desire == pDesire && title == pHabit
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth(0.48f)
                                            .clickable {
                                                desire = pDesire
                                                title = pHabit
                                                intensityType = preset.intensityType
                                                targetValueText = preset.targetValue
                                                quantityUnit = preset.unit
                                            },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (selected) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            },
                                        ),
                                        border = BorderStroke(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            },
                                        ),
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                text = pHabit,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = "${preset.targetValue} ${preset.unit}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = desire,
                                onValueChange = { desire = it },
                                label = { Text(stringResource(R.string.pillar_desire_label)) },
                                placeholder = { Text(stringResource(R.string.pillar_desire_hint)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text(stringResource(R.string.pillar_habit_label)) },
                                placeholder = { Text(stringResource(R.string.pillar_habit_hint)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = intensityType == IntensityType.TIME,
                                    onClick = {
                                        intensityType = IntensityType.TIME
                                        if (targetValueText.isBlank()) targetValueText = "30"
                                    },
                                    label = { Text(stringResource(R.string.intensity_time)) },
                                )
                                FilterChip(
                                    selected = intensityType == IntensityType.QUANTITY,
                                    onClick = {
                                        intensityType = IntensityType.QUANTITY
                                        if (targetValueText.isBlank()) targetValueText = "20"
                                    },
                                    label = { Text(stringResource(R.string.intensity_quantity)) },
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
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
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                if (intensityType == IntensityType.QUANTITY) {
                                    OutlinedTextField(
                                        value = quantityUnit,
                                        onValueChange = { quantityUnit = it },
                                        label = { Text(stringResource(R.string.unit_label)) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }

                        else -> {
                            Text(
                                text = stringResource(R.string.onboarding_step3_title),
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Text(
                                text = stringResource(R.string.onboarding_step3_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            val unitPreview = if (intensityType == IntensityType.TIME) "min" else quantityUnit.ifBlank { "units" }
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = desire.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleLarge,
                                    )
                                    Text(
                                        text = "0 / ${targetValueText.ifBlank { "1" }} $unitPreview · ${stringResource(R.string.consolidation_progress, 0)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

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
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step -= 1 },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.onboarding_back))
                    }
                }
                if (step < 2) {
                    Button(
                        onClick = { step += 1 },
                        enabled = step != 1 || (desire.isNotBlank() && title.isNotBlank() && (targetValueText.toIntOrNull() ?: 0) > 0),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.onboarding_continue))
                    }
                } else {
                    Button(
                        onClick = {
                            val rawTarget = targetValueText.toIntOrNull()?.coerceAtLeast(1) ?: 30
                            val targetStored = if (intensityType == IntensityType.TIME) rawTarget * 60 else rawTarget
                            val unitStored = if (intensityType == IntensityType.TIME) "min" else quantityUnit.ifBlank { "units" }
                            saving = true
                            scope.launch {
                                val activeCount = container.repository.getActiveHabitCount()
                                container.repository.createHabit(
                                    desire = desire,
                                    title = title,
                                    intensityType = intensityType,
                                    targetIntensity = targetStored,
                                    intensityUnit = unitStored,
                                    frequencyType = FrequencyType.DAILY,
                                    frequencyValue = 127,
                                    consumeExtraCreditIfNeeded = activeCount >= 2,
                                    reminderEnabled = reminderEnabled,
                                    reminderHour = if (reminderEnabled) reminderHour else null,
                                    reminderMinute = if (reminderEnabled) reminderMinute else null,
                                )
                                container.repository.markOnboardingCompleted()
                                saving = false
                                onFinished()
                            }
                        },
                        enabled = !saving && desire.isNotBlank() && title.isNotBlank(),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.onboarding_finish_cta))
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingThemeOption(
    label: String,
    selected: Boolean,
    colors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            colors.forEach { c ->
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(c)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        )
    }
}
