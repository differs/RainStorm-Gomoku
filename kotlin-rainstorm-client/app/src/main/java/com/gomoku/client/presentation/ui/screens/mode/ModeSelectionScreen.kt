package com.gomoku.client.presentation.ui.screens.mode

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.gomoku.client.R
import com.gomoku.client.ads.BannerAdView
import com.gomoku.client.domain.model.AIDifficulty
import com.gomoku.client.presentation.ui.theme.*
import com.gomoku.client.presentation.viewmodel.GameViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModeSelectionScreen(
    onPlayVsAI: (AIDifficulty) -> Unit,
    onPlayLocal: () -> Unit,
    onPlayOnline: () -> Unit,
    onAccountSettings: () -> Unit,
    onViewHistory: () -> Unit,
    viewModel: GameViewModel = hiltViewModel()
) {
    var showAIDifficultyDialog by remember { mutableStateOf(false) }
    var showKeyGenerationDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var keyGenerationError by remember { mutableStateOf<String?>(null) }

    val keyGenerationState by viewModel.keyGenerationState.collectAsState()
    val hasKeyPair = keyGenerationState is GameViewModel.KeyGenerationState.Success
    val currentTheme by viewModel.appTheme.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.game_title)) },
                actions = {
                    IconButton(onClick = { showThemeDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = stringResource(R.string.theme),
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        bottomBar = {
            // Lazy load banner ad to improve initial screen load time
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.select_game_mode),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(vertical = 16.dp)
            )

            ModeCard(
                icon = Icons.Default.SmartToy,
                title = stringResource(R.string.player_vs_ai),
                description = stringResource(R.string.ai_description),
                onClick = { showAIDifficultyDialog = true }
            )

            ModeCard(
                icon = Icons.Default.People,
                title = stringResource(R.string.local_pvp),
                description = stringResource(R.string.local_description),
                onClick = onPlayLocal
            )

            ModeCard(
                icon = Icons.Default.Wifi,
                title = stringResource(R.string.online_pvp),
                description = if (hasKeyPair) stringResource(R.string.online_description) else stringResource(R.string.key_required),
                onClick = {
                    Log.d("ModeSelection", "Online PvP clicked, hasKeyPair=$hasKeyPair")
                    if (hasKeyPair) {
                        Log.d("ModeSelection", "Navigating to online mode, checking connection status")
                        viewModel.connectIfNeeded()
                        onPlayOnline()
                    } else {
                        Log.d("ModeSelection", "No key pair, starting key generation")
                        viewModel.generateNewKeyPair()
                        showKeyGenerationDialog = true
                    }
                },
                enabled = true
            )

            Divider(modifier = Modifier.padding(vertical = 8.dp))

            ModeCard(
                icon = Icons.Default.Palette,
                title = stringResource(R.string.theme) + ": " + currentTheme.name.lowercase().replaceFirstChar { it.uppercase() },
                description = stringResource(R.string.tap_to_change_theme),
                onClick = { showThemeDialog = true },
                isSecondary = true
            )

            ModeCard(
                icon = Icons.Default.Person,
                title = stringResource(R.string.account_settings),
                description = stringResource(R.string.account_description),
                onClick = onAccountSettings,
                isSecondary = true
            )

            ModeCard(
                icon = Icons.Default.History,
                title = stringResource(R.string.game_history),
                description = stringResource(R.string.history_description),
                onClick = onViewHistory,
                isSecondary = true
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    LaunchedEffect(keyGenerationState) {
        if (keyGenerationState is GameViewModel.KeyGenerationState.Success) {
            showKeyGenerationDialog = false
            keyGenerationError = null
        } else if (keyGenerationState is GameViewModel.KeyGenerationState.Error) {
            keyGenerationError = (keyGenerationState as GameViewModel.KeyGenerationState.Error).message
        }
    }

    if (showKeyGenerationDialog) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text(stringResource(R.string.generating_identity_key)) },
            text = {
                when (val state = keyGenerationState) {
                    is GameViewModel.KeyGenerationState.Generating -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Text(stringResource(R.string.generating_key_pair))
                        }
                    }
                    is GameViewModel.KeyGenerationState.Error -> {
                        Text(stringResource(R.string.failed_to_generate_key, state.message))
                    }
                    else -> {
                        Text(stringResource(R.string.key_generation_message))
                    }
                }
            },
            confirmButton = {
                if (keyGenerationState is GameViewModel.KeyGenerationState.Success) {
                    TextButton(onClick = {
                        showKeyGenerationDialog = false
                        onPlayOnline()
                    }) {
                        Text(stringResource(R.string.continue_to_online))
                    }
                }
            },
            dismissButton = {
                if (keyGenerationState !is GameViewModel.KeyGenerationState.Generating) {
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
            onDifficultySelected = { difficulty ->
                android.util.Log.d("ModeSelection", "Selected difficulty=$difficulty, calling onPlayVsAI")
                viewModel.setAIDifficulty(difficulty)
                showAIDifficultyDialog = false
                onPlayVsAI(difficulty)
            }
        )
    }

    if (showThemeDialog) {
        ThemeSelectorDialog(
            currentTheme = currentTheme,
            onThemeSelected = { theme ->
                viewModel.setAppTheme(theme)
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
        ThemeOption(AppTheme.CLASSIC, R.string.theme_classic, R.string.theme_classic_desc, ClassicPrimary, ClassicSecondary),
        ThemeOption(AppTheme.NEON, R.string.theme_neon, R.string.theme_neon_desc, NeonPrimary, NeonSecondary),
        ThemeOption(AppTheme.TROPICAL, R.string.theme_tropical, R.string.theme_tropical_desc, TropicalPrimary, TropicalSecondary),
        ThemeOption(AppTheme.SPACE, R.string.theme_space, R.string.theme_space_desc, SpacePrimary, SpaceSecondary),
        ThemeOption(AppTheme.CANDY, R.string.theme_candy, R.string.theme_candy_desc, CandyPrimary, CandySecondary),
        ThemeOption(AppTheme.FOREST, R.string.theme_forest, R.string.theme_forest_desc, ForestPrimary, ForestSecondary),
        ThemeOption(AppTheme.SUNSET, R.string.theme_sunset, R.string.theme_sunset_desc, Color(0xFFFF6B6B), Color(0xFF4ECDC4)),
        ThemeOption(AppTheme.OCEAN, R.string.theme_ocean, R.string.theme_ocean_desc, Color(0xFF006064), Color(0xFF00BCD4)),
        ThemeOption(AppTheme.SAKURA, R.string.theme_sakura, R.string.theme_sakura_desc, Color(0xFFFF69B4), Color(0xFFFFB7C5)),
        ThemeOption(AppTheme.MONOCHROME, R.string.theme_monochrome, R.string.theme_monochrome_desc, Color(0xFF808080), Color(0xFFBDBDBD)),
        ThemeOption(AppTheme.CAT, R.string.theme_cat, R.string.theme_cat_desc, Color(0xFFFFAB91), Color(0xFF8D6E63)),
        ThemeOption(AppTheme.DOG, R.string.theme_dog, R.string.theme_dog_desc, Color(0xFF64B5F6), Color(0xFFFFB74D)),
        ThemeOption(AppTheme.PISCES, R.string.theme_pisces, R.string.theme_pisces_desc, PiscesPrimary, PiscesSecondary),
        ThemeOption(AppTheme.GLASS, R.string.theme_glass, R.string.theme_glass_desc, GlassPrimary, GlassSecondary),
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
        }
    )
}

