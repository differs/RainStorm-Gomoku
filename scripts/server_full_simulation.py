#!/usr/bin/env python3
"""
Rust 服务端完整逻辑推演脚本
模拟所有方法、参数、状态设置和流程
"""

import time
from dataclasses import dataclass, field
from typing import Dict, List, Optional, Callable, Any
from enum import Enum
from collections import defaultdict
import random


# ==================== 枚举定义 ====================


class Ruleset(Enum):
    FREESTYLE = "freestyle"
    RENJU = "renju"


class PlayerStatus(Enum):
    IDLE = "IDLE"
    IN_QUEUE = "IN_QUEUE"
    IN_GAME = "IN_GAME"
    OFFLINE = "OFFLINE"


class ConnectionStatus(Enum):
    DISCONNECTED = "DISCONNECTED"
    CONNECTING = "CONNECTING"
    READY = "READY"
    ERROR = "ERROR"


class GameStatus(Enum):
    IDLE = "IDLE"
    MATCHMAKING = "MATCHMAKING"
    IN_PROGRESS = "IN_PROGRESS"
    GAME_OVER = "GAME_OVER"


# ==================== 配置类 ====================


@dataclass
class MatchmakingConfig:
    """匹配配置"""

    max_wait_seconds: int = 60
    max_elo_diff: int = 500
    queue_check_interval_ms: int = 500
    elo_expansion_rate: int = 10
    base_elo_diff: int = 100

    def calculate_elo_threshold(self, wait_seconds: int) -> int:
        """计算ELO阈值"""
        dynamic_diff = self.base_elo_diff + (wait_seconds * self.elo_expansion_rate)
        return min(dynamic_diff, self.max_elo_diff)


@dataclass
class GameConfig:
    """游戏配置"""

    disconnect_timeout_seconds: int = 120
    move_timeout_seconds: int = 60


# ==================== 实体类 ====================


@dataclass
class Player:
    """玩家"""

    player_id: str
    elo: int
    ws_sender: Optional[str] = None
    status: PlayerStatus = PlayerStatus.IDLE
    current_room: Optional[str] = None
    country: Optional[str] = None


@dataclass
class MatchmakingPlayer:
    """队列中的玩家"""

    player: Player
    rules: Ruleset
    joined_at: float = field(default_factory=time.time)
    ws_sender: Optional[str] = None

    def wait_seconds(self) -> int:
        return int(time.time() - self.joined_at)


@dataclass
class GameRoom:
    """游戏房间"""

    room_id: str
    rules: Ruleset
    player_black: Player
    player_white: Player
    board: List[int] = field(default_factory=lambda: [0] * 225)
    next_player: Optional[Player] = None
    move_number: int = 0
    status: GameStatus = GameStatus.IDLE


# ==================== 服务类 ====================


