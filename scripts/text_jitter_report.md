==========================================================================================
📐 Text Width Jitter Detection Report
   检测文本/数字更新导致的布局跳动问题
==========================================================================================

📊 Summary
--------------------------------------------------
  🔴 HIGH Severity:    18
  🟡 MEDIUM Severity:  254
  🟢 LOW Severity:     214
  📝 Total Issues:     486
  📁 Files Scanned:    49


==========================================================================================
🔴 HIGH Severity Issues (需要立即修复)
==========================================================================================

[HIGH] Timer text with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:101
   📝 计时器文本宽度会随数字变化（1:30 → 0:05）
   💻 @SerialName("remaining_time") val remainingTime: Float = 60f
   💡 使用等宽数字或固定宽度的容器，如 Text("0:00", modifier = Modifier.width(48.dp))

[HIGH] Dynamic number display without fixed width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/AccountSettingsScreen.kt:104
   📝 计时器/数字显示没有固定宽度，数字变化时会导致宽度跳动
   💻 title = { Text(stringResource(R.string.account_settings_title)) },
   💡 使用固定宽度如 Modifier.width(60.dp) 或设置最小宽度

[HIGH] Dynamic string without width constraint
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/PrivacyScreen.kt:125
   📝 动态内容文本没有宽度约束，长度变化时会导致布局跳动
   💻 Text(
   💡 使用 Modifier.widthIn(min = xxx.dp, max = xxx.dp) 或固定宽度

[HIGH] Dynamic number display without fixed width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/spectator/SpectatorScreen.kt:130
   📝 计时器/数字显示没有固定宽度，数字变化时会导致宽度跳动
   💻 Text(
   💡 使用固定宽度如 Modifier.width(60.dp) 或设置最小宽度

[HIGH] Dynamic string without width constraint
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/PrivacyScreen.kt:135
   📝 动态内容文本没有宽度约束，长度变化时会导致布局跳动
   💻 Text(
   💡 使用 Modifier.widthIn(min = xxx.dp, max = xxx.dp) 或固定宽度

[HIGH] Dynamic number display without fixed width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameScreen.kt:161
   📝 计时器/数字显示没有固定宽度，数字变化时会导致宽度跳动
   💻 Text(
   💡 使用固定宽度如 Modifier.width(60.dp) 或设置最小宽度

[HIGH] Dynamic number display without fixed width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/history/HistoryScreen.kt:193
   📝 计时器/数字显示没有固定宽度，数字变化时会导致宽度跳动
   💻 Text(
   💡 使用固定宽度如 Modifier.width(60.dp) 或设置最小宽度

[HIGH] Dynamic number display without fixed width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameScreen.kt:211
   📝 计时器/数字显示没有固定宽度，数字变化时会导致宽度跳动
   💻 Text(
   💡 使用固定宽度如 Modifier.width(60.dp) 或设置最小宽度

[HIGH] Dynamic number display without fixed width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:248
   📝 计时器/数字显示没有固定宽度，数字变化时会导致宽度跳动
   💻 drawText(
   💡 使用固定宽度如 Modifier.width(60.dp) 或设置最小宽度

[HIGH] Dynamic string without width constraint
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:329
   📝 动态内容文本没有宽度约束，长度变化时会导致布局跳动
   💻 Text(
   💡 使用 Modifier.widthIn(min = xxx.dp, max = xxx.dp) 或固定宽度

[HIGH] Dynamic number display without fixed width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:355
   📝 计时器/数字显示没有固定宽度，数字变化时会导致宽度跳动
   💻 Text(
   💡 使用固定宽度如 Modifier.width(60.dp) 或设置最小宽度

[HIGH] Dynamic number display without fixed width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:360
   📝 计时器/数字显示没有固定宽度，数字变化时会导致宽度跳动
   💻 Text(
   💡 使用固定宽度如 Modifier.width(60.dp) 或设置最小宽度

[HIGH] Timer text with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:392
   📝 计时器文本宽度会随数字变化（1:30 → 0:05）
   💻 timeRemaining: Long? = null,
   💡 使用等宽数字或固定宽度的容器，如 Text("0:00", modifier = Modifier.width(48.dp))

[HIGH] Dynamic number display without fixed width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:402
   📝 计时器/数字显示没有固定宽度，数字变化时会导致宽度跳动
   💻 Text(
   💡 使用固定宽度如 Modifier.width(60.dp) 或设置最小宽度

[HIGH] Dynamic number display without fixed width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:450
   📝 计时器/数字显示没有固定宽度，数字变化时会导致宽度跳动
   💻 androidx.compose.material3.Text(
   💡 使用固定宽度如 Modifier.width(60.dp) 或设置最小宽度

[HIGH] Dynamic string without width constraint
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/LocalGameScreen.kt:578
   📝 动态内容文本没有宽度约束，长度变化时会导致布局跳动
   💻 Text(
   💡 使用 Modifier.widthIn(min = xxx.dp, max = xxx.dp) 或固定宽度

[HIGH] Dynamic number display without fixed width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/LocalGameScreen.kt:588
   📝 计时器/数字显示没有固定宽度，数字变化时会导致宽度跳动
   💻 Text(
   💡 使用固定宽度如 Modifier.width(60.dp) 或设置最小宽度

[HIGH] Timer text with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:897
   📝 计时器文本宽度会随数字变化（1:30 → 0:05）
   💻 private fun startTurnTimer(remainingTime: Long, timeLimit: Int, isMyTurn: Boolean) {
   💡 使用等宽数字或固定宽度的容器，如 Text("0:00", modifier = Modifier.width(48.dp))

==========================================================================================
🟡 MEDIUM Severity Issues (建议修复)
==========================================================================================

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/domain/model/DomainModels.kt:7
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val elo: Int = 1000,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/domain/model/SpectatorGameRoom.kt:8
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val eloBlack: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/domain/model/SpectatorGameRoom.kt:9
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val eloWhite: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/domain/model/DomainModels.kt:13
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val rank: Int = 0,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/domain/model/DomainModels.kt:14
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val rankName: String = "Beginner",
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/GomokuApplication.kt:16
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 Log.d("GomokuApplication", "Initializing AdMob and preloading ads...")
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:16
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("your_elo") val yourElo: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/GomokuApplication.kt:18
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 // Initialize AdMob and preload ads
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/domain/model/GameHistory.kt:20
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val eloChange: Int?,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/GomokuApplication.kt:21
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 // Preload app open ad immediately
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/GomokuApplication.kt:22
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 Log.d("GomokuApplication", "Starting app open ad preload...")
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/GomokuApplication.kt:25
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 // Preload rewarded ad on main thread (must be called on main UI thread)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:25
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 * Rank color system — each rank tier has a distinct color palette.
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/SplashActivity.kt:27
   📝 倒计时显示没有固定尺寸
   💻 private const val MIN_SPLASH_DELAY_MS = 2000L  // Increased to 2 seconds to allow ads to load
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/GomokuApplication.kt:29
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 Log.d("GomokuApplication", "Starting rewarded ad preload...")
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/GomokuApplication.kt:31
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 Log.d("GomokuApplication", "Rewarded ad preload completed")
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/GomokuApplication.kt:33
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 Log.e("GomokuApplication", "Error preloading rewarded ad: ${e.message}", e)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameScreen.kt:35
   📝 倒计时显示没有固定尺寸
   💻 val timeRemaining by viewModel.turnTimeRemaining.collectAsState()
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/GomokuApplication.kt:37
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 // Preload banner ads in the background
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ai/GomokuAI.kt:37
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val score: Int
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/GomokuApplication.kt:38
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 preloadBannerAds()
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/domain/model/DomainModels.kt:40
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val eloChange: Int? = null,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/GomokuApplication.kt:41
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 private fun preloadBannerAds() {
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ai/GomokuAI.kt:41
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val score: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/crypto/CryptoService.kt:43
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 Log.d(TAG, "Step 3: Generating key pair")
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:45
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("opponent_elo") val opponentElo: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ads/AdManager.kt:50
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 private var preloadJob: Job? = null
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ads/AdManager.kt:51
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 private const val preloadIntervalMs = 30000L
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ads/AdManager.kt:57
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 startPeriodicPreload(context)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:57
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("player_black_elo") val playerBlackElo: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:59
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("player_black_rank_name") val playerBlackRankName: String,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ads/AdManager.kt:60
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 private fun startPeriodicPreload(context: Context) {
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/LocalGameScreen.kt:61
   📝 倒计时显示没有固定尺寸
   💻 android.util.Log.d("LocalGameScreen", "Game over! Waiting 3 seconds before showing result...")
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ads/AdManager.kt:61
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 preloadJob?.cancel()
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:61
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("player_white_elo") val playerWhiteElo: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ads/AdManager.kt:62
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 preloadJob = CoroutineScope(Dispatchers.Main).launch {
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/LocalGameScreen.kt:63
   📝 倒计时显示没有固定尺寸
   💻 android.util.Log.d("LocalGameScreen", "3 seconds elapsed, triggering onGameOver()")
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:63
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("player_white_rank_name") val playerWhiteRankName: String,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ads/AdManager.kt:64
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 preloadAllAds(context)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ads/AdManager.kt:65
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 delay(preloadIntervalMs)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameHistoryRepository.kt:66
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 eloChange: Int?,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ads/AdManager.kt:70
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 fun preloadAllAds(context: Context) {
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:73
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 fun getPrimaryColor(rankName: String): Color = when (rankName.lowercase()) {
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:73
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 fun getPrimaryColor(rankName: String): Color = when (rankName.lowercase()) {
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ads/AdManager.kt:75
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 fun stopPeriodicPreload() {
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ads/AdManager.kt:76
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 preloadJob?.cancel()
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ads/AdManager.kt:77
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 preloadJob = null
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:86
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 fun getGradient(rankName: String): Brush {
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:87
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val (start, end) = when (rankName.lowercase()) {
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameHistoryRepository.kt:96
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 eloChange = eloChange,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameHistoryRepository.kt:96
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 eloChange = eloChange,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:102
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 fun getRankIcon(rankName: String): String = when (rankName.lowercase()) {
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:102
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 fun getRankIcon(rankName: String): String = when (rankName.lowercase()) {
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:104
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 elo = response.yourElo
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:115
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 fun getRankTier(rankName: String): Int = when (rankName.lowercase()) {
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:115
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 fun getRankTier(rankName: String): Int = when (rankName.lowercase()) {
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:121
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 Log.d("GameBoard", "WinningLine received: size=${line.size}, points=$line")
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameScreen.kt:127
   📝 倒计时显示没有固定尺寸
   💻 // Turn indicator with countdown timer
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameOverScreen.kt:127
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val baseSign = if (g.eloChange!! - bonus >= 0) "+" else ""
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:128
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 text = stringResource(R.string.elo_format, p.elo),
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:128
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 text = stringResource(R.string.elo_format, p.elo),
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameOverScreen.kt:128
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 rows.add("Base" to "$baseSign${g.eloChange!! - bonus}")
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameScreen.kt:131
   📝 倒计时显示没有固定尺寸
   💻 timeRemaining = timeRemaining,
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameScreen.kt:131
   📝 倒计时显示没有固定尺寸
   💻 timeRemaining = timeRemaining,
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:133
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 text = p.rankName,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:134
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 fun calculateRankProgressFromElo(elo: Int, rankName: String): Float {
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:134
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 fun calculateRankProgressFromElo(elo: Int, rankName: String): Float {
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:135
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val tier = RankColors.getRankTier(rankName)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:135
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 Log.d(TAG, "[StatsResponse] Received: elo=${stats.elo}, wins=${stats.wins}, losses=${stats.losses}")
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:135
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 Log.d(TAG, "[StatsResponse] Received: elo=${stats.elo}, wins=${stats.wins}, losses=${stats.losses}")
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:136
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val currentElo = _player.value?.elo ?: 1000
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:139
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("elo_before") val eloBefore: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:139
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("elo_before") val eloBefore: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:140
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 Log.d("GameBoard", "drawWinningLine called with ${line.size} points")
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:140
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 return ((elo - currentMin).toFloat() / (nextMin - currentMin)).coerceIn(0f, 1f)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:142
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("elo_after") val eloAfter: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:142
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("elo_after") val eloAfter: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:142
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 elo = stats.elo,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:142
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 elo = stats.elo,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:143
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 fun getNextRankElo(rankName: String): Int {
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:144
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val tier = RankColors.getRankTier(rankName)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:148
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 rank = 0,  // Not in new response
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:149
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 * Animated circular rank badge with icon
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:149
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 rankName = stats.rankName,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:149
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 rankName = stats.rankName,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/history/HistoryDetailScreen.kt:150
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 historyItem.eloChange?.let { change ->
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:153
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 rankName: String,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/history/HistoryDetailScreen.kt:153
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 text = "${stringResource(R.string.elo_change)}: ${if (change >= 0) "+" else ""}$change",
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:154
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 Log.d(TAG, "[StatsResponse] SKIPPED - game just ended. Current ELO=$currentElo, Stats ELO=${stats.el
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:157
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val color = RankColors.getPrimaryColor(rankName)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:158
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val icon = RankColors.getRankIcon(rankName)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:159
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val tier = RankColors.getRankTier(rankName)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:159
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("black_elo") val blackElo: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:160
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("white_elo") val whiteElo: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:161
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 // Subtle pulsing glow for high ranks
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameHistoryRepository.kt:161
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val eloChange: Int?,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:162
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val infiniteTransition = rememberInfiniteTransition(label = "rankGlow")
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:162
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 rankName = stats.rankName,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:162
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 rankName = stats.rankName,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:177
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 // Outer glow ring for high ranks
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/domain/model/DomainModels.kt:177
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val rank: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameOverScreen.kt:178
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 AdAction.DOUBLE_POINTS -> "Watch an ad to double your ELO points for this game!"
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameHistoryRepository.kt:178
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 eloChange = eloChange,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameHistoryRepository.kt:178
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 eloChange = eloChange,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/AccountSettingsScreen.kt:184
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 Log.d(TAG, "Authentication failed or cancelled, not generating key")
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:186
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val elo: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:192
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("rank_name") val rankName: String,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:192
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("rank_name") val rankName: String,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:194
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 brush = RankColors.getGradient(rankName)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:197
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 elo = player.elo,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:197
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 elo = player.elo,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:203
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 rankName = player.rankName,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:203
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 rankName = player.rankName,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ai/GomokuAI.kt:206
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 var score = myEval.score - oppEval.score
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ai/GomokuAI.kt:206
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 var score = myEval.score - oppEval.score
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ai/GomokuAI.kt:206
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 var score = myEval.score - oppEval.score
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ai/GomokuAI.kt:209
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 score += DOUBLE_FOUR
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:213
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 elo: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ai/GomokuAI.kt:213
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 score += DOUBLE_THREE
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:214
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 rankName: String,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ai/GomokuAI.kt:216
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 return score
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:219
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val progress = calculateRankProgressFromElo(elo, rankName)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:219
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val progress = calculateRankProgressFromElo(elo, rankName)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:220
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val rankColor = RankColors.getPrimaryColor(rankName)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:220
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val rankColor = RankColors.getPrimaryColor(rankName)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:221
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val nextElo = getNextRankElo(rankName)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameScreen.kt:229
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 text = stringResource(R.string.elo_format, info.elo),
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameScreen.kt:229
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 text = stringResource(R.string.elo_format, info.elo),
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:230
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 text = "$elo",
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:232
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 color = rankColor,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameScreen.kt:234
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 text = info.rankName,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:252
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("new_elo_black") val newEloBlack: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:253
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("new_elo_white") val newEloWhite: Int
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ai/GomokuAI.kt:255
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 var score = counts["five"]!! * FIVE +
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:256
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 .background(brush = RankColors.getGradient(rankName))
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:256
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 text = stringResource(R.string.rank_progress),
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:261
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 progress = calculateRankProgress(p.elo, p.rank),
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:261
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 progress = calculateRankProgress(p.elo, p.rank),
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ai/GomokuAI.kt:263
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 if (counts["five"]!! > 0) score += FIVE
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ai/GomokuAI.kt:265
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 score += DOUBLE_FOUR
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:266
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 text = stringResource(R.string.rank_name, "${p.rank}: ${p.rankName}"),
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:266
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 text = stringResource(R.string.rank_name, "${p.rank}: ${p.rankName}"),
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:266
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 text = stringResource(R.string.rank_name, "${p.rank}: ${p.rankName}"),
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ai/GomokuAI.kt:268
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 score += DOUBLE_THREE
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:271
   📝 倒计时显示没有固定尺寸
   💻 // Start countdown timer for our turn (convert seconds to milliseconds)
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:271
   📝 倒计时显示没有固定尺寸
   💻 // Start countdown timer for our turn (convert seconds to milliseconds)
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:271
   📝 倒计时显示没有固定尺寸
   💻 // Start countdown timer for our turn (convert seconds to milliseconds)
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ai/GomokuAI.kt:272
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 score = score,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ai/GomokuAI.kt:272
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 score = score,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:274
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("elo_black") val eloBlack: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:274
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("elo_black") val eloBlack: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:275
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("elo_white") val eloWhite: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:275
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("elo_white") val eloWhite: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:281
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPolygon(color: Color, points: List<
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:282
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 if (points.isEmpty()) return
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:284
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 moveTo(points[0].x, points[0].y)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:284
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 moveTo(points[0].x, points[0].y)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:285
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 points.drop(1).forEach { lineTo(it.x, it.y) }
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:291
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("new_elo_black") val newEloBlack: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:292
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("new_elo_white") val newEloWhite: Int
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:314
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("elo_before") val eloBefore: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:314
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("elo_before") val eloBefore: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:315
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("elo_after") val eloAfter: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:315
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("elo_after") val eloAfter: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:323
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val rank: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:325
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val elo: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:336
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("opponent_elo") val opponentElo: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:338
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("elo_change") val eloChange: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:338
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("elo_change") val eloChange: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:343
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 private fun calculateRankProgress(elo: Int, rank: Int): Float {
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:343
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 private fun calculateRankProgress(elo: Int, rank: Int): Float {
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:344
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val ranks = listOf(0, 1000, 1200, 1400, 1600, 1800, 2000, 2200, 2400, 2600)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:345
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 if (rank >= ranks.size - 1) return 1f
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:345
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 if (rank >= ranks.size - 1) return 1f
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:346
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val currentRankMin = ranks[rank]
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:346
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val currentRankMin = ranks[rank]
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:347
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val nextRankMin = ranks[rank + 1]
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:347
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val nextRankMin = ranks[rank + 1]
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:348
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 return (elo - currentRankMin).toFloat() / (nextRankMin - currentRankMin)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:358
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("opponent_elo") val opponentElo: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:359
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 @SerialName("opponent_rank_name") val opponentRankName: String,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:361
   📝 倒计时显示没有固定尺寸
   💻 @SerialName("remaining_seconds") val remainingSeconds: Int?
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/history/HistoryScreen.kt:366
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 item.eloChange?.let { change ->
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:368
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 elo: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/history/HistoryScreen.kt:369
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 text = "${stringResource(R.string.elo_change)}: ${if (change >= 0) "+" else ""}$change",
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:374
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 rankName: String = "Beginner",
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:374
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 eloBlack = start.eloBlack,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:374
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 eloBlack = start.eloBlack,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:375
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 eloWhite = start.eloWhite,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:375
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 eloWhite = start.eloWhite,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:392
   📝 倒计时显示没有固定尺寸
   💻 timeRemaining: Long? = null,
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ai/GomokuAI.kt:396
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 private fun addRandomNoise(score: Int, noiseFactor: Double): Int {
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ai/GomokuAI.kt:397
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val noise = (score * noiseFactor * (Math.random() - 0.5)).toInt()
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/ai/GomokuAI.kt:398
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 return score + noise
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:401
   📝 倒计时显示没有固定尺寸
   💻 // Convert milliseconds to seconds for display
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:401
   📝 倒计时显示没有固定尺寸
   💻 // Convert milliseconds to seconds for display
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:402
   📝 倒计时显示没有固定尺寸
   💻 val timeRemainingSeconds = timeRemaining?.let { it / 1000f }
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:402
   📝 倒计时显示没有固定尺寸
   💻 val timeRemainingSeconds = timeRemaining?.let { it / 1000f }
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:407
   📝 倒计时显示没有固定尺寸
   💻 timeRemainingSeconds == null -> textColor
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:408
   📝 倒计时显示没有固定尺寸
   💻 timeRemainingSeconds > 30f -> Success
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:409
   📝 倒计时显示没有固定尺寸
   💻 timeRemainingSeconds > 10f -> Warning
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:417
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 label = { Text(rankName) },
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/AccountSettingsScreen.kt:428
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 is GameViewModel.KeyGenerationState.Generating -> {
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:430
   📝 倒计时显示没有固定尺寸
   💻 // Show countdown timer if available
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/AccountSettingsScreen.kt:430
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 text = stringResource(R.string.generating_key_pair_ed25519),
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:431
   📝 倒计时显示没有固定尺寸
   💻 if (timeRemaining != null) {
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:432
   📝 倒计时显示没有固定尺寸
   💻 val totalSeconds = timeRemaining / 1000
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:433
   📝 倒计时显示没有固定尺寸
   💻 val minutes = (totalSeconds / 60).toInt()
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:434
   📝 倒计时显示没有固定尺寸
   💻 val seconds = (totalSeconds % 60).toInt()
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:435
   📝 倒计时显示没有固定尺寸
   💻 val timeText = if (minutes > 0) {
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:436
   📝 倒计时显示没有固定尺寸
   💻 String.format("%d:%02d", minutes, seconds)
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:436
   📝 倒计时显示没有固定尺寸
   💻 String.format("%d:%02d", minutes, seconds)
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:438
   📝 倒计时显示没有固定尺寸
   💻 String.format("0:%02d", seconds)
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:442
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 StatItem(label = stringResource(R.string.elo_rating), value = elo.toString())
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:442
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 StatItem(label = stringResource(R.string.elo_rating), value = elo.toString())
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:442
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 StatItem(label = stringResource(R.string.elo_rating), value = elo.toString())
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:443
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 title = { Text(stringResource(R.string.generating_identity_key)) },
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:446
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 is GameViewModel.KeyGenerationState.Generating -> {
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:452
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 Text(stringResource(R.string.generating_key_pair))
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:461
   📝 倒计时显示没有固定尺寸
   💻 if (timeRemaining != null && timeLimit != null && timeLimit > 0) {
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:464
   📝 倒计时显示没有固定尺寸
   💻 progress = { (timeRemaining / timeLimit.toFloat()).coerceIn(0f, 1f) },
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:474
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 if (keyGenerationState !is GameViewModel.KeyGenerationState.Generating) {
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/LocalGameScreen.kt:484
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 opponentElo?.let { elo ->
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/LocalGameScreen.kt:487
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 text = stringResource(R.string.elo_format, elo),
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/LocalGameScreen.kt:487
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 text = stringResource(R.string.elo_format, elo),
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:537
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val points = mutableListOf<Point>()
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:540
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 points.add(Point(cx, cy))
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:544
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 points
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:554
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 finalEloChanges = Pair(over.eloBefore, over.eloAfter),
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:554
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 finalEloChanges = Pair(over.eloBefore, over.eloAfter),
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:555
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 eloChange = totalChange,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:559
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 _player.value = _player.value?.copy(elo = over.eloAfter)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:559
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 _player.value = _player.value?.copy(elo = over.eloAfter)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:567
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 Log.d(TAG, "AdBonusApplied: base=${bonus.baseChange}, bonus=${bonus.bonus}, ${bonus.eloBefore} → ${b
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:567
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 Log.d(TAG, "AdBonusApplied: base=${bonus.baseChange}, bonus=${bonus.bonus}, ${bonus.eloBefore} → ${b
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:570
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 _player.value = _player.value?.copy(elo = bonus.eloAfter)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:570
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 _player.value = _player.value?.copy(elo = bonus.eloAfter)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:575
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 finalEloChanges = Pair(bonus.eloBefore, bonus.eloAfter),
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:575
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 finalEloChanges = Pair(bonus.eloBefore, bonus.eloAfter),
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:576
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 eloChange = bonus.baseChange + bonus.bonus,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/viewmodel/GameViewModel.kt:606
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 elo = game.opponentElo,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/viewmodel/GameViewModel.kt:607
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 rankName = game.opponentRankName,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/viewmodel/GameViewModel.kt:656
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 _keyGenerationState.value = KeyGenerationState.Generating
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:663
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 text = stringResource(R.string.elo_format_label, game.opponentElo),
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:674
   📝 倒计时显示没有固定尺寸
   💻 game.remainingSeconds?.let { seconds ->
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:676
   📝 倒计时显示没有固定尺寸
   💻 text = stringResource(R.string.time_seconds, seconds),
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:676
   📝 倒计时显示没有固定尺寸
   💻 text = stringResource(R.string.time_seconds, seconds),
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:678
   📝 倒计时显示没有固定尺寸
   💻 color = if (seconds < 60) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVa
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/viewmodel/GameViewModel.kt:774
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 data object Generating : KeyGenerationState()
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/viewmodel/GameViewModel.kt:782
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 eloChange: Int?
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/viewmodel/GameViewModel.kt:785
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 historyRepository.addGameResult(gameRoom, outcome, eloChange, _currentGameMode.value)
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/viewmodel/GameViewModel.kt:810
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val elo: Int,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Elo/score display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/viewmodel/GameViewModel.kt:811
   📝 ELO分数/积分显示宽度不固定，数值变化时可能跳动
   💻 val rankName: String,
   💡 使用固定宽度或等宽数字字体: Text(elo, modifier = Modifier.width(60.dp))

[MEDIUM] Countdown display without fixed dimensions
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:914
   📝 倒计时显示没有固定尺寸
   💻 delay(100L) // Update every 100ms for smooth countdown
   💡 使用固定尺寸或等宽字体: Text("00:00", fontFamily = Monospace)

==========================================================================================
🟢 LOW Severity Issues (可选改进)
==========================================================================================

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/domain/model/DomainModels.kt:13
   📝 段位/称号显示宽度不固定
   💻 val rank: Int = 0,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/domain/model/DomainModels.kt:14
   📝 段位/称号显示宽度不固定
   💻 val rankName: String = "Beginner",
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:25
   📝 段位/称号显示宽度不固定
   💻 * Rank color system — each rank tier has a distinct color palette.
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/AboutScreen.kt:25
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.about)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/PrivacyScreen.kt:27
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.privacy_policy)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/AboutScreen.kt:36
   📝 段位/称号显示宽度不固定
   💻 titleContentColor = MaterialTheme.colorScheme.onPrimary,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/spectator/SpectatorScreen.kt:37
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.spectator_mode)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/PrivacyScreen.kt:38
   📝 段位/称号显示宽度不固定
   💻 titleContentColor = MaterialTheme.colorScheme.onPrimary,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/theme/Typography.kt:46
   📝 段位/称号显示宽度不固定
   💻 titleLarge = TextStyle(
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/history/HistoryDetailScreen.kt:47
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.game_review)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:48
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.profile_button)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/spectator/SpectatorScreen.kt:51
   📝 段位/称号显示宽度不固定
   💻 titleContentColor = MaterialTheme.colorScheme.onPrimary,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/theme/Typography.kt:52
   📝 段位/称号显示宽度不固定
   💻 titleMedium = TextStyle(
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/PrivacyScreen.kt:55
   📝 段位/称号显示宽度不固定
   💻 text = stringResource(R.string.privacy_title),
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/history/HistoryDetailScreen.kt:55
   📝 段位/称号显示宽度不固定
   💻 titleContentColor = MaterialTheme.colorScheme.onPrimary,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:55
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.game_title)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:55
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.game_title)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/NicknameSettingsScreen.kt:56
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.connecting)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:56
   📝 段位/称号显示宽度不固定
   💻 titleContentColor = MaterialTheme.colorScheme.onPrimary,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/theme/Typography.kt:58
   📝 段位/称号显示宽度不固定
   💻 titleSmall = TextStyle(
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:59
   📝 段位/称号显示宽度不固定
   💻 @SerialName("player_black_rank_name") val playerBlackRankName: String,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/BiometricActivity.kt:61
   📝 段位/称号显示宽度不固定
   💻 .setSubtitle("Authenticate to generate or access cryptographic keys")
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:63
   📝 段位/称号显示宽度不固定
   💻 @SerialName("player_white_rank_name") val playerWhiteRankName: String,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/theme/DesignTokens.kt:66
   📝 段位/称号显示宽度不固定
   💻 val level1: Dp = 1.dp       // Level 1 - raised cards, small components
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/theme/DesignTokens.kt:67
   📝 段位/称号显示宽度不固定
   💻 val level2: Dp = 2.dp       // Level 2 - medium cards
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/theme/DesignTokens.kt:68
   📝 段位/称号显示宽度不固定
   💻 val level3: Dp = 4.dp       // Level 3 - dropdowns, menus
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/theme/DesignTokens.kt:69
   📝 段位/称号显示宽度不固定
   💻 val level4: Dp = 8.dp       // Level 4 - bottom sheets, dialogs
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/theme/DesignTokens.kt:70
   📝 段位/称号显示宽度不固定
   💻 val level5: Dp = 12.dp      // Level 5 - bottom navigation, top bars
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/theme/DesignTokens.kt:71
   📝 段位/称号显示宽度不固定
   💻 val level6: Dp = 16.dp      // Level 6 - modals, key popups
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameScreen.kt:71
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.game)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:73
   📝 段位/称号显示宽度不固定
   💻 fun getPrimaryColor(rankName: String): Color = when (rankName.lowercase()) {
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:73
   📝 段位/称号显示宽度不固定
   💻 fun getPrimaryColor(rankName: String): Color = when (rankName.lowercase()) {
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/PrivacyScreen.kt:73
   📝 段位/称号显示宽度不固定
   💻 title = stringResource(R.string.privacy_intro_title),
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/PrivacyScreen.kt:73
   📝 段位/称号显示宽度不固定
   💻 title = stringResource(R.string.privacy_intro_title),
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/NicknameSettingsScreen.kt:75
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.nickname_ad_title)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/NicknameSettingsScreen.kt:75
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.nickname_ad_title)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:76
   📝 段位/称号显示宽度不固定
   💻 titleContentColor = MaterialTheme.colorScheme.onSurface
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/history/HistoryScreen.kt:77
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.game_history)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/PrivacyScreen.kt:80
   📝 段位/称号显示宽度不固定
   💻 title = stringResource(R.string.privacy_data_title),
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/PrivacyScreen.kt:80
   📝 段位/称号显示宽度不固定
   💻 title = stringResource(R.string.privacy_data_title),
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:86
   📝 段位/称号显示宽度不固定
   💻 fun getGradient(rankName: String): Brush {
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/AboutScreen.kt:86
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleLarge.copy(
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameScreen.kt:86
   📝 段位/称号显示宽度不固定
   💻 titleContentColor = MaterialTheme.colorScheme.onPrimary,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:87
   📝 段位/称号显示宽度不固定
   💻 val (start, end) = when (rankName.lowercase()) {
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/history/HistoryDetailScreen.kt:87
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleMedium
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/PrivacyScreen.kt:91
   📝 段位/称号显示宽度不固定
   💻 title = stringResource(R.string.privacy_crypto_title),
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/PrivacyScreen.kt:91
   📝 段位/称号显示宽度不固定
   💻 title = stringResource(R.string.privacy_crypto_title),
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:91
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.find_match)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/history/HistoryScreen.kt:92
   📝 段位/称号显示宽度不固定
   💻 titleContentColor = MaterialTheme.colorScheme.onPrimary,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/PrivacyScreen.kt:98
   📝 段位/称号显示宽度不固定
   💻 title = stringResource(R.string.privacy_third_party_title),
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/PrivacyScreen.kt:98
   📝 段位/称号显示宽度不固定
   💻 title = stringResource(R.string.privacy_third_party_title),
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:102
   📝 段位/称号显示宽度不固定
   💻 fun getRankIcon(rankName: String): String = when (rankName.lowercase()) {
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:102
   📝 段位/称号显示宽度不固定
   💻 fun getRankIcon(rankName: String): String = when (rankName.lowercase()) {
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameOverScreen.kt:103
   📝 段位/称号显示宽度不固定
   💻 val title = when (outcome) {
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/AccountSettingsScreen.kt:104
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.account_settings_title)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/AccountSettingsScreen.kt:104
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.account_settings_title)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:104
   📝 段位/称号显示宽度不固定
   💻 titleContentColor = MaterialTheme.colorScheme.onPrimary,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/PrivacyScreen.kt:105
   📝 段位/称号显示宽度不固定
   💻 title = stringResource(R.string.privacy_contact_title),
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/PrivacyScreen.kt:105
   📝 段位/称号显示宽度不固定
   💻 title = stringResource(R.string.privacy_contact_title),
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/AboutScreen.kt:105
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleMedium
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/LocalGameScreen.kt:105
   📝 段位/称号显示宽度不固定
   💻 title = { Text(gameTitle) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:107
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleLarge
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/AccountSettingsScreen.kt:112
   📝 段位/称号显示宽度不固定
   💻 titleContentColor = MaterialTheme.colorScheme.onPrimary,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:115
   📝 段位/称号显示宽度不固定
   💻 fun getRankTier(rankName: String): Int = when (rankName.lowercase()) {
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:115
   📝 段位/称号显示宽度不固定
   💻 fun getRankTier(rankName: String): Int = when (rankName.lowercase()) {
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/PrivacyScreen.kt:119
   📝 段位/称号显示宽度不固定
   💻 title: String,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:121
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleLarge,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/NicknameSettingsScreen.kt:123
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.nickname_settings)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/LocalGameScreen.kt:123
   📝 段位/称号显示宽度不固定
   💻 titleContentColor = MaterialTheme.colorScheme.onPrimary,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/PrivacyScreen.kt:126
   📝 段位/称号显示宽度不固定
   💻 text = title,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/PrivacyScreen.kt:127
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleMedium,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/AccountSettingsScreen.kt:129
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleLarge
   💡 考虑使用固定宽度或居中布局

[LOW] Percentage display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:130
   📝 百分比显示宽度不固定
   💻 * Rank thresholds for progress bar calculation
   💡 使用固定宽度如 width(60.dp)

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/NicknameSettingsScreen.kt:131
   📝 段位/称号显示宽度不固定
   💻 titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:133
   📝 段位/称号显示宽度不固定
   💻 text = p.rankName,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:134
   📝 段位/称号显示宽度不固定
   💻 fun calculateRankProgressFromElo(elo: Int, rankName: String): Float {
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:134
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleMedium,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:135
   📝 段位/称号显示宽度不固定
   💻 val tier = RankColors.getRankTier(rankName)
   💡 考虑使用固定宽度或居中布局

[LOW] Percentage display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:138
   📝 百分比显示宽度不固定
   💻 // Only update if game is not in progress (avoid overwriting game result ELO)
   💡 使用固定宽度如 width(60.dp)

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:142
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleMedium,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:143
   📝 段位/称号显示宽度不固定
   💻 fun getNextRankElo(rankName: String): Int {
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameOverScreen.kt:143
   📝 段位/称号显示宽度不固定
   💻 OnlineGameResult(title.first, title.second, infoMap, canShowAd, game?.adBonusMultiplier ?: 1.0)
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameOverScreen.kt:143
   📝 段位/称号显示宽度不固定
   💻 OnlineGameResult(title.first, title.second, infoMap, canShowAd, game?.adBonusMultiplier ?: 1.0)
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:144
   📝 段位/称号显示宽度不固定
   💻 val tier = RankColors.getRankTier(rankName)
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:147
   📝 段位/称号显示宽度不固定
   💻 title = stringResource(R.string.wins),
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameOverScreen.kt:147
   📝 段位/称号显示宽度不固定
   💻 val title = when (localResult) {
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:148
   📝 段位/称号显示宽度不固定
   💻 rank = 0,  // Not in new response
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:149
   📝 段位/称号显示宽度不固定
   💻 * Animated circular rank badge with icon
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:149
   📝 段位/称号显示宽度不固定
   💻 * Animated circular rank badge with icon
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:149
   📝 段位/称号显示宽度不固定
   💻 rankName = stats.rankName,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:149
   📝 段位/称号显示宽度不固定
   💻 rankName = stats.rankName,
   💡 考虑使用固定宽度或居中布局

[LOW] Percentage display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/AnimatedComponents.kt:152
   📝 百分比显示宽度不固定
   💻 val radius = ((i % 4) + 1).toFloat()
   💡 使用固定宽度如 width(60.dp)

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:153
   📝 段位/称号显示宽度不固定
   💻 rankName: String,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:153
   📝 段位/称号显示宽度不固定
   💻 title = stringResource(R.string.losses),
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:157
   📝 段位/称号显示宽度不固定
   💻 val color = RankColors.getPrimaryColor(rankName)
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:158
   📝 段位/称号显示宽度不固定
   💻 val icon = RankColors.getRankIcon(rankName)
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameOverScreen.kt:158
   📝 段位/称号显示宽度不固定
   💻 LocalGameResult(title.first, title.second, infoMap)
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameOverScreen.kt:158
   📝 段位/称号显示宽度不固定
   💻 LocalGameResult(title.first, title.second, infoMap)
   💡 考虑使用固定宽度或居中布局

[LOW] Percentage display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/AnimatedComponents.kt:159
   📝 百分比显示宽度不固定
   💻 val alpha = twinkleEffect * twinkle * (0.5f + (i % 5) * 0.1f)
   💡 使用固定宽度如 width(60.dp)

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:159
   📝 段位/称号显示宽度不固定
   💻 val tier = RankColors.getRankTier(rankName)
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:161
   📝 段位/称号显示宽度不固定
   💻 // Subtle pulsing glow for high ranks
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:162
   📝 段位/称号显示宽度不固定
   💻 val infiniteTransition = rememberInfiniteTransition(label = "rankGlow")
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:162
   📝 段位/称号显示宽度不固定
   💻 rankName = stats.rankName,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt:162
   📝 段位/称号显示宽度不固定
   💻 rankName = stats.rankName,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:167
   📝 段位/称号显示宽度不固定
   💻 title = stringResource(R.string.draws),
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:173
   📝 段位/称号显示宽度不固定
   💻 title = stringResource(R.string.total),
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameScreen.kt:173
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.end_game)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameOverScreen.kt:174
   📝 段位/称号显示宽度不固定
   💻 title = { Text("Watch Ad") },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:177
   📝 段位/称号显示宽度不固定
   💻 // Outer glow ring for high ranks
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/domain/model/DomainModels.kt:177
   📝 段位/称号显示宽度不固定
   💻 val rank: Int,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:188
   📝 段位/称号显示宽度不固定
   💻 // Main badge circle
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:191
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleMedium,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:192
   📝 段位/称号显示宽度不固定
   💻 @SerialName("rank_name") val rankName: String,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:192
   📝 段位/称号显示宽度不固定
   💻 @SerialName("rank_name") val rankName: String,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:194
   📝 段位/称号显示宽度不固定
   💻 brush = RankColors.getGradient(rankName)
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:197
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleMedium
   💡 考虑使用固定宽度或居中布局

[LOW] Percentage display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:200
   📝 百分比显示宽度不固定
   💻 text = "${(p.winRate * 100).toInt()}%",
   💡 使用固定宽度如 width(60.dp)

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:203
   📝 段位/称号显示宽度不固定
   💻 rankName = player.rankName,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:203
   📝 段位/称号显示宽度不固定
   💻 rankName = player.rankName,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/LocalGameScreen.kt:204
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleLarge,
   💡 考虑使用固定宽度或居中布局

[LOW] Percentage display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:209
   📝 百分比显示宽度不固定
   💻 * Rank progress bar with gradient fill
   💡 使用固定宽度如 width(60.dp)

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:214
   📝 段位/称号显示宽度不固定
   💻 rankName: String,
   💡 考虑使用固定宽度或居中布局

[LOW] Percentage display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:219
   📝 百分比显示宽度不固定
   💻 val progress = calculateRankProgressFromElo(elo, rankName)
   💡 使用固定宽度如 width(60.dp)

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:219
   📝 段位/称号显示宽度不固定
   💻 val progress = calculateRankProgressFromElo(elo, rankName)
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:220
   📝 段位/称号显示宽度不固定
   💻 val rankColor = RankColors.getPrimaryColor(rankName)
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:220
   📝 段位/称号显示宽度不固定
   💻 val rankColor = RankColors.getPrimaryColor(rankName)
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameOverScreen.kt:220
   📝 段位/称号显示宽度不固定
   💻 title = { Text("Game Over") },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:221
   📝 段位/称号显示宽度不固定
   💻 val nextElo = getNextRankElo(rankName)
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameOverScreen.kt:223
   📝 段位/称号显示宽度不固定
   💻 titleContentColor = MaterialTheme.colorScheme.onPrimary
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:228
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleLarge
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameScreen.kt:230
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleMedium,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:232
   📝 段位/称号显示宽度不固定
   💻 color = rankColor,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameScreen.kt:234
   📝 段位/称号显示宽度不固定
   💻 text = info.rankName,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/history/HistoryScreen.kt:235
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.clear_history)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:238
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleLarge
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameOverScreen.kt:245
   📝 段位/称号显示宽度不固定
   💻 text = gameResult.title,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:251
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleMedium,
   💡 考虑使用固定宽度或居中布局

[LOW] Percentage display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:254
   📝 百分比显示宽度不固定
   💻 .fillMaxWidth(fraction = progress)
   💡 使用固定宽度如 width(60.dp)

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/RankComponents.kt:256
   📝 段位/称号显示宽度不固定
   💻 .background(brush = RankColors.getGradient(rankName))
   💡 考虑使用固定宽度或居中布局

[LOW] Percentage display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:256
   📝 百分比显示宽度不固定
   💻 text = stringResource(R.string.rank_progress),
   💡 使用固定宽度如 width(60.dp)

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:256
   📝 段位/称号显示宽度不固定
   💻 text = stringResource(R.string.rank_progress),
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:257
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleMedium
   💡 考虑使用固定宽度或居中布局

[LOW] Percentage display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:261
   📝 百分比显示宽度不固定
   💻 progress = calculateRankProgress(p.elo, p.rank),
   💡 使用固定宽度如 width(60.dp)

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:261
   📝 段位/称号显示宽度不固定
   💻 progress = calculateRankProgress(p.elo, p.rank),
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:266
   📝 段位/称号显示宽度不固定
   💻 text = stringResource(R.string.rank_name, "${p.rank}: ${p.rankName}"),
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:266
   📝 段位/称号显示宽度不固定
   💻 text = stringResource(R.string.rank_name, "${p.rank}: ${p.rankName}"),
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:266
   📝 段位/称号显示宽度不固定
   💻 text = stringResource(R.string.rank_name, "${p.rank}: ${p.rankName}"),
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/LocalGameScreen.kt:269
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.end_game)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:272
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleMedium,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:287
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleMedium
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:293
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleLarge
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/history/HistoryScreen.kt:294
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleMedium,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:303
   📝 段位/称号显示宽度不固定
   💻 title: String,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/LocalGameScreen.kt:303
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.game_paused)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:308
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleSmall,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:323
   📝 段位/称号显示宽度不固定
   💻 val rank: Int,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:330
   📝 段位/称号显示宽度不固定
   💻 text = title,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/LocalGameScreen.kt:330
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.select_color)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:343
   📝 段位/称号显示宽度不固定
   💻 private fun calculateRankProgress(elo: Int, rank: Int): Float {
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:344
   📝 段位/称号显示宽度不固定
   💻 val ranks = listOf(0, 1000, 1200, 1400, 1600, 1800, 2000, 2200, 2400, 2600)
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:345
   📝 段位/称号显示宽度不固定
   💻 if (rank >= ranks.size - 1) return 1f
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:345
   📝 段位/称号显示宽度不固定
   💻 if (rank >= ranks.size - 1) return 1f
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:346
   📝 段位/称号显示宽度不固定
   💻 val currentRankMin = ranks[rank]
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:346
   📝 段位/称号显示宽度不固定
   💻 val currentRankMin = ranks[rank]
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:347
   📝 段位/称号显示宽度不固定
   💻 val nextRankMin = ranks[rank + 1]
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/profile/ProfileScreen.kt:347
   📝 段位/称号显示宽度不固定
   💻 val nextRankMin = ranks[rank + 1]
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/LocalGameScreen.kt:353
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleMedium
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/AccountSettingsScreen.kt:357
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleMedium,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:357
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleSmall,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt:359
   📝 段位/称号显示宽度不固定
   💻 @SerialName("opponent_rank_name") val opponentRankName: String,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameOverScreen.kt:366
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleMedium
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:374
   📝 段位/称号显示宽度不固定
   💻 rankName: String = "Beginner",
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/LocalGameScreen.kt:384
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleMedium
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:398
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleMedium
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:404
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleMedium
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:406
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleSmall,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/LocalGameScreen.kt:408
   📝 段位/称号显示宽度不固定
   💻 title = {
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/LocalGameScreen.kt:412
   📝 段位/称号显示宽度不固定
   💻 RewardedAdAction.ONLINE_GAME_BONUS -> stringResource(R.string.ad_bonus_title)
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameOverScreen.kt:412
   📝 段位/称号显示宽度不固定
   💻 val title: String,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:417
   📝 段位/称号显示宽度不固定
   💻 label = { Text(rankName) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameOverScreen.kt:418
   📝 段位/称号显示宽度不固定
   💻 title: String,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameOverScreen.kt:423
   📝 段位/称号显示宽度不固定
   💻 ) : GameResult(title, color, info)
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameOverScreen.kt:426
   📝 段位/称号显示宽度不固定
   💻 title: String,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameOverScreen.kt:429
   📝 段位/称号显示宽度不固定
   💻 ) : GameResult(title, color, info)
   💡 考虑使用固定宽度或居中布局

[LOW] Percentage display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:434
   📝 百分比显示宽度不固定
   💻 val seconds = (totalSeconds % 60).toInt()
   💡 使用固定宽度如 width(60.dp)

[LOW] Percentage display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:436
   📝 百分比显示宽度不固定
   💻 String.format("%d:%02d", minutes, seconds)
   💡 使用固定宽度如 width(60.dp)

[LOW] Percentage display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:436
   📝 百分比显示宽度不固定
   💻 String.format("%d:%02d", minutes, seconds)
   💡 使用固定宽度如 width(60.dp)

[LOW] Percentage display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:438
   📝 百分比显示宽度不固定
   💻 String.format("0:%02d", seconds)
   💡 使用固定宽度如 width(60.dp)

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/AccountSettingsScreen.kt:438
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleSmall
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:443
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.generating_identity_key)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/AccountSettingsScreen.kt:449
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleSmall,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:453
   📝 段位/称号显示宽度不固定
   💻 style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:459
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleLarge,
   💡 考虑使用固定宽度或居中布局

[LOW] Percentage display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt:464
   📝 百分比显示宽度不固定
   💻 progress = { (timeRemaining / timeLimit.toFloat()).coerceIn(0f, 1f) },
   💡 使用固定宽度如 width(60.dp)

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:471
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleLarge,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/LocalGameScreen.kt:488
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleMedium,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:511
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleMedium
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:529
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.select_theme)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/AccountSettingsScreen.kt:550
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleSmall,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:562
   📝 段位/称号显示宽度不固定
   💻 title = {
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/LocalGameScreen.kt:580
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleMedium
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/AccountSettingsScreen.kt:604
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleSmall,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/viewmodel/GameViewModel.kt:607
   📝 段位/称号显示宽度不固定
   💻 rankName = game.opponentRankName,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:639
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleSmall,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/matchmaking/MatchmakingScreen.kt:642
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleSmall
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:657
   📝 段位/称号显示宽度不固定
   💻 Triple(AIDifficulty.EASY, R.string.easy, R.string.beginner_level),
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:658
   📝 段位/称号显示宽度不固定
   💻 Triple(AIDifficulty.MEDIUM, R.string.medium, R.string.intermediate_level),
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/AccountSettingsScreen.kt:659
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.delete_identity_key)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:659
   📝 段位/称号显示宽度不固定
   💻 Triple(AIDifficulty.HARD, R.string.hard, R.string.advanced_level)
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:665
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.select_ai_difficulty)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/mode/ModeSelectionScreen.kt:706
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleMedium,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/AccountSettingsScreen.kt:712
   📝 段位/称号显示宽度不固定
   💻 style = MaterialTheme.typography.titleSmall,
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/home/AccountSettingsScreen.kt:742
   📝 段位/称号显示宽度不固定
   💻 title = { Text(stringResource(R.string.import_private_key)) },
   💡 考虑使用固定宽度或居中布局

[LOW] Rank/title display with variable width
   📍 /home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/viewmodel/GameViewModel.kt:811
   📝 段位/称号显示宽度不固定
   💻 val rankName: String,
   💡 考虑使用固定宽度或居中布局

==========================================================================================
💡 Solutions / 解决方案
==========================================================================================

1. 计时器/数字固定宽度
   ─────────────────────────────────────────────────────────
   ❌ 问题: Text("timeRemaining")
   ✅ 解决: 
      Text(
          text = formatTime(timeRemaining),
          modifier = Modifier.width(48.dp)  // 固定宽度
      )
      
      // 或使用等宽数字
      Text(
          text = String.format("%02d:%02d", min, sec),
          fontFamily = FontFamily.Monospace
      )

2. 动态内容最小宽度
   ─────────────────────────────────────────────────────────
   ❌ 问题: Text(text = player.nickname)
   ✅ 解决:
      Text(
          text = player.nickname,
          modifier = Modifier.widthIn(min = 48.dp, max = 120.dp)
      )

3. Row 中图标+文本
   ─────────────────────────────────────────────────────────
   ❌ 问题: Row { Icon(); Text(dynamicText) }
   ✅ 解决:
      Row {
          Icon()
          Text(
              text = dynamicText,
              modifier = Modifier.widthIn(min = 60.dp)
          )
      }

4. ELO/分数显示
   ─────────────────────────────────────────────────────────
   ❌ 问题: Text("ELO: \(elo)")
   ✅ 解决:
      Text(
          text = elo.toString(),
          modifier = Modifier.width(60.dp)  // 固定宽度
      )

5. 推荐做法
   ─────────────────────────────────────────────────────────
   • 使用 FontFamily.Monospace 确保数字等宽
   • 为动态文本设置 widthIn(min = X.dp, max = Y.dp)
   • 使用 Text("00:00") 固定占位符宽度
   • 考虑使用 Canvas 绘制计时器，完全控制尺寸


==========================================================================================
🎯 Common Jitter Scenarios / 常见抖动场景
==========================================================================================

场景 1: 计时器从 "1:30" 跳到 "0:05"
   影响: 宽度从约 36dp 跳到约 28dp，布局明显右移
   解决: Modifier.width(48.dp) 或等宽字体

场景 2: ELO 从 "999" 跳到 "1000"
   影响: 3位变4位，宽度增加
   解决: Modifier.width(60.dp) 固定宽度

场景 3: 玩家名字长度变化
   影响: 短名字→长名字，右侧内容被推挤
   解决: Modifier.widthIn(min = 80.dp, max = 150.dp)

场景 4: 进度百分比 9% → 10%
   影响: 宽度变化，数字右对齐时跳动
   解决: Text("99%", modifier = Modifier.width(36.dp))

场景 5: 倒计时秒数变化
   影响: 偶数/奇数字符宽度略有不同
   解决: fontFamily = FontFamily.Monospace
