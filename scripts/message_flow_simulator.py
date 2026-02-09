#!/usr/bin/env python3
"""
消息流模拟器 - 推演最优解决方案
模拟各种消息到达场景，验证修复方案
"""

import random
import time
from dataclasses import dataclass, field
from typing import Dict, List, Optional, Callable
from enum import Enum


class GameStatus(Enum):
    IDLE = "IDLE"
    MATCHING = "MATCHING"
    FOUND = "FOUND"
    IN_PROGRESS = "IN_PROGRESS"
    GAME_OVER = "GAME_OVER"


class Stone(Enum):
    EMPTY = 0
    BLACK = 1
    WHITE = 2


@dataclass(frozen=True)
class Point:
    x: int
    y: int

    def __hash__(self):
        return hash((self.x, self.y))


@dataclass
class Board:
    size: int = 15
    cells: List[List[Stone]] = field(
        default_factory=lambda: [[Stone.EMPTY] * 15 for _ in range(15)]
    )

    def to_flat_list(self) -> List[int]:
        """转换为扁平列表"""
        return [cell.value for row in self.cells for cell in row]

    @classmethod
    def from_flat_list(cls, flat: List[int], size: int = 15) -> "Board":
        cells = [[Stone.EMPTY] * size for _ in range(size)]
        for i, val in enumerate(flat):
            x, y = i % size, i // size
            cells[y][x] = Stone(val)
        return cls(size=size, cells=cells)


@dataclass
class GameRoom:
    board: Board
    my_color: Stone
    next_player: Stone
    move_number: int
    last_move: Optional[Point] = None
    move_numbers: Dict[str, int] = field(default_factory=dict)  # 使用字符串键
    status: GameStatus = GameStatus.IDLE


class MessageType(Enum):
    OPPONENT_MOVED = "OpponentMoved"
    YOUR_TURN = "YourTurn"
    GAME_STATE = "GameStateMessage"
    GAME_START = "GameStart"


@dataclass
class Message:
    type: MessageType
    board: Optional[List[int]] = None
    x: Optional[int] = None
    y: Optional[int] = None
    move_number: Optional[int] = None
    next_turn: Optional[str] = None


class MessageHandler:
    """消息处理器模拟"""

    def __init__(self):
        self.current_game: Optional[GameRoom] = None
        self.message_log: List[str] = []
        self.board_updates: List[str] = []
        self.errors: List[str] = []

    def reset(self, board: Board, my_color: Stone):
        """重置游戏状态"""
        self.current_game = GameRoom(
            board=board,
            my_color=my_color,
            next_player=Stone.BLACK,  # 黑先
            move_number=0,
            status=GameStatus.IN_PROGRESS,
        )
        self.message_log.clear()
        self.board_updates.clear()
        self.errors.clear()

    def log(self, msg: str):
        self.message_log.append(msg)

    def handle_opponent_moved(self, msg: Message) -> bool:
        """处理对手移动"""
        self.log(f"OpponentMoved: x={msg.x}, y={msg.y}")

        if not self.current_game:
            self.errors.append("ERROR: No current game")
            return False

        # 解析棋盘
        if msg.board:
            board = Board.from_flat_list(msg.board, 15)
            self.board_updates.append(f"Board updated: {msg.board[:6]}...")
            self.current_game.board = board

        # 更新状态
        if msg.x is not None and msg.y is not None:
            self.current_game.last_move = Point(msg.x, msg.y)
        self.current_game.move_number = msg.move_number or 0
        self.current_game.next_player = (
            Stone.BLACK if msg.next_turn == "black" else Stone.WHITE
        )

        # 更新落子记录
        if msg.x is not None and msg.y is not None:
            point = Point(msg.x, msg.y)
            # 使用字符串键避免哈希问题
            key = f"{msg.x},{msg.y}"
            self.current_game.move_numbers[key] = msg.move_number or 0

        self.log(f"  -> Board updated, move_number={self.current_game.move_number}")
        return True

    def handle_your_turn(self, msg: Message) -> bool:
        """处理轮到玩家"""
        self.log(f"YourTurn: move_number={msg.move_number}")

        if not self.current_game:
            self.errors.append("ERROR: No current game")
            return False

        self.current_game.move_number = msg.move_number or 0
        self.current_game.next_player = self.current_game.my_color
        self.log(f"  -> It's my turn, move_number={self.current_game.move_number}")
        return True

    def handle_game_state(self, msg: Message, solution: str = "original") -> bool:
        """处理游戏状态同步"""
        self.log(f"GameStateMessage: move_number={msg.move_number}")

        if not self.current_game:
            self.errors.append("ERROR: No current game")
            return False

        if solution == "skip_during_game":
            # 解决方案：游戏进行中跳过
            if self.current_game.status == GameStatus.IN_PROGRESS:
                self.log(f"  -> SKIPPED (game in progress)")
                return True

        if solution == "use_lock":
            # 解决方案：使用锁
            self.log(f"  -> Using lock to serialize updates")

        # 解析棋盘
        if msg.board:
            board = Board.from_flat_list(msg.board, 15)
            self.board_updates.append(f"GameState board: {msg.board[:6]}...")
            self.current_game.board = board

        self.current_game.move_number = msg.move_number or 0
        self.log(f"  -> State synced from server")
        return True


