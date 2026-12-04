package com.memorialo.app.feature.auth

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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memorialo.app.AppContainer
import com.memorialo.app.R
import com.memorialo.app.core.i18n.SupportedLocale
import com.memorialo.app.ui.components.MemorialoIcons
import kotlinx.coroutines.launch

/**
 * First-time Email Registration screen.
 * Explicitly asks the user which language (EN / ES / PT) to use in Memorialo.
 * Google Sign-In is intentionally excluded from MVP.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    container: AppContainer,
    onAuthenticated: () -> Unit,
    onGoToLogin: () -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val appState by container.repository.observeAppState().collectAsStateWithLifecycle(initialValue = null)
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var chosenLocale by remember { mutableStateOf<SupportedLocale?>(SupportedLocale.fromSystemLocale()) }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(appState?.preferredLocale) {
        appState?.preferredLocale?.let { chosenLocale = it }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.auth_register_title), fontWeight = FontWeight.Bold) },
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text(stringResource(R.string.auth_name_label)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(stringResource(R.string.auth_email_label)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(stringResource(R.string.auth_password_label)) },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.auth_language_question),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SupportedLocale.entries.forEach { loc ->
                    FilterChip(
                        selected = chosenLocale == loc,
                        onClick = {
                            chosenLocale = loc
                            scope.launch { container.repository.updatePreferredLocale(loc) }
                        },
                        label = { Text(loc.nativeLabel) },
                    )
                }
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Button(
                onClick = {
                    val selectedLang = chosenLocale ?: return@Button
                    loading = true
                    errorMsg = null
                    scope.launch {
                        runCatching {
                            container.repository.registerByEmail(
                                email = email,
                                password = password,
                                displayName = displayName,
                                chosenLocale = selectedLang,
                            )
                        }.onSuccess {
                            loading = false
                            onAuthenticated()
                        }.onFailure { err ->
                            loading = false
                            errorMsg = err.message ?: "Registration failed"
                        }
                    }
                },
                enabled = !loading && email.contains("@") && password.length >= 8 && chosenLocale != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.auth_submit_register))
            }

            TextButton(onClick = onGoToLogin, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.auth_switch_to_login))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    container: AppContainer,
    onAuthenticated: () -> Unit,
    onGoToRegister: () -> Unit,
    onGoToForgot: () -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.auth_login_title), fontWeight = FontWeight.Bold) },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(stringResource(R.string.auth_email_label)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(stringResource(R.string.auth_password_label)) },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Button(
                onClick = {
                    loading = true
                    errorMsg = null
                    scope.launch {
                        runCatching {
                            container.repository.loginByEmail(email, password)
                        }.onSuccess {
                            loading = false
                            onAuthenticated()
                        }.onFailure { err ->
                            loading = false
                            errorMsg = err.message ?: "Sign in failed"
                        }
                    }
                },
                enabled = !loading && email.contains("@") && password.length >= 8,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.auth_submit_login))
            }

            TextButton(onClick = onGoToForgot, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.auth_forgot_link))
            }

            TextButton(onClick = onGoToRegister, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.auth_switch_to_register))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForgotPasswordScreen(
    container: AppContainer,
    onDone: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var codeRequested by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.auth_forgot_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onDone) {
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(stringResource(R.string.auth_email_label)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            if (!codeRequested) {
                Button(
                    onClick = {
                        scope.launch {
                            runCatching { container.apiClient.forgotPassword(email.trim()) }
                                .onSuccess {
                                    codeRequested = true
                                    statusMsg = "OK"
                                }
                                .onFailure { statusMsg = it.message }
                        }
                    },
                    enabled = email.contains("@"),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.auth_forgot_title))
                }
            } else {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Code (6 digits)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = { Text(stringResource(R.string.auth_password_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Button(
                    onClick = {
                        scope.launch {
                            runCatching {
                                container.apiClient.resetPassword(email.trim(), code.trim(), newPassword)
                            }.onSuccess { onDone() }
                                .onFailure { statusMsg = it.message }
                        }
                    },
                    enabled = code.length >= 6 && newPassword.length >= 8,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.auth_forgot_title))
                }
            }

            if (statusMsg != null) {
                Text(statusMsg!!, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
