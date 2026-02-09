#!/usr/bin/env python3
"""
服务端限制条件分析器
自动搜索所有配置和限制条件
"""

import re
import os
from collections import defaultdict
from typing import Dict, List


class ServerConstraintsAnalyzer:
    """服务端限制条件分析器"""

    def __init__(self):
        self.rs_files: List[str] = []
        self.constraints: Dict[str, Dict] = defaultdict(dict)

    def find_rust_files(self, base_path: str):
        """查找所有 Rust 文件"""
        for root, dirs, files in os.walk(base_path):
            for file in files:
                if file.endswith(".rs") and "target" not in root:
                    self.rs_files.append(os.path.join(root, file))
        print(f"找到 {len(self.rs_files)} 个 Rust 文件")

    def extract_config_values(self):
        """提取配置值"""
        for file_path in self.rs_files:
            filename = os.path.basename(file_path)
            with open(file_path, "r") as f:
                content = f.read()
                lines = content.split("\n")

            # 提取配置
            configs = {
                "max_wait_seconds": (r"max_wait_seconds\s*:\s*(\d+)", "60"),
                "max_elo_diff": (r"max_elo_diff\s*:\s*(\d+)", "500"),
                "base_elo_diff": (r"base_elo_diff\s*:\s*(\d+)", "100"),
                "elo_expansion_rate": (r"elo_expansion_rate\s*:\s*(\d+)", "10"),
                "queue_check_interval_ms": (
                    r"queue_check_interval_ms\s*:\s*(\d+)",
                    "500",
                ),
                "move_timeout_seconds": (r"move_timeout_seconds\s*:\s*(\d+)", "60"),
                "disconnect_timeout_seconds": (
                    r"disconnect_timeout_seconds\s*:\s*(\d+)",
                    "120",
                ),
            }

            for name, (pattern, default) in configs.items():
                match = re.search(pattern, content)
                if match:
                    self.constraints[name] = {
                        "value": match.group(1),
                        "file": filename,
                        "description": self.get_description(name),
                    }

    def get_description(self, name: str) -> str:
        """获取描述"""
        descriptions = {
            "max_wait_seconds": "匹配: 最大等待时间(秒)",
            "max_elo_diff": "匹配: 最大ELO差距",
            "base_elo_diff": "匹配: 基础ELO差距",
            "elo_expansion_rate": "匹配: 每秒ELO阈值扩展",
            "queue_check_interval_ms": "匹配: 队列检查间隔(毫秒)",
            "move_timeout_seconds": "游戏: 落子超时(秒)",
            "disconnect_timeout_seconds": "游戏: 断线超时(秒)",
        }
        return descriptions.get(name, name)

    def analyze_matchmaking_logic(self):
        """分析匹配逻辑"""
        print("\n" + "=" * 80)
        print("🎯 匹配逻辑详细分析")
        print("=" * 80)

        for file_path in self.rs_files:
            if "matchmaking" in file_path and "service.rs" in file_path:
                print(f"\n📁 {os.path.basename(file_path)}")

                with open(file_path, "r") as f:
                    lines = f.readlines()

                for i, line in enumerate(lines, 1):
                    line = line.strip()

                    # 查找关键条件
                    if "queue.len()" in line and "< 2" in line:
                        print(f"  行{i}: {line}")
                        print(f"       ↑ 队列人数 < 2 时不处理")

                    if "elo_diff" in line and ("<=" in line or "<" in line):
                        print(f"  行{i}: {line}")

                    if "best_elo_diff" in line:
                        print(f"  行{i}: {line}")

                    if "calculate_elo_threshold" in line:
                        print(f"  行{i}: {line}")

    def analyze_timing_and_timeouts(self):
        """分析时间相关配置"""
        print("\n" + "=" * 80)
        print("⏱️ 时间配置分析")
        print("=" * 80)

        timing_items = [
            ("queue_check_interval_ms", "队列检查间隔"),
            ("move_timeout_seconds", "落子超时"),
            ("disconnect_timeout_seconds", "断线超时"),
            ("max_wait_seconds", "最大等待时间"),
        ]

        print("\n📊 时间配置汇总:")
        print("-" * 60)
        for name, desc in timing_items:
            if name in self.constraints:
                c = self.constraints[name]
                print(f"  {name:35s} = {c['value']:>6s}  ({desc})")
                print(f"      文件: {c['file']}")
            else:
                print(f"  {name:35s} = 未找到")

    def analyze_elo_matching(self):
        """分析ELO匹配逻辑"""
        print("\n" + "=" * 80)
        print("📈 ELO 匹配逻辑分析")
        print("=" * 80)

        # 获取配置
        base_elo = int(self.constraints.get("base_elo_diff", {}).get("value", 100))
        expansion_rate = int(
            self.constraints.get("elo_expansion_rate", {}).get("value", 10)
        )
        max_elo = int(self.constraints.get("max_elo_diff", {}).get("value", 500))

        print(f"\nELO 匹配参数:")
        print(f"  基础差距阈值: {base_elo}")
        print(f"  扩展率: {expansion_rate}/秒")
        print(f"  最大差距: {max_elo}")

        print(f"\n等待时间 vs ELO阈值:")
        print("-" * 40)
        for wait in [0, 10, 20, 30, 40, 50, 60]:
            threshold = min(base_elo + wait * expansion_rate, max_elo)
            print(f"  等待{wait:2d}秒 -> 阈值: {threshold}")

    def find_potential_bugs(self):
        """查找潜在问题"""
        print("\n" + "=" * 80)
        print("🔍 潜在问题分析")
        print("=" * 80)

        bugs = []

        for file_path in self.rs_files:
            filename = os.path.basename(file_path)
            with open(file_path, "r") as f:
                lines = f.readlines()

            for i, line in enumerate(lines, 1):
                # 检查 Bug 1: elo_diff < best_elo_diff
                if "elo_diff < best_elo_diff" in line:
                    bugs.append(
                        {
                            "type": "匹配逻辑Bug",
                            "file": filename,
                            "line": i,
                            "desc": "elo_diff < best_elo_diff 可能导致等于阈值时无法匹配",
                            "severity": "HIGH",
                        }
                    )

                # 检查 Bug 2: 队列人数检查
                if "queue.len()" in line and "< 2" in line:
                    bugs.append(
                        {
                            "type": "队列人数限制",
                            "file": filename,
                            "line": i,
                            "desc": "队列人数 < 2 时直接返回，可能延迟匹配",
                            "severity": "LOW",
                        }
                    )

        print("\n发现的问题:")
        for bug in bugs:
            severity_icon = "🔴" if bug["severity"] == "HIGH" else "🟡"
            print(f"\n  {severity_icon} {bug['type']}")
            print(f"     文件: {bug['file']}:{bug['line']}")
            print(f"     说明: {bug['desc']}")

    def print_all_config_locations(self):
        """打印所有配置的位置"""
        print("\n" + "=" * 80)
        print("📍 配置位置详情")
        print("=" * 80)

        # 在配置文件中查找
        config_file = "/home/de/works/rainstorm/src/config/mod.rs"
        if os.path.exists(config_file):
            print(f"\n📁 {config_file}")

            with open(config_file, "r") as f:
                lines = f.readlines()

            for i, line in enumerate(lines, 1):
                if "max_wait" in line or "max_elo" in line or "base_elo" in line:
                    print(f"  行{i}: {line.strip()}")


def main():
    print("=" * 80)
    print("🔍 Rust 服务端限制条件分析器")
    print("=" * 80)

    analyzer = ServerConstraintsAnalyzer()

    # 查找文件
    base_path = "/home/de/works/rainstorm/src"
    print(f"\n📂 搜索目录: {base_path}")
    analyzer.find_rust_files(base_path)

    # 提取配置
    print("\n🔍 提取配置...")
    analyzer.extract_config_values()

    # 分析匹配逻辑
    analyzer.analyze_matchmaking_logic()

    # 分析时间配置
    analyzer.analyze_timing_and_timeouts()

    # 分析 ELO 匹配
    analyzer.analyze_elo_matching()

    # 查找问题
    analyzer.find_potential_bugs()

    # 打印配置位置
    analyzer.print_all_config_locations()

    print("\n" + "=" * 80)
    print("✅ 分析完成")
    print("=" * 80)


if __name__ == "__main__":
    main()
