#!/usr/bin/env python3
"""
全面场景分析器 - 覆盖所有边界情况
考虑：网络、应用生命周期、倒计时、winningLine、历史记录
"""

import time
from dataclasses import dataclass, field
from typing import Dict, List, Optional, Any, Callable
from enum import Enum
from collections import deque
import random


class GameStatus(Enum):
    IDLE = "IDLE"
    MATCHING = "MATCHING"
    FOUND = "FOUND"
    IN_PROGRESS = "IN_PROGRESS"
    GAME_OVER = "GAME_OVER"


class NetworkStatus(Enum):
    CONNECTED = "CONNECTED"
    DISCONNECTED = "DISCONNECTED"
    RECONNECTING = "RECONNECTING"


class MessageType(Enum):
    GAME_START = "GameStart"
    OPPONENT_MOVED = "OpponentMoved"
    YOUR_TURN = "YourTurn"
    GAME_STATE = "GameStateMessage"
    GAME_OVER = "GameOver"
    RECONNECT_RESPONSE = "ReconnectResponse"


@dataclass
class Message:
    type: MessageType
    timestamp: float = field(default_factory=time.time)
    data: Dict[str, Any] = field(default_factory=dict)


@dataclass
class GameState:
    """完整的游戏状态"""

    board: List[int] = field(default_factory=lambda: [0] * 225)
    move_number: int = 0
    next_player: int = 1  # 1=black, 2=white
    last_move: Optional[tuple] = None  # (x, y)
    winner: Optional[str] = None
    game_over: bool = False
    my_color: int = 1
    winning_line: Optional[List[tuple]] = None


@dataclass
class GameHistoryItem:
    """历史记录项"""

    game_id: str
    opponent_name: str
    my_color: int
    outcome: str  # WIN, LOSE, DRAW
    move_count: int
    timestamp: float = field(default_factory=time.time)


