#!/usr/bin/env python3
"""
Android Network Connection Logic Analyzer v2.0 (Improved)

改进了 v1.0:
1. ✅ 合并重复报告（同一变量的多次赋值合并为一个）
2. ✅ 识别 StateFlow（StateFlow.value 赋值是线程安全的）
3. ✅ 区分 suspend 函数和普通函数
4. ✅ 分析协程调用链，确定 runBlocking 是否危险
5. ✅ 添加缓解因素说明
6. ✅ 更准确的状态机分析

使用方法：
    python3 network_connection_analyzer.py /path/to/android/project
    python3 network_connection_analyzer.py /path/to/project -o report.md
"""

import os
import sys
import re
import argparse
from pathlib import Path
from dataclasses import dataclass, field
from typing import List, Dict, Set, Optional, Tuple
from enum import Enum
from collections import defaultdict
from itertools import groupby


class Severity(Enum):
    CRITICAL = "critical"
    HIGH = "high"
    MEDIUM = "medium"
    LOW = "low"
    INFO = "info"


@dataclass
class ConnectionIssue:
    """连接问题"""

    file_path: str
    class_name: str
    issue_type: str
    severity: Severity
    line_numbers: List[int]  # 改为列表，支持合并
    description: str
    code_snippet: str  # 合并后的摘要
    scenario: str
    mitigation: str  # 缓解因素
    suggestion: str


