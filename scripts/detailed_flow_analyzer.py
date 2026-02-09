#!/usr/bin/env python3
"""
Detailed Network Game Flow Analyzer
深入分析网络对战的消息流和同步问题
"""

import os
import re
from dataclasses import dataclass, field
from pathlib import Path
from typing import Dict, List, Set, Tuple, Optional


@dataclass
class FlowStep:
    """流程步骤"""

    step: str
    trigger: str  # 触发条件
    action: str  # 执行的操作
    next_step: str  # 下一步
    state_updates: List[str] = field(default_factory=list)


class DetailedFlowAnalyzer:
    """详细流程分析器"""

    def __init__(self, base_path: str):
        self.base_path = Path(base_path)
        self.flow_steps: List[FlowStep] = []
        self.issues: List[Dict] = []

    def analyze_game_start_flow(self):
        """分析 GameStart 流程"""
        print("\n" + "=" * 80)
        print("📐 GameStart 流程详细分析")
        print("=" * 80)

        flow = [
            FlowStep(
                step="1. MatchFound",
                trigger="服务器发送 MatchFound",
                action="""
                1. 创建 GameRoom 基础信息
                2. 设置 playerBlack/playerWhite
                3. myColor = yourColor
                4. opponentId = opponent_id
                """,
                next_step="2. 等待 GameStart",
                state_updates=["currentGame = GameRoom", "gameStatus = IDLE"],
            ),
            FlowStep(
                step="2. GameStart",
                trigger="服务器发送 GameStart",
                action="""
                1. 解析 board (List<Int>)
                2. 创建 Board 对象
                3. 更新 currentGame.board
                4. 更新 myColor, nextPlayer
                5. 设置 status = FOUND
                6. 启动计时器
                """,
                next_step="3. 导航到游戏",
                state_updates=[
                    "board = Board.fromFlatList()",
                    "status = FOUND",
                    "startTurnTimer",
                ],
            ),
            FlowStep(
                step="3. OpponentMoved",
                trigger="服务器发送 OpponentMoved",
                action="""
                1. 解析 moved.board
                2. 创建新 Board
                3. 更新 board
                4. 更新 moveNumbers
                5. 更新 lastMovesHistory
                6. 等待 YourTurn
                """,
                next_step="4. YourTurn",
                state_updates=[
                    "board = moved.board",
                    "moveNumbers[point] = moveNumber",
                ],
            ),
            FlowStep(
                step="4. YourTurn",
                trigger="服务器发送 YourTurn",
                action="""
                1. 解析 turn.board (完整的棋盘)
                2. 更新 nextPlayer = yourColor
                3. 更新 moveNumber
                4. 启动计时器
                """,
                next_step="5. 我落子",
                state_updates=["nextPlayer = WHITE/BLACK", "startTurnTimer"],
            ),
        ]

        self.flow_steps = flow

        for step in flow:
            print(f"\n📍 {step.step}")
            print(f"   触发: {step.trigger}")
            print(f"   操作: {step.action}")
            print(f"   下一步: {step.next_step}")
            print(f"   状态更新: {', '.join(step.state_updates)}")

    def identify_race_conditions(self):
        """识别竞态条件"""
        print("\n" + "=" * 80)
        print("⚠️ 竞态条件分析")
        print("=" * 80)

        issues = [
            {
                "location": "GameStateMessage vs OpponentMoved",
                "description": "两个消息都可能更新 board，但顺序不确定",
                "risk": "HIGH",
                "solution": "确保 GameState 只在恢复时使用，正常游戏使用 OpponentMoved",
            },
            {
                "location": "YourTurn 和 OpponentMoved",
                "description": "如果几乎同时到达，可能导致状态不一致",
                "risk": "MEDIUM",
                "solution": "使用 AtomicReference 或确保顺序处理",
            },
            {
                "location": "makeMove 本地更新 vs 服务器确认",
                "description": "本地立即更新棋盘，但服务器可能拒绝",
                "risk": "MEDIUM",
                "solution": "考虑使用临时状态或回滚机制",
            },
            {
                "location": "计时器启动/停止",
                "description": "多个地方调用 startTurnTimer/stopTurnTimer",
                "risk": "MEDIUM",
                "solution": "使用 try-finally 确保配对",
            },
        ]

        for issue in issues:
            print(f"\n📍 {issue['location']}")
            print(f"   描述: {issue['description']}")
            print(f"   风险: {issue['risk']}")
            print(f"   解决: {issue['solution']}")

        self.issues = issues

    def analyze_state_consistency(self):
        """分析状态一致性"""
        print("\n" + "=" * 80)
        print("🔄 状态一致性分析")
        print("=" * 80)

        state_groups = {
            "GameRoom 核心状态": [
                "board",
                "myColor",
                "nextPlayer",
                "moveNumber",
                "lastMove",
                "moveNumbers",
            ],
            "游戏结果状态": [
                "outcome",
                "winningLine",
                "finalEloChanges",
            ],
            "计时器状态": [
                "turnTimeRemaining",
                "turnTimeLimit",
                "isMyTurnTimer",
            ],
            "匹配状态": [
                "matchmakingState.status",
                "gameStatus",
            ],
        }

        for group_name, states in state_groups.items():
            print(f"\n📦 {group_name}")
            for state in states:
                print(f"   - {state}")

        print("\n\n🔍 潜在不一致场景:")
        scenarios = [
            (
                "恢复游戏",
                "ReconnectResponse → GameStartState",
                [
                    "currentGame.board 应该从服务器同步",
                    "moveNumbers 应该重新计算",
                    "计时器状态应该根据服务器时间设置",
                    "winningLine 应该显示",
                ],
            ),
            (
                "正常游戏",
                "OpponentMoved → YourTurn",
                [
                    "OpponentMoved 更新 board 和 moveNumbers",
                    "YourTurn 更新 nextPlayer 和 moveNumber",
                    "两个消息应该按顺序到达",
                ],
            ),
            (
                "游戏结束",
                "OpponentMoved winner / GameOver",
                ["应该停止计时器", "应该显示 winningLine", "应该设置 outcome"],
            ),
        ]

        for scenario_name, trigger, checks in scenarios:
            print(f"\n📍 场景: {scenario_name}")
            print(f"   触发: {trigger}")
            for check in checks:
                print(f"   ✅ {check}")

    def generate_recommendations(self):
        """生成优化建议"""
        print("\n" + "=" * 80)
        print("💡 优化建议")
        print("=" * 80)

        recommendations = [
            {
                "priority": "HIGH",
                "title": "统一消息处理顺序",
                "description": "确保 GameState 只在恢复时使用，正常游戏使用 OpponentMoved",
                "action": "在 GameStateMessage handler 中添加判断：如果 gameStatus 是 IN_PROGRESS，则跳过处理",
            },
            {
                "priority": "HIGH",
                "title": "确保 OpponentMoved 消息能正确显示棋子",
                "description": "检查 board 解析是否正确，moveNumbers 是否更新",
                "action": "在 OpponentMoved handler 中添加调试日志，打印 board 内容",
            },
            {
                "priority": "MEDIUM",
                "title": "使用原子操作保护状态更新",
                "description": "对 currentGame 的更新使用原子操作防止竞态",
                "action": "考虑使用 MutableStateFlow 的 update 方法",
            },
            {
                "priority": "MEDIUM",
                "title": "计时器配对检查",
                "description": "确保每次 startTurnTimer 都有对应的 stopTurnTimer",
                "action": "在 startTurnTimer 开始时记录日志，在 stopTurnTimer 时验证",
            },
            {
                "priority": "LOW",
                "title": "添加状态同步验证",
                "description": "在关键状态更新后验证一致性",
                "action": "添加断言或日志检查关键状态的一致性",
            },
        ]

        for rec in recommendations:
            print(f"\n[{rec['priority']}] {rec['title']}")
            print(f"   描述: {rec['description']}")
            print(f"   操作: {rec['action']}")

    def run(self):
        """运行完整分析"""
        self.analyze_game_start_flow()
        self.identify_race_conditions()
        self.analyze_state_consistency()
        self.generate_recommendations()

        print("\n" + "=" * 80)
        print("✅ 分析完成")
        print("=" * 80)


def main():
    import argparse

    parser = argparse.ArgumentParser(description="Detailed Network Game Flow Analyzer")
    parser.add_argument(
        "path", nargs="?", default="/home/de/works/rainstorm", help="Path to analyze"
    )

    args = parser.parse_args()

    analyzer = DetailedFlowAnalyzer(args.path)
    analyzer.run()


if __name__ == "__main__":
    main()
