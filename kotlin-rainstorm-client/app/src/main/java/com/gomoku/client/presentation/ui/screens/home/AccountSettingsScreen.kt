package com.gomoku.client.presentation.ui.screens.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.gomoku.client.R
import com.gomoku.client.crypto.KeyUnlockManager
import com.gomoku.client.presentation.ui.BiometricActivity
import com.gomoku.client.presentation.viewmodel.GameViewModel
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*

private const val TAG = "AccountSettingsScreen"

private fun Context.findActivity(): ComponentActivity? {
    var context = this
    while (context is ContextWrapper) {
        if (context is ComponentActivity) {
            return context
        }
        context = context.baseContext
    }
    return null
}

@Composable
fun AccountSettingsScreen(
    onBack: () -> Unit,
    onOnlinePlay: () -> Unit,
    onPrivacy: () -> Unit,
    onAbout: () -> Unit,
    onProfile: () -> Unit = {},
    viewModel: GameViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val activity = context.findActivity() as? BiometricActivity

    val keyUnlockManager = remember { KeyUnlockManager(context) }

    val keyState = viewModel.keyGenerationState.collectAsState().value
    val unlockState = keyUnlockManager.unlockState.collectAsState().value
    val isUnlocked = keyUnlockManager.isUnlocked.collectAsState().value
    val hasKeyPair = viewModel.hasKeyPair.collectAsState().value
    val lastError = keyUnlockManager.lastError.collectAsState().value

    DisposableEffect(Unit) {
        onDispose {
            keyUnlockManager.onCleared()
        }
    }

    fun launchBiometricAuth(onResult: (KeyUnlockManager.AuthResult) -> Unit) {
        Log.d(TAG, "launchBiometricAuth() called")
        if (activity != null) {
            Log.d(TAG, "Calling activity.authenticateWithBiometrics()")
            activity.authenticateWithBiometrics { result ->
                Log.d(TAG, "Biometric result: $result")
                when (result) {
                    is KeyUnlockManager.AuthResult.Success -> {
                        Log.d(TAG, "Authentication succeeded, setting authenticated state")
                        keyUnlockManager.setAuthenticated(true)
                    }
                    is KeyUnlockManager.AuthResult.Failed -> {
                        Log.d(TAG, "Authentication failed")
                        keyUnlockManager.lock()
                    }
                    is KeyUnlockManager.AuthResult.Cancelled -> {
                        Log.d(TAG, "Authentication cancelled")
                        keyUnlockManager.lock()
                    }
                    is KeyUnlockManager.AuthResult.Error -> {
                        Log.d(TAG, "Authentication error: ${result.message}")
                        keyUnlockManager.lock()
                    }
                }
                onResult(result)
            }
        } else {
            Log.e(TAG, "Activity not found!")
            Toast.makeText(context, R.string.activity_not_found, Toast.LENGTH_LONG).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.account_settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.identity_key_management),
                    style = MaterialTheme.typography.titleLarge
                )
            }

            item {
                if (lastError != null) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Error,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = lastError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { keyUnlockManager.clearError() }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            item {
                when {
                    !hasKeyPair && keyState is GameViewModel.KeyGenerationState.Idle -> {
                        KeyRequiredCard(
                            onGenerate = {
                                Log.d(TAG, "Generate button clicked")
                                launchBiometricAuth { result ->
                                    Log.d(TAG, "After biometric auth, result: $result")
                                    when (result) {
                                        is KeyUnlockManager.AuthResult.Success -> {
                                            Log.d(TAG, "Calling viewModel.generateNewKeyPair()")
                                            viewModel.generateNewKeyPair()
                                        }
                                        else -> {
                                            Log.d(TAG, "Authentication failed or cancelled, not generating key")
                                        }
                                    }
                                }
                            }
                        )
                    }
                    else -> {
                        KeyStatusCard(
                            keyState = keyState,
                            unlockState = unlockState,
                            isUnlocked = isUnlocked,
                            onUnlock = {
                                Log.d(TAG, "Unlock button clicked")
                                launchBiometricAuth { result ->
                                    when (result) {
                                        is KeyUnlockManager.AuthResult.Success -> {
                                            viewModel.connect()
                                        }
                                        else -> {}
                                    }
                                }
                            },
                            onLock = { keyUnlockManager.lock() },
                            onGenerateNew = {
                                Log.d(TAG, "Regenerate button clicked")
                                launchBiometricAuth { result ->
                                    if (result is KeyUnlockManager.AuthResult.Success) {
                                        viewModel.generateNewKeyPair()
                                    }
                                }
                            }
                        )
                    }
                }
            }

            item {
                if (isUnlocked && keyState is GameViewModel.KeyGenerationState.Success) {
                    OnlinePlayCard(
                        publicKey = keyState.publicKey,
                        onPlayOnline = onOnlinePlay
                    )
                }
            }

            item {
                if (isUnlocked && keyState is GameViewModel.KeyGenerationState.Success) {
                    BackupKeyCard(
                        onBackupPrivateKey = {
                            val privateKey = viewModel.exportPrivateKey()
                            if (privateKey != null) {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText("Gomoku Private Key", privateKey)
                                clipboard.setPrimaryClip(clip)
                                Toast.makeText(context, R.string.private_key_copied, Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, R.string.failed_export_key, Toast.LENGTH_SHORT).show()
                            }
                        },
                        onBackupPublicKey = {
                            val publicKey = viewModel.exportPublicKey()
                            if (publicKey != null) {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText("Gomoku Public Key", publicKey)
                                clipboard.setPrimaryClip(clip)
                                Toast.makeText(context, R.string.public_key_copied, Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, R.string.failed_export_key, Toast.LENGTH_SHORT).show()
                            }
                        },
                        onDeleteKey = {
                            viewModel.deleteKeyPair()
                            Toast.makeText(context, R.string.key_deleted, Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }

            item {
                if (hasKeyPair) {
                    ImportKeyCard(
                        onImportPrivateKey = { key ->
                            viewModel.importPrivateKey(key)
                        }
                    )
                }
            }

            item {
                Text(
                    text = stringResource(R.string.key_generation_message_new),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                TextButton(
                    onClick = onProfile,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.profile_button))
                }
            }

            item {
                TextButton(
                    onClick = onPrivacy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.PrivacyTip,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.privacy_policy))
                }
            }

            item {
                TextButton(
                    onClick = onAbout,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.about))
                }
            }
        }
    }
}

