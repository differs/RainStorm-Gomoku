#!/usr/bin/env python3
"""
Rust 服务端匹配逻辑分析器
沙盘推演：分析服务端匹配逻辑，找出可能的卡住原因
"""

import time
from dataclasses import dataclass, field
from typing import Dict, List, Optional, Tuple
from enum import Enum
from collections import defaultdict
import random


class Ruleset(Enum):
    FREESTYLE = "freestyle"
    RENJU = "renju"


class PlayerStatus(Enum):
    IDLE = "idle"
    IN_QUEUE = "in_queue"
    IN_GAME = "in_game"
    OFFLINE = "offline"


@dataclass
class Player:
    """玩家"""

    player_id: str
    elo: int
    country: Optional[str] = None
    status: PlayerStatus = PlayerStatus.IDLE
    joined_at: float = 0.0
    rules: Optional[Ruleset] = None
    tx: Optional[str] = None  # 模拟 WebSocket sender


@dataclass
class MatchmakingConfig:
    """匹配配置"""

    max_wait_seconds: int = 60
    max_elo_diff: int = 500
    queue_check_interval_ms: int = 500
    elo_expansion_rate: int = 10
    base_elo_diff: int = 100

    def calculate_elo_threshold(self, wait_seconds: int) -> int:
        """计算动态ELO阈值"""
        dynamic_diff = self.base_elo_diff + (wait_seconds * self.elo_expansion_rate)
        return min(dynamic_diff, self.max_elo_diff)


