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
import com.gomoku.client.presentation.viewmodel.GameViewModel

@Composable
fun NicknameSettingsScreen(
    onBack: () -> Unit,
    viewModel: GameViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val nickname by viewModel.userNickname.collectAsState()
    val connectionStatus by viewModel.connectionState.collectAsState()
    var editedNickname by remember { mutableStateOf(nickname) }
    var showError by remember { mutableStateOf<String?>(null) }
    var hasWatchedAd by remember { mutableStateOf(false) }
    var isAdLoading by remember { mutableStateOf(false) }

    LaunchedEffect(nickname) {
        editedNickname = nickname
    }

    LaunchedEffect(Unit) {
        if (connectionStatus.status != ConnectionStatus.CONNECTED) {
            Log.d("NicknameSettings", "Auto-connecting...")
            viewModel.connectToServer()
        }
    }

    if (connectionStatus.status != ConnectionStatus.CONNECTED) {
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
                        },
                        enabled = !isAdLoading
                    ) {
                        Icon(Icons.Default.PlayCircle, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.watch_ad))
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onBack,
                    enabled = !isAdLoading
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
        return@NicknameSettingsScreen
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nickname_settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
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
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.nickname_description),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = editedNickname,
                            onValueChange = {
                                editedNickname = it
                                showError = null
                            },
                            label = { Text(stringResource(R.string.your_nickname)) },
                            placeholder = { Text(stringResource(R.string.nickname_placeholder)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Done
                            ),
                            isError = showError != null,
                            supportingText = if (showError != null) {{ Text(showError!!) }} else null,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = stringResource(R.string.nickname_tip),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            editedNickname = nickname
                            showError = null
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.reset))
                    }

                    Button(
                        onClick = {
                            val trimmed = editedNickname.trim()
                            when {
                                trimmed.isEmpty() -> {
                                    showError = context.getString(R.string.nickname_empty_error)
                                }
                                trimmed.length > 20 -> {
                                    showError = context.getString(R.string.nickname_too_long)
                                }
                                else -> {
                                    viewModel.setNicknameWithSignature(trimmed)
                                    Toast.makeText(context, R.string.nickname_saved, Toast.LENGTH_SHORT).show()
                                    onBack()
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.save))
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.nickname_network_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
