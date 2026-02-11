package com.gomoku.client.ai

import com.gomoku.client.domain.model.Board
import com.gomoku.client.domain.model.Point
import com.gomoku.client.domain.model.Stone
import com.gomoku.client.domain.model.AIDifficulty
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class GomokuAI @Inject constructor() {

    companion object {
        private const val BOARD_SIZE = 15
        private const val FIVE = 100_000_000
        private const val OPEN_FOUR = 90_000_000
        private const val FOUR = 100_000
        private const val OPEN_THREE = 5_000_000
        private const val THREE = 10_000
        private const val OPEN_TWO = 2_000
        private const val TWO = 500
        private const val DOUBLE_THREE = 50_000_000
        private const val DOUBLE_FOUR = 90_000_000
        private const val BROKEN_FOUR = 20_000

        private val DIRECTIONS = listOf(
            Pair(0, 1),
            Pair(1, 0),
            Pair(1, 1),
            Pair(1, -1)
        )
    }

    data class AIMove(
        val point: Point,
        val score: Int
    )

    data class EvaluationResult(
        val score: Int,
        val five: Int,
        val openFour: Int,
        val four: Int,
        val openThree: Int,
        val three: Int,
        val openTwo: Int,
        val two: Int
    )

    fun findBestMove(
        board: Board,
        aiColor: Stone,
        difficulty: com.gomoku.client.domain.model.AIDifficulty = com.gomoku.client.domain.model.AIDifficulty.MEDIUM
    ): Point {
        val startTime = System.currentTimeMillis()
        val maxTimeMs = when (difficulty) {
            AIDifficulty.EASY -> 800L
            AIDifficulty.MEDIUM -> 1500L
            AIDifficulty.HARD -> 3000L
        }

        // 攻防权重差异 - 体现 ELO 水平
        // EASY (800 ELO): 偏防守，被动应对
        // MEDIUM (1300 ELO): 攻防平衡
        // HARD (2000 ELO): 激进进攻，主动出击
        val (attackWeight, defendWeight) = when (difficulty) {
            AIDifficulty.EASY -> Pair(1.0, 2.0)
            AIDifficulty.MEDIUM -> Pair(2.0, 1.5)
            AIDifficulty.HARD -> Pair(3.0, 1.0)
        }

        val emptyPositions = getCandidateMoves(board, 2)

        if (emptyPositions.isEmpty()) {
            return Point(7, 7)
        }

        var bestMove: Point = emptyPositions.first()
        var bestScore = Int.MIN_VALUE

        val humanColor = if (aiColor == Stone.BLACK) Stone.WHITE else Stone.BLACK

        for (pos in emptyPositions) {
            if (System.currentTimeMillis() - startTime > maxTimeMs) {
                break
            }

            val attackScore = evaluatePosition(board, pos.x, pos.y, aiColor)
            val defendScore = evaluatePosition(board, pos.x, pos.y, humanColor)

            // 使用难度对应的攻防权重
            var totalScore = (attackScore * attackWeight + defendScore * defendWeight).toInt()

            if (difficulty == com.gomoku.client.domain.model.AIDifficulty.EASY) {
                totalScore = addRandomNoise(totalScore, 0.2)
            }

            if (totalScore > bestScore) {
                bestScore = totalScore
                bestMove = pos
            }
        }

        return bestMove
    }

    private fun getCandidateMoves(board: Board, range: Int): List<Point> {
        val candidates = mutableSetOf<Point>()
        val occupied = mutableSetOf<Point>()

        for (y in 0 until BOARD_SIZE) {
            for (x in 0 until BOARD_SIZE) {
                if (board.getStone(Point(x, y)) != Stone.EMPTY) {
                    occupied.add(Point(x, y))
                }
            }
        }

        for (point in occupied) {
            for (dy in -range..range) {
                for (dx in -range..range) {
                    if (dx == 0 && dy == 0) continue

                    val nx = point.x + dx
                    val ny = point.y + dy

                    if (nx in 0 until BOARD_SIZE && ny in 0 until BOARD_SIZE) {
                        if (board.getStone(Point(nx, ny)) == Stone.EMPTY) {
                            candidates.add(Point(nx, ny))
                        }
                    }
                }
            }
        }

        if (candidates.isEmpty()) {
            candidates.add(Point(7, 7))
        }

        return candidates.toList()
    }

    fun evaluatePosition(board: Board, x: Int, y: Int, player: Stone): Int {
        var totalScore = 0

        for ((dr, dc) in DIRECTIONS) {
            val lineScore = evaluateLine(board, x, y, dr, dc, player)
            totalScore += lineScore
        }

        return totalScore
    }

    private fun evaluateLine(board: Board, x: Int, y: Int, dr: Int, dc: Int, player: Stone): Int {
        var count = 1
        var openEnds = 0

        var r = y + dr
        var c = x + dc
        while (r in 0 until BOARD_SIZE && c in 0 until BOARD_SIZE) {
            when (board.getStone(Point(c, r))) {
                player -> count++
                Stone.EMPTY -> {
                    openEnds++
                    break
                }
                else -> break
            }
            r += dr
            c += dc
        }

        r = y - dr
        c = x - dc
        while (r in 0 until BOARD_SIZE && c in 0 until BOARD_SIZE) {
            when (board.getStone(Point(c, r))) {
                player -> count++
                Stone.EMPTY -> {
                    openEnds++
                    break
                }
                else -> break
            }
            r -= dr
            c -= dc
        }

        return when (count) {
            5 -> FIVE
            4 -> when (openEnds) {
                2 -> OPEN_FOUR
                1 -> FOUR
                else -> count
            }
            3 -> when (openEnds) {
                2 -> OPEN_THREE
                1 -> THREE
                else -> count
            }
            2 -> when (openEnds) {
                2 -> OPEN_TWO
                1 -> TWO
                else -> count
            }
            else -> count
        }
    }

    fun evaluateBoard(board: Board, player: Stone): Int {
        val myEval = evaluatePlayer(board, player)
        val oppEval = evaluatePlayer(
            board,
            if (player == Stone.BLACK) Stone.WHITE else Stone.BLACK
        )

        var score = myEval.score - oppEval.score

        if (myEval.openFour >= 2 || (myEval.openFour >= 1 && myEval.openThree >= 1)) {
            score += DOUBLE_FOUR
        }

        if (myEval.openThree >= 2) {
            score += DOUBLE_THREE
        }

        return score
    }

    private fun evaluatePlayer(board: Board, player: Stone): EvaluationResult {
        val counts = mutableMapOf(
            "five" to 0,
            "openFour" to 0,
            "four" to 0,
            "openThree" to 0,
            "three" to 0,
            "openTwo" to 0,
            "two" to 0
        )

        val processed = mutableSetOf<Pair<Int, Int>>()

        for (y in 0 until BOARD_SIZE) {
            for (x in 0 until BOARD_SIZE) {
                if (board.getStone(Point(x, y)) != player) continue

                for ((dr, dc) in DIRECTIONS) {
                    if (isAlreadyProcessed(processed, x, y, dr, dc)) continue

                    val shape = analyzeShape(board, x, y, dr, dc, player)

                    when (shape) {
                        ShapeType.FIVE -> counts["five"] = counts["five"]!! + 1
                        ShapeType.OPEN_FOUR -> counts["openFour"] = counts["openFour"]!! + 1
                        ShapeType.FOUR -> counts["four"] = counts["four"]!! + 1
                        ShapeType.OPEN_THREE -> counts["openThree"] = counts["openThree"]!! + 1
                        ShapeType.THREE -> counts["three"] = counts["three"]!! + 1
                        ShapeType.OPEN_TWO -> counts["openTwo"] = counts["openTwo"]!! + 1
                        ShapeType.TWO -> counts["two"] = counts["two"]!! + 1
                        ShapeType.NONE -> {}
                    }
                }
            }
        }

        var score = counts["five"]!! * FIVE +
                counts["openFour"]!! * OPEN_FOUR +
                counts["four"]!! * FOUR +
                counts["openThree"]!! * OPEN_THREE +
                counts["three"]!! * THREE +
                counts["openTwo"]!! * OPEN_TWO +
                counts["two"]!! * TWO

        if (counts["five"]!! > 0) score += FIVE
        if (counts["openFour"]!! >= 2 || (counts["openFour"]!! >= 1 && counts["openThree"]!! >= 1)) {
            score += DOUBLE_FOUR
        }
        if (counts["openThree"]!! >= 2) {
            score += DOUBLE_THREE
        }

        return EvaluationResult(
            score = score,
            five = counts["five"]!!,
            openFour = counts["openFour"]!!,
            four = counts["four"]!!,
            openThree = counts["openThree"]!!,
            three = counts["three"]!!,
            openTwo = counts["openTwo"]!!,
            two = counts["two"]!!
        )
    }

    private fun isAlreadyProcessed(
        processed: MutableSet<Pair<Int, Int>>,
        x: Int, y: Int,
        dr: Int, dc: Int
    ): Boolean {
        val key = Pair(x * 100 + y, dr * 10 + dc)
        return if (processed.contains(key)) {
            true
        } else {
            processed.add(key)
            false
        }
    }

    private fun analyzeShape(
        board: Board,
        x: Int,
        y: Int,
        dr: Int,
        dc: Int,
        player: Stone
    ): ShapeType {
        if (board.getStone(Point(x, y)) != player) {
            return ShapeType.NONE
        }

        val prevR = y - dr
        val prevC = x - dc
        if (prevR in 0 until BOARD_SIZE && prevC in 0 until BOARD_SIZE) {
            if (board.getStone(Point(prevC, prevR)) == player) {
                return ShapeType.NONE
            }
        }

        val consecutive = countConsecutive(board, x, y, dr, dc, player)

        if (consecutive >= 5) {
            return ShapeType.FIVE
        }

        val (r1, c1) = Pair(y - dr, x - dc)
        val (r2, c2) = Pair(y + dr * (consecutive + 1), x + dc * (consecutive + 1))

        val openBefore = r1 in 0 until BOARD_SIZE && c1 in 0 until BOARD_SIZE &&
                board.getStone(Point(c1, r1)) == Stone.EMPTY
        val openAfter = r2 in 0 until BOARD_SIZE && c2 in 0 until BOARD_SIZE &&
                board.getStone(Point(c2, r2)) == Stone.EMPTY

        val blockedBefore = r1 in 0 until BOARD_SIZE && c1 in 0 until BOARD_SIZE &&
                board.getStone(Point(c1, r1)) == player.opponent()
        val blockedAfter = r2 in 0 until BOARD_SIZE && c2 in 0 until BOARD_SIZE &&
                board.getStone(Point(c2, r2)) == player.opponent()

        val openEnds = (if (openBefore) 1 else 0) + (if (openAfter) 1 else 0)
        val blocked = (if (blockedBefore) 1 else 0) + (if (blockedAfter) 1 else 0)

        return when (consecutive) {
            4 -> when (openEnds) {
                2 -> ShapeType.OPEN_FOUR
                1 -> ShapeType.FOUR
                else -> ShapeType.NONE
            }
            3 -> when (openEnds) {
                2 -> ShapeType.OPEN_THREE
                1 -> if (blocked == 1) ShapeType.THREE else ShapeType.NONE
                else -> ShapeType.NONE
            }
            2 -> when (openEnds) {
                2 -> ShapeType.OPEN_TWO
                1 -> if (blocked == 1) ShapeType.TWO else ShapeType.NONE
                else -> ShapeType.NONE
            }
            else -> ShapeType.NONE
        }
    }

    private fun countConsecutive(
        board: Board,
        x: Int,
        y: Int,
        dr: Int,
        dc: Int,
        player: Stone
    ): Int {
        var count = 1

        var r = y + dr
        var c = x + dc
        while (r in 0 until BOARD_SIZE && c in 0 until BOARD_SIZE) {
            if (board.getStone(Point(c, r)) == player) {
                count++
                r += dr
                c += dc
            } else {
                break
            }
        }

        r = y - dr
        c = x - dc
        while (r in 0 until BOARD_SIZE && c in 0 until BOARD_SIZE) {
            if (board.getStone(Point(c, r)) == player) {
                count++
                r -= dr
                c -= dc
            } else {
                break
            }
        }

        return count
    }

    private fun addRandomNoise(score: Int, noiseFactor: Double): Int {
        val noise = (score * noiseFactor * (Math.random() - 0.5)).toInt()
        return score + noise
    }

    private fun Stone.opponent(): Stone {
        return when (this) {
            Stone.BLACK -> Stone.WHITE
            Stone.WHITE -> Stone.BLACK
            else -> Stone.EMPTY
        }
    }

    enum class ShapeType {
        FIVE,
        OPEN_FOUR,
        FOUR,
        OPEN_THREE,
        THREE,
        OPEN_TWO,
        TWO,
        NONE
    }
}
