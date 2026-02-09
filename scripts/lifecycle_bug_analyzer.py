#!/usr/bin/env python3
"""
生命周期Bug分析器
场景1: 返回主页再恢复 - 按钮不可点击
场景2: 杀死进程恢复 - 棋子不显示/流程卡住
"""

import time
from dataclasses import dataclass, field
from typing import Dict, List, Optional, Any, Callable
from enum import Enum
from collections import deque


class GameStatus(Enum):
    IDLE = "IDLE"
    MATCHING = "MATCHING"
    FOUND = "FOUND"
    IN_PROGRESS = "IN_PROGRESS"
    GAME_OVER = "GAME_OVER"


class ConnectionStatus(Enum):
    DISCONNECTED = "DISCONNECTED"
    CONNECTING = "CONNECTING"
    READY = "READY"
    ERROR = "ERROR"


class NetworkStatus(Enum):
    CONNECTED = "CONNECTED"
    DISCONNECTED = "DISCONNECTED"
    RECONNECTING = "RECONNECTING"


@dataclass
class GameState:
    """游戏状态"""

    board: List[int] = field(default_factory=lambda: [0] * 225)
    move_number: int = 0
    my_color: int = 1  # 1=black, 2=white
    next_player: int = 1
    last_move: Optional[tuple] = None
    outcome: Optional[str] = None
    winning_line: Optional[List[tuple]] = None
    timer_remaining: int = 60
    timer_running: bool = False


@dataclass
class UiState:
    """UI状态"""

    buttons_enabled: bool = True
    is_my_turn: bool = False
    show_loading: bool = False
    show_error: Optional[str] = None
    navigation_target: Optional[str] = None


