package com.gomoku.client.presentation.ui.screens.profile

import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.gomoku.client.R
import com.gomoku.client.crypto.KeyUnlockManager
import com.gomoku.client.domain.model.ConnectionState
import com.gomoku.client.domain.model.ConnectionStatus
import com.gomoku.client.presentation.viewmodel.OnlineGameViewModel

@Composable
fun ProfileScreen(
    keyUnlockManager: KeyUnlockManager?,
    onlineGameViewModel: OnlineGameViewModel = hiltViewModel(),
    onBack: () -> Unit,
    onNavigateToNicknameSettings: () -> Unit = {}
) {
    val player = onlineGameViewModel.player.collectAsState().value
    val userNickname = onlineGameViewModel.userNickname.collectAsState().value
    val connectionState = onlineGameViewModel.connectionState.collectAsState().value

    var isConnecting by remember { mutableStateOf(false) }
    var showAuthDialog by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    // 监听解锁状态变化
    LaunchedEffect(keyUnlockManager?.unlockState?.value) {
        if (keyUnlockManager == null) return@LaunchedEffect
        
        Log.d("ProfileScreen", "Unlock state changed: ${keyUnlockManager.unlockState.value}")
        // 如果解锁成功，尝试重新连接
        if (keyUnlockManager.isUnlocked.value && isConnecting) {
            val result = onlineGameViewModel.ensureConnected()
            isConnecting = false
            if (result.isSuccess) {
                Log.d("ProfileScreen", "Connected after unlock, refreshing stats...")
                onlineGameViewModel.refreshPlayerStats()
            }
        }
    }

    LaunchedEffect(connectionState.status) {
        if (connectionState.status != ConnectionStatus.READY) {
            Log.d("ProfileScreen", "Not connected (status=${connectionState.status}), attempting connect...")
            isConnecting = true
            authError = null
            
            val result = onlineGameViewModel.ensureConnected()
            isConnecting = false
            
            if (result.isFailure) {
                val error = result.exceptionOrNull()
                Log.e("ProfileScreen", "Connection failed: ${error?.message}")
                
                // 检测是否是认证失败且 keyUnlockManager 可用
                val errorMessage = error?.message ?: ""
                if (keyUnlockManager != null && (
                    errorMessage.contains("Authentication") || 
                    errorMessage.contains("authenticate") ||
                    errorMessage.contains("Authentication required"))) {
                    Log.d("ProfileScreen", "Auth required, showing dialog...")
                    showAuthDialog = true
                }
            } else {
                Log.d("ProfileScreen", "Connected, refreshing player stats...")
                onlineGameViewModel.refreshPlayerStats()
            }
        }
    }

    // 解锁对话框
    if (showAuthDialog && keyUnlockManager != null) {
        AlertDialog(
            onDismissRequest = { showAuthDialog = false },
            title = { Text(stringResource(R.string.biometric_auth_required)) },
            text = { Text(stringResource(R.string.biometric_auth_required_to_unlock)) },
            confirmButton = {
                TextButton(onClick = {
                    showAuthDialog = false
                    isConnecting = true
                    keyUnlockManager.clearError()
                    keyUnlockManager.setAuthenticated(true)
                }) {
                    Text(stringResource(R.string.unlock))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAuthDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.profile_button)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.back))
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
        if (isConnecting || player == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = if (isConnecting) stringResource(R.string.connectting) else stringResource(R.string.loading),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            val p = player!!

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(R.string.player),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${p.id.take(16)}...",
                                style = MaterialTheme.typography.headlineSmall
                            )

                            val displayNickname = p.nickname?.takeIf { it.isNotBlank() } ?: userNickname.takeIf { it.isNotBlank() }
                            if (!displayNickname.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = displayNickname,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.elo_format, p.elo),
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = p.rankName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatCard(
                            title = stringResource(R.string.wins),
                            value = p.wins.toString(),
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.primaryContainer
                        )
                        StatCard(
                            title = stringResource(R.string.losses),
                            value = p.losses.toString(),
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.errorContainer
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatCard(
                            title = stringResource(R.string.draws),
                            value = p.draws.toString(),
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        )
                        StatCard(
                            title = stringResource(R.string.total),
                            value = p.totalGames.toString(),
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.win_rate_label),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${(p.winRate * 100).toInt()}%",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.current_streak),
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(
                                    text = stringResource(R.string.streak_wins, p.streak),
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = stringResource(R.string.best_streak),
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(
                                    text = stringResource(R.string.streak_wins, p.maxStreak),
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                        }
                    }
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.rank_progress),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = calculateRankProgress(p.elo, p.rank),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.rank_name, "${p.rank}: ${p.rankName}"),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                item {
                    Card(
                        onClick = onNavigateToNicknameSettings,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = stringResource(R.string.nickname_settings),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceVariant
) {
    // 根据背景色自动选择合适的文字颜色
    val contentColor = when {
        color == MaterialTheme.colorScheme.primaryContainer -> MaterialTheme.colorScheme.onPrimaryContainer
        color == MaterialTheme.colorScheme.secondaryContainer -> MaterialTheme.colorScheme.onSecondaryContainer
        color == MaterialTheme.colorScheme.tertiaryContainer -> MaterialTheme.colorScheme.onTertiaryContainer
        color == MaterialTheme.colorScheme.errorContainer -> MaterialTheme.colorScheme.onErrorContainer
        color == MaterialTheme.colorScheme.surfaceVariant -> MaterialTheme.colorScheme.onSurfaceVariant
        color.red + color.green + color.blue < 0.5 -> MaterialTheme.colorScheme.onSurface // 深色背景用浅色文字
        else -> MaterialTheme.colorScheme.onSurface // 浅色背景用深色文字
    }
    
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = color)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = contentColor,
                modifier = Modifier.widthIn(min = 80.dp),  // Fixed width to prevent jitter
                textAlign = TextAlign.Center  // Center text for consistent appearance
            )
        }
    }
}

private fun calculateRankProgress(elo: Int, rank: Int): Float {
    val ranks = listOf(0, 1000, 1200, 1400, 1600, 1800, 2000, 2200, 2400, 2600)
    if (rank >= ranks.size - 1) return 1f
    val currentRankMin = ranks[rank]
    val nextRankMin = ranks[rank + 1]
    return (elo - currentRankMin).toFloat() / (nextRankMin - currentRankMin)
}
