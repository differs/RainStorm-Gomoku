#!/usr/bin/env python3
"""简化 GameRepository - 标记需要修改的地方"""

# 读取文件
with open(
    "kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt",
    "r",
) as f:
    lines = f.readlines()

# 修改后的内容
modified_lines = []
i = 0
while i < len(lines):
    line = lines[i]

    # 1. 标记 pendingGameStateMessage 需要移除
    if "private var pendingGameStateMessage: GameStateMessage? = null" in line:
        modified_lines.append(line)
        modified_lines.append(
            "    // TODO: 移除 pendingGameStateMessage - 不应该暂存状态\n"
        )
        i += 1
        continue

    # 2. 标记 makeMove 需要简化
    if "fun makeMove(roomId: String, x: Int, y: Int)" in line:
        # 找到完整的函数
        modified_lines.append(line)
        i += 1
        # 注释掉乐观更新代码
        while i < len(lines) and "webSocketClient.sendMessage" not in lines[i]:
            if "_currentGame.value?.let { current ->" in lines[i]:
                modified_lines.append(
                    "        // TODO: 简化 makeMove - 只发送消息，不更新本地状态\n"
                )
                i += 1
                continue
            i += 1
        modified_lines.append(lines[i])
        i += 1
        continue

    # 3. 标记重连逻辑需要简化
    if "// 对比本地和服务器状态" in line:
        # 跳过整个对比逻辑块
        modified_lines.append(
            "                            // TODO: 简化重连逻辑 - 只使用服务器状态\n"
        )
        modified_lines.append(
            "                            // 移除 localMoveNumber, serverMoveNumber 对比\n"
        )
        # 找到 try {
        while i < len(lines):
            if "try {" in lines[i]:
                modified_lines.append(lines[i])
                i += 1
                break
            i += 1
        continue

    modified_lines.append(line)
    i += 1

# 写回文件
with open(
    "kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt",
    "w",
) as f:
    f.writelines(modified_lines)

print("已标记需要修改的地方")
