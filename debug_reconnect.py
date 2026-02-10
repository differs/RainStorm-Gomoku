#!/usr/bin/env python3
"""
断线恢复调试脚本 - 只信任服务器状态

模拟场景：
1. 用户是白棋 (white)
2. 对手是黑棋 (black)
3. 断线重连时，只使用服务器返回的状态
"""

from dataclasses import dataclass, field
from typing import Optional, List, Dict, Tuple
from enum import Enum


class Stone(Enum):
    EMPTY = 0
    BLACK = 1
    WHITE = 2


class Color(Enum):
    BLACK = "black"
    WHITE = "white"


@dataclass(frozen=True)
class Point:
    x: int
    y: int


@dataclass
class GameState:
    """本地游戏状态"""

    board: List[List[Stone]] = field(
        default_factory=lambda: [[Stone.EMPTY for _ in range(15)] for _ in range(15)]
    )
    my_color: Color = Color.WHITE
    next_player: Color = Color.BLACK
    move_number: int = 0
    last_move: Optional[Point] = None
    move_numbers: Dict[Point, int] = field(default_factory=dict)


def print_board(state: GameState, label: str = ""):
    """打印棋盘"""
    print(f"\n{'=' * 50}")
    print(f"{label}")
    print(f"{'=' * 50}")
    print(
        f"my_color={state.my_color}, next_player={state.next_player}, move_number={state.move_number}"
    )
    print(f"last_move={state.last_move}")

    # 统计
    black = sum(row.count(Stone.BLACK) for row in state.board)
    white = sum(row.count(Stone.WHITE) for row in state.board)
    print(f"棋盘: 黑子={black}, 白子={white}")

    # 打印棋盘
    print("    ", end="")
    for x in range(15):
        print(f"{x:2d} ", end="")
    print()

    for y in range(15):
        print(f"{y:2d}  ", end="")
        for x in range(15):
            stone = state.board[y][x]
            if stone == Stone.EMPTY:
                print(" · ", end="")
            elif stone == Stone.BLACK:
                print(" ● ", end="")
            elif stone == Stone.WHITE:
                print(" ○ ", end="")
        print()
    print()


def count_stones(board: List[List[Stone]]) -> Tuple[int, int]:
    """统计黑白子数量"""
    black = sum(row.count(Stone.BLACK) for row in board)
    white = sum(row.count(Stone.WHITE) for row in board)
    return black, white


