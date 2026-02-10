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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.gomoku.client.R
import com.gomoku.client.crypto.KeyUnlockManager
import com.gomoku.client.presentation.viewmodel.KeyGenerationState
import com.gomoku.client.presentation.viewmodel.OnlineGameViewModel
import com.gomoku.client.presentation.viewmodel.SettingsViewModel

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
    onlineGameViewModel: OnlineGameViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val keyState = settingsViewModel.keyGenerationState.collectAsState().value
    val hasKeyPair = settingsViewModel.hasKeyPair.collectAsState().value

    var showKeyInfoDialog by remember { mutableStateOf(false) }
    var showImportKeyDialog by remember { mutableStateOf(false) }
    var importedKey by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        settingsViewModel.checkExistingKey()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.account_settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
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
                    text = stringResource(R.string.crypto_identity),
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
                                        text = stringResource(R.string.identity_key),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = if (hasKeyPair) {
                                            stringResource(R.string.key_generated)
                                        } else {
                                            stringResource(R.string.key_not_generated)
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
                                        contentDescription = stringResource(R.string.key_info)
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
                                        text = stringResource(R.string.generating_key),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            is KeyGenerationState.Error -> {
                                Text(
                                    text = stringResource(R.string.key_generation_failed, keyState.message),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            is KeyGenerationState.Success -> {
                                Text(
                                    text = stringResource(R.string.key_ready),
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
                                text = stringResource(R.string.key_actions),
                                style = MaterialTheme.typography.titleSmall
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        Log.d(TAG, "Export private key clicked")
                                        val privateKey = settingsViewModel.exportPrivateKey()
                                        if (privateKey != null) {
                                            Log.d(TAG, "Private key exported successfully")
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            val clip = ClipData.newPlainText("Gomoku Private Key", privateKey)
                                            clipboard.setPrimaryClip(clip)
                                            Toast.makeText(context, R.string.private_key_copied, Toast.LENGTH_SHORT).show()
                                        } else {
                                            Log.e(TAG, "Failed to export private key")
                                            Toast.makeText(context, R.string.failed_to_export_key, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.export_private))
                                }

                                OutlinedButton(
                                    onClick = {
                                        Log.d(TAG, "Export public key clicked")
                                        val publicKey = settingsViewModel.exportPublicKey()
                                        if (publicKey != null) {
                                            Log.d(TAG, "Public key exported successfully")
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            val clip = ClipData.newPlainText("Gomoku Public Key", publicKey)
                                            clipboard.setPrimaryClip(clip)
                                            Toast.makeText(context, R.string.public_key_copied, Toast.LENGTH_SHORT).show()
                                        } else {
                                            Log.e(TAG, "Failed to export public key")
                                            Toast.makeText(context, R.string.failed_to_export_key, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Copy, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.export_public))
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedButton(
                                onClick = { showImportKeyDialog = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.import_private))
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedButton(
                                onClick = {
                                    Log.d(TAG, "Delete key clicked")
                                    settingsViewModel.deleteKeyPair()
                                    Toast.makeText(context, R.string.key_deleted, Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.delete_key))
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
                            title = { Text(stringResource(R.string.import_private_key)) },
                            text = {
                                Column {
                                    OutlinedTextField(
                                        value = importedKey,
                                        onValueChange = {
                                            importedKey = it
                                            importError = null
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text(stringResource(R.string.private_key)) },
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
                                            importError = context.getString(R.string.key_cannot_be_empty)
                                            return@TextButton
                                        }
                                        Log.d(TAG, "Import key clicked")
                                        val success = settingsViewModel.importPrivateKey(importedKey)
                                        if (success) {
                                            Log.d(TAG, "Key imported successfully")
                                            Toast.makeText(context, R.string.key_imported, Toast.LENGTH_SHORT).show()
                                            showImportKeyDialog = false
                                            importedKey = ""
                                            importError = null
                                        } else {
                                            Log.e(TAG, "Failed to import key")
                                            importError = context.getString(R.string.invalid_key_format)
                                        }
                                    }
                                ) {
                                    Text(stringResource(R.string.import_key))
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
                                    Text(stringResource(R.string.cancel))
                                }
                            }
                        )
                    }
                }
            } else {
                item {
                    Button(
                        onClick = {
                            Log.d(TAG, "Generate new key clicked")
                            settingsViewModel.generateKeyPair()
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
                        Text(stringResource(R.string.generate_key))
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
                    text = stringResource(R.string.online),
                    style = MaterialTheme.typography.titleMedium
                )
            }

            item {
                Card(
                    onClick = {
                        Log.d(TAG, "Connect clicked, current state: $keyState")
                        if (keyState is KeyGenerationState.Success) {
                            onOnlinePlay()
                        } else {
                            Log.d(TAG, "Generating key before connecting...")
                            settingsViewModel.generateKeyPair()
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
                            text = stringResource(R.string.play_online),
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
                            text = stringResource(R.string.profile),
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
                            text = stringResource(R.string.privacy),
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
                            text = stringResource(R.string.about),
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
            title = { Text(stringResource(R.string.key_info)) },
            text = {
                Column {
                    Text(
                        text = stringResource(R.string.key_info_description),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.key_info_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showKeyInfoDialog = false }) {
                    Text(stringResource(R.string.understand))
                }
            }
        )
    }
}