class MatchmakingService:
    """
    匹配服务

    主要方法:
    - handle_join_queue(player_id, elo, ws_sender, rules)
    - handle_leave_queue(player_id, rules)
    - process_queue_for_rules(rules)
    - create_room_for_match(player1, player2, rules)
    - notify_match_found(event)
    """

    def __init__(self, config: MatchmakingConfig = None):
        self.config = config or MatchmakingConfig()
        self.queues: Dict[Ruleset, List[MatchmakingPlayer]] = defaultdict(list)
        self.online_players: Dict[str, Player] = {}
        self.subscriptions: Dict[str, str] = {}  # player_id -> ws_sender
        self.match_history: List[Dict] = []
        self.event_log: List[str] = []

    def log(self, msg: str):
        timestamp = time.strftime("%H:%M:%S")
        log_msg = f"[{timestamp}] [Matchmaking] {msg}"
        self.event_log.append(log_msg)
        print(f"  {msg}")

    # ==================== 核心方法 ====================

    def handle_join_queue(
        self, player_id: str, elo: int, ws_sender: str, rules: Ruleset
    ) -> bool:
        """
        处理玩家加入队列

        参数:
            player_id: 玩家ID
            elo: 玩家ELO
            ws_sender: WebSocket发送者标识
            rules: 游戏规则 (freestyle/renju)

        状态变化:
            IDLE -> IN_QUEUE

        返回:
            bool: 是否成功加入
        """
        self.log(
            f"handle_join_queue: player={player_id}, elo={elo}, rules={rules.value}"
        )

        # 1. 检查是否已在队列中
        if rules in self.queues:
            if any(p.player.player_id == player_id for p in self.queues[rules]):
                self.log(f"  ⚠️ 玩家已在队列中，忽略")
                return False

        # 2. 创建玩家和队列记录
        player = Player(player_id=player_id, elo=elo, ws_sender=ws_sender)
        player.status = PlayerStatus.IN_QUEUE

        queue_player = MatchmakingPlayer(
            player=player, rules=rules, ws_sender=ws_sender
        )

        # 3. 加入队列
        self.queues[rules].append(queue_player)
        self.online_players[player_id] = player

        self.log(f"  ✅ 加入队列，队列人数: {len(self.queues[rules])}")

        # 4. 立即尝试匹配
        self.process_queue_for_rules(rules)

        return True

    def handle_leave_queue(self, player_id: str, rules: Ruleset) -> bool:
        """
        处理玩家离开队列

        参数:
            player_id: 玩家ID
            rules: 游戏规则

        状态变化:
            IN_QUEUE -> IDLE
        """
        self.log(f"handle_leave_queue: player={player_id}, rules={rules.value}")

        if rules in self.queues:
            initial_len = len(self.queues[rules])
            self.queues[rules] = [
                p for p in self.queues[rules] if p.player.player_id != player_id
            ]

            if len(self.queues[rules]) < initial_len:
                if player_id in self.online_players:
                    self.online_players[player_id].status = PlayerStatus.IDLE
                self.log(f"  ✅ 离开队列")
                return True

        self.log(f"  ⚠️ 玩家不在队列中")
        return False

    def process_queue_for_rules(self, rules: Ruleset):
        """
        处理指定规则的队列

        流程:
        1. 检查队列人数 >= 2
        2. 按加入时间排序
        3. 遍历玩家，寻找最佳匹配
        4. 创建房间，通知玩家
        5. 从队列移除已匹配玩家

        匹配算法:
        - 计算每个玩家的ELO阈值
        - 寻找ELO差距最小且在阈值内的玩家
        - 优先匹配ELO差距为0的
        """
        self.log(f"process_queue_for_rules: rules={rules.value}")

        queue = self.queues.get(rules, [])

        # 1. 检查人数
        if len(queue) < 2:
            self.log(f"  队列人数不足: {len(queue)} < 2")
            return

        # 2. 排序
        queue.sort(key=lambda p: p.joined_at)
        self.log(f"  队列人数: {len(queue)}")
        for i, p in enumerate(queue):
            self.log(
                f"    [{i}] {p.player.player_id} (ELO:{p.player.elo}, 等待{p.wait_seconds()}秒)"
            )

        # 3. 匹配
        matched_pairs: List[tuple] = []
        matched_indices = set()

        for i in range(len(queue)):
            if i in matched_indices:
                continue

            p1 = queue[i]
            wait_seconds = p1.wait_seconds()
            elo_threshold = self.config.calculate_elo_threshold(wait_seconds)

            self.log(
                f"  尝试匹配 {p1.player.player_id} (ELO:{p1.player.elo}), 等待{wait_seconds}秒, 阈值:{elo_threshold}"
            )

            best_match_idx = None
            best_elo_diff = elo_threshold

            for j in range(i + 1, len(queue)):
                if j in matched_indices:
                    continue

                p2 = queue[j]
                elo_diff = abs(p1.player.elo - p2.player.elo)

                # 匹配条件: 差距 <= 阈值
                if elo_diff <= elo_threshold and elo_diff <= best_elo_diff:
                    best_elo_diff = elo_diff
                    best_match_idx = j

                    if elo_diff == 0:
                        self.log(f"    找到完美匹配ELO差距0")
                        break

            if best_match_idx is not None:
                p2 = queue[best_match_idx]
                matched_indices.add(i)
                matched_indices.add(best_match_idx)
                matched_pairs.append((p1, p2))
                self.log(
                    f"    🎉 匹配成功: {p1.player.player_id} vs {p2.player.player_id}, 差距:{best_elo_diff}"
                )
            else:
                self.log(f"    未找到匹配 (阈值:{elo_threshold})")

        # 4. 移除已匹配
        if matched_pairs:
            indices = sorted(matched_indices, reverse=True)
            for idx in indices:
                queue.pop(idx)
            self.log(f"  移除 {len(matched_pairs)} 对玩家")

            # 5. 创建房间
            for p1, p2 in matched_pairs:
                self.create_room_for_match(p1, p2, rules)

    def create_room_for_match(
        self, p1: MatchmakingPlayer, p2: MatchmakingPlayer, rules: Ruleset
    ) -> GameRoom:
        """
        为匹配的玩家创建房间

        参数:
            p1: 玩家1
            p2: 玩家2
            rules: 游戏规则

        状态变化:
            IN_QUEUE -> IN_GAME

        返回:
            GameRoom: 创建的房间
        """
        room_id = f"room_{int(time.time())}_{random.randint(1000, 9999)}"

        # 随机分配黑白
        if random.random() < 0.5:
            player_black, player_white = p1.player, p2.player
        else:
            player_black, player_white = p2.player, p1.player

        # 更新状态
        p1.player.status = PlayerStatus.IN_GAME
        p1.player.current_room = room_id
        p2.player.status = PlayerStatus.IN_GAME
        p2.player.current_room = room_id

        room = GameRoom(
            room_id=room_id,
            rules=rules,
            player_black=player_black,
            player_white=player_white,
            next_player=player_black,  # 黑先
            status=GameStatus.IN_PROGRESS,
        )

        self.log(f"create_room_for_match: {room_id}")
        self.log(f"  黑: {player_black.player_id} (ELO:{player_black.elo})")
        self.log(f"  白: {player_white.player_id} (ELO:{player_white.elo})")

        # 记录
        self.match_history.append(
            {
                "room_id": room_id,
                "player_black": player_black.player_id,
                "player_white": player_white.player_id,
                "elo_diff": abs(player_black.elo - player_white.elo),
                "timestamp": time.time(),
            }
        )

        # 通知玩家
        self.notify_match_found(room)

        return room

    def notify_match_found(self, room: GameRoom):
        """通知玩家匹配成功"""
        self.log(f"notify_match_found: room={room.room_id}")

        # 通过 WebSocket 发送消息
        for player in [room.player_black, room.player_white]:
            if player.ws_sender:
                self.log(f"  发送 MatchFound 到 {player.player_id}")

    def get_queue_size(self, rules: Ruleset) -> int:
        """获取队列人数"""
        return len(self.queues.get(rules, []))