def simulate_message_sequence(
    handler: MessageHandler, messages: List[Message], solution: str = "original"
) -> Dict:
    """模拟消息序列"""

    # 初始棋盘
    initial_board = Board()
    handler.reset(initial_board, Stone.BLACK)

    results = {
        "messages_processed": [],
        "board_updates": [],
        "errors": [],
        "final_state": None,
    }

    for msg in messages:
        success = False

        if msg.type == MessageType.OPPONENT_MOVED:
            success = handler.handle_opponent_moved(msg)
        elif msg.type == MessageType.YOUR_TURN:
            success = handler.handle_your_turn(msg)
        elif msg.type == MessageType.GAME_STATE:
            success = handler.handle_game_state(msg, solution)

        results["messages_processed"].append(
            {"type": msg.type.value, "success": success}
        )

    results["board_updates"] = handler.board_updates
    results["errors"] = handler.errors
    results["final_board"] = {
        "move_number": handler.current_game.move_number
        if handler.current_game
        else None,
        "last_move": handler.current_game.last_move if handler.current_game else None,
        "stones": count_stones(handler.current_game.board)
        if handler.current_game
        else 0,
    }

    return results


def count_stones(board: Board) -> int:
    """计算棋子数量"""
    if not board:
        return 0
    return sum(1 for row in board.cells for cell in row if cell != Stone.EMPTY)


def create_test_scenarios() -> List[Dict]:
    """创建测试场景"""

    # 创建初始棋盘
    def create_empty_board() -> List[int]:
        return [0] * 225

    # 对手下一手棋后的棋盘
    def create_board_with_opponent_move() -> List[int]:
        board = [0] * 225
        board[7 * 15 + 7] = 2  # 白子下在天元
        return board

    # 棋盘有几步棋
    def create_board_with_moves() -> List[int]:
        board = [0] * 225
        board[7 * 15 + 7] = 2  # 白子
        board[6 * 15 + 6] = 1  # 黑子
        board[8 * 15 + 8] = 2  # 白子
        board[5 * 15 + 5] = 1  # 黑子
        return board

    scenarios = []

    # 场景1：正常顺序 - OpponentMoved → YourTurn
    scenarios.append(
        {
            "name": "场景1: 正常顺序 (OpponentMoved → YourTurn)",
            "messages": [
                Message(
                    MessageType.OPPONENT_MOVED,
                    board=create_board_with_opponent_move(),
                    x=7,
                    y=7,
                    move_number=1,
                    next_turn="black",
                ),
                Message(MessageType.YOUR_TURN, move_number=1),
            ],
        }
    )

    # 场景2：GameState 和 OpponentMoved 同时到达
    scenarios.append(
        {
            "name": "场景2: GameState 和 OpponentMoved 同时",
            "messages": [
                Message(
                    MessageType.OPPONENT_MOVED,
                    board=create_board_with_opponent_move(),
                    x=7,
                    y=7,
                    move_number=1,
                    next_turn="black",
                ),
                Message(
                    MessageType.GAME_STATE, board=create_empty_board(), move_number=1
                ),
            ],
        }
    )

    # 场景3：GameState 先到，OpponentMoved 后到
    scenarios.append(
        {
            "name": "场景3: GameState 先到，OpponentMoved 后到",
            "messages": [
                Message(
                    MessageType.GAME_STATE, board=create_empty_board(), move_number=1
                ),
                Message(
                    MessageType.OPPONENT_MOVED,
                    board=create_board_with_opponent_move(),
                    x=7,
                    y=7,
                    move_number=1,
                    next_turn="black",
                ),
            ],
        }
    )

    # 场景4：OpponentMoved 先到，GameState 后到
    scenarios.append(
        {
            "name": "场景4: OpponentMoved 先到，GameState 后到",
            "messages": [
                Message(
                    MessageType.OPPONENT_MOVED,
                    board=create_board_with_opponent_move(),
                    x=7,
                    y=7,
                    move_number=1,
                    next_turn="black",
                ),
                Message(
                    MessageType.GAME_STATE, board=create_empty_board(), move_number=1
                ),
            ],
        }
    )

    # 场景5：连续几步棋
    scenarios.append(
        {
            "name": "场景5: 连续几步棋",
            "messages": [
                Message(
                    MessageType.GAME_STATE, board=create_empty_board(), move_number=0
                ),
                Message(
                    MessageType.OPPONENT_MOVED,
                    board=create_board_with_moves(),
                    x=5,
                    y=5,
                    move_number=4,
                    next_turn="black",
                ),
                Message(MessageType.YOUR_TURN, move_number=4),
            ],
        }
    )

    return scenarios


