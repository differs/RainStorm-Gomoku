package com.gomoku.client.presentation.ui.screens.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.gomoku.client.R
import com.gomoku.client.crypto.KeyUnlockManager
import com.gomoku.client.presentation.ui.BiometricActivity
import com.gomoku.client.presentation.viewmodel.KeyGenerationState
import com.gomoku.client.presentation.viewmodel.OnlineGameViewModel
import com.gomoku.client.presentation.viewmodel.SettingsViewModel
import timber.log.Timber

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
    onProfile: () -> Unit = {},
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    onlineGameViewModel: OnlineGameViewModel = hiltViewModel(),
    keyUnlockManager: KeyUnlockManager? = null  // Nullable to handle EntryPointAccessors failure
) {
    val context = LocalContext.current
    val keyState = settingsViewModel.keyGenerationState.collectAsState().value
    val hasKeyPair = settingsViewModel.hasKeyPair.collectAsState().value
    val pendingOperation = settingsViewModel.pendingKeyOperation.collectAsState().value
    // Safely collect isUnlocked state, default to false if keyUnlockManager is null
    val isUnlocked by keyUnlockManager?.isUnlocked?.collectAsState() ?: mutableStateOf(false)

    var showKeyInfoDialog by remember { mutableStateOf(false) }
    var showImportKeyDialog by remember { mutableStateOf(false) }
    var showKeyGenerationDialog by remember { mutableStateOf(false) }
    var importedKey by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }

    // 处理挂起的密钥操作，自动触发生物识别
    LaunchedEffect(pendingOperation) {
        if (pendingOperation != null) {
            Timber.tag(TAG).d("🔐 pendingKeyOperation detected: $pendingOperation, triggering biometric auth")
            val activity = context.findActivity() as? BiometricActivity
            activity?.authenticateWithBiometrics { result ->
                when (result) {
                    is KeyUnlockManager.AuthResult.Success -> {
                        Timber.tag(TAG).d("🔐✅ Biometric auth success for pending operation")
                        settingsViewModel.onKeyAuthenticated()
                    }
                    is KeyUnlockManager.AuthResult.Failed -> {
                        Timber.tag(TAG).e("🔐❌ Biometric auth failed for pending operation")
                        settingsViewModel.cancelPendingKeyOperation()
                    }
                    is KeyUnlockManager.AuthResult.Error -> {
                        Timber.tag(TAG).e("🔐❌ Biometric auth error: ${result.message}")
                        settingsViewModel.cancelPendingKeyOperation()
                    }
                    is KeyUnlockManager.AuthResult.Cancelled -> {
                        Timber.tag(TAG).d("🔐❌ Biometric auth cancelled for pending operation")
                        settingsViewModel.cancelPendingKeyOperation()
                    }
                }
            } ?: run {
                Timber.tag(TAG).e("🔐❌ Activity is not BiometricActivity, cannot authenticate")
                settingsViewModel.cancelPendingKeyOperation()
            }
        }
    }

    LaunchedEffect(Unit) {
        settingsViewModel.checkExistingKey()
    }

    LaunchedEffect(keyState) {
        if (keyState is KeyGenerationState.Success) {
            showKeyGenerationDialog = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.account_settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Cryptographic Identity",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Key,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Identity Key",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = if (hasKeyPair) {
                                            "Key generated"
                                        } else {
                                            "Key not generated"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (hasKeyPair) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        }
                                    )
                                }
                            }

                            if (hasKeyPair) {
                                IconButton(onClick = { showKeyInfoDialog = true }) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = "Key Info"
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        when (keyState) {
                            is KeyGenerationState.Generating -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "Generating key...",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            is KeyGenerationState.Error -> {
                                Text(
                                    text = "Key generation failed: ${keyState.message}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            is KeyGenerationState.Success -> {
                                Text(
                                    text = "Key ready",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            else -> {}
                        }
                    }
                }
            }

            if (hasKeyPair) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = "Key Actions",
                                style = MaterialTheme.typography.titleSmall
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        Timber.tag(TAG).d("Export private key clicked")
                                        val context = context
                                        val activity = context as? BiometricActivity

                                        // 检查是否需要认证
                                        if (settingsViewModel.requestExportPrivateKey()) {
                                            // 需要认证，显示认证对话框
                                            Timber.tag(TAG).d("Biometric auth required for export")
                                            activity?.authenticateWithBiometrics { result ->
                                                when (result) {
                                                    is KeyUnlockManager.AuthResult.Success -> {
                                                        Timber.tag(TAG).d("Biometric auth success for export")
                                                        settingsViewModel.onBiometricAuthenticatedForExport()
                                                        // 认证成功后导出
                                                        val privateKey = settingsViewModel.exportPrivateKey()
                                                        if (privateKey != null) {
                                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                            val clip = ClipData.newPlainText("Gomoku Private Key", privateKey)
                                                            clipboard.setPrimaryClip(clip)
                                                            Toast.makeText(context, "Private key copied", Toast.LENGTH_SHORT).show()
                                                        } else {
                                                            Toast.makeText(context, "Failed to export key", Toast.LENGTH_SHORT).show()
                                                        }
                                                    }
                                                    is KeyUnlockManager.AuthResult.Failed -> {
                                                        Timber.tag(TAG).e("Biometric auth failed for export")
                                                        settingsViewModel.cancelBiometricAuth()
                                                        Toast.makeText(context, "Authentication failed", Toast.LENGTH_SHORT).show()
                                                    }
                                                    is KeyUnlockManager.AuthResult.Error -> {
                                                        Timber.tag(TAG).e("Biometric auth error: ${result.message}")
                                                        settingsViewModel.cancelBiometricAuth()
                                                        Toast.makeText(context, "Authentication error: ${result.message}", Toast.LENGTH_SHORT).show()
                                                    }
                                                    is KeyUnlockManager.AuthResult.Cancelled -> {
                                                        Timber.tag(TAG).d("Biometric auth cancelled for export")
                                                        settingsViewModel.cancelBiometricAuth()
                                                    }
                                                }
                                            } ?: run {
                                                Timber.tag(TAG).e("Activity is not BiometricActivity, cannot authenticate")
                                                Toast.makeText(context, "Cannot authenticate", Toast.LENGTH_SHORT).show()
                                            }
                                        } else {
                                            // 已认证，直接导出
                                            val privateKey = settingsViewModel.exportPrivateKey()
                                            if (privateKey != null) {
                                                Timber.tag(TAG).d("Private key exported successfully")
                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                val clip = ClipData.newPlainText("Gomoku Private Key", privateKey)
                                                clipboard.setPrimaryClip(clip)
                                                Toast.makeText(context, "Private key copied", Toast.LENGTH_SHORT).show()
                                            } else {
                                                Timber.tag(TAG).e("Failed to export private key (already authenticated)")
                                                Toast.makeText(context, "Failed to export key", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Export Private")
                                }

                                OutlinedButton(
                                    onClick = {
                                        Timber.tag(TAG).d(TAG, "Export public key clicked")
                                        val publicKey = settingsViewModel.exportPublicKey()
                                        if (publicKey != null) {
                                            Timber.tag(TAG).d(TAG, "Public key exported successfully")
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            val clip = ClipData.newPlainText("Gomoku Public Key", publicKey)
                                            clipboard.setPrimaryClip(clip)
                                            Toast.makeText(context, "Public key copied", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Timber.tag(TAG).e(TAG, "Failed to export public key")
                                            Toast.makeText(context, "Failed to export key", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Export Public")
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedButton(
                                onClick = { showImportKeyDialog = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Import Private")
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedButton(
                                onClick = {
                                    Timber.tag(TAG).d(TAG, "Delete key clicked")
                                    settingsViewModel.deleteKeyPair()
                                    Toast.makeText(context, "Key deleted", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Delete Key")
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // 调试用：锁定/解锁状态显示和按钮
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isUnlocked) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.errorContainer
                                    }
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "🔐 Auth Status",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = if (isUnlocked) "🔓 Unlocked" else "🔒 Locked",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isUnlocked) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onErrorContainer
                                            }
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                keyUnlockManager?.lock()
                                                Timber.tag(TAG).d("🔒 Manual lock")
                                            },
                                            modifier = Modifier.weight(1f),
                                            enabled = isUnlocked
                                        ) {
                                            Icon(Icons.Default.Lock, contentDescription = null)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Lock")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val activity = context.findActivity() as? BiometricActivity
                                                activity?.authenticateWithBiometrics { result ->
                                                    when (result) {
                                                        is KeyUnlockManager.AuthResult.Success -> {
                                                            Timber.tag(TAG).d("🔓 Manual unlock success")
                                                        }
                                                        else -> {
                                                            Timber.tag(TAG).d("🔓 Manual unlock cancelled/failed")
                                                        }
                                                    }
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                            enabled = !isUnlocked
                                        ) {
                                            Icon(Icons.Default.Fingerprint, contentDescription = null)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Unlock")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showImportKeyDialog) {
                    item {
                        AlertDialog(
                            onDismissRequest = {
                                showImportKeyDialog = false
                                importedKey = ""
                                importError = null
                            },
                            title = { Text("Import Private Key") },
                            text = {
                                Column {
                                    OutlinedTextField(
                                        value = importedKey,
                                        onValueChange = {
                                            importedKey = it
                                            importError = null
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text("Private Key") },
                                        keyboardOptions = KeyboardOptions(
                                            capitalization = KeyboardCapitalization.Sentences
                                        ),
                                        isError = importError != null,
                                        supportingText = importError?.let { { Text(it) } }
                                    )
                                }
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        if (importedKey.isBlank()) {
                                            importError = "Key cannot be empty"
                                            return@TextButton
                                        }
                                        Timber.tag(TAG).d(TAG, "Import key clicked")
                                        val success = settingsViewModel.importPrivateKey(importedKey)
                                        if (success) {
                                            Timber.tag(TAG).d(TAG, "Key imported successfully")
                                            Toast.makeText(context, "Key imported", Toast.LENGTH_SHORT).show()
                                            showImportKeyDialog = false
                                            importedKey = ""
                                            importError = null
                                        } else {
                                            Timber.tag(TAG).e(TAG, "Failed to import key")
                                            importError = "Invalid key format"
                                        }
                                    }
                                ) {
                                    Text("Import")
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = {
                                        showImportKeyDialog = false
                                        importedKey = ""
                                        importError = null
                                    }
                                ) {
                                    Text("Cancel")
                                }
                            }
                        )
                    }
                }
            } else {
                item {
                    Button(
                        onClick = {
                            Timber.tag(TAG).d("🔑🔘 Generate new key clicked")
                            val needsAuth = settingsViewModel.requestGenerateKeyPair()
                            Timber.tag(TAG).d("🔑🔘 needsAuth=$needsAuth")
                            if (needsAuth) {
                                showKeyGenerationDialog = true
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = keyState !is KeyGenerationState.Generating
                    ) {
                        if (keyState is KeyGenerationState.Generating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Generate Key")
                    }

                    if (showKeyGenerationDialog) {
                        AlertDialog(
                            onDismissRequest = {
                                if (keyState is KeyGenerationState.PendingAuthentication) {
                                    settingsViewModel.cancelBiometricAuth()
                                    showKeyGenerationDialog = false
                                }
                            },
                            title = { Text("Generating Identity Key") },
                            text = {
                                when (val state = keyState) {
                                    is KeyGenerationState.PendingAuthentication -> {
                                        Column {
                                            Text("Biometric authentication required")
                                        }
                                    }
                                    is KeyGenerationState.Generating -> {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                            Text("Generating key pair...")
                                        }
                                    }
                                    is KeyGenerationState.Error -> {
                                        Text("Failed to generate key: ${state.message}")
                                    }
                                    else -> {
                                        Text("Please authenticate to generate your cryptographic identity key.")
                                    }
                                }
                            },
                            confirmButton = {
                                when (keyState) {
                                    is KeyGenerationState.Success -> {
                                        TextButton(onClick = {
                                            showKeyGenerationDialog = false
                                        }) {
                                            Text("Continue")
                                        }
                                    }
                                    is KeyGenerationState.PendingAuthentication -> {
                                            TextButton(onClick = {
                                                Timber.tag(TAG).d("🔐🔑🔔 Authenticate button clicked")
                                                val activity = context.findActivity()
                                                activity?.let {
                                                    Timber.tag(TAG).d("🔐🔑🔔 Found activity: ${it.javaClass.simpleName}")
                                                    (it as? BiometricActivity)?.let { biometricActivity ->
                                                        Timber.tag(TAG).d("🔐🔑🔔 Is BiometricActivity, calling authenticateWithBiometrics()")
                                                        biometricActivity.authenticateWithBiometrics { result ->
                                                            Timber.tag(TAG).d("🔐🔑🔔 Auth callback received: ${result::class.simpleName}")
                                                            when (result) {
                                                                is KeyUnlockManager.AuthResult.Success -> {
                                                                    Timber.tag(TAG).d("🔐🔑✅ AuthResult.Success, calling onBiometricAuthenticated()")
                                                                    settingsViewModel.onBiometricAuthenticated()
                                                                }
                                                                is KeyUnlockManager.AuthResult.Failed -> {
                                                                    Timber.tag(TAG).w("🔐🔑❌ AuthResult.Failed")
                                                                    settingsViewModel.cancelBiometricAuth()
                                                                    showKeyGenerationDialog = false
                                                                }
                                                                is KeyUnlockManager.AuthResult.Cancelled -> {
                                                                    Timber.tag(TAG).w("🔐🔑❌ AuthResult.Cancelled")
                                                                    settingsViewModel.cancelBiometricAuth()
                                                                    showKeyGenerationDialog = false
                                                                }
                                                                is KeyUnlockManager.AuthResult.Error -> {
                                                                    Timber.tag(TAG).e("🔐🔑❌ AuthResult.Error: ${result.message}")
                                                                    settingsViewModel.cancelBiometricAuth()
                                                                    showKeyGenerationDialog = false
                                                                }
                                                            }
                                                        }
                                                    } ?: run {
                                                        Timber.tag(TAG).e("🔐🔑❌ Activity is not BiometricActivity!")
                                                    }
                                                } ?: run {
                                                    Timber.tag(TAG).e("🔐🔑❌ Activity is null!")
                                                }
                                            }) {
                                            Text("Authenticate")
                                        }
                                    }
                                    else -> {}
                                }
                            },
                            dismissButton = {
                                if (keyState !is KeyGenerationState.Generating &&
                                    keyState !is KeyGenerationState.PendingAuthentication) {
                                    TextButton(onClick = { showKeyGenerationDialog = false }) {
                                        Text("Cancel")
                                    }
                                }
                            }
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))
            }

            item {
                Text(
                    text = "Online",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            item {
                Card(
                    onClick = {
                        Timber.tag(TAG).d("🔘🌐 Connect clicked, keyState=$keyState")
                        if (keyState is KeyGenerationState.Success) {
                            Timber.tag(TAG).d("🔘🌐 Has key, navigating to online play")
                            onOnlinePlay()
                        } else {
                            Timber.tag(TAG).d("🔘🌐 No key, requesting key generation...")
                            val needsAuth = settingsViewModel.requestGenerateKeyPair()
                            if (needsAuth) {
                                showKeyGenerationDialog = true
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Wifi,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Play Online",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }

            item {
                Card(
                    onClick = onProfile,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Profile",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }

            item {
                Card(
                    onClick = onPrivacy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.PrivacyTip,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Privacy",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "About",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.about_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showKeyInfoDialog) {
        AlertDialog(
            onDismissRequest = { showKeyInfoDialog = false },
            title = { Text("Key Info") },
            text = {
                Column {
                    Text(
                        text = "Your cryptographic identity key is stored securely on your device.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Never share your private key with anyone!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showKeyInfoDialog = false }) {
                    Text("OK")
                }
            }
        )
    }
}