class RoomService:
    """
    房间服务

    主要方法:
    - handle_make_move(room_id, player_id, row, col)
    - check_move_timeout(room)
    - handle_game_over(room, winner_id, reason)
    """

    def __init__(self, config: GameConfig = None):
        self.config = config or GameConfig()
        self.rooms: Dict[str, GameRoom] = {}
        self.event_log: List[str] = []

    def log(self, msg: str):
        timestamp = time.strftime("%H:%M:%S")
        log_msg = f"[{timestamp}] [Room] {msg}"
        self.event_log.append(log_msg)
        print(f"  {msg}")

    def handle_make_move(
        self, room_id: str, player_id: str, row: int, col: int
    ) -> bool:
        """
        处理落子

        参数:
            room_id: 房间ID
            player_id: 玩家ID
            row: 行 (0-14)
            col: 列 (0-14)

        检查:
        - 玩家是否在房间中
        - 是否轮到该玩家
        - 位置是否有效
        - 游戏是否进行中

        返回:
            bool: 是否成功
        """
        self.log(
            f"handle_make_move: room={room_id}, player={player_id}, pos=({row},{col})"
        )

        room = self.rooms.get(room_id)
        if not room:
            self.log(f"  ❌ 房间不存在")
            return False

        if room.status != GameStatus.IN_PROGRESS:
            self.log(f"  ❌ 游戏未进行中")
            return False

        # 检查是否是轮到该玩家
        if room.next_player.player_id != player_id:
            self.log(f"  ❌ 不是你的回合")
            return False

        # 检查位置
        index = row * 15 + col
        if room.board[index] != 0:
            self.log(f"  ❌ 位置已有棋子")
            return False

        # 落子
        stone = 1 if room.next_player == room.player_black else 2
        room.board[index] = stone
        room.move_number += 1
        room.next_player = (
            room.player_white
            if room.next_player == room.player_black
            else room.player_black
        )

        self.log(f"  ✅ 落子成功, move_number={room.move_number}")

        # 检查是否获胜
        if self.check_win(room, row, col, stone):
            winner = room.player_black if stone == 1 else room.player_white
            self.handle_game_over(room, winner.player_id, "five_in_a_row")

        return True

    def check_win(self, room: GameRoom, row: int, col: int, stone: int) -> bool:
        """检查是否获胜"""
        # 简化实现：检查四个方向
        directions = [(1, 0), (0, 1), (1, 1), (1, -1)]

        for dx, dy in directions:
            count = 1
            # 正方向
            x, y = row + dx, col + dy
            while 0 <= x < 15 and 0 <= y < 15 and room.board[x * 15 + y] == stone:
                count += 1
                x += dx
                y += dy
            # 反方向
            x, y = row - dx, col - dy
            while 0 <= x < 15 and 0 <= y < 15 and room.board[x * 15 + y] == stone:
                count += 1
                x -= dx
                y -= dy

            if count >= 5:
                return True

        return False

    def handle_game_over(self, room: GameRoom, winner_id: str, reason: str):
        """处理游戏结束"""
        self.log(
            f"handle_game_over: room={room.room_id}, winner={winner_id}, reason={reason}"
        )

        room.status = GameStatus.GAME_OVER

        # 更新玩家状态
        for player in [room.player_black, room.player_white]:
            player.status = PlayerStatus.IDLE
            player.current_room = None