class LifecycleBugSimulator:
    """
    生命周期Bug模拟器

    Bug1: 返回主页恢复 - 按钮不可点击
    原因: 状态不一致，UI组件收不到正确的状态更新

    Bug2: 杀死进程恢复 - 棋子不显示/流程卡住
    原因:
    1. 重连后 ReconnectResponse 处理不完整
    2. OpponentMoved 在重连期间丢失
    3. 计时器状态不正确导致流程卡住
    """

    def __init__(self):
        self.game_state = GameState()
        self.ui_state = UiState()
        self.network_status = NetworkStatus.CONNECTED
        self.message_queue: List[Dict] = []
        self.event_log: List[str] = []
        self.saved_state: Optional[Dict] = None

    def log(self, event: str):
        timestamp = time.time()
        self.event_log.append(f"[{timestamp:.2f}] {event}")
        print(f"  📝 {event}")

    # ==================== Bug 1: 返回主页恢复 ====================

    def simulate_bug1_return_home(self):
        """模拟场景: 游戏中返回主页，恢复时按钮不可点击"""
        print("\n" + "=" * 70)
        print("🔍 Bug1: 返回主页恢复 - 按钮不可点击")
        print("=" * 70)

        self.event_log.clear()

        # 1. 游戏进行中
        self.log("1. 游戏进行中，按钮可点击")
        self.ui_state.buttons_enabled = True
        self.game_state.is_my_turn = False
        self.game_status = GameStatus.IN_PROGRESS

        # 2. 返回主页
        self.log("2. 用户点击返回主页")
        self.game_status = GameStatus.IDLE  # ❌ 问题：这里不应该设为 IDLE
        self.ui_state.buttons_enabled = False  # ❌ 按钮被禁用
        self.log("   ❌ 问题: gameStatus 设为 IDLE，按钮被禁用")

        # 3. 尝试恢复
        self.log("3. 尝试恢复游戏")
        self.game_status = GameStatus.IN_PROGRESS  # 恢复状态
        self.log(f"   gameStatus = IN_PROGRESS")

        # 检查UI状态
        if not self.ui_state.buttons_enabled:
            self.log("   ❌ Bug: 按钮仍然不可点击!")
            self.log("   原因: 返回主页时没有保存 is_my_turn 状态")

        # 正确流程
        self.log("\n✅ 正确流程应该是:")
        self.log("   1. 返回主页时保存: is_my_turn, gameStatus=IN_PROGRESS")
        self.log("   2. 恢复时根据保存的状态恢复UI")

    # ==================== Bug 2: 杀死进程恢复 ====================

    def simulate_bug2_kill_process(self):
        """模拟场景: 杀死进程后恢复，棋子不显示/流程卡住"""
        print("\n" + "=" * 70)
        print("🔍 Bug2: 杀死进程恢复 - 棋子不显示/流程卡住")
        print("=" * 70)

        self.event_log.clear()
        self.game_state = GameState()

        # 1. 正常游戏进行中
        self.log("1. 游戏进行中，轮到对手下棋")
        self.game_state.board = [0] * 225
        self.game_state.move_number = 3
        self.game_state.next_player = 2  # 对手(白棋)
        self.game_state.timer_running = True
        self.game_state.timer_remaining = 55
        self.game_status = GameStatus.IN_PROGRESS

        # 2. 对手落子
        self.log("2. 对手落子 (7,7)")
        self.game_state.board[7 * 15 + 7] = 2  # 白子
        self.game_state.move_number = 4
        self.game_state.last_move = (7, 7)
        self.game_state.next_player = 1  # 轮到黑棋(我)
        self.log("   棋盘: 4子, 最后一手: (7,7)")

        # 3. 应用被杀死
        self.log("3. 应用被杀死 (进程终止)")
        self.log("   保存状态到磁盘:")
        self.saved_state = {
            "board": self.game_state.board.copy(),
            "move_number": self.game_state.move_number,
            "my_color": self.game_state.my_color,
            "last_move": self.game_state.last_move,
            "game_status": "IN_PROGRESS",
            "timer_remaining": self.game_state.timer_remaining,
        }
        self.log(f"   保存: move_number={self.game_state.move_number}")
        self.log(f"   保存: last_move={self.game_state.last_move}")
        self.log(f"   保存: timer_remaining={self.game_state.timer_remaining}")

        # 4. 重启应用
        self.log("4. 重启应用")
        self.game_state = GameState()
        self.log("   加载保存的状态:")
        if self.saved_state:
            self.game_state.board = self.saved_state["board"]
            self.game_state.move_number = self.saved_state["move_number"]
            self.game_state.last_move = self.saved_state["last_move"]
            self.game_state.timer_remaining = self.saved_state["timer_remaining"]
        self.log(f"   加载: move_number={self.game_state.move_number}")
        self.log(f"   加载: last_move={self.game_state.last_move}")
        self.log(
            f"   加载: board stone count: {sum(1 for x in self.game_state.board if x != 0)}"
        )

        # 5. 请求重连
        self.log("5. 发送重连请求")
        self.network_status = NetworkStatus.RECONNECTING

        # 6. 收到重连响应
        self.log("6. 收到 ReconnectResponse")
        # ❌ 问题: 服务器返回的状态可能不是最新的
        # 假设服务器返回的状态缺少了最新的一步棋
        server_board = [0] * 225
        server_board[7 * 15 + 7] = 2  # 只有白子，没有黑子
        self.game_state.board = server_board
        self.game_state.move_number = 3  # ❌ 还是3，缺少最新的一步
        self.log(f"   ❌ 问题: 服务器返回 move_number=3，但应该是4")
        self.log(f"   ❌ 问题: 对手的最新棋子没有显示")

        # 7. 检查问题
        self.log("\n🔍 问题分析:")
        local_stones = sum(1 for x in self.game_state.board if x != 0)
        self.log(f"   本地棋子数: {local_stones}")
        self.log(f"   实际应该有的棋子数: 4 (3黑1白)")
        if local_stones < 4:
            self.log(f"   ❌ Bug: 棋子丢失了 {4 - local_stones} 个")

        # 8. 流程卡住分析
        self.log("\n🔍 流程卡住分析:")
        self.log("   计时器状态:")
        self.log(f"     timer_remaining: {self.game_state.timer_remaining}")
        self.log(f"     timer_running: {self.game_state.timer_running}")
        self.log("   可能的原因:")
        self.log("   - 计时器没有正确恢复")
        self.log("   - YourTurn 消息没有正确处理")
        self.log("   - gameStatus 状态不一致")

    # ==================== 解决方案推演 ====================

    def design_solution(self):
        """设计解决方案"""
        print("\n" + "=" * 70)
        print("💡 解决方案设计")
        print("=" * 70)

        solutions = {
            "Bug1_按钮不可点击": {
                "问题": "返回主页时状态丢失，UI无法恢复",
                "原因": [
                    "gameStatus 被设为 IDLE",
                    "is_my_turn 状态没有保存",
                    "导航逻辑没有处理恢复场景",
                ],
                "解决": [
                    "1. 返回主页时保存: gameStatus=IN_PROGRESS, isMyTurn, moveNumber",
                    "2. 恢复页面时检查 savedState 并恢复",
                    "3. 导航到游戏页面时传递恢复标志",
                ],
            },
            "Bug2_棋子不显示": {
                "问题": "重连后棋子丢失，流程卡住",
                "原因": [
                    "ReconnectResponse 返回的状态不是最新",
                    "OpponentMoved 消息在断线期间丢失",
                    "本地保存的状态过期",
                ],
                "解决": [
                    "1. 重连后主动请求 GameState 而非依赖缓存",
                    "2. 对比本地状态和服务器状态，取最新",
                    "3. 使用时间戳或 moveNumber 判断哪个更新",
                    "4. 如果服务器状态较旧，等待 OpponentMoved 补充",
                ],
            },
            "Bug2_流程卡住": {
                "问题": "计时器不工作，UI无响应",
                "原因": [
                    "timer_remaining 没有正确恢复",
                    "gameStatus 和 timer 状态不一致",
                    "YourTurn 消息处理时条件不满足",
                ],
                "解决": [
                    "1. 重连成功后立即启动/恢复计时器",
                    "2. 计时器状态使用 AtomicReference 保护",
                    "3. YourTurn 处理时强制检查 timer 状态",
                ],
            },
        }

        for bug_name, solution in solutions.items():
            print(f"\n📍 {bug_name}")
            print(f"   问题: {solution['问题']}")
            print(f"   原因:")
            for reason in solution["原因"]:
                print(f"     - {reason}")
            print(f"   解决:")
            for fix in solution["解决"]:
                print(f"     ✅ {fix}")


def run_all_simulations():
    """运行所有模拟"""
    print("=" * 70)
    print("🎮 生命周期Bug沙盘推演")
    print("=" * 70)

    simulator = LifecycleBugSimulator()

    # Bug 1: 返回主页恢复
    simulator.simulate_bug1_return_home()

    # Bug 2: 杀死进程恢复
    simulator.simulate_bug2_kill_process()

    # 解决方案
    simulator.design_solution()

    # 总结
    print("\n" + "=" * 70)
    print("📋 总结")
    print("=" * 70)
    print("""
Bug1: 返回主页恢复 - 按钮不可点击
  ❌ 原因: 返回时状态设为IDLE，is_my_turn丢失
  ✅ 解决: 返回时保存IN_PROGRESS状态和isMyTurn

Bug2: 杀死进程恢复 - 棋子不显示/流程卡住
  ❌ 原因1: 服务器返回过期状态
  ✅ 解决1: 对比本地和服务器状态，取最新

  ❌ 原因2: 断线期间的OpponentMoved丢失
  ✅ 解决2: 等待并处理补充消息

  ❌ 原因3: 计时器状态不一致
  ✅ 解决3: 重连后立即同步计时器状态
""")


if __name__ == "__main__":
    run_all_simulations()
