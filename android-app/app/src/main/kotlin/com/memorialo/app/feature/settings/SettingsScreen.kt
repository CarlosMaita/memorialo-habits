package com.memorialo.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memorialo.app.AppContainer
import com.memorialo.app.R
import com.memorialo.app.core.i18n.SupportedLocale
import com.memorialo.app.ui.theme.MemorialoColors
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
    val pendingSync by container.repository.observePendingSyncCount().collectAsStateWithLifecycle(initialValue = 0)
    var syncFeedback by remember { mutableStateOf<String?>(null) }
    var syncing by remember { mutableStateOf(false) }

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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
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