# ==================== 完整流程推演 ====================


def run_full_simulation():
    """运行完整流程推演"""
    print("=" * 80)
    print("🎮 Rust 服务端完整逻辑推演")
    print("=" * 80)

    # 初始化
    matchmaking = MatchmakingService()
    room_service = RoomService()

    # 场景1: 单个玩家加入队列
    print("\n" + "=" * 60)
    print("📋 场景1: 玩家A加入队列")
    print("=" * 60)

    matchmaking.handle_join_queue(
        player_id="player_A", elo=1000, ws_sender="ws_A", rules=Ruleset.FREESTYLE
    )

    # 场景2: 第二个玩家加入
    print("\n" + "=" * 60)
    print("📋 场景2: 玩家B加入队列 (ELO差距=202)")
    print("=" * 60)

    matchmaking.handle_join_queue(
        player_id="player_B", elo=798, ws_sender="ws_B", rules=Ruleset.FREESTYLE
    )

    # 检查匹配结果
    if matchmaking.match_history:
        match = matchmaking.match_history[-1]
        print(f"\n🎉 匹配成功!")
        print(f"  房间: {match['room_id']}")
        print(f"  黑: {match['player_black']}")
        print(f"  白: {match['player_white']}")
        print(f"  ELO差距: {match['elo_diff']}")

        # 场景3: 游戏进行
        print("\n" + "=" * 60)
        print("📋 场景3: 游戏进行 - 黑方落子")
        print("=" * 60)

        room_service.handle_make_move(
            room_id=match["room_id"], player_id=match["player_black"], row=7, col=7
        )

        # 场景4: 白方落子
        print("\n" + "=" * 60)
        print("📋 场景4: 游戏进行 - 白方落子")
        print("=" * 60)

        room_service.handle_make_move(
            room_id=match["room_id"], player_id=match["player_white"], row=6, col=6
        )

    # 场景5: ELO差距大的情况
    print("\n" + "=" * 60)
    print("📋 场景5: ELO差距大的情况")
    print("=" * 60)

    matchmaking2 = MatchmakingService()

    # 玩家C (ELO 500)
    matchmaking2.handle_join_queue("player_C", 500, "ws_C", Ruleset.FREESTYLE)

    # 玩家D (ELO 1200, 差距700)
    matchmaking2.handle_join_queue("player_D", 1200, "ws_D", Ruleset.FREESTYLE)

    if matchmaking2.match_history:
        match = matchmaking2.match_history[-1]
        print(f"  匹配成功: 差距 {match['elo_diff']}")
    else:
        print(f"  ❌ 未匹配 (ELO差距太大)")
        print(f"  说明: 需要等待阈值扩展")
        print(f"  等待10秒后阈值=200, 仍然不够")
        print(f"  等待20秒后阈值=300, 仍然不够")
        print(f"  等待40秒后阈值=500, 可以匹配!")

    # 场景6: 多人排队
    print("\n" + "=" * 60)
    print("📋 场景6: 多人排队")
    print("=" * 60)

    matchmaking3 = MatchmakingService()

    players = [
        ("P1", 800),
        ("P2", 850),
        ("P3", 900),
        ("P4", 1200),
        ("P5", 1250),
    ]

    for player_id, elo in players:
        matchmaking3.handle_join_queue(
            player_id, elo, f"ws_{player_id}", Ruleset.FREESTYLE
        )

    print(f"\n匹配结果: {len(matchmaking3.match_history)} 场游戏")

    for i, match in enumerate(matchmaking3.match_history):
        print(
            f"  游戏{i + 1}: {match['player_black']} vs {match['player_white']} (差距:{match['elo_diff']})"
        )


