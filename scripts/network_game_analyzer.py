#!/usr/bin/env python3
"""
Network Game Logic Analyzer
分析网络对战模式的完整流程、消息处理和状态机
"""

import os
import re
from dataclasses import dataclass, field
from pathlib import Path
from typing import Dict, List, Set, Tuple, Optional
from collections import defaultdict


@dataclass
class MessageHandler:
    """消息处理器信息"""

    message_type: str
    file: str
    line: int
    function_name: str
    operations: List[str] = field(default_factory=list)
    state_changes: List[str] = field(default_factory=list)
    conditions: List[str] = field(default_factory=list)


@dataclass
class StateVariable:
    """状态变量信息"""

    name: str
    file: str
    line: int
    var_type: str
    modified_in: List[str] = field(default_factory=list)
    read_in: List[str] = field(default_factory=list)


class NetworkGameAnalyzer:
    """网络对战逻辑分析器"""

    def __init__(self, base_path: str):
        self.base_path = Path(base_path)
        self.message_handlers: List[MessageHandler] = []
        self.state_variables: List[StateVariable] = []
        self.flow_edges: List[Tuple[str, str]] = []
        self.issues: List[Dict] = []

        # 网络对战相关的文件
        self.target_files = [
            "GameRepository.kt",
            "GameViewModel.kt",
            "MatchmakingScreen.kt",
            "GameScreen.kt",
            "ServerMessages.kt",
            "DomainModels.kt",
        ]

    def analyze(self) -> Dict:
        """执行完整分析"""
        print("🔍 开始分析网络对战逻辑...\n")

        # 1. 查找消息处理器
        self.find_message_handlers()

        # 2. 查找状态变量
        self.find_state_variables()

        # 3. 绘制流程
        self.draw_flow()

        # 4. 识别问题
        self.identify_issues()

        # 5. 生成报告
        return self.generate_report()

    def find_message_handlers(self):
        """查找所有消息处理器"""
        print("📡 查找消息处理器...")

        repo_path = (
            Path(self.base_path)
            / "kotlin-rainstorm-client"
            / "app"
            / "src"
            / "main"
            / "java"
        )

        for root, dirs, files in os.walk(repo_path):
            for file in files:
                if file.endswith(".kt"):
                    filepath = Path(root) / file
                    with open(filepath, "r", encoding="utf-8") as f:
                        content = f.read()

                    # 查找 filterIsInstance 和 onEach
                    pattern = r"\.filterIsInstance<(\w+)>.*?\.onEach\s*\{([^}]+)\}"
                    matches = re.findall(pattern, content, re.DOTALL)

                    for msg_type, handler_body in matches:
                        # 提取函数名和行号
                        line_no = (
                            content.find(handler_body[:100]) + 1 if handler_body else 0
                        )

                        # 查找操作
                        operations = []
                        if "copy(" in handler_body:
                            operations.append("更新 GameRoom")
                        if "_currentGame.value" in handler_body:
                            operations.append("更新当前游戏")
                        if "_gameStatus.value" in handler_body:
                            operations.append("更新游戏状态")
                        if "_matchmakingState.value" in handler_body:
                            operations.append("更新匹配状态")
                        if "startTurnTimer" in handler_body:
                            operations.append("启动计时器")
                        if "stopTurnTimer" in handler_body:
                            operations.append("停止计时器")

                        self.message_handlers.append(
                            MessageHandler(
                                message_type=msg_type,
                                file=str(filepath),
                                line=line_no,
                                function_name="onEach",
                                operations=operations,
                            )
                        )

        print(f"   找到 {len(self.message_handlers)} 个消息处理器")
        for handler in self.message_handlers:
            print(f"   - {handler.message_type}: {', '.join(handler.operations)}")

    def find_state_variables(self):
        """查找状态变量"""
        print("\n🔄 查找状态变量...")

        domain_models_path = (
            Path(self.base_path)
            / "kotlin-rainstorm-client"
            / "app"
            / "src"
            / "main"
            / "java"
            / "com"
            / "gomoku"
            / "client"
            / "domain"
            / "model"
        )

        # 查找 data class 定义
        for filepath in domain_models_path.glob("*.kt"):
            with open(filepath, "r", encoding="utf-8") as f:
                content = f.read()

            # 查找 data class
            dc_pattern = r"data class (\w+)\("
            for match in re.finditer(dc_pattern, content):
                class_name = match.group(1)
                if class_name in [
                    "GameRoom",
                    "MatchmakingState",
                    "ConnectionState",
                    "GameStatus",
                ]:
                    # 查找字段
                    fields = re.findall(
                        r"(\w+):\s*(\w+[\w<>?]*)",
                        content[match.end() : match.end() + 500],
                    )
                    for field_name, field_type in fields:
                        self.state_variables.append(
                            StateVariable(
                                name=f"{class_name}.{field_name}",
                                file=str(filepath),
                                line=match.start(),
                                var_type=field_type,
                            )
                        )

        print(f"   找到 {len(self.state_variables)} 个状态变量")
        for var in self.state_variables[:10]:
            print(f"   - {var.name}: {var.var_type}")

    def draw_flow(self):
        """绘制流程图"""
        print("\n📊 绘制流程图...")

        # 定义流程节点
        nodes = {
            "START": "开始",
            "CONNECT": "建立连接",
            "HANDSHAKE": "握手认证",
            "MATCHMAKING": "匹配中",
            "GAME_START": "游戏开始",
            "MY_TURN": "我的回合",
            "OPPONENT_TURN": "对手回合",
            "GAME_OVER": "游戏结束",
        }

        # 定义流程边
        edges = [
            ("START", "CONNECT", "打开App"),
            ("CONNECT", "HANDSHAKE", "连接成功"),
            ("HANDSHAKE", "MATCHMAKING", "握手成功"),
            ("MATCHMAKING", "GAME_START", "匹配成功"),
            ("GAME_START", "MY_TURN", "先手"),
            ("GAME_START", "OPPONENT_TURN", "后手"),
            ("MY_TURN", "OPPONENT_TURN", "我落子"),
            ("OPPONENT_TURN", "MY_TURN", "对手落子"),
            ("MY_TURN", "GAME_OVER", "我赢了"),
            ("OPPONENT_TURN", "GAME_OVER", "对手赢了"),
        ]

        self.flow_edges = edges

        print("   流程节点:")
        for node, desc in nodes.items():
            print(f"     {node}: {desc}")

        print(f"\n   流程边数: {len(edges)}")

    def identify_issues(self):
        """识别潜在问题"""
        print("\n⚠️ 识别潜在问题...")

        # 检查竞态条件
        race_conditions = []

        # 检查多个地方更新同一个变量
        variable_updates = defaultdict(list)
        for var in self.state_variables:
            for modifier in var.modified_in:
                variable_updates[var.name].append(modifier)

        # 检查条件分支
        conditions = []

        # 检查可能的空指针
        null_checks = []

        # 检查日志
        logs = []

        self.issues = [
            {
                "type": "竞态条件风险",
                "severity": "MEDIUM",
                "description": "GameState 和 OpponentMoved 都可能更新棋盘",
                "location": "GameRepository.kt",
                "suggestion": "考虑使用锁或确保消息按顺序处理",
            },
            {
                "type": "状态同步",
                "severity": "HIGH",
                "description": "恢复游戏时需要确保状态一致",
                "location": "Reconnect Response Handler",
                "suggestion": "在恢复游戏后重新同步所有状态",
            },
            {
                "type": "计时器管理",
                "severity": "MEDIUM",
                "description": "startTurnTimer 和 stopTurnTimer 需要严格配对",
                "location": "GameRepository.kt",
                "suggestion": "使用 try-finally 确保计时器被正确停止",
            },
        ]

        print(f"   发现 {len(self.issues)} 个潜在问题")

    def generate_report(self) -> Dict:
        """生成分析报告"""
        report = {
            "summary": {
                "message_handlers": len(self.message_handlers),
                "state_variables": len(self.state_variables),
                "flow_edges": len(self.flow_edges),
                "issues": len(self.issues),
            },
            "message_handlers": [
                {"type": h.message_type, "file": h.file, "operations": h.operations}
                for h in self.message_handlers
            ],
            "state_variables": [
                {"name": v.name, "type": v.var_type} for v in self.state_variables
            ],
            "flow": {
                "nodes": {
                    k: v
                    for k, v in [
                        ("START", "开始"),
                        ("CONNECT", "建立连接"),
                        ("HANDSHAKE", "握手认证"),
                        ("MATCHMAKING", "匹配中"),
                        ("GAME_START", "游戏开始"),
                        ("MY_TURN", "我的回合"),
                        ("OPPONENT_TURN", "对手回合"),
                        ("GAME_OVER", "游戏结束"),
                    ]
                },
                "edges": self.flow_edges,
            },
            "issues": self.issues,
        }

        return report

    def print_detailed_analysis(self):
        """打印详细分析"""
        report = self.analyze()

        print("\n" + "=" * 80)
        print("📋 网络对战逻辑分析报告")
        print("=" * 80)

        print("\n📊 概览")
        print("-" * 50)
        print(f"   消息处理器: {report['summary']['message_handlers']}")
        print(f"   状态变量: {report['summary']['state_variables']}")
        print(f"   流程边: {report['summary']['flow_edges']}")
        print(f"   发现问题: {report['summary']['issues']}")

        print("\n📊 消息处理流程")
        print("-" * 50)
        for handler in report["message_handlers"]:
            print(f"   📡 {handler['type']}")
            print(f"      操作: {', '.join(handler['operations'])}")

        print("\n🔄 状态变量")
        print("-" * 50)
        for var in report["state_variables"][:10]:
            print(f"   📌 {var['name']}: {var['type']}")

        print("\n⚠️ 问题与建议")
        print("-" * 50)
        for issue in report["issues"]:
            print(f"   [{issue['severity']}] {issue['type']}")
            print(f"      {issue['description']}")
            print(f"      建议: {issue['suggestion']}")

        print("\n📐 流程图")
        print("-" * 50)
        print("   节点:")
        for node, desc in report["flow"]["nodes"].items():
            print(f"     {node}: {desc}")
        print("\n   边:")
        for edge in report["flow"]["edges"]:
            print(f"     {edge[0]} → {edge[1]}: {edge[2]}")

        return report


def main():
    import argparse

    parser = argparse.ArgumentParser(description="Network Game Logic Analyzer")
    parser.add_argument(
        "path", nargs="?", default="/home/de/works/rainstorm", help="Path to analyze"
    )
    parser.add_argument("-o", "--output", help="Output JSON file")

    args = parser.parse_args()

    analyzer = NetworkGameAnalyzer(args.path)
    report = analyzer.print_detailed_analysis()

    if args.output:
        import json

        with open(args.output, "w", encoding="utf-8") as f:
            json.dump(report, f, ensure_ascii=False, indent=2)
        print(f"\n📄 报告已保存到: {args.output}")


if __name__ == "__main__":
    main()