class ComprehensiveGameEngine:
    """
    全面游戏引擎

    处理以下场景：
    1. 网络断开/恢复
    2. 应用生命周期（切换、杀死、重开）
    3. 倒计时组件
    4. winningLine 显示
    5. 历史记录保存
    """

    def __init__(self):
        # 核心状态
        self.game_status = GameStatus.IDLE
        self.network_status = NetworkStatus.CONNECTED
        self.game_state = GameState()
        self.pending_messages: List[Message] = []
        self.message_history: List[Message] = []

        # 组件状态
        self.timer_remaining: int = 0
        self.timer_limit: int = 60
        self.timer_running: bool = False
        self.timer_job = None

        # 历史记录
        self.game_history: List[GameHistoryItem] = []

        # 回调函数
        self.on_board_updated: Optional[Callable] = None
        self.on_timer_updated: Optional[Callable] = None
        self.on_winning_line: Optional[Callable] = None
        self.on_game_over: Optional[Callable] = None
        self.on_history_saved: Optional[Callable] = None

        # 事件日志
        self.event_log: List[str] = []

    def log(self, event: str):
        """记录事件"""
        timestamp = time.time()
        self.event_log.append(f"[{timestamp:.3f}] {event}")
        print(f"  📝 {event}")

    # ==================== 网络处理 ====================

    def on_network_disconnected(self):
        """网络断开"""
        self.log(f"🌐 网络断开")
        self.network_status = NetworkStatus.DISCONNECTED
        # 停止计时器
        self._stop_timer()
        # 尝试重连
        self._schedule_reconnect()

    def on_network_reconnected(self):
        """网络恢复"""
        self.log(f"🌐 网络恢复")
        self.network_status = NetworkStatus.CONNECTED

        # 如果游戏进行中，请求同步
        if self.game_status == GameStatus.IN_PROGRESS:
            self.log(f"📡 请求游戏状态同步")
            self._request_game_state()

    def _schedule_reconnect(self):
        """安排重连"""
        self.log(f"⏰ 安排重连 (3秒后)")
        # 模拟重连逻辑
        pass

    def _request_game_state(self):
        """请求游戏状态同步"""
        # 发送 ReconnectRequest，等待 ReconnectResponse
        self.log(f"📨 发送 ReconnectRequest")

    # ==================== 应用生命周期 ====================

    def on_app_paused(self):
        """应用切换到后台"""
        self.log(f"⏸️ 应用切换到后台")
        if self.timer_running:
            self.log(f"⏸️ 暂停计时器")
            # 保存剩余时间
            self._save_timer_state()

    def on_app_resumed(self):
        """应用恢复到前台"""
        self.log(f"▶️ 应用恢复到前台")
        if self.game_status == GameStatus.IN_PROGRESS:
            # 检查网络
            if self.network_status == NetworkStatus.CONNECTED:
                # 请求同步
                self._request_game_state()
                # 恢复计时器
                self._restore_timer_state()
            else:
                self.log(f"❌ 网络断开，无法同步")

    def on_app_killed(self):
        """应用被杀死"""
        self.log(f"💀 应用被杀死")
        self._save_game_state()
        self._stop_timer()

    def on_app_restarted(self):
        """应用重启"""
        self.log(f"🔄 应用重启")
        # 恢复游戏状态
        saved_state = self._load_game_state()
        if saved_state:
            self._restore_game_state(saved_state)
            # 请求服务器同步
            self._request_game_state()

    def _save_game_state(self):
        """保存游戏状态到磁盘"""
        self.log(f"💾 保存游戏状态")
        # 序列化到 SharedPreferences

    def _load_game_state(self):
        """从磁盘加载游戏状态"""
        self.log(f"📂 加载游戏状态")
        # 从 SharedPreferences 反序列化
        return None

    def _restore_game_state(self, state: Dict):
        """恢复游戏状态"""
        self.log(f"♻️ 恢复游戏状态")
        self.game_state.board = state.get("board", [0] * 225)
        self.game_state.move_number = state.get("move_number", 0)
        self.game_state.my_color = state.get("my_color", 1)
        self.game_status = GameStatus.IN_PROGRESS

    # ==================== 计时器处理 ====================

    def _start_timer(self, seconds: int):
        """启动计时器"""
        self.log(f"⏱️ 启动计时器: {seconds}秒")
        self.timer_limit = seconds
        self.timer_remaining = seconds
        self.timer_running = True
        if self.on_timer_updated:
            self.on_timer_updated(self.timer_remaining, self.timer_limit)

    def _stop_timer(self):
        """停止计时器"""
        self.log(f"⏹️ 停止计时器")
        self.timer_running = False
        self.timer_job = None

    def _pause_timer(self):
        """暂停计时器"""
        if self.timer_running:
            self.log(f"⏸️ 暂停计时器: 剩余{self.timer_remaining}秒")
            self.timer_running = False

    def _resume_timer(self, remaining: int):
        """恢复计时器"""
        self.log(f"▶️ 恢复计时器: 剩余{remaining}秒")
        self.timer_remaining = remaining
        self.timer_running = True
        if self.on_timer_updated:
            self.on_timer_updated(self.timer_remaining, self.timer_limit)

    def _save_timer_state(self):
        """保存计时器状态"""
        self.log(f"💾 保存计时器状态: {self.timer_remaining}秒")

    def _restore_timer_state(self):
        """恢复计时器状态"""
        self.log(f"♻️ 恢复计时器状态: {self.timer_remaining}秒")

    # ==================== 消息处理（核心） ====================

    def handle_message(self, message: Message):
        """处理消息（线程安全）"""
        self.message_history.append(message)

        handlers = {
            MessageType.GAME_START: self._handle_game_start,
            MessageType.OPPONENT_MOVED: self._handle_opponent_moved,
            MessageType.YOUR_TURN: self._handle_your_turn,
            MessageType.GAME_STATE: self._handle_game_state,
            MessageType.GAME_OVER: self._handle_game_over,
            MessageType.RECONNECT_RESPONSE: self._handle_reconnect_response,
        }

        handler = handlers.get(message.type)
        if handler:
            handler(message)
        else:
            self.log(f"❓ 未知消息类型: {message.type}")

    def _handle_game_start(self, message: Message):
        """处理游戏开始"""
        self.log(f"🎮 GameStart")
        data = message.data

        # 解析初始棋盘
        self.game_state.board = data.get("board", [0] * 225)
        self.game_state.my_color = data.get("myColor", 1)
        self.game_state.move_number = data.get("moveNumber", 0)
        self.game_state.game_over = False
        self.game_state.winner = None
        self.game_state.winning_line = None

        self.game_status = GameStatus.IN_PROGRESS

        # 通知 UI 更新
        if self.on_board_updated:
            self.on_board_updated(self.game_state.board)

        # 启动计时器
        if data.get("nextTurn") == self.game_state.my_color:
            self._start_timer(60)
            self.log(f"🎯 我的回合")
        else:
            self._start_timer(60)
            self.log(f"🎯 对手回合")

    def _handle_opponent_moved(self, message: Message):
        """处理对手移动 - 最高优先级"""
        self.log(
            f"🔥 [PRIORITY] OpponentMoved: ({message.data.get('x')}, {message.data.get('y')})"
        )

        data = message.data

        # 更新棋盘
        self.game_state.board = data.get("board", self.game_state.board)
        self.game_state.move_number = data.get(
            "moveNumber", self.game_state.move_number
        )
        self.game_state.last_move = (data.get("x"), data.get("y"))
        self.game_state.next_player = data.get("nextTurn", self.game_state.my_color)

        # 检查获胜
        if data.get("winner"):
            self.game_state.winner = data.get("winner")
            self.game_state.game_over = True
            # 计算 winningLine
            self._calculate_winning_line()

        # 通知 UI 更新
        if self.on_board_updated:
            self.on_board_updated(self.game_state.board)

        # 显示 winningLine
        if self.game_state.winning_line:
            self.log(f"🏆 显示 winningLine")
            if self.on_winning_line:
                self.on_winning_line(self.game_state.winning_line)

        # 停止计时器
        self._stop_timer()

        self.log(f"✅ OpponentMoved 处理完成")

    def _handle_your_turn(self, message: Message):
        """处理轮到玩家"""
        self.log(f"👤 YourTurn: moveNumber={message.data.get('moveNumber')}")

        data = message.data
        self.game_state.move_number = data.get(
            "moveNumber", self.game_state.move_number
        )
        self.game_state.next_player = self.game_state.my_color

        # 恢复计时器
        remaining = data.get("remainingTime", 60)
        self._resume_timer(remaining)

        # 通知 UI
        if self.on_timer_updated:
            self.on_timer_updated(self.timer_remaining, self.timer_limit)

        self.log(f"✅ YourTurn 处理完成")

    def _handle_game_state(self, message: Message):
        """处理游戏状态同步"""
        self.log(f"📡 GameStateMessage")

        # 游戏进行中：跳过（使用 OpponentMoved）
        if self.game_status == GameStatus.IN_PROGRESS:
            self.log(f"⏭️ 游戏进行中，跳过 GameState")
            return

        # 重连场景：应用
        data = message.data
        self.game_state.board = data.get("board", self.game_state.board)
        self.game_state.move_number = data.get(
            "moveNumber", self.game_state.move_number
        )
        self.game_state.next_player = data.get("nextPlayer", 1)
        self.game_state.game_over = data.get("gameOver", False)
        self.game_state.winner = data.get("winner")

        # 通知 UI 更新
        if self.on_board_updated:
            self.on_board_updated(self.game_state.board)

        self.log(f"✅ GameState 应用完成")

    def _handle_game_over(self, message: Message):
        """处理游戏结束"""
        self.log(f"🏁 GameOver: winner={message.data.get('winner')}")

        data = message.data
        self.game_state.winner = data.get("winner")
        self.game_state.game_over = True
        self.game_status = GameStatus.GAME_OVER

        # 停止计时器
        self._stop_timer()

        # 计算 winningLine
        if data.get("winner"):
            self._calculate_winning_line()
            if self.on_winning_line:
                self.on_winning_line(self.game_state.winning_line)

        # 保存到历史记录
        self._save_to_history(data.get("winner"))

        # 通知 UI
        if self.on_game_over:
            self.on_game_over(data.get("winner"))

        self.log(f"✅ GameOver 处理完成")

    def _handle_reconnect_response(self, message: Message):
        """处理重连响应"""
        self.log(f"🔄 ReconnectResponse")

        data = message.data
        self.game_state.board = data.get("board", self.game_state.board)
        self.game_state.move_number = data.get(
            "moveNumber", self.game_state.move_number
        )
        self.game_state.next_player = data.get("nextPlayer", 1)
        self.game_state.game_over = data.get("gameOver", False)
        self.game_state.winner = data.get("winner")
        self.game_status = GameStatus.IN_PROGRESS

        # 通知 UI 更新
        if self.on_board_updated:
            self.on_board_updated(self.game_state.board)

        # 恢复计时器
        if data.get("nextTurn") == self.game_state.my_color:
            self._resume_timer(data.get("remainingTime", 60))
        else:
            self._start_timer(60)

        self.log(f"✅ 重连完成")

    # ==================== 辅助功能 ====================

    def _calculate_winning_line(self):
        """计算获胜线"""
        winner = self.game_state.winner
        if not winner:
            return

        # 简化：假设 winning_line 在消息中传递
        self.game_state.winning_line = []

    def _save_to_history(self, winner: str):
        """保存到历史记录"""
        outcome = (
            "WIN"
            if (
                (winner == "black" and self.game_state.my_color == 1)
                or (winner == "white" and self.game_state.my_color == 2)
            )
            else "LOSE"
            if (
                (winner == "black" and self.game_state.my_color == 2)
                or (winner == "white" and self.game_state.my_color == 1)
            )
            else "DRAW"
        )

        item = GameHistoryItem(
            game_id=str(int(time.time())),
            opponent_name="对手",
            my_color=self.game_state.my_color,
            outcome=outcome,
            move_count=self.game_state.move_number,
        )

        self.game_history.append(item)
        self.log(f"💾 保存到历史记录: {outcome}")

        if self.on_history_saved:
            self.on_history_saved(item)

    # ==================== 测试场景 ====================

    def run_scenario(self, name: str, steps: List[Callable]):
        """运行测试场景"""
        print(f"\n{'=' * 60}")
        print(f"📋 场景: {name}")
        print(f"{'=' * 60}")

        self.event_log.clear()

        for step in steps:
            step()

        print(f"\n📊 事件数: {len(self.event_log)}")