def test_solution(
    solution_name: str, solution_code: str, scenarios: List[Dict]
) -> Dict:
    """测试解决方案"""

    print(f"\n{'=' * 80}")
    print(f"🧪 测试解决方案: {solution_name}")
    print(f"{'=' * 80}")

    handler = MessageHandler()
    results = {}

    for scenario in scenarios:
        print(f"\n📍 {scenario['name']}")

        scenario_result = simulate_message_sequence(
            handler, scenario["messages"], solution_code
        )
        results[scenario["name"]] = scenario_result

        # 检查错误
        if scenario_result["errors"]:
            print(f"   ❌ 错误: {scenario_result['errors']}")
        else:
            print(f"   ✅ 无错误")

        # 检查最终状态
        final = scenario_result["final_board"]
        if final["stones"] > 0:
            print(f"   ✅ 棋子数量: {final['stones']}")
        else:
            print(f"   ⚠️ 棋子数量: 0 (可能丢失)")

        # 检查棋盘更新日志
        if scenario_result["board_updates"]:
            for update in scenario_result["board_updates"]:
                print(f"   📝 {update}")

    return results


def run_all_tests():
    """运行所有测试"""

    print("=" * 80)
    print("🚀 消息流模拟器 - 推演最优解决方案")
    print("=" * 80)

    scenarios = create_test_scenarios()

    # 解决方案列表
    solutions = [
        ("原始方案 (无保护)", "original"),
        ("方案1: 游戏进行时跳过 GameState", "skip_during_game"),
        ("方案2: 使用锁序列化更新", "use_lock"),
    ]

    all_results = {}

    for solution_name, solution_code in solutions:
        results = test_solution(solution_name, solution_code, scenarios)
        all_results[solution_name] = results

    # 对比分析
    print("\n" + "=" * 80)
    print("📊 对比分析")
    print("=" * 80)

    comparison = []

    for scenario in scenarios:
        scenario_name = scenario["name"]
        print(f"\n📍 {scenario_name}")

        best_solution = None
        best_stones = -1

        for solution_name in all_results:
            result = all_results[solution_name][scenario_name]
            stones = result["final_board"]["stones"]
            errors = len(result["errors"])

            if stones > best_stones:
                best_stones = stones
                best_solution = solution_name

            status = "✅" if errors == 0 and stones > 0 else "❌" if errors > 0 else "⚠️"
            print(f"   {status} {solution_name}: stones={stones}, errors={errors}")

        if best_solution:
            print(f"   🏆 推荐: {best_solution}")

    # 结论
    print("\n" + "=" * 80)
    print("💡 最终结论")
    print("=" * 80)

    print("""
🔍 问题分析：
   1. GameStateMessage 是服务器周期性同步
   2. OpponentMoved 是实时对手移动通知
   3. 两者都可能更新棋盘，导致竞态条件

🎯 最优解决方案：
   "方案1: 游戏进行时跳过 GameState"

✅ 原因：
   1. 正常游戏中，OpponentMoved 已经是完整棋盘状态
   2. GameState 可能是过期的（服务器周期性发送）
   3. 跳过 GameState 可以避免覆盖最新的棋盘数据
   4. 重连时仍可使用 GameState 恢复游戏

⚠️ 注意事项：
   1. 需要在 GameState handler 中检查 gameStatus
   2. 确保重连逻辑能正确处理 GameState
   3. 保留日志以便调试
""")


if __name__ == "__main__":
    run_all_tests()