def simulate_reconnect_with_server_state_only():
    """
    模拟断线重连 - 只使用服务器状态
    """
    print("=" * 60)
    print("模拟断线恢复 - 只信任服务器状态")
    print("=" * 60)

    # 场景1: 初始游戏状态
    print("\n【场景1】初始游戏状态")
    print("用户是白棋，对手是黑棋。黑棋先下。")

    # 初始棋盘（服务器返回）
    server_board = [[Stone.EMPTY for _ in range(15)] for _ in range(15)]
    server_board[7][7] = Stone.BLACK  # 黑棋下 (7,7)
    black_count, white_count = count_stones(server_board)
    print(f"服务器棋盘: 黑子={black_count}, 白子={white_count}")

    # 创建本地状态（初始）
    local_state = GameState(
        board=server_board,
        my_color=Color.WHITE,
        next_player=Color.WHITE,  # 轮到白棋
        move_number=1,
    )
    print_board(local_state, "本地状态（初始）")

    # 场景2: 用户下棋
    print("\n【场景2】用户下棋 (白棋)")
    user_move = Point(7, 8)  # 白棋下 (7, 8)

    # 更新本地棋盘
    local_state.board[user_move.y][user_move.x] = Stone.WHITE
    local_state.move_number += 1
    local_state.next_player = Color.BLACK
    local_state.last_move = user_move
    local_state.move_numbers[user_move] = local_state.move_number

    black_count, white_count = count_stones(local_state.board)
    print(f"本地棋盘: 黑子={black_count}, 白子={white_count}")
    print_board(local_state, "用户下棋后")

    # 场景3: 断线重连
    print("\n【场景3】断线重连")
    print("重新连接到服务器，获取最新状态...")

    # 服务器返回的状态（假设在这期间对方下了一步）
    server_board_after = [[Stone.EMPTY for _ in range(15)] for _ in range(15)]
    server_board_after[7][7] = Stone.BLACK  # 黑棋 (7,7)
    server_board_after[7][8] = Stone.WHITE  # 白棋 (7,8)
    server_board_after[8][7] = Stone.BLACK  # 黑棋下 (8,7) - 新的一步

    server_my_color = Color.WHITE
    server_next_player = Color.WHITE
    server_move_number = 3

    print(f"服务器棋盘: 黑子=2, 白子=2 (黑棋下了两步，白棋下一步)")
    print(f"服务器: my_color={server_my_color}, next_player={server_next_player}")

    # 关键：只使用服务器状态
    print("\n【关键步骤】只使用服务器状态，丢弃本地状态")

    print("丢弃本地棋盘，使用服务器棋盘...")
    local_state.board = server_board_after
    local_state.my_color = server_my_color
    local_state.next_player = server_next_player
    local_state.move_number = server_move_number

    # 重新计算 move_numbers
    local_state.move_numbers = {}
    move_num = 1
    for y in range(15):
        for x in range(15):
            if local_state.board[y][x] != Stone.EMPTY:
                local_state.move_numbers[Point(x, y)] = move_num
                move_num += 1

    # 找最后一步
    if local_state.move_numbers:
        last_move_point = max(local_state.move_numbers.items(), key=lambda x: x[1])[0]
        local_state.last_move = last_move_point

    print_board(local_state, "重连后使用服务器状态")

    # 验证
    print("\n【验证】")
    black_count, white_count = count_stones(local_state.board)
    print(f"✅ 棋盘: 黑子={black_count}, 白子={white_count}")
    print(f"✅ 我的颜色: {local_state.my_color}")
    print(f"✅ 轮到: {local_state.next_player}")
    print(f"✅ 步数: {local_state.move_number}")
    print(f"✅ 最后落子: {local_state.last_move}")

    # 检查是否正确
    assert black_count == 2, f"黑子数量错误: {black_count}"
    assert white_count == 2, f"白子数量错误: {white_count}"
    assert local_state.my_color == Color.WHITE, "颜色错误"
    assert local_state.move_number == 3, f"步数错误: {local_state.move_number}"

    print("\n✅ 所有验证通过！")


def simulate_bug_scenario():
    """
    模拟之前的 bug 场景
    """
    print("\n" + "=" * 60)
    print("模拟之前的 bug 场景")
    print("=" * 60)

    # 服务器返回的状态
    server_board = [[Stone.EMPTY for _ in range(15)] for _ in range(15)]
    server_board[7][7] = Stone.BLACK  # 黑棋 (7,7)
    server_board[7][8] = Stone.WHITE  # 白棋 (7,8)
    server_board[8][7] = Stone.BLACK  # 黑棋 (8,7)

    black_count, white_count = count_stones(server_board)
    print(f"服务器棋盘: 黑子={black_count}, 白子={white_count}")
    print(f"用户是: 白棋")

    # 之前代码的 bug：可能错误地处理了颜色
    buggy_my_color = Color.BLACK  # 错误的颜色（之前可能发生）

    print(f"\n【Bug 场景】如果错误地把 my_color 设为 {buggy_my_color}:")
    print(f"   棋盘有 {black_count} 黑子, {white_count} 白子")
    print(f"   但你应该是白棋！")
    print(f"   这会导致你的落子被显示成黑子！")

    # 正确的情况
    correct_my_color = Color.WHITE
    print(f"\n【正确情况】my_color={correct_my_color}:")
    print(f"   黑子数 = 对手落子 = {black_count}")
    print(f"   白子数 = 我的落子 = {white_count}")
    print(f"   ✓ 正确！")


if __name__ == "__main__":
    simulate_reconnect_with_server_state_only()
    simulate_bug_scenario()

    print("\n" + "=" * 60)
    print("调试结论")
    print("=" * 60)
    print("""
断线恢复时必须只使用服务器返回的状态：
1. my_color 必须来自服务器的 your_color
2. board 必须来自服务器的 board
3. next_player 必须来自服务器的 nextTurn
4. move_number 必须等于服务器 board 上的棋子数

关键检查：
- 如果 my_color=WHITE 且 board 上有 N 个白子，那是你下的
- 如果 my_color=BLACK 且 board 上有 N 个黑子，那是你下的
- 任何混合使用本地/服务器状态都会导致不一致
""")
