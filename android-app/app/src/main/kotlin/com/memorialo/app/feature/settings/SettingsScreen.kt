package com.memorialo.app.feature.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.memorialo.app.core.export.HabitDataExporter
import com.memorialo.app.core.i18n.SupportedLocale
import com.memorialo.app.domain.AppThemeStyle
import com.memorialo.app.feature.notifications.HabitRecoveryScheduler
import com.memorialo.app.ui.components.MemorialoIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    container: AppContainer,
    onOpenRegister: () -> Unit,
    onOpenLogin: () -> Unit,
    onOpenPaywall: () -> Unit,
    onOpenOnboarding: () -> Unit,
    onOpenArchivedHistory: () -> Unit,
    onAccountDeleted: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appState by container.repository.observeAppState().collectAsStateWithLifecycle(initialValue = null)
    val archivedHabits by container.repository.observeArchivedHabits().collectAsStateWithLifecycle(initialValue = emptyList())
    val pendingSync by container.repository.observePendingSyncCount().collectAsStateWithLifecycle(initialValue = 0)
    var syncFeedback by remember { mutableStateOf<String?>(null) }
    var syncing by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var deletingAccount by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    var exportFeedback by remember { mutableStateOf<String?>(null) }
    var recoveryEnabled by remember { mutableStateOf(HabitRecoveryScheduler.isEnabled(context)) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val content = HabitDataExporter.exportJson(container.database)
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(content.toByteArray(Charsets.UTF_8))
                        } ?: error("Output stream unavailable")
                    }
                }.onSuccess {
                    exportFeedback = context.getString(R.string.settings_export_success)
                }.onFailure { err ->
                    exportFeedback = context.getString(R.string.settings_export_error, err.message ?: "error")
                }
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val content = HabitDataExporter.exportCsv(container.database)
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(content.toByteArray(Charsets.UTF_8))
                        } ?: error("Output stream unavailable")
                    }
                }.onSuccess {
                    exportFeedback = context.getString(R.string.settings_export_success)
                }.onFailure { err ->
                    exportFeedback = context.getString(R.string.settings_export_error, err.message ?: "error")
                }
            }
        }
    }

    val activeTheme = appState?.themeStyle ?: AppThemeStyle.CLASSIC
    val legalLang = appState?.preferredLocale?.code ?: "en"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title), fontWeight = FontWeight.Bold) },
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
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // SECTION 1: APPEARANCE
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsSectionHeader(stringResource(R.string.settings_section_appearance))
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = MemorialoIcons.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(stringResource(R.string.theme_section_title), fontWeight = FontWeight.Bold)
                        }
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

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 14.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )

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

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 14.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.recovery_settings_title),
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = stringResource(R.string.recovery_settings_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Switch(
                                checked = recoveryEnabled,
                                onCheckedChange = { enabled ->
                                    recoveryEnabled = enabled
                                    HabitRecoveryScheduler.setEnabled(context, enabled)
                                },
                            )
                        }
                    }
                }
            }

            // SECTION 2: ACCOUNT & SYNC
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsSectionHeader(stringResource(R.string.settings_section_account))
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = MemorialoIcons.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(stringResource(R.string.settings_account), fontWeight = FontWeight.Bold)
                        }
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
                                    enabled = !syncing && !deletingAccount,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = MemorialoIcons.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.settings_sync_now))
                                }
                                OutlinedButton(
                                    onClick = { scope.launch { container.repository.logout() } },
                                    enabled = !deletingAccount,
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
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    deleteError = null
                                    showDeleteConfirm = true
                                },
                                enabled = !deletingAccount,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    imageVector = MemorialoIcons.Delete,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.settings_delete_account))
                            }
                            if (deleteError != null) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = deleteError!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }

            // SECTION 3: HISTORY & DATA
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsSectionHeader(stringResource(R.string.settings_section_history))
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        // Dedicated navigation row to Archived Habits History screen
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenArchivedHistory)
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = MemorialoIcons.Archive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.archived_history_title),
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_archived_history_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "${archivedHabits.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 12.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )

                        Text(stringResource(R.string.settings_data_title), fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    exportFeedback = null
                                    exportJsonLauncher.launch("memorialo-backup-${LocalDate.now()}.json")
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(R.string.settings_export_json))
                            }
                            OutlinedButton(
                                onClick = {
                                    exportFeedback = null
                                    exportCsvLauncher.launch("memorialo-backup-${LocalDate.now()}.csv")
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(R.string.settings_export_csv))
                            }
                        }
                        if (exportFeedback != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = exportFeedback!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            // SECTION 4: PRO (if enabled) & LEGAL
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsSectionHeader(
                    stringResource(
                        if (com.memorialo.app.BuildConfig.PRO_PLANS_ENABLED) {
                            R.string.settings_section_pro_legal
                        } else {
                            R.string.settings_legal_title
                        },
                    ),
                )
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (com.memorialo.app.BuildConfig.PRO_PLANS_ENABLED) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = MemorialoIcons.Sparkles,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(stringResource(R.string.paywall_title), fontWeight = FontWeight.Bold)
                            }
                            Button(onClick = onOpenPaywall, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.go_pro_cta))
                            }
                        }
                        OutlinedButton(onClick = onOpenOnboarding, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.settings_replay_onboarding))
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = {
                                    val intent = Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://memorialo.com/$legalLang/privacy/"),
                                    )
                                    runCatching { context.startActivity(intent) }
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(R.string.settings_privacy_policy))
                            }
                            TextButton(
                                onClick = {
                                    val intent = Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://memorialo.com/$legalLang/terms/"),
                                    )
                                    runCatching { context.startActivity(intent) }
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(stringResource(R.string.settings_terms_service))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { if (!deletingAccount) showDeleteConfirm = false },
            title = {
                Text(
                    text = stringResource(R.string.delete_account_confirm_title),
                    fontWeight = FontWeight.Bold,
                )
            },
            text = { Text(stringResource(R.string.delete_account_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        deletingAccount = true
                        deleteError = null
                        scope.launch {
                            runCatching { container.repository.deleteAccount() }
                                .onSuccess {
                                    deletingAccount = false
                                    showDeleteConfirm = false
                                    onAccountDeleted()
                                }
                                .onFailure { err ->
                                    deletingAccount = false
                                    showDeleteConfirm = false
                                    deleteError = context.getString(
                                        R.string.delete_account_error,
                                        err.message ?: "error",
                                    )
                                }
                        }
                    },
                    enabled = !deletingAccount,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(stringResource(R.string.delete_account_confirm_cta))
                }
            },
            dismissButton = {
                IconButton(
                    onClick = { showDeleteConfirm = false },
                    enabled = !deletingAccount,
                ) {
                    Icon(imageVector = MemorialoIcons.Close, contentDescription = null)
                }
            },
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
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
