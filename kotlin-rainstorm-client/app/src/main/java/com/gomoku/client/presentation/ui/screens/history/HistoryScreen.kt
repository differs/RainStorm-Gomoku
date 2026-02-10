package com.gomoku.client.presentation.ui.screens.history

import android.util.Log
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.gomoku.client.R
import com.gomoku.client.domain.model.GameHistoryFilter
import com.gomoku.client.domain.model.GameHistoryItem
import com.gomoku.client.domain.model.GameHistoryModeFilter
import com.gomoku.client.presentation.ui.theme.Error
import com.gomoku.client.presentation.ui.theme.Success
import com.gomoku.client.presentation.ui.theme.Warning
import com.gomoku.client.presentation.viewmodel.HistoryViewModel

@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel = hiltViewModel(),
    onBack: () -> Unit,
    onGameDetail: (GameHistoryItem) -> Unit
) {
    val history by viewModel.gameHistory.collectAsState(initial = emptyList())
    var searchQuery by remember { mutableStateOf("") }
    var outcomeFilter by remember { mutableStateOf(GameHistoryFilter.ALL) }
    var modeFilter by remember { mutableStateOf(GameHistoryModeFilter.ALL) }
    var showClearDialog by remember { mutableStateOf(false) }

    Log.d("HistoryScreen", "history.size=${history.size}, history=$history")

    val filteredHistory = remember(history, searchQuery, outcomeFilter, modeFilter) {
        val result = history.filter { item ->
            val matchesSearch = searchQuery.isBlank() ||
                    item.gameMode.contains(searchQuery, ignoreCase = true) ||
                    item.variant.contains(searchQuery, ignoreCase = true) ||
                    item.outcome.contains(searchQuery, ignoreCase = true) ||
                    item.myColor.contains(searchQuery, ignoreCase = true)

            val matchesOutcome = when (outcomeFilter) {
                GameHistoryFilter.ALL -> true
                GameHistoryFilter.WINS -> item.isWin
                GameHistoryFilter.LOSSES -> item.isLose
                GameHistoryFilter.DRAWS -> item.isDraw
            }

            val matchesMode = when (modeFilter) {
                GameHistoryModeFilter.ALL -> true
                GameHistoryModeFilter.ONLINE -> item.gameMode == "ONLINE"
                GameHistoryModeFilter.LOCAL_PVP -> item.gameMode == "LOCAL_PVP"
                GameHistoryModeFilter.LOCAL_AI -> item.gameMode == "LOCAL_AI"
            }

            matchesSearch && matchesOutcome && matchesMode
        }
        Log.d("HistoryScreen", "filteredHistory.size=${result.size}")
        result
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.game_history)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    if (history.isNotEmpty()) {
                        IconButton(onClick = { showClearDialog = true }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.clear_history))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text(stringResource(R.string.search_history)) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.clear))
                                    }
                                }
                            },
                            singleLine = true
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = stringResource(R.string.result_filter),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = outcomeFilter == GameHistoryFilter.ALL,
                                onClick = { outcomeFilter = GameHistoryFilter.ALL },
                                label = { Text(stringResource(R.string.all)) }
                            )
                            FilterChip(
                                selected = outcomeFilter == GameHistoryFilter.WINS,
                                onClick = { outcomeFilter = GameHistoryFilter.WINS },
                                label = { Text(stringResource(R.string.wins)) }
                            )
                            FilterChip(
                                selected = outcomeFilter == GameHistoryFilter.LOSSES,
                                onClick = { outcomeFilter = GameHistoryFilter.LOSSES },
                                label = { Text(stringResource(R.string.losses)) }
                            )
                            FilterChip(
                                selected = outcomeFilter == GameHistoryFilter.DRAWS,
                                onClick = { outcomeFilter = GameHistoryFilter.DRAWS },
                                label = { Text(stringResource(R.string.draws)) }
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = modeFilter == GameHistoryModeFilter.ALL,
                                onClick = { modeFilter = GameHistoryModeFilter.ALL },
                                label = { Text(stringResource(R.string.all)) }
                            )
                            FilterChip(
                                selected = modeFilter == GameHistoryModeFilter.ONLINE,
                                onClick = { modeFilter = GameHistoryModeFilter.ONLINE },
                                label = { Text(stringResource(R.string.online)) }
                            )
                            FilterChip(
                                selected = modeFilter == GameHistoryModeFilter.LOCAL_PVP,
                                onClick = { modeFilter = GameHistoryModeFilter.LOCAL_PVP },
                                label = { Text(stringResource(R.string.local_pvp_history)) }
                            )
                            FilterChip(
                                selected = modeFilter == GameHistoryModeFilter.LOCAL_AI,
                                onClick = { modeFilter = GameHistoryModeFilter.LOCAL_AI },
                                label = { Text(stringResource(R.string.vs_ai)) }
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.history_count, filteredHistory.size, history.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (filteredHistory.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.no_history),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredHistory, key = { it.id }) { item ->
                    HistoryCard(
                        item = item,
                        onClick = { onGameDetail(item) },
                        onDelete = { viewModel.deleteHistoryItem(item.id) }
                    )
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.clear_history)) },
            text = { Text(stringResource(R.string.clear_history_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearHistory()
                        showClearDialog = false
                    }
                ) {
                    Text(stringResource(R.string.clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun HistoryCard(
    item: GameHistoryItem,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val outcomeColor = when {
        item.isWin -> Success
        item.isLose -> Error
        else -> Warning
    }

    val outcomeText = when {
        item.isWin -> stringResource(R.string.win)
        item.isLose -> stringResource(R.string.lose)
        else -> stringResource(R.string.draw)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.formattedTime,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = item.gameMode,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = outcomeColor,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = outcomeText,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }

                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = stringResource(R.string.history_delete),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${stringResource(R.string.variant)}: ${item.variant}",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${stringResource(R.string.moves)}: ${item.moveCount}",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "${stringResource(R.string.color)}: ${item.myColor}",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.End
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "${stringResource(R.string.opponent)}: ${item.opponentName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (item.opponentElo != null) {
                Text(
                    text = "ELO: ${item.myElo} vs ${item.opponentElo}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item.eloChange?.let { change ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${stringResource(R.string.elo_change)}: ${if (change >= 0) "+" else ""}$change",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (change >= 0) Success else Error
                )
            }
        }
    }
}