def print_method_summary():
    """打印方法汇总"""
    print("\n" + "=" * 80)
    print("📖 服务端方法汇总")
    print("=" * 80)

    methods = [
        (
            "MatchmakingService",
            [
                (
                    "handle_join_queue",
                    "玩家加入队列",
                    ["player_id", "elo", "ws_sender", "rules"],
                ),
                ("handle_leave_queue", "玩家离开队列", ["player_id", "rules"]),
                ("process_queue_for_rules", "处理队列", ["rules"]),
                ("create_room_for_match", "创建房间", ["player1", "player2", "rules"]),
                ("notify_match_found", "通知匹配成功", ["room"]),
                ("get_queue_size", "获取队列人数", ["rules"]),
            ],
        ),
        (
            "RoomService",
            [
                (
                    "handle_make_move",
                    "处理落子",
                    ["room_id", "player_id", "row", "col"],
                ),
                ("check_win", "检查获胜", ["room", "row", "col", "stone"]),
                ("handle_game_over", "游戏结束", ["room", "winner_id", "reason"]),
            ],
        ),
    ]

    for service_name, method_list in methods:
        print(f"\n📁 {service_name}")
        for method_name, desc, params in method_list:
            print(f"  {method_name}")
            print(f"    描述: {desc}")
            print(f"    参数: {params}")


def print_config_summary():
    """打印配置汇总"""
    print("\n" + "=" * 80)
    print("⚙️ 配置汇总")
    print("=" * 80)

    config = MatchmakingConfig()
    game_config = GameConfig()

    print("\n匹配配置:")
    print(f"  max_wait_seconds: {config.max_wait_seconds}")
    print(f"  max_elo_diff: {config.max_elo_diff}")
    print(f"  queue_check_interval_ms: {config.queue_check_interval_ms}")
    print(f"  elo_expansion_rate: {config.elo_expansion_rate}/秒")
    print(f"  base_elo_diff: {config.base_elo_diff}")

    print("\nELO阈值表:")
    print("-" * 40)
    for wait in [0, 10, 20, 30, 40, 50, 60]:
        threshold = config.calculate_elo_threshold(wait)
        print(f"  等待{wait:2d}秒 -> 阈值: {threshold}")

    print("\n游戏配置:")
    print(f"  disconnect_timeout_seconds: {game_config.disconnect_timeout_seconds}")
    print(f"  move_timeout_seconds: {game_config.move_timeout_seconds}")


def print_state_transitions():
    """打印状态转换"""
    print("\n" + "=" * 80)
    print("🔄 状态转换图")
    print("=" * 80)

    transitions = """
玩家状态:
  IDLE -> IN_QUEUE (加入队列)
  IN_QUEUE -> IN_GAME (匹配成功)
  IN_GAME -> IDLE (游戏结束)
  任意状态 -> OFFLINE (断线)

游戏状态:
  IDLE -> MATCHMAKING (开始匹配)
  MATCHMAKING -> IN_PROGRESS (匹配成功)
  IN_PROGRESS -> GAME_OVER (游戏结束)
  GAME_OVER -> IDLE (重置)

匹配状态 (客户端):
  IDLE -> SEARCHING (发送quick_match)
  SEARCHING -> FOUND (收到MatchFound)
  FOUND -> IN_PROGRESS (收到GameStart)
"""

    print(transitions)


if __name__ == "__main__":
    run_full_simulation()
    print_method_summary()
    print_config_summary()
    print_state_transitions()