data class ThemeOption(
    val appTheme: AppTheme,
    val nameResId: Int,
    val descriptionResId: Int,
    val primaryColor: Color,
    val secondaryColor: Color
)

@Composable
fun ThemeCard(
    theme: ThemeOption,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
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
                        .background(theme.primaryColor)
                )
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(theme.secondaryColor)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(theme.nameResId),
                style = MaterialTheme.typography.titleSmall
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
    onDifficultySelected: (AIDifficulty) -> Unit
) {
    val difficulties = listOf(
        Triple(AIDifficulty.EASY, R.string.easy, R.string.beginner_level),
        Triple(AIDifficulty.MEDIUM, R.string.medium, R.string.intermediate_level),
        Triple(AIDifficulty.HARD, R.string.hard, R.string.advanced_level)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.select_ai_difficulty)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                difficulties.forEach { (difficulty, nameResId, descResId) ->
                    Card(
                        onClick = { onDifficultySelected(difficulty) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val icon = when (difficulty) {
                                AIDifficulty.EASY -> Icons.Default.SentimentDissatisfied
                                AIDifficulty.MEDIUM -> Icons.Default.SentimentNeutral
                                AIDifficulty.HARD -> Icons.Default.SentimentVerySatisfied
                            }
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(nameResId),
                                    style = MaterialTheme.typography.titleMedium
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
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun ModeCard(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    isSecondary: Boolean = false
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        colors = CardDefaults.cardColors(
            containerColor = if (isSecondary) {
                MaterialTheme.colorScheme.surfaceVariant
            } else {
                MaterialTheme.colorScheme.primaryContainer
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = if (enabled) {
                    if (isSecondary) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    }
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                }
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (enabled) {
                        if (isSecondary) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        }
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    }
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) {
                        if (isSecondary) {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        }
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    }
                )
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = if (enabled) {
                    if (isSecondary) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    }
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                }
            )
        }
    }
}