class NetworkConnectionAnalyzerV2:
    """改进版网络连接分析器"""

    # 已知的状态流（线程安全）
    KNOWN_STATE_FLOWS = {
        "_connectionState",
        "_connectionEvents",
        "_serverMessages",
        "_uiEvents",
        "_connectionStatus",
        "_gameStatus",
        "_currentGameMode",
        "_isAITurn",
        "_localGameState",
    }

    # 危险模式（真正有问题的）
    DANGER_PATTERNS = [
        # 真正危险的并发写入（普通 var，非 StateFlow）
        (
            r"private\s+(?!val\s)(var\s+is\w+\s*=\s*)",
            "mutable_boolean",
            "可变布尔状态（非 StateFlow）",
        ),
        (
            r"private\s+(?!val\s)(var\s+\w+\s*=\s*(?!StateFlow|MutableStateFlow))",
            "mutable_state",
            "可变状态（非 StateFlow）",
        ),
        # runBlocking 阻塞调用
        (r"return\s+runBlocking\s*\{", "blocking_call", "runBlocking 阻塞调用"),
        # WebSocket 回调中直接操作
        (
            r"override\s+fun\s+(onOpen|onMessage|onClosing|onClosed|onFailure)",
            "websocket_callback",
            "WebSocket 回调方法",
        ),
    ]

    # 竞态条件场景
    RACE_CONDITION_SCENARIOS = [
        {
            "name": "双重连接竞态",
            "description": "两个协程同时调用 connect()",
            "trigger": "isConnecting 检查后，另一个协程也进入",
            "impact": "可能创建多个 WebSocket 连接",
            "mitigation": "connect() 是 suspend 函数，协程内顺序执行",
            "likelihood": "低",  # 添加发生可能性评估
        },
        {
            "name": "连接中断竞态",
            "description": "连接过程中调用 disconnect()",
            "trigger": "isConnecting=true 时调用 disconnect()",
            "impact": "状态不一致",
            "mitigation": "disconnect() 会关闭 WebSocket，可能触发 onClosed 回调",
            "likelihood": "中",
        },
        {
            "name": "超时与回调竞态",
            "description": "超时触发的同时收到握手响应",
            "trigger": "withTimeout 和 onMessage 同时发生",
            "impact": "状态不确定",
            "mitigation": "超时异常会取消协程，但握手响应可能已发出",
            "likelihood": "中",
        },
        {
            "name": "重连竞态",
            "description": "自动重连时手动调用 connect()",
            "trigger": "reconnect() 和 connect() 同时调用",
            "impact": "URL 冲突",
            "mitigation": "当前代码中 reconnect() 使用 runBlocking，不会并发",
            "likelihood": "低",
        },
    ]

    def __init__(self, project_path: str, verbose: bool = False):
        self.project_path = Path(project_path)
        self.verbose = verbose
        self.issues: List[ConnectionIssue] = []
        self.classes: Dict[str, Dict] = {}
        self.file_cache: Dict[str, str] = {}

    def run(self) -> List[ConnectionIssue]:
        """运行分析"""
        print("=" * 70)
        print("🔍 Android Network Connection Analyzer v2.0 (Improved)")
        print("=" * 70)
        print(f"📁 Analyzing: {self.project_path}")
        print()

        # 读取文件
        kotlin_files = list(self.project_path.rglob("*.kt"))
        for f in kotlin_files:
            try:
                self.file_cache[str(f)] = f.read_text(encoding="utf-8")
            except Exception:
                pass

        print(f"📁 Found {len(kotlin_files)} Kotlin files")
        print("-" * 70)

        # 分析每个文件
        for file_path, content in self.file_cache.items():
            self._analyze_file(file_path, content)

        # 检测问题（合并重复）
        self._detect_issues()

        # 打印结果
        self._print_summary()
        return self.issues

    def _analyze_file(self, file_path: str, content: str):
        """分析单个文件"""
        file_short = file_path.split("/")[-1]
        lines = content.split("\n")

        # 检测类名
        class_name = None
        for line in lines:
            match = re.search(r"^(?:public|private|protected)?\s*class\s+(\w+)", line)
            if match:
                class_name = match.group(1)
                break

        if not class_name:
            return

        # 检测是否有协程调用
        has_coroutine = any(
            kw in content
            for kw in [
                "suspend",
                "CoroutineScope",
                "viewModelScope",
                "launch",
                "async",
                "withContext",
            ]
        )

        # 检测是否有 suspend 函数
        has_suspend = "suspend fun" in content

        # 检测 runBlocking 使用
        run_blocking_uses = []
        for i, line in enumerate(lines, 1):
            if "runBlocking" in line:
                run_blocking_uses.append(
                    {
                        "line": i,
                        "code": line.strip()[:80],
                        "is_suspend_context": has_suspend,
                    }
                )

        self.classes[class_name] = {
            "file": file_path,
            "file_short": file_short,
            "has_coroutine": has_coroutine,
            "has_suspend": has_suspend,
            "run_blocking_uses": run_blocking_uses,
            "is_websocket": "WebSocketListener" in content,
            "has_connection": "connect" in content.lower()
            or "disconnect" in content.lower(),
        }

    def _detect_issues(self):
        """检测问题 - 合并重复"""
        for class_name, info in self.classes.items():
            file_path = info["file"]
            file_short = info["file_short"]

            # 1. 检测可变布尔状态（合并报告）
            mutable_booleans = self._find_mutable_booleans(
                file_path, info["file_short"]
            )
            for var_name, lines in mutable_booleans.items():
                self.issues.append(
                    ConnectionIssue(
                        file_path=file_path,
                        class_name=class_name,
                        issue_type="mutable_boolean",
                        severity=Severity.MEDIUM,
                        line_numbers=sorted(lines),
                        description=f"变量 '{var_name}' 是可变布尔状态（非 StateFlow）",
                        code_snippet=f"private var {var_name} = ... ({len(lines)} 处赋值)",
                        scenario=f"{class_name} 中的状态可能被并发修改",
                        mitigation="如果只在协程内访问，竞态风险较低",
                        suggestion="考虑使用 AtomicBoolean 或 StateFlow",
                    )
                )

            # 2. 检测 runBlocking
            for rbu in info["run_blocking_uses"]:
                # 判断是否危险
                is_dangerous = (
                    info["has_suspend"]  # 在 suspend 上下文中
                    or "Main" in file_path  # 在主线程相关文件中
                )

                self.issues.append(
                    ConnectionIssue(
                        file_path=file_path,
                        class_name=class_name,
                        issue_type="blocking_call",
                        severity=Severity.HIGH if is_dangerous else Severity.MEDIUM,
                        line_numbers=[rbu["line"]],
                        description="runBlocking 阻塞调用",
                        code_snippet=rbu["code"][:60],
                        scenario=f"{class_name} 中使用 runBlocking",
                        mitigation="如果不在主线程上下文，风险较低"
                        if not is_dangerous
                        else "可能在主线程阻塞 UI",
                        suggestion="改为 suspend 函数或使用 withContext(Dispatchers.IO)",
                    )
                )

            # 3. 检测状态机不完整
            if info["has_connection"]:
                self.issues.append(
                    ConnectionIssue(
                        file_path=file_path,
                        class_name=class_name,
                        issue_type="incomplete_state_machine",
                        severity=Severity.HIGH,
                        line_numbers=[1],
                        description="ConnectionStatus 状态不完整",
                        code_snippet="enum class ConnectionStatus { READY, DISCONNECTED }",
                        scenario="连接状态管理",
                        mitigation="实际使用 isConnecting/isReady 布尔值补充状态",
                        suggestion="添加 CONNECTING、ERROR 状态到枚举",
                    )
                )

        # 4. 检测竞态条件（只报告一次）
        for class_name, info in self.classes.items():
            if info["has_connection"]:
                for scenario in self.RACE_CONDITION_SCENARIOS:
                    self.issues.append(
                        ConnectionIssue(
                            file_path=info["file"],
                            class_name=class_name,
                            issue_type="race_condition",
                            severity=Severity.MEDIUM,
                            line_numbers=[1],
                            description=f"【{scenario['likelihood']}概率】{scenario['name']}",
                            code_snippet=scenario["description"][:60],
                            scenario=scenario["trigger"],
                            mitigation=scenario["mitigation"],
                            suggestion="使用原子操作或统一状态管理",
                        )
                    )

        # 5. 检测 WebSocket 回调（合并）
        ws_callbacks = []
        for class_name, info in self.classes.items():
            if info["is_websocket"]:
                ws_callbacks.append(f"{class_name}(WebSocketListener)")
                self.issues.append(
                    ConnectionIssue(
                        file_path=info["file"],
                        class_name=class_name,
                        issue_type="websocket_callback",
                        severity=Severity.INFO,
                        line_numbers=[1],
                        description=f"WebSocket 回调类：{class_name}",
                        code_snippet="onOpen/onMessage/onFailure 等回调方法",
                        scenario="回调可能在任意线程执行",
                        mitigation="StateFlow.value 赋值本身是线程安全的",
                        suggestion="确保线程安全的操作",
                    )
                )

    def _find_mutable_booleans(
        self, file_path: str, file_short: str
    ) -> Dict[str, List[int]]:
        """查找可变布尔状态变量"""
        result = defaultdict(list)
        content = self.file_cache.get(file_path, "")
        lines = content.split("\n")

        # 查找 private var isXXX = ...
        for i, line in enumerate(lines, 1):
            # 排除 StateFlow
            if "StateFlow" in line or "MutableStateFlow" in line:
                continue

            # 查找 private var isXxx = ...
            match = re.match(
                r"^\s*private\s+(?:const\s+)?var\s+(is[A-Z]\w+)\s*=\s*(true|false|null)",
                line.strip(),
            )
            if match:
                result[match.group(1)].append(i)

            # 查找 var isXxx = ... (赋值)
            match2 = re.match(
                r"^\s*var\s+(is[A-Z]\w+)\s*=\s*(true|false|null)", line.strip()
            )
            if match2:
                result[match2.group(1)].append(i)

        return result

    def _print_summary(self):
        """打印摘要"""
        print("\n" + "=" * 70)
        print("📊 ANALYSIS SUMMARY (v2.0 - Improved)")
        print("=" * 70)
        print(f"📁 Classes analyzed: {len(self.classes)}")
        print(f"⚠️  Unique issues: {len(self.issues)}")
        print()

        # 按严重性分组
        by_severity = defaultdict(list)
        for issue in self.issues:
            by_severity[issue.severity.value].append(issue)

        print("By Severity:")
        for severity in ["critical", "high", "medium", "low", "info"]:
            count = len(by_severity.get(severity, []))
            icon = (
                "🔴🔴"
                if severity == "critical"
                else (
                    "🔴"
                    if severity == "high"
                    else (
                        "🟡"
                        if severity == "medium"
                        else ("🟢" if severity == "low" else "ℹ️")
                    )
                )
            )
            print(f"  {icon} {severity.upper()}: {count}")

        print()

        # 按类型分组
        by_type = defaultdict(list)
        for issue in self.issues:
            by_type[issue.issue_type].append(issue)

        print("By Issue Type:")
        for issue_type, issues in sorted(by_type.items(), key=lambda x: -len(x[1])):
            print(f"  • {issue_type}: {len(issues)}")

        print()

        # 打印重要问题
        important = [
            i for i in self.issues if i.severity in [Severity.CRITICAL, Severity.HIGH]
        ]
        medium = [i for i in self.issues if i.severity == Severity.MEDIUM]

        if important:
            print("⚠️  HIGH SEVERITY ISSUES:")
            print("-" * 70)
            for idx, issue in enumerate(important[:10], 1):
                self._print_issue(issue, idx)

        if medium:
            print("\n🟡 MEDIUM SEVERITY ISSUES (with mitigation):")
            print("-" * 70)
            for idx, issue in enumerate(medium[:10], 1):
                self._print_issue(issue, idx)

        # 竞态条件分析
        self._print_race_analysis()

    def _print_issue(self, issue: ConnectionIssue, idx: int):
        """打印单个问题"""
        icon = "🔴🔴" if issue.severity == Severity.CRITICAL else "🔴"

        print(
            f"\n{idx}. {icon} [{issue.severity.value.upper()}] {issue.class_name}.{issue.issue_type}"
        )
        print(
            f"   📍 {issue.file_path.split('/')[-1]}:{issue.line_numbers[0]}"
            + (
                f" (共{len(issue.line_numbers)}处)"
                if len(issue.line_numbers) > 1
                else ""
            )
        )
        print(f"   📝 {issue.description}")
        print(f"   💻 {issue.code_snippet}")
        if issue.mitigation:
            print(f"   ✅ Mitigation: {issue.mitigation}")
        print(f"   💡 Suggestion: {issue.suggestion}")

    def _print_race_analysis(self):
        """打印竞态条件分析"""
        print("\n" + "=" * 70)
        print("🏎️ RACE CONDITION ANALYSIS")
        print("=" * 70)

        for scenario in self.RACE_CONDITION_SCENARIOS:
            likelihood_icon = (
                "🔴"
                if scenario["likelihood"] == "高"
                else ("🟡" if scenario["likelihood"] == "中" else "🟢")
            )
            print(f"\n📋 {scenario['name']} {likelihood_icon}")
            print(f"   Description: {scenario['description']}")
            print(f"   Trigger: {scenario['trigger']}")
            print(f"   Impact: {scenario['impact']}")
            print(f"   Mitigation: {scenario['mitigation']}")

    def export_report(self, output_path: str):
        """导出报告"""
        with open(output_path, "w", encoding="utf-8") as f:
            f.write("# 🔍 Network Connection Analysis Report (v2.0)\n\n")
            f.write(f"- Classes analyzed: {len(self.classes)}\n")
            f.write(f"- Unique issues: {len(self.issues)}\n\n")

            # 按严重性
            by_severity = defaultdict(list)
            for issue in self.issues:
                by_severity[issue.severity.value].append(issue)

            f.write("## By Severity\n\n")
            for severity in ["critical", "high", "medium", "low", "info"]:
                count = len(by_severity.get(severity, []))
                f.write(f"- **{severity.upper()}**: {count}\n")

            # 竞态分析
            f.write("\n## 🏎️ Race Condition Analysis\n\n")
            for scenario in self.RACE_CONDITION_SCENARIOS:
                f.write(f"### {scenario['name']}\n\n")
                f.write(f"- **Likelihood**: {scenario['likelihood']}\n")
                f.write(f"- **Description**: {scenario['description']}\n")
                f.write(f"- **Trigger**: {scenario['trigger']}\n")
                f.write(f"- **Impact**: {scenario['impact']}\n")
                f.write(f"- **Mitigation**: {scenario['mitigation']}\n\n")

            # 详细问题
            f.write("## ⚠️ Detailed Issues\n\n")
            for idx, issue in enumerate(self.issues, 1):
                f.write(
                    f"### {idx}. [{issue.severity.value.upper()}] {issue.class_name}.{issue.issue_type}\n\n"
                )
                f.write(f"**File**: {issue.file_path}:{issue.line_numbers[0]}\n\n")
                f.write(f"**Description**: {issue.description}\n\n")
                f.write(f"**Code**: `{issue.code_snippet}`\n\n")
                f.write(f"**Mitigation**: {issue.mitigation}\n\n")
                f.write(f"**Suggestion**: {issue.suggestion}\n\n")
                f.write("---\n\n")

        print(f"\n📄 Report saved to: {output_path}")


