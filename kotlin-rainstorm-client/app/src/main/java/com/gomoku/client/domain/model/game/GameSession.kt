package com.gomoku.client.domain.model.game

import com.gomoku.client.domain.model.Board
import com.gomoku.client.domain.model.GameOutcome
import com.gomoku.client.domain.model.GameRules
import com.gomoku.client.domain.model.Point
import com.gomoku.client.domain.model.Stone

/**
 * 领域模型：游戏会话
 *
 * 包含游戏的核心业务状态，不包含UI专用数据。
 * 遵循Clean Architecture的依赖规则，只包含领域逻辑。
 */
data class GameSession(
    val id: String,
    val playerBlack: String,
    val playerWhite: String,
    val board: Board,
    val nextPlayer: Stone,
    val moveNumber: Int,
    val lastMove: Point?,
    val rules: GameRules,
    val myColor: Stone,
    val opponentId: String,
    val opponentElo: Int,
    val opponentRankName: String,
    val opponentCountry: String?,
    val opponentCountryCode: String? = null,
    val isOpponentDisconnected: Boolean = false,
    val disconnectedRemainingSeconds: Long? = null,
    val outcome: GameOutcome? = null,
    val finalEloChanges: Pair<Int, Int>? = null,
    val eloChange: Int? = null,
    val adBonusUsed: Boolean = false,
    val adBonusMultiplier: Double = 1.0,
    val adBonus: Int? = null
) {
    /**
     * 是否轮到当前玩家下棋
     */
    val isMyTurn: Boolean
        get() = nextPlayer == myColor

    /**
     * 游戏是否已结束
     */
    val isGameOver: Boolean
        get() = outcome != null

    /**
     * 获取对手的颜色
     */
    val opponentColor: Stone
        get() = if (myColor == Stone.BLACK) Stone.WHITE else Stone.BLACK

    /**
     * 获取我方是否执黑
     */
    val isMyColorBlack: Boolean
        get() = myColor == Stone.BLACK

    /**
     * 获取对手是否执黑
     */
    val isOpponentColorBlack: Boolean
        get() = opponentColor == Stone.BLACK

    /**
     * 检查指定位置是否在棋盘范围内
     */
    fun isValidPosition(point: Point): Boolean {
        return point.x in 0 until board.size && point.y in 0 until board.size
    }

    /**
     * 检查指定位置是否已有棋子
     */
    fun isPositionOccupied(point: Point): Boolean {
        return isValidPosition(point) && board.getStone(point) != Stone.EMPTY
    }

    /**
     * 检查指定位置是否是空位
     */
    fun isPositionEmpty(point: Point): Boolean {
        return isValidPosition(point) && board.getStone(point) == Stone.EMPTY
    }

    companion object {
        /**
         * 创建一个新的初始游戏会话
         */
        fun createNew(
            roomId: String,
            playerBlack: String,
            playerWhite: String,
            myColor: Stone,
            opponentId: String,
            opponentElo: Int,
            opponentRankName: String,
            opponentCountry: String?,
            rules: GameRules = GameRules()
        ): GameSession {
            return GameSession(
                id = roomId,
                playerBlack = playerBlack,
                playerWhite = playerWhite,
                board = Board(size = rules.boardSize),
                nextPlayer = Stone.BLACK,  // 黑先
                moveNumber = 0,
                lastMove = null,
                rules = rules,
                myColor = myColor,
                opponentId = opponentId,
                opponentElo = opponentElo,
                opponentRankName = opponentRankName,
                opponentCountry = opponentCountry,
                opponentCountryCode = null
            )
        }
    }
}
