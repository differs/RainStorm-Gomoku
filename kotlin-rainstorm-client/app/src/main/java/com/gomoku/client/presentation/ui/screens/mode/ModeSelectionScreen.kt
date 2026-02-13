package com.gomoku.client.presentation.ui.screens.mode

import android.util.Log
import timber.log.Timber
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.gomoku.client.R
import com.gomoku.client.ads.AdManager
import com.gomoku.client.ads.BannerAdView
import com.gomoku.client.ads.HideAdsManager
import com.gomoku.client.domain.model.AIDifficulty
import com.gomoku.client.domain.model.GameMode
import com.gomoku.client.domain.model.PlayerColor
import com.gomoku.client.presentation.ui.theme.*
import com.gomoku.client.presentation.viewmodel.OnlineGameViewModel
import com.gomoku.client.presentation.viewmodel.KeyGenerationState
import com.gomoku.client.presentation.viewmodel.SettingsViewModel
import com.gomoku.client.crypto.KeyUnlockManager
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.activity.ComponentActivity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModeSelectionScreen(
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    onlineGameViewModel: OnlineGameViewModel = hiltViewModel(),
    onPlayVsAI: (AIDifficulty, PlayerColor) -> Unit,
    onPlayLocal: (GameMode) -> Unit,
    onPlayOnline: () -> Unit,
    onAccountSettings: () -> Unit,
    onViewHistory: () -> Unit,
    onProfile: () -> Unit = {}
) {
    var showAIDifficultyDialog by remember { mutableStateOf(false) }
    var showKeyGenerationDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var keyGenerationError by remember { mutableStateOf<String?>(null) }

    val keyGenerationState by settingsViewModel.keyGenerationState.collectAsState()
    val hasKeyPair = keyGenerationState is KeyGenerationState.Success
    val currentTheme by settingsViewModel.appTheme.collectAsState()
    val context = LocalContext.current
    val activity = context as? ComponentActivity

    // Hide ads state
    var adsHiddenRemainingMs by remember { mutableStateOf(0L) }
    var isAdsHidden by remember { mutableStateOf(false) }

    // Update hide ads state
    LaunchedEffect(Unit) {
        while (true) {
            isAdsHidden = HideAdsManager.isAdsHidden
            adsHiddenRemainingMs = HideAdsManager.getHideAdsRemainingTime()
            kotlinx.coroutines.delay(60000) // Update every minute
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.game_title)) },
                navigationIcon = {
                    IconButton(onClick = onProfile) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = stringResource(R.string.profile_button),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showThemeDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = stringResource(R.string.theme),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                contentAlignment = Alignment.Center
            ) {
                BannerAdView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                )
            }
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)  // Ensure background color is applied
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.select_game_mode),
                    style = MaterialTheme.typography.titleLarge
                )
            }

            item {
                Card(
                    onClick = { showAIDifficultyDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.SmartToy,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.player_vs_ai),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.ai_description),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Card(
                    onClick = { onPlayLocal(GameMode.LOCAL_PVP) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.People,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.local_pvp),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.local_description),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Card(
                    onClick = {
                        val hasKey = keyGenerationState is KeyGenerationState.Success
                        val hasKeyPair = settingsViewModel.hasKeyPair.value
                        val state = keyGenerationState

                        Timber.tag("ModeSelection").d("🎯 Online clicked: hasKey=$hasKey, hasKeyPair=$hasKeyPair, state=$state")

                        when {
                            // 场景1：有密钥且已解锁 → 直接进入
                            hasKey -> {
                                Timber.tag("ModeSelection").d("🎯 Scenario 1: Has key and unlocked, entering online")
                                onPlayOnline()
                            }
                            // 场景2：有密钥但未解锁 → 先进入PendingAuthentication，再显示对话框
                            hasKeyPair && state is KeyGenerationState.Idle -> {
                                Timber.tag("ModeSelection").d("🎯 Scenario 2: Has key but locked, requesting auth")
                                val needsAuth = settingsViewModel.requestGenerateKeyPair()
                                if (needsAuth) {
                                    showKeyGenerationDialog = true
                                }
                            }
                            // 场景3：没有密钥 → 触发生成流程
                            else -> {
                                Timber.tag("ModeSelection").d("🎯 Scenario 3: No key, requesting key generation")
                                val needsAuth = settingsViewModel.requestGenerateKeyPair()
                                if (needsAuth) {
                                    showKeyGenerationDialog = true
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Wifi,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.online_pvp),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (hasKeyPair) stringResource(R.string.online_description) else stringResource(R.string.key_required),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.settings),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            item {
                Card(
                    onClick = { showThemeDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Palette,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.theme),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = currentTheme.name.lowercase().replaceFirstChar { it.uppercase() },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Card(
                    onClick = onAccountSettings,
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.account_settings),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.account_description),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Hide Ads Card
            item {
                Card(
                    onClick = {
                        if (isAdsHidden) {
                            val remainingMinutes = (adsHiddenRemainingMs / 60000).toInt()
                            val remainingText = if (remainingMinutes >= 60) {
                                "${remainingMinutes / 60}h ${remainingMinutes % 60}m"
                            } else {
                                "${remainingMinutes}m"
                            }
                            Toast.makeText(
                                context,
                                context.getString(R.string.ads_hidden_remaining, remainingText),
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            activity?.let { act ->
                                AdManager.showRewardedAd(
                                    activity = act,
                                    onAdDismissed = { earned ->
                                        if (earned) {
                                            HideAdsManager.setHideAdsForDuration()
                                            Toast.makeText(context, R.string.ads_hidden, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    onAdFailed = {
                                        Toast.makeText(context, R.string.toast_ad_failed, Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isAdsHidden)
                            MaterialTheme.colorScheme.secondaryContainer
                        else
                            MaterialTheme.colorScheme.primaryContainer
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isAdsHidden)
                                        MaterialTheme.colorScheme.secondary
                                    else
                                        MaterialTheme.colorScheme.primary
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isAdsHidden) Icons.Default.CheckCircle else Icons.Default.VideoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isAdsHidden) stringResource(R.string.ads_hidden) else stringResource(R.string.hide_ads),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (!isAdsHidden) {
                                Text(
                                    text = stringResource(R.string.hide_ads_description),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                val remainingMinutes = (adsHiddenRemainingMs / 60000).toInt()
                                val remainingText = if (remainingMinutes >= 60) {
                                    "${remainingMinutes / 60}h ${remainingMinutes % 60}m"
                                } else {
                                    "${remainingMinutes}m"
                                }
                                Text(
                                    text = stringResource(R.string.ads_hidden_remaining, remainingText),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (!isAdsHidden) {
                            Icon(
                                imageVector = Icons.Default.PlayCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    onClick = onViewHistory,
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.game_history),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.history_description),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    LaunchedEffect(keyGenerationState) {
        if (keyGenerationState is KeyGenerationState.Success) {
            showKeyGenerationDialog = false
            keyGenerationError = null
        } else if (keyGenerationState is KeyGenerationState.Error) {
            keyGenerationError = (keyGenerationState as KeyGenerationState.Error).message
        }
    }

    if (showKeyGenerationDialog) {
        val hasKeyPair = settingsViewModel.hasKeyPair.value

        AlertDialog(
            onDismissRequest = {
                if (keyGenerationState is KeyGenerationState.PendingAuthentication) {
                    settingsViewModel.cancelBiometricAuth()
                    showKeyGenerationDialog = false
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    if (hasKeyPair) {
                        stringResource(R.string.unlock_identity_key)
                    } else {
                        stringResource(R.string.generating_identity_key)
                    }
                )
            },
            text = {
                when (val state = keyGenerationState) {
                    is KeyGenerationState.PendingAuthentication -> {
                        Column {
                            Text(
                                if (hasKeyPair) {
                                    stringResource(R.string.biometric_auth_required_to_unlock)
                                } else {
                                    stringResource(R.string.biometric_auth_required_to_generate)
                                }
                            )
                        }
                    }
                    is KeyGenerationState.Generating -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Text(stringResource(R.string.generating_key_pair))
                        }
                    }
                    is KeyGenerationState.Error -> {
                        Text(stringResource(R.string.failed_to_generate_key, state.message))
                    }
                    else -> {
                        Text(
                            if (hasKeyPair) {
                                stringResource(R.string.key_unlock_message)
                            } else {
                                stringResource(R.string.key_generation_message)
                            }
                        )
                    }
                }
            },
            confirmButton = {
                val hasKeyPair = settingsViewModel.hasKeyPair.value

                when (keyGenerationState) {
                    is KeyGenerationState.Success -> {
                        TextButton(onClick = {
                            showKeyGenerationDialog = false
                            onPlayOnline()
                        }) {
                            Text(stringResource(R.string.continue_to_online))
                        }
                    }
                    is KeyGenerationState.PendingAuthentication -> {
                        TextButton(onClick = {
                            val activity = context as? com.gomoku.client.presentation.ui.BiometricActivity
                            activity?.authenticateWithBiometrics { result ->
                                when (result) {
                                    is KeyUnlockManager.AuthResult.Success -> {
                                        if (hasKeyPair) {
                                            // 场景2：已有密钥 → 解锁后直接进入在线模式
                                            Timber.tag("ModeSelection").d("🔑 Existing key unlocked, entering online mode")
                                            settingsViewModel.onKeyAuthenticated()
                                            showKeyGenerationDialog = false
                                            onPlayOnline()
                                        } else {
                                            // 场景3：没有密钥 → 生成新密钥
                                            Timber.tag("ModeSelection").d("🔑 Authenticated, generating new key")
                                            settingsViewModel.onBiometricAuthenticated()
                                        }
                                    }
                                    else -> {
                                        settingsViewModel.cancelBiometricAuth()
                                        showKeyGenerationDialog = false
                                    }
                                }
                            }
                        }) {
                            Text(stringResource(R.string.authenticate))
                        }
                    }
                    is KeyGenerationState.Error -> {
                        TextButton(onClick = {
                            showKeyGenerationDialog = false
                        }) {
                            Text(stringResource(R.string.ok))
                        }
                    }
                    else -> {}
                }
            },
            dismissButton = {
                if (keyGenerationState !is KeyGenerationState.Generating &&
                    keyGenerationState !is KeyGenerationState.PendingAuthentication) {
                    TextButton(onClick = { showKeyGenerationDialog = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            }
        )
    }

    if (showAIDifficultyDialog) {
        AIDifficultyDialog(
            onDismiss = { showAIDifficultyDialog = false },
            onDifficultySelected = { difficulty, color ->
                Log.d("ModeSelection", "Selected difficulty=$difficulty, color=$color")
                showAIDifficultyDialog = false
                onPlayVsAI(difficulty, color)
            }
        )
    }

    if (showThemeDialog) {
        ThemeSelectorDialog(
            currentTheme = currentTheme,
            onThemeSelected = { theme ->
                settingsViewModel.setAppTheme(theme)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false }
        )
    }
}

@Composable
fun ThemeSelectorDialog(
    currentTheme: AppTheme,
    onThemeSelected: (AppTheme) -> Unit,
    onDismiss: () -> Unit
) {
    val themes = listOf(
        ThemeOption(AppTheme.CLASSIC, R.string.theme_classic, R.string.theme_classic_desc),
        ThemeOption(AppTheme.NEON, R.string.theme_neon, R.string.theme_neon_desc),
        ThemeOption(AppTheme.TROPICAL, R.string.theme_tropical, R.string.theme_tropical_desc),
        ThemeOption(AppTheme.SPACE, R.string.theme_space, R.string.theme_space_desc),
        ThemeOption(AppTheme.CANDY, R.string.theme_candy, R.string.theme_candy_desc),
        ThemeOption(AppTheme.FOREST, R.string.theme_forest, R.string.theme_forest_desc),
        ThemeOption(AppTheme.SUNSET, R.string.theme_sunset, R.string.theme_sunset_desc),
        ThemeOption(AppTheme.OCEAN, R.string.theme_ocean, R.string.theme_ocean_desc),
        ThemeOption(AppTheme.SAKURA, R.string.theme_sakura, R.string.theme_sakura_desc),
        ThemeOption(AppTheme.MONOCHROME, R.string.theme_monochrome, R.string.theme_monochrome_desc),
        ThemeOption(AppTheme.PROFESSIONAL, R.string.theme_professional, R.string.theme_professional_desc),
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.select_theme)) },
        text = {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(themes) { theme ->
                    ThemeCard(
                        theme = theme,
                        isSelected = theme.appTheme == currentTheme,
                        onClick = { onThemeSelected(theme.appTheme) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close))
            }
        },
        dismissButton = {}
    )
}

data class ThemeOption(
    val appTheme: AppTheme,
    val nameResId: Int,
    val descriptionResId: Int
)

@Composable
fun ThemeCard(
    theme: ThemeOption,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    // 根据主题类型获取对应的颜色
    val primaryColor = when (theme.appTheme) {
        AppTheme.CLASSIC -> ClassicPrimary
        AppTheme.NEON -> NeonPrimary
        AppTheme.TROPICAL -> TropicalPrimary
        AppTheme.SPACE -> SpacePrimary
        AppTheme.CANDY -> CandyPrimary
        AppTheme.FOREST -> ForestPrimary
        AppTheme.SUNSET -> Color(0xFFFF6B6B)
        AppTheme.OCEAN -> Color(0xFF006064)
        AppTheme.SAKURA -> Color(0xFFFF69B4)
        AppTheme.MONOCHROME -> Color(0xFF808080)
        AppTheme.PROFESSIONAL -> ProfessionalPrimary
    }
    val secondaryColor = when (theme.appTheme) {
        AppTheme.CLASSIC -> ClassicSecondary
        AppTheme.NEON -> NeonSecondary
        AppTheme.TROPICAL -> TropicalSecondary
        AppTheme.SPACE -> SpaceSecondary
        AppTheme.CANDY -> CandySecondary
        AppTheme.FOREST -> ForestSecondary
        AppTheme.SUNSET -> Color(0xFF4ECDC4)
        AppTheme.OCEAN -> Color(0xFF00BCD4)
        AppTheme.SAKURA -> Color(0xFFFFB7C5)
        AppTheme.MONOCHROME -> Color(0xFFBDBDBD)
        AppTheme.PROFESSIONAL -> ProfessionalSecondary
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (isSelected) 8.dp else 4.dp
        ),
        border = if (isSelected) {
            androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(primaryColor),
                )
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(secondaryColor),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(theme.nameResId),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(theme.descriptionResId),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AIDifficultyDialog(
    onDismiss: () -> Unit,
    onDifficultySelected: (AIDifficulty, PlayerColor) -> Unit
) {
    val difficulties = listOf(
        Triple(AIDifficulty.EASY, R.string.easy, R.string.beginner_level),
        Triple(AIDifficulty.MEDIUM, R.string.medium, R.string.intermediate_level),
        Triple(AIDifficulty.HARD, R.string.hard, R.string.advanced_level)
    )

    var selectedDifficulty by remember { mutableStateOf(AIDifficulty.MEDIUM) }
    var selectedColor by remember { mutableStateOf(PlayerColor.BLACK) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResource(R.string.select_ai_difficulty)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Difficulty selection
                Text(
                    text = stringResource(R.string.difficulty_label),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                difficulties.forEach { (difficulty, nameResId, descResId) ->
                    Card(
                        onClick = { selectedDifficulty = difficulty },
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (selectedDifficulty == difficulty) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        elevation = CardDefaults.cardElevation(
                            defaultElevation = if (selectedDifficulty == difficulty) 4.dp else 1.dp
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RadioButton(
                                selected = selectedDifficulty == difficulty,
                                onClick = { selectedDifficulty = difficulty }
                            )
                            val icon = when (difficulty) {
                                AIDifficulty.EASY -> Icons.Default.SentimentDissatisfied
                                AIDifficulty.MEDIUM -> Icons.Default.SentimentNeutral
                                AIDifficulty.HARD -> Icons.Default.SentimentVerySatisfied
                            }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(nameResId),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(descResId),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                // Color selection
                Text(
                    text = stringResource(R.string.your_color_label),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                        Card(
                            onClick = { selectedColor = PlayerColor.BLACK },
                            modifier = Modifier.weight(1f),
                            colors = CardDefaults.cardColors(
                                containerColor = if (selectedColor == PlayerColor.BLACK) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                RadioButton(
                                    selected = selectedColor == PlayerColor.BLACK,
                                    onClick = { selectedColor = PlayerColor.BLACK }
                                )
                                Text(
                                    text = stringResource(R.string.ai_black),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = stringResource(R.string.you_are_black),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Card(
                            onClick = { selectedColor = PlayerColor.WHITE },
                            modifier = Modifier.weight(1f),
                            colors = CardDefaults.cardColors(
                                containerColor = if (selectedColor == PlayerColor.WHITE) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                RadioButton(
                                    selected = selectedColor == PlayerColor.WHITE,
                                    onClick = { selectedColor = PlayerColor.WHITE }
                                )
                                Text(
                                    text = stringResource(R.string.ai_white),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = stringResource(R.string.you_are_white),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onDifficultySelected(selectedDifficulty, selectedColor) }
            ) {
                Text(stringResource(R.string.start_game))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