class RustMatchmakingSimulator:
    """
    Rust 服务端匹配逻辑模拟器
    复刻 Rust 代码的匹配逻辑
    """

    def __init__(self):
        self.queues: Dict[Ruleset, List[Player]] = defaultdict(list)
        self.online_players: Dict[str, Player] = {}
        self.subscriptions: Dict[str, str] = {}  # player_id -> event_sender
        self.config = MatchmakingConfig()
        self.match_history: List[Dict] = []
        self.event_log: List[str] = []

    def log(self, msg: str):
        timestamp = time.strftime("%H:%M:%S")
        log_msg = f"[{timestamp}] {msg}"
        self.event_log.append(log_msg)
        print(f"  {msg}")

    def join_queue(self, player: Player):
        """玩家加入队列 (Rust: handle_join_queue)"""
        rules = player.rules

        # 检查是否已在队列中
        if rules in self.queues:
            if any(p.player_id == player.player_id for p in self.queues[rules]):
                self.log(f"⚠️ 玩家 {player.player_id} 已在 {rules.value} 队列中")
                return

        player.status = PlayerStatus.IN_QUEUE
        player.joined_at = time.time()
        self.queues[rules].append(player)
        self.online_players[player.player_id] = player

        self.log(
            f"✅ 玩家 {player.player_id} (ELO:{player.elo}) 加入 {rules.value} 队列"
        )
        self.log(f"   队列大小: {len(self.queues[rules])}")

        # 尝试立即匹配
        self.process_queue_for_rules(rules)

    def leave_queue(self, player_id: str, rules: Ruleset):
        """玩家离开队列 (Rust: handle_leave_queue)"""
        if rules in self.queues:
            initial_len = len(self.queues[rules])
            self.queues[rules] = [
                p for p in self.queues[rules] if p.player_id != player_id
            ]
            removed = len(self.queues[rules]) < initial_len

            if removed:
                self.log(f"🚪 玩家 {player_id} 离开 {rules.value} 队列")
                if player_id in self.online_players:
                    self.online_players[player_id].status = PlayerStatus.IDLE

    def process_queue_for_rules(self, rules: Ruleset):
        """处理队列 (Rust: process_queue_for_rules)"""
        queue = self.queues.get(rules, [])
        queue_len = len(queue)

        self.log(f"\n🔍 处理 {rules.value} 队列: {queue_len} 人")

        if queue_len < 2:
            self.log(f"   ❌ 人数不足 (需要2人，当前{queue_len}人)")
            return

        # 按加入时间排序
        queue.sort(key=lambda p: p.joined_at)
        self.log(f"   排序后队列:")
        for i, p in enumerate(queue):
            wait = int(time.time() - p.joined_at)
            self.log(f"     [{i}] {p.player_id} (ELO:{p.elo}, 等待{wait}秒)")

        # 匹配逻辑
        matched_pairs: List[Tuple[Player, Player]] = []
        matched_indices = set()

        for i in range(queue_len):
            if i in matched_indices:
                continue

            player1 = queue[i]
            wait_seconds = int(time.time() - player1.joined_at)
            elo_threshold = self.config.calculate_elo_threshold(wait_seconds)

            self.log(f"\n   尝试匹配玩家 {player1.player_id} (ELO:{player1.elo})")
            self.log(f"   已等待 {wait_seconds} 秒，ELO阈值: {elo_threshold}")

            # 寻找最佳匹配
            best_match_idx = None
            best_elo_diff = elo_threshold

            for j in range(i + 1, queue_len):
                if j in matched_indices:
                    continue

                player2 = queue[j]
                elo_diff = abs(player1.elo - player2.elo)

                if elo_diff <= elo_threshold and elo_diff < best_elo_diff:
                    best_elo_diff = elo_diff
                    best_match_idx = j

                    if elo_diff == 0:
                        self.log(f"   ✅ 找到完美匹配! ELO差值为0")
                        break

            if best_match_idx is not None:
                player2 = queue[best_match_idx]
                matched_indices.add(i)
                matched_indices.add(best_match_idx)
                matched_pairs.append((player1, player2))

                self.log(
                    f"   🎉 匹配成功: {player1.player_id} (ELO:{player1.elo}) vs {player2.player_id} (ELO:{player2.elo})"
                )
                self.log(f"      ELO差值: {best_elo_diff}")
            else:
                self.log(f"   ❌ 未找到匹配 (阈值:{elo_threshold})")

        # 移除已匹配的玩家
        if matched_indices:
            indices = sorted(matched_indices, reverse=True)
            for idx in indices:
                queue.pop(idx)
            self.log(f"\n   移除 {len(matched_pairs)} 对玩家")
            self.log(f"   剩余队列: {len(queue)} 人")

            # 创建房间
            for p1, p2 in matched_pairs:
                self.create_room(p1, p2, rules)
        else:
            self.log(f"\n   ⚠️ 没有找到任何匹配")

    def create_room(self, player1: Player, player2: Player, rules: Ruleset):
        """创建房间 (Rust: create_room_for_match)"""
        room_id = f"room_{int(time.time())}_{random.randint(1000, 9999)}"

        self.log(f"\n🏠 创建房间: {room_id}")
        self.log(f"   规则: {rules.value}")
        self.log(f"   玩家1: {player1.player_id} (ELO:{player1.elo})")
        self.log(f"   玩家2: {player2.player_id} (ELO:{player2.elo})")

        # 更新状态
        player1.status = PlayerStatus.IN_GAME
        player2.status = PlayerStatus.IN_GAME

        # 记录匹配
        self.match_history.append(
            {
                "room_id": room_id,
                "player1": player1.player_id,
                "player2": player2.player_id,
                "elo1": player1.elo,
                "elo2": player2.elo,
                "elo_diff": abs(player1.elo - player2.elo),
                "rules": rules.value,
                "timestamp": time.time(),
            }
        )

    def get_queue_info(self, rules: Ruleset) -> Dict:
        """获取队列信息"""
        queue = self.queues.get(rules, [])
        return {
            "size": len(queue),
            "players": [
                (p.player_id, p.elo, int(time.time() - p.joined_at)) for p in queue
            ],
        }


def simulate_scenario(name: str, players: List[Player], config: Dict = None):
    """模拟特定场景"""
    print("\n" + "=" * 70)
    print(f"📋 场景: {name}")
    print("=" * 70)

    simulator = RustMatchmakingSimulator()
    if config:
        simulator.config = MatchmakingConfig(**config)

    for player in players:
        simulator.join_queue(player)

    return simulator