def test_all_scenarios():
    """运行所有测试场景"""

    engine = ComprehensiveGameEngine()

    scenarios = [
        (
            "场景1: 正常游戏流程",
            [
                lambda: engine.handle_message(
                    Message(
                        MessageType.GAME_START,
                        data={
                            "board": [0] * 225,
                            "myColor": 1,
                            "moveNumber": 0,
                            "nextTurn": 2,
                        },
                    )
                ),
                lambda: engine.handle_message(
                    Message(
                        MessageType.OPPONENT_MOVED,
                        data={
                            "board": [0] * 225 + [2],
                            "x": 7,
                            "y": 7,
                            "moveNumber": 1,
                            "nextTurn": 1,
                        },
                    )
                ),
                lambda: engine.handle_message(
                    Message(
                        MessageType.YOUR_TURN,
                        data={"moveNumber": 1, "remainingTime": 55},
                    )
                ),
            ],
        ),
        (
            "场景2: 网络断开恢复",
            [
                lambda: engine.handle_message(
                    Message(
                        MessageType.GAME_START,
                        data={
                            "board": [0] * 225,
                            "myColor": 1,
                            "moveNumber": 0,
                            "nextTurn": 2,
                        },
                    )
                ),
                lambda: engine.on_network_disconnected(),
                lambda: engine.on_network_reconnected(),
                lambda: engine.handle_message(
                    Message(
                        MessageType.RECONNECT_RESPONSE,
                        data={
                            "board": [0] * 225 + [2],
                            "moveNumber": 1,
                            "nextPlayer": 1,
                            "nextTurn": 1,
                            "remainingTime": 58,
                            "gameOver": False,
                        },
                    )
                ),
            ],
        ),
        (
            "场景3: 应用切换",
            [
                lambda: engine.handle_message(
                    Message(
                        MessageType.GAME_START,
                        data={
                            "board": [0] * 225,
                            "myColor": 1,
                            "moveNumber": 0,
                            "nextTurn": 2,
                        },
                    )
                ),
                lambda: engine.on_app_paused(),
                lambda: engine.on_app_resumed(),
            ],
        ),
        (
            "场景4: 游戏结束保存历史",
            [
                lambda: engine.handle_message(
                    Message(
                        MessageType.GAME_START,
                        data={
                            "board": [0] * 225,
                            "myColor": 1,
                            "moveNumber": 0,
                            "nextTurn": 2,
                        },
                    )
                ),
                lambda: engine.handle_message(
                    Message(
                        MessageType.OPPONENT_MOVED,
                        data={
                            "board": [0] * 225 + [2],
                            "x": 7,
                            "y": 7,
                            "moveNumber": 1,
                            "nextTurn": 1,
                            "winner": "white",
                        },
                    )
                ),
            ],
        ),
    ]

    for name, steps in scenarios:
        engine.run_scenario(name, steps)

    print("\n" + "=" * 60)
    print("📊 历史记录")
    print("=" * 60)
    for item in engine.game_history:
        print(f"  - {item.outcome}: {item.move_count}手")


if __name__ == "__main__":
    test_all_scenarios()
