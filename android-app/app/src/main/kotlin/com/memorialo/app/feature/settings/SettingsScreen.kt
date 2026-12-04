package com.memorialo.app.feature.settings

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memorialo.app.AppContainer
import com.memorialo.app.R
import com.memorialo.app.core.i18n.SupportedLocale
import com.memorialo.app.domain.AppThemeStyle
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    container: AppContainer,
    onOpenRegister: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenPaywall: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appState by container.repository.observeAppState().collectAsStateWithLifecycle(initialValue = null)
    val archivedHabits by container.repository.observeArchivedHabits().collectAsStateWithLifecycle(initialValue = emptyList())
    val pendingSync by container.repository.observePendingSyncCount().collectAsStateWithLifecycle(initialValue = 0)
    var syncFeedback by remember { mutableStateOf<String?>(null) }
    var syncing by remember { mutableStateOf(false) }

    val activeTheme = appState?.themeStyle ?: AppThemeStyle.CLASSIC

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title), fontWeight = FontWeight.Bold) },
                navigationIcon = { TextButton(onClick = onBack) { Text("←") } },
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
            // App Theme & Color Style Picker
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.theme_section_title), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ThemeSwatchOption(
                            label = stringResource(R.string.theme_classic),
                            selected = activeTheme == AppThemeStyle.CLASSIC,
                            colors = listOf(Color(0xFFFAF9F6), Color(0xFF047857), Color(0xFF10B981)),
                            onClick = { scope.launch { container.repository.updateThemeStyle(AppThemeStyle.CLASSIC) } },
                            modifier = Modifier.weight(1f),
                        )
                        ThemeSwatchOption(
                            label = stringResource(R.string.theme_modern_noir),
                            selected = activeTheme == AppThemeStyle.MODERN_NOIR,
                            colors = listOf(Color(0xFF09090B), Color(0xFFF4F4F5), Color(0xFF818CF8)),
                            onClick = { scope.launch { container.repository.updateThemeStyle(AppThemeStyle.MODERN_NOIR) } },
                            modifier = Modifier.weight(1f),
                        )
                        ThemeSwatchOption(
                            label = stringResource(R.string.theme_blossom),
                            selected = activeTheme == AppThemeStyle.BLOSSOM,
                            colors = listOf(Color(0xFFFFF7FA), Color(0xFFDB2777), Color(0xFFA855F7)),
                            onClick = { scope.launch { container.repository.updateThemeStyle(AppThemeStyle.BLOSSOM) } },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.settings_language), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SupportedLocale.entries.forEach { loc ->
                            FilterChip(
                                selected = appState?.preferredLocale == loc,
                                onClick = {
                                    scope.launch { container.repository.updatePreferredLocale(loc) }
                                },
                                label = { Text(loc.nativeLabel) },
                            )
                        }
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.settings_account), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    val email = appState?.loggedInEmail
                    if (email == null) {
                        Text(
                            text = stringResource(R.string.home_subtitle_offline),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onOpenRegister, modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.auth_register_title))
                            }
                            OutlinedButton(onClick = onOpenLogin, modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.auth_submit_login))
                            }
                        }
                    } else {
                        Text(email, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Pending outbox: $pendingSync",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    syncing = true
                                    syncFeedback = null
                                    scope.launch {
                                        runCatching { container.repository.syncNow() }
                                            .onSuccess { ok ->
                                                syncing = false
                                                syncFeedback = if (ok) {
                                                    context.getString(R.string.sync_success)
                                                } else {
                                                    context.getString(R.string.detail_saved_offline)
                                                }
                                            }
                                            .onFailure { err ->
                                                syncing = false
                                                syncFeedback = context.getString(
                                                    R.string.sync_error,
                                                    err.message ?: "error",
                                                )
                                            }
                                    }
                                },
                                enabled = !syncing,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(R.string.settings_sync_now))
                            }
                            OutlinedButton(
                                onClick = { scope.launch { container.repository.logout() } },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(R.string.settings_logout))
                            }
                        }
                        if (syncFeedback != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = syncFeedback!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            if (archivedHabits.isNotEmpty()) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(stringResource(R.string.archived_habits_title), fontWeight = FontWeight.Bold)
                        archivedHabits.forEach { archived ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(archived.title, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = archived.desire,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            container.repository.setHabitArchived(archived.id, archived = false)
                                        }
                                    },
                                ) {
                                    Text(stringResource(R.string.action_unarchive))
                                }
                            }
                        }
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.paywall_title), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onOpenPaywall, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.go_pro_cta))
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeSwatchOption(
    label: String,
    selected: Boolean,
    colors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(12.dp),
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