def run_all_scenarios():
    """运行所有场景"""
    print("=" * 70)
    print("🎮 Rust 服务端匹配逻辑沙盘推演")
    print("=" * 70)

    # 场景1: 正常匹配
    print("\n" + "=" * 70)
    print("📋 场景1: 正常匹配")
    print("=" * 70)

    simulator = RustMatchmakingSimulator()
    players1 = [
        Player("玩家A", 1000, rules=Ruleset.FREESTYLE),
        Player("玩家B", 1050, rules=Ruleset.FREESTYLE),
    ]
    for p in players1:
        simulator.join_queue(p)

    # 场景2: ELO差距大，等待扩展
    print("\n" + "=" * 70)
    print("📋 场景2: ELO差距大，等待扩展")
    print("=" * 70)

    simulator2 = RustMatchmakingSimulator()
    players2 = [
        Player("高ELO", 1500, rules=Ruleset.FREESTYLE),
        Player("低ELO", 500, rules=Ruleset.FREESTYLE),
    ]

    # 玩家1先加入
    simulator2.join_queue(players2[0])
    print(f"\n⏰ 等待5秒，ELO阈值应该扩展...")
    time.sleep(5)

    # 玩家2加入
    simulator2.join_queue(players2[1])

    # 场景3: 多人排队
    print("\n" + "=" * 70)
    print("📋 场景3: 多人排队")
    print("=" * 70)

    simulator3 = RustMatchmakingSimulator()
    players3 = [
        Player("玩家1", 800, rules=Ruleset.FREESTYLE),
        Player("玩家2", 850, rules=Ruleset.FREESTYLE),
        Player("玩家3", 900, rules=Ruleset.FREESTYLE),
        Player("玩家4", 1200, rules=Ruleset.FREESTYLE),
        Player("玩家5", 1250, rules=Ruleset.FREESTYLE),
    ]
    for p in players3:
        simulator3.join_queue(p)

    # 场景4: 不同规则
    print("\n" + "=" * 70)
    print("📋 场景4: 不同规则分开排队")
    print("=" * 70)

    simulator4 = RustMatchmakingSimulator()
    players4 = [
        Player("自由式A", 1000, rules=Ruleset.FREESTYLE),
        Player("自由式B", 1100, rules=Ruleset.FREESTYLE),
        Player("日式A", 1000, rules=Ruleset.RENJU),
        Player("日式B", 1100, rules=Ruleset.RENJU),
    ]
    for p in players4:
        simulator4.join_queue(p)

    # 场景5: 问题复现 - 卡住
    print("\n" + "=" * 70)
    print("📋 场景5: 问题复现 - 卡住")
    print("=" * 70)
    print("""
    问题分析: 客户端发送 quick_match 后卡在 searching

    可能原因:
    1. 玩家加入队列后 process_queue 没有被调用
    2. process_queue 逻辑有问题
    3. WebSocket tx 为 None，消息无法发送
    4. MatchFound 事件没有正确通知客户端
    """)

    simulator5 = RustMatchmakingSimulator()

    # 模拟玩家加入但tx为None
    problem_player = Player("问题玩家", 1000, rules=Ruleset.FREESTYLE, tx=None)
    simulator5.join_queue(problem_player)

    # 添加第二个玩家
    normal_player = Player("正常玩家", 1050, rules=Ruleset.FREESTYLE, tx="sender_123")
    simulator5.join_queue(normal_player)

    # 场景6: ELO 差距阈值分析
    print("\n" + "=" * 70)
    print("📋 场景6: ELO 差距阈值计算")
    print("=" * 70)

    config = MatchmakingConfig()
    print(
        f"\n配置: base_elo_diff={config.base_elo_diff}, max_elo_diff={config.max_elo_diff}"
    )
    print(f"       elo_expansion_rate={config.elo_expansion_rate}/秒")

    print(f"\n等待时间 vs ELO阈值:")
    for wait in [0, 10, 20, 30, 40, 50, 60]:
        threshold = config.calculate_elo_threshold(wait)
        print(f"  {wait:2d}秒 -> 阈值: {threshold}")

    # 总结
    print("\n" + "=" * 70)
    print("📊 问题分析总结")
    print("=" * 70)
    print("""
🔍 可能导致卡住的原因:

1. WebSocket tx 为 None
   - 问题: 玩家加入队列时 tx=None
   - 结果: MatchFound 事件无法发送
   - 检查: 客户端发送 quick_match 时是否有有效的 WebSocket 连接

2. process_queue 没有被调用
   - 问题: handle_join_queue 调用 process_queue_for_rules
   - 检查: 是否有定时器定期调用 process_queue

3. ELO 差距太大
   - 初始阈值: 100 (0秒等待)
   - 最大阈值: 500 (60秒等待)
   - 如果两个玩家 ELO 差距 > 500，即使等待60秒也无法匹配

4. 不同规则分开排队
   - freestyle 和 renju 是分开的队列
   - 确保双方选择相同的规则

🔧 解决方案:

1. 检查客户端 WebSocket 连接状态
2. 增加 ELO 阈值或等待时间
3. 确保双方选择相同的游戏规则
4. 检查服务端日志中的 [Matchmaking] 调试信息
""")


if __name__ == "__main__":
    run_all_scenarios()
