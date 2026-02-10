package com.gomoku.client.presentation.ui.screens.home

import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.gomoku.client.R
import com.gomoku.client.ads.AdManager
import com.gomoku.client.domain.model.ConnectionStatus
import com.gomoku.client.presentation.viewmodel.OnlineGameViewModel
import com.gomoku.client.presentation.viewmodel.SettingsViewModel

@Composable
fun NicknameSettingsScreen(
    onBack: () -> Unit,
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    onlineGameViewModel: OnlineGameViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val nickname by settingsViewModel.userNickname.collectAsState()
    val connectionState by onlineGameViewModel.connectionState.collectAsState()
    var editedNickname by remember { mutableStateOf(nickname) }
    var showError by remember { mutableStateOf<String?>(null) }
    var hasWatchedAd by remember { mutableStateOf(false) }
    var isAdLoading by remember { mutableStateOf(false) }

    LaunchedEffect(nickname) {
        editedNickname = nickname
    }

    LaunchedEffect(Unit) {
        if (connectionState.status != ConnectionStatus.READY) {
            Log.d("NicknameSettings", "Auto-connecting...")
            onlineGameViewModel.ensureConnected()
        }
    }

    if (connectionState.status != ConnectionStatus.READY) {
        AlertDialog(
            onDismissRequest = { },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.connecting)) },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularProgressIndicator()
                    Text(stringResource(R.string.connecting_server))
                }
            },
            confirmButton = { }
        )
        return@NicknameSettingsScreen
    }

    if (!hasWatchedAd) {
        AlertDialog(
            onDismissRequest = { },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.nickname_ad_title)) },
            text = { Text(stringResource(R.string.nickname_ad_description)) },
            confirmButton = {
                if (isAdLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                } else {
                    Button(
                        onClick = {
                            isAdLoading = true
                            AdManager.showRewardedAd(
                                activity = context as android.app.Activity,
                                onAdDismissed = { earned ->
                                    isAdLoading = false
                                    if (earned) {
                                        hasWatchedAd = true
                                    } else {
                                        Toast.makeText(context, context.getString(R.string.ad_not_completed), Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onAdFailed = {
                                    isAdLoading = false
                                    Toast.makeText(context, context.getString(R.string.ad_failed), Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    ) {
                        Icon(Icons.Default.PlayCircle, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.watch_ad))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { hasWatchedAd = true }) {
                    Text(stringResource(R.string.skip))
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nickname_settings)) },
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.nickname_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                OutlinedTextField(
                    value = editedNickname,
                    onValueChange = { editedNickname = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.nickname)) },
                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done
                    ),
                    singleLine = true,
                    isError = showError != null,
                    supportingText = showError?.let { { error -> { Text(error) } } }
                )
            }

            item {
                Button(
                    onClick = {
                        if (editedNickname.isBlank()) {
                            showError = context.getString(R.string.nickname_empty_error)
                            return@Button
                        }
                        settingsViewModel.setNickname(editedNickname)
                        Toast.makeText(context, context.getString(R.string.nickname_saved), Toast.LENGTH_SHORT).show()
                        onBack()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.save))
                }
            }

            item {
                Text(
                    text = stringResource(R.string.nickname_network_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
