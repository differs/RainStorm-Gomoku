#!/usr/bin/env python3
"""
分析 GameRepository.kt 中依赖本地状态的代码
"""

import re


def analyze_local_state_dependence(file_path):
    """分析代码中对本地状态的依赖"""

    with open(file_path, "r", encoding="utf-8") as f:
        content = f.read()
        lines = content.split("\n")

    issues = []

    # 1. 检查 _currentGame.value 的使用模式
    current_game_uses = []
    for i, line in enumerate(lines, 1):
        if "_currentGame.value" in line:
            # 检查是否用于比较、获取值、或者直接修改
            if any(
                pattern in line
                for pattern in [
                    "?.let",
                    "?.also",
                    "?.run",
                    "_currentGame.value?.",
                    "_currentGame.value =",
                    "?.copy",
                    "_currentGame.value.let",
                    "if (_currentGame.value",
                    "== _currentGame.value",
                    "_currentGame.value ==",
                ]
            ):
                current_game_uses.append((i, line.strip()))

    print("=" * 70)
    print("1. _currentGame.value 的使用（需要检查是否应该信任服务器）")
    print("=" * 70)
    for i, line in current_game_uses:
        print(f"{i:4d}: {line}")

    # 2. 检查 pendingOpponentMoves 暂存逻辑
    print("\n" + "=" * 70)
    print("2. pendingOpponentMoves 暂存逻辑（应该移除）")
    print("=" * 70)
    in_pending_section = False
    for i, line in enumerate(lines, 1):
        if "pendingOpponentMoves" in line:
            print(f"{i:4d}: {line.strip()}")
            in_pending_section = True
        elif in_pending_section and (
            ".add(" in line or ".clear()" in line or "pendingOpponentMoves" not in line
        ):
            in_pending_section = False

    # 3. 检查本地与服务器状态对比逻辑
    print("\n" + "=" * 70)
    print("3. 本地 vs 服务器状态对比逻辑（应该移除）")
    print("=" * 70)
    comparison_patterns = [
        "localMoveNumber",
        "serverMoveNumber",
        "localBoard",
        "serverBoard",
        "localMoveNumber",
        "useServerState",
        "serverMoveNumber > localMoveNumber",
        "localMoveNumber > serverMoveNumber",
        "if (serverMoveNumber > localMoveNumber)",
        "if (localMoveNumber > serverMoveNumber)",
    ]
    for i, line in enumerate(lines, 1):
        if any(pattern in line for pattern in comparison_patterns):
            print(f"{i:4d}: {line.strip()}")

    # 4. 检查乐观更新逻辑
    print("\n" + "=" * 70)
    print("4. makeMove 中的乐观更新逻辑")
    print("=" * 70)
    in_make_move = False
    for i, line in enumerate(lines, 1):
        if "fun makeMove" in line:
            in_make_move = True
        if in_make_move:
            if (
                re.match(r"^\s*(private |public )?fun ", line)
                and "makeMove" not in line
            ):
                in_make_move = False
                break
            if any(
                pattern in line
                for pattern in [
                    "placeStone",
                    "val newBoard",
                    "乐观",
                    "optimistic",
                    "本地乐观",
                    "_currentGame.value = current.copy",
                ]
            ):
                print(f"{i:4d}: {line.strip()}")

    # 5. 检查是否应该信任服务器数据的检查
    print("\n" + "=" * 70)
    print("5. 不信任服务器的检查逻辑")
    print("=" * 70)
    distrust_patterns = [
        "if (_currentGame.value == null)",
        "_currentGame.value?.let { current ->",
        "if (localMoveNumber > serverMoveNumber)",
        "if (!useServerState)",
        "pendingGameStateMessage",
        "pendingOpponentMoves",
    ]
    for i, line in enumerate(lines, 1):
        if any(pattern in line for pattern in distrust_patterns):
            print(f"{i:4d}: {line.strip()}")

    # 6. 统计
    print("\n" + "=" * 70)
    print("6. 统计摘要")
    print("=" * 70)

    local_state_vars = [
        "pendingOpponentMoves",
        "pendingGameStateMessage",
        "localMoveNumber",
        "localBoard",
    ]

    for var_name in local_state_vars:
        count = content.count(var_name)
        print(f"{var_name}: {count} 次引用")

    print("\n建议:")
    print("1. 移除 pendingOpponentMoves 暂存逻辑")
    print("2. 移除 pendingGameStateMessage 暂存逻辑")
    print("3. makeMove 只发送消息，不更新本地")
    print("4. 重连时只使用服务器状态，丢弃本地临时状态")
    print("5. OpponentMoved 只处理服务器返回的 board")


if __name__ == "__main__":
    file_path = "kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt"
    analyze_local_state_dependence(file_path)
