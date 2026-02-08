package com.gomoku.client.util

import kotlin.random.Random

object BotNames {
    private val CYBERPUNK_NAMES = listOf(
        "最强大脑",
        "世界冠军",
        "赛博领航者",
        "量子棋手",
        "神经漫游者",
        "数据猎手",
        "代码大师",
        "矩阵霸主",
        "虚拟战神",
        "算法皇帝",
        "二进制剑客",
        "芯片武士",
        "赛博刺客",
        "零点能者",
        "全息战神",
        "暗黑算法",
        "钢铁意志",
        "雷霆战机",
        "星云棋手",
        "银河流光"
    )

    fun getRandomBotName(): String {
        return CYBERPUNK_NAMES[Random.nextInt(CYBERPUNK_NAMES.size)]
    }

    fun getBotNames(): List<String> = CYBERPUNK_NAMES
}