@Composable
private fun KeyRequiredCard(
    onGenerate: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Fingerprint,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.onTertiaryContainer
            )

            Text(
                text = stringResource(R.string.identity_key_required),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )

            Text(
                text = stringResource(R.string.generate_key_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f),
                textAlign = TextAlign.Center
            )

            Button(
                onClick = onGenerate,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.generate_key_biometrics))
            }
        }
    }
}

@Composable
private fun KeyStatusCard(
    keyState: GameViewModel.KeyGenerationState,
    unlockState: KeyUnlockManager.UnlockState,
    isUnlocked: Boolean,
    onUnlock: () -> Unit,
    onLock: () -> Unit,
    onGenerateNew: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = when {
                isUnlocked -> MaterialTheme.colorScheme.primaryContainer
                keyState is GameViewModel.KeyGenerationState.Error -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                    tint = when {
                        isUnlocked -> MaterialTheme.colorScheme.primary
                        keyState is GameViewModel.KeyGenerationState.Error -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )

                Column(modifier = Modifier.weight(1f)) {
                    when (keyState) {
                        is GameViewModel.KeyGenerationState.Idle -> {
                            Text(
                                text = stringResource(R.string.key_not_initialized),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        is GameViewModel.KeyGenerationState.Generating -> {
                            Text(
                                text = stringResource(R.string.generating_key_pair_ed25519),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        is GameViewModel.KeyGenerationState.Success -> {
                            Text(
                                text = "Identity Key",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Key: ${keyState.publicKey.take(24)}...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        is GameViewModel.KeyGenerationState.Error -> {
                            Text(
                                text = stringResource(R.string.key_generation_failed),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = keyState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            when (keyState) {
                is GameViewModel.KeyGenerationState.Success -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isUnlocked) {
                            Button(
                                onClick = onLock,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary
                                )
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.lock))
                            }
                        } else {
                            Button(
                                onClick = onUnlock,
                                modifier = Modifier.weight(1f),
                                enabled = unlockState !is KeyUnlockManager.UnlockState.Authenticating
                            ) {
                                if (unlockState is KeyUnlockManager.UnlockState.Authenticating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Default.Fingerprint, contentDescription = null)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.unlock))
                            }
                        }

                        OutlinedButton(
                            onClick = onGenerateNew,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.retry))
                        }
                    }
                }
                is GameViewModel.KeyGenerationState.Error -> {
                    Button(onClick = onGenerateNew) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.retry))
                    }
                }
                else -> {}
            }
        }
    }
}

@Composable
private fun OnlinePlayCard(
    publicKey: String,
    onPlayOnline: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Wifi,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(
                    text = stringResource(R.string.online_play_available),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }

            Text(
                text = stringResource(R.string.online_play_ready),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
            )

            Button(
                onClick = onPlayOnline,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.play_online))
            }
        }
    }
}

@Composable
private fun BackupKeyCard(
    onBackupPrivateKey: () -> Unit,
    onBackupPublicKey: () -> Unit,
    onDeleteKey: () -> Unit
) {
    var showDeleteDialog by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Backup,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.backup_keys),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = stringResource(R.string.export_keys_description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onBackupPrivateKey,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.export_private))
                }

                OutlinedButton(
                    onClick = onBackupPublicKey,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.VpnKey, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.export_public))
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.delete))
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.delete_identity_key)) },
            text = { Text(stringResource(R.string.delete_identity_key_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteKey()
                        showDeleteDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun ImportKeyCard(
    onImportPrivateKey: (String) -> Boolean
) {
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ContentPaste,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.import_key),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = stringResource(R.string.import_encrypted_key),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )

            OutlinedButton(
                onClick = { showImportDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.import_private_key))
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = {
                showImportDialog = false
                importText = ""
                importError = null
            },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.import_private_key)) },
            text = {
                Column {
                    Text(
                        text = stringResource(R.string.paste_encrypted_key),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = importText,
                        onValueChange = {
                            importText = it
                            importError = null
                        },
                        label = { Text(stringResource(R.string.encrypted_private_key)) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 5,
                        isError = importError != null
                    )
                    importError?.let {
                        Text(
                            text = it,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (importText.isBlank()) {
                            importError = context.getString(R.string.enter_private_key)
                            return@TextButton
                        }
                        val success = onImportPrivateKey(importText.trim())
                        if (success) {
                            showImportDialog = false
                            importText = ""
                            importError = null
                            Toast.makeText(context, R.string.import_success, Toast.LENGTH_SHORT).show()
                        } else {
                            importError = context.getString(R.string.invalid_key_format)
                        }
                    }
                ) {
                    Text(stringResource(R.string.import_private_key))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showImportDialog = false
                        importText = ""
                        importError = null
                    }
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