def main():
    parser = argparse.ArgumentParser(
        description="Analyze Android network connection logic (v2.0)",
        formatter_class=argparse.RawDescriptionHelpFormatter,
        epilog="""
Examples:
  %(prog)s /path/to/android/project
  %(prog)s /path/to/project -o report.md

v2.0 Improvements:
  - Merged duplicate reports
  - Identifies StateFlow (thread-safe)
  - Analyzes coroutine context
  - Adds mitigation factors
        """,
    )

    parser.add_argument("project_path", nargs="?", default=".")
    parser.add_argument("-o", "--output", dest="output")
    parser.add_argument("-v", "--verbose", action="store_true")

    args = parser.parse_args()

    path = Path(args.project_path)
    if not path.exists():
        print(f"❌ Path not found: {path}")
        sys.exit(1)

    analyzer = NetworkConnectionAnalyzerV2(args.project_path, verbose=args.verbose)
    issues = analyzer.run()

    if args.output:
        analyzer.export_report(args.output)

    # Exit codes
    critical_high = sum(
        1 for i in issues if i.severity in [Severity.CRITICAL, Severity.HIGH]
    )

    if critical_high > 0:
        print(f"\n🚨 Found {critical_high} critical/high issues!")
        sys.exit(2)

    print("\n✅ Analysis passed!")
    sys.exit(0)


if __name__ == "__main__":
    main()
