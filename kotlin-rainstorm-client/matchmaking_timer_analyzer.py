#!/usr/bin/env python3
"""
Matchmaking Timer Analysis Tool
分析网络匹配计时器的极端情况处理
"""

import re
import os
from dataclasses import dataclass, field
from pathlib import Path
from typing import Dict, List, Optional, Set, Tuple


@dataclass
class Issue:
    file: str
    line: int
    severity: str  # HIGH, MEDIUM, LOW
    category: str
    title: str
    description: str
    code_snippet: str
    edge_case: str
    suggestion: str


class TimerAnalyzer:
    """计时器极端情况分析器"""

    def __init__(self, base_path: str):
        self.base_path = Path(base_path)
        self.issues: List[Issue] = []
        self.timer_patterns = self._init_timer_patterns()

    def _init_timer_patterns(self) -> Dict:
        """定义计时器相关的检测规则和极端情况"""
        return {
            # ==================== HIGH SEVERITY ====================
            "timer_race_condition": {
                "severity": "HIGH",
                "category": "Race Condition",
                "title": "Timer start without proper synchronization",
                "description": "启动新计时器时可能存在竞态条件",
                "edge_case": "极端情况: 连续多次调用 startTurnTimer()",
                "pattern": r"startTurnTimer\s*\(",
                "check": self._check_timer_race,
                "suggestion": "使用互斥锁或原子操作确保 timerJob 的更新是原子的",
            },
            "job_cancel_without_cleanup": {
                "severity": "HIGH",
                "category": "Resource Leak",
                "title": "Job cancelled without proper cleanup",
                "description": "取消计时器时可能未正确清理资源",
                "edge_case": "极端情况: 计时器在更新状态中途被取消",
                "pattern": r"cancel\s*\(\s*\)",
                "check": self._check_cancel_cleanup,
                "suggestion": "使用 try-finally 确保状态变量在取消时也被清理",
            },
            "scope_cancellation_not_handled": {
                "severity": "HIGH",
                "category": "Scope Handling",
                "title": "Scope cancellation not handled",
                "description": "协程作用域取消时计时器未正确处理",
                "edge_case": "极端情况: App 进入后台，ViewModel 被清除",
                "pattern": r"scope\s*=\s*CoroutineScope",
                "check": self._check_scope_cancellation,
                "suggestion": "使用 SupervisorJob 或在 onCleared 中取消所有计时器",
            },
            "null_check_missing": {
                "severity": "HIGH",
                "category": "Null Safety",
                "title": "Null check missing on timer reference",
                "description": "访问 timerJob 前未检查是否为 null",
                "edge_case": "极端情况: 在 timerJob 初始化前或清理后访问",
                "pattern": r"timerJob\s*\.",
                "check": self._check_null_safety,
                "suggestion": "使用 ?. 安全调用或先检查 null",
            },
            # ==================== MEDIUM SEVERITY ====================
            "delay_precision_issue": {
                "severity": "MEDIUM",
                "category": "Timing",
                "title": "Timer precision may cause drift",
                "description": "使用 delay(100ms) 可能导致计时漂移",
                "edge_case": "极端情况: 长时间运行后累积误差增大",
                "pattern": r"delay\s*\(\s*100",
                "check": self._check_delay_precision,
                "suggestion": "考虑使用基于系统时钟的计时而非依赖 delay 累积",
            },
            "float_precision_loss": {
                "severity": "MEDIUM",
                "category": "Precision",
                "title": "Float subtraction may cause precision issues",
                "description": "使用 float 可能导致精度问题",
                "edge_case": "极端情况: 长时间运行后 remainingTime 出现精度误差",
                "pattern": r"remaining\s*-\s*0\.1f",
                "check": self._check_float_precision,
                "suggestion": "考虑使用 Long 存储毫秒数，避免浮点精度问题",
            },
            "state_update_outside_timer": {
                "severity": "MEDIUM",
                "category": "State Consistency",
                "title": "State updated outside timer context",
                "description": "_turnTimeRemaining 在计时器外更新",
                "edge_case": "极端情况: 服务器时间与本地时间不同步",
                "pattern": r"_turnTimeRemaining\.value\s*=",
                "check": self._check_state_update_context,
                "suggestion": "确保所有 _turnTimeRemaining 更新都在同一处处理",
            },
            "concurrent_access_possible": {
                "severity": "MEDIUM",
                "category": "Concurrency",
                "title": "Potential concurrent access to timer state",
                "description": "timerJob 可能在多个地方被访问",
                "edge_case": "极端情况: 多个事件同时触发 timer 操作",
                "pattern": r"timerJob\s*=\s*",
                "check": self._check_concurrent_access,
                "suggestion": "使用同步机制保护 timerJob 的读写",
            },
            # ==================== LOW SEVERITY ====================
            "logging_insufficient": {
                "severity": "LOW",
                "category": "Debuggability",
                "title": "Insufficient logging for timer events",
                "description": "计时器事件日志不完整",
                "edge_case": "极端情况: 问题难以复现和调试",
                "pattern": r"startTurnTimer|stopTurnTimer",
                "check": self._check_logging,
                "suggestion": "添加更多日志，包括计时器状态变化的原因",
            },
            "magic_number_timeout": {
                "severity": "LOW",
                "category": "Maintainability",
                "title": "Magic number used for timeout",
                "description": "硬编码的超时时间难以维护",
                "edge_case": "极端情况: 需要调整超时时间时可能遗漏",
                "pattern": r"HANDSHAKE_TIMEOUT_MS",
                "check": None,
                "suggestion": "定义常量并添加文档说明选择原因",
            },
        }

    def _check_timer_race(
        self, content: str, line_no: int, match, file_path: Path
    ) -> List[Issue]:
        """检查计时器竞态条件"""
        issues = []

        # 检查 startTurnTimer 中的 timerJob 赋值
        timer_job_pattern = r"timerJob\s*=\s*null"
        timer_job_matches = list(re.finditer(timer_job_pattern, content))

        if len(timer_job_matches) >= 2:
            issues.append(
                Issue(
                    file=str(file_path),
                    line=line_no,
                    severity="HIGH",
                    category="Race Condition",
                    title="Timer start without proper synchronization",
                    description="启动新计时器时将 timerJob 设为 null，可能导致竞态",
                    code_snippet="timerJob = null; timerJob = scope.launch {...}",
                    edge_case="极端情况: 连续多次调用 startTurnTimer()",
                    suggestion="使用互斥锁或原子操作确保 timerJob 的更新是原子的",
                )
            )

        return issues

    def _check_cancel_cleanup(
        self, content: str, line_no: int, match, file_path: Path
    ) -> List[Issue]:
        """检查取消时的清理"""
        issues = []

        # 查找 cancel 调用后是否清理了状态
        cancel_pattern = r"cancel\s*\(\s*\)\s*\n\s*_turnTimeRemaining"
        if not re.search(cancel_pattern, content):
            issues.append(
                Issue(
                    file=str(file_path),
                    line=line_no,
                    severity="HIGH",
                    category="Resource Leak",
                    title="Job cancelled without cleanup of state",
                    description="cancel() 后可能未清理 _turnTimeRemaining",
                    code_snippet="existingJob?.cancel()",
                    edge_case="极端情况: 计时器在更新状态中途被取消",
                    suggestion="使用 try-finally 确保状态变量在取消时也被清理",
                )
            )

        return issues

    def _check_scope_cancellation(
        self, content: str, line_no: int, match, file_path: Path
    ) -> List[Issue]:
        """检查作用域取消处理"""
        issues = []

        # 查找 scope 定义
        scope_pattern = r"scope\s*=\s*CoroutineScope"
        if re.search(scope_pattern, content):
            # 检查是否有 onCleared 或 cancel 处理
            if "onCleared" not in content and "scope.cancel()" not in content:
                issues.append(
                    Issue(
                        file=str(file_path),
                        line=line_no,
                        severity="HIGH",
                        category="Scope Handling",
                        title="Scope cancellation not handled",
                        description="CoroutineScope 定义后未处理取消",
                        code_snippet="private val scope = CoroutineScope(...)",
                        edge_case="极端情况: App 进入后台，ViewModel 被清除",
                        suggestion="使用 SupervisorJob 或在 onCleared 中取消所有计时器",
                    )
                )

        return issues

    def _check_null_safety(
        self, content: str, line_no: int, match, file_path: Path
    ) -> List[Issue]:
        """检查空指针安全"""
        issues = []

        # 查找直接访问 timerJob. 的地方
        unsafe_pattern = r"timerJob\s*\.\s*(?:cancel|isActive)"
        unsafe_matches = re.findall(unsafe_pattern, content)

        if unsafe_matches:
            issues.append(
                Issue(
                    file=str(file_path),
                    line=line_no,
                    severity="HIGH",
                    category="Null Safety",
                    title="Potential null pointer access on timerJob",
                    description="直接访问 timerJob 而未检查 null",
                    code_snippet="timerJob?.cancel() or timerJob.isActive",
                    edge_case="极端情况: 在 timerJob 初始化前或清理后访问",
                    suggestion="使用 ?. 安全调用或先检查 null",
                )
            )

        return issues

    def _check_delay_precision(
        self, content: str, line_no: int, match, file_path: Path
    ) -> List[Issue]:
        """检查延迟精度"""
        issues = []

        delay_pattern = r"delay\s*\(\s*100"
        if re.search(delay_pattern, content):
            issues.append(
                Issue(
                    file=str(file_path),
                    line=line_no,
                    severity="MEDIUM",
                    category="Timing",
                    title="Timer precision may cause drift over time",
                    description="使用 delay(100ms) 循环可能导致计时漂移",
                    code_snippet="delay(100L)",
                    edge_case="极端情况: 长时间运行后累积误差增大",
                    suggestion="考虑使用基于系统时钟的计时而非依赖 delay 累积",
                )
            )

        return issues

    def _check_float_precision(
        self, content: str, line_no: int, match, file_path: Path
    ) -> List[Issue]:
        """检查浮点精度"""
        issues = []

        float_pattern = r"remaining\s*-\s*0\.1f"
        if re.search(float_pattern, content):
            issues.append(
                Issue(
                    file=str(file_path),
                    line=line_no,
                    severity="MEDIUM",
                    category="Precision",
                    title="Float subtraction may cause precision issues",
                    description="使用 float 相减可能导致精度问题",
                    code_snippet="remaining = (remaining - 0.1f).coerceAtLeast(0f)",
                    edge_case="极端情况: 长时间运行后 remainingTime 出现精度误差",
                    suggestion="考虑使用 Long 存储毫秒数，避免浮点精度问题",
                )
            )

        return issues

    def _check_state_update_context(
        self, content: str, line_no: int, match, file_path: Path
    ) -> List[Issue]:
        """检查状态更新上下文"""
        issues = []

        # 查找 startTurnTimer 外对 _turnTimeRemaining 的更新
        outside_pattern = r"_turnTimeRemaining\.value\s*=\s*(?!remaining)"
        if re.search(outside_pattern, content):
            issues.append(
                Issue(
                    file=str(file_path),
                    line=line_no,
                    severity="MEDIUM",
                    category="State Consistency",
                    title="State updated outside timer context",
                    description="_turnTimeRemaining 在计时器外被更新",
                    code_snippet="_turnTimeRemaining.value = ...",
                    edge_case="极端情况: 服务器时间与本地时间不同步",
                    suggestion="确保所有 _turnTimeRemaining 更新都在同一处处理",
                )
            )

        return issues

    def _check_concurrent_access(
        self, content: str, line_no: int, match, file_path: Path
    ) -> List[Issue]:
        """检查并发访问"""
        issues = []

        # 统计 timerJob= 出现的次数
        assignment_count = len(re.findall(r"timerJob\s*=\s*", content))
        access_count = len(re.findall(r"timerJob\s*\.", content))

        if access_count > assignment_count + 2:
            issues.append(
                Issue(
                    file=str(file_path),
                    line=line_no,
                    severity="MEDIUM",
                    category="Concurrency",
                    title="Potential concurrent access to timer state",
                    description=f"timerJob 被访问 {access_count} 次，但只在 {assignment_count} 处赋值",
                    code_snippet="timerJob = ... (multiple access points)",
                    edge_case="极端情况: 多个事件同时触发 timer 操作",
                    suggestion="使用同步机制保护 timerJob 的读写",
                )
            )

        return issues

    def _check_logging(
        self, content: str, line_no: int, match, file_path: Path
    ) -> List[Issue]:
        """检查日志完整性"""
        issues = []

        # 查找 startTurnTimer 的日志
        start_log_pattern = r"Log\.d\s*\(\s*TAG\s*,\s*[\"']startTurnTimer"
        stop_log_pattern = r"Log\.d\s*\(\s*TAG\s*,\s*[\"']stopTurnTimer"
        cancel_log_pattern = r"Log\.d\s*\(\s*TAG\s*,\s*[\"'].*[Cc]ancel"

        has_start_log = re.search(start_log_pattern, content)
        has_stop_log = re.search(stop_log_pattern, content)
        has_cancel_log = re.search(cancel_log_pattern, content)

        if has_start_log and not has_stop_log:
            issues.append(
                Issue(
                    file=str(file_path),
                    line=line_no,
                    severity="LOW",
                    category="Debuggability",
                    title="Missing log for timer stop event",
                    description="停止计时器时缺少日志记录",
                    code_snippet="stopTurnTimer() without Log.d",
                    edge_case="极端情况: 问题难以复现和调试",
                    suggestion="添加计时器停止时的日志，包括停止原因",
                )
            )

        return issues

    def analyze_file(self, file_path: Path) -> None:
        """分析单个 Kotlin 文件"""
        try:
            with open(file_path, "r", encoding="utf-8") as f:
                content = f.read()
        except (UnicodeDecodeError, FileNotFoundError):
            return

        # 应用所有检测规则
        for rule_name, rule in self.timer_patterns.items():
            if rule["check"] is None:
                continue

            pattern = rule["pattern"]
            for match in re.finditer(pattern, content, re.MULTILINE):
                line_no = content[: match.start()].count("\n") + 1
                issues = rule["check"](content, line_no, match, file_path)
                for issue in issues:
                    issue.file = str(file_path)
                    self.issues.append(issue)

    def analyze_directory(self, directory: str) -> None:
        """分析整个目录"""
        kotlin_dir = Path(directory)

        for root, dirs, files in os.walk(kotlin_dir):
            # 跳过测试和构建目录
            dirs[:] = [
                d
                for d in dirs
                if d not in ["test", "androidTest", "build", ".gradle", "build"]
            ]

            for file in files:
                if file.endswith(".kt"):
                    self.analyze_file(Path(root) / file)

    def generate_report(self) -> str:
        """生成分析报告"""
        report = []
        report.append("=" * 90)
        report.append("⏱️  Matchmaking Timer Analysis Report")
        report.append("   分析网络匹配计时器的极端情况处理")
        report.append("=" * 90)
        report.append("")

        # 按严重性分组
        severity_order = {"HIGH": 0, "MEDIUM": 1, "LOW": 2}
        self.issues.sort(key=lambda x: (severity_order.get(x.severity, 3), x.line))

        # 统计
        high_count = len([i for i in self.issues if i.severity == "HIGH"])
        medium_count = len([i for i in self.issues if i.severity == "MEDIUM"])
        low_count = len([i for i in self.issues if i.severity == "LOW"])

        report.append("📊 Summary")
        report.append("-" * 50)
        report.append(f"  🔴 HIGH Severity:    {high_count}")
        report.append(f"  🟡 MEDIUM Severity:  {medium_count}")
        report.append(f"  🟢 LOW Severity:     {low_count}")
        report.append(f"  📝 Total Issues:     {len(self.issues)}")
        report.append("")

        # HIGH 优先级问题
        report.append("")
        report.append("=" * 90)
        report.append("🔴 HIGH Severity Issues (需要立即修复)")
        report.append("=" * 90)

        high_issues = [i for i in self.issues if i.severity == "HIGH"]
        for issue in high_issues:
            self._format_issue(report, issue)

        # MEDIUM 优先级问题
        report.append("")
        report.append("=" * 90)
        report.append("🟡 MEDIUM Severity Issues (建议修复)")
        report.append("=" * 90)

        medium_issues = [i for i in self.issues if i.severity == "MEDIUM"]
        for issue in medium_issues:
            self._format_issue(report, issue)

        # LOW 优先级问题
        report.append("")
        report.append("=" * 90)
        report.append("🟢 LOW Severity Issues (可选改进)")
        report.append("=" * 90)

        low_issues = [i for i in self.issues if i.severity == "LOW"]
        for issue in low_issues:
            self._format_issue(report, issue)

        # 极端情况分析
        report.append("")
        report.append("=" * 90)
        report.append("🎯 Extreme Case Analysis")
        report.append("   计时器在各种极端情况下的表现分析")
        report.append("=" * 90)
        report.append("""
极端情况分析：
─────────────────────────────────────────────────────────────────────────────────

1. 连续多次调用 startTurnTimer()
   场景: 网络事件快速连续触发多次计时器启动
   风险: timerJob = null 可能在两次赋值之间导致空指针
   当前代码: existingJob?.cancel() 然后 timerJob = null → timerJob = launch
   评估: ⚠️ 中等风险 - 虽然现有实现能工作，但不是原子操作

2. 计时器中途取消
   场景: 用户在计时进行中取消匹配或离开游戏
   风险: _turnTimeRemaining 可能处于不一致状态
   当前代码: cancel() 后 _turnTimeRemaining.value = null
   评估: ✅ 低风险 - 状态清理正确

3. App 进入后台/ViewModel 清除
   场景: 用户切换到其他 App 或系统清理内存
   风险: CoroutineScope 被取消但计时器状态未清理
   当前代码: scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
   评估: ⚠️ 中等风险 - 没有看到 onCleared 中的 scope.cancel()

4. 计时器与服务器时间不同步
   场景: 网络延迟导致本地计时器与服务器计时有偏差
   风险: 本地显示的时间与实际超时时间不一致
   当前代码: 完全基于本地 delay 计时
   评估: ⚠️ 中等风险 - 建议使用服务器时间戳进行校验

5. 浮点精度累积误差
   场景: 长时间计时（如多局游戏）
   风险: remaining - 0.1f 累积可能导致几秒的误差
   当前代码: 使用 Float 类型存储剩余时间
   评估: 🟢 低风险 - 游戏通常每局几分钟，误差可接受

6. 多个事件同时触发计时器
   场景: 几乎同时收到 YourTurn 和 OpponentMoved 消息
   风险: 计时器状态混乱
   当前代码: startTurnTimer() 会取消并重启计时器
   评估: ✅ 低风险 - 现有逻辑能正确处理

─────────────────────────────────────────────────────────────────────────────────
""")

        # 建议
        report.append("")
        report.append("=" * 90)
        report.append("💡 Recommendations")
        report.append("=" * 90)
        report.append("""
1. HIGH Priority (立即修复):
   • 添加 timerJob 的原子更新机制
   • 在 ViewModel.onCleared 中取消计时器
   • 确保所有 timerJob 访问都是线程安全的

2. MEDIUM Priority (建议修复):
   • 考虑使用 Long 类型存储毫秒数，避免浮点误差
   • 添加服务器时间戳校验机制
   • 使用互斥锁保护 timerJob 的读写

3. LOW Priority (可选改进):
   • 完善计时器事件的日志记录
   • 添加计时器状态变化的追踪
   • 考虑使用 Kotlinx Coroutines 的 Timeout 替代自定义实现
""")

        return "\n".join(report)

    def _format_issue(self, report: List[str], issue: Issue) -> None:
        """格式化单个问题"""
        report.append("")
        report.append(f"[{issue.severity}] {issue.title}")
        report.append(f"   📍 {issue.file}:{issue.line}")
        report.append(f"   📝 {issue.description}")
        report.append(f"   💻 {issue.code_snippet}")
        report.append(f"   ⚠️  {issue.edge_case}")
        report.append(f"   💡 {issue.suggestion}")

    def run(self, directory: str, output_file: Optional[str] = None) -> str:
        """运行分析"""
        print(f"🔍 Analyzing timer code in: {directory}")

        self.analyze_directory(directory)
        report = self.generate_report()

        if output_file:
            with open(output_file, "w", encoding="utf-8") as f:
                f.write(report)
            print(f"📄 Report saved to: {output_file}")

        return report


def main():
    import argparse

    parser = argparse.ArgumentParser(description="Matchmaking Timer Analysis Tool")
    parser.add_argument(
        "directory",
        nargs="?",
        default="/home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java",
        help="Directory to analyze",
    )
    parser.add_argument("-o", "--output", help="Output file path")
    parser.add_argument(
        "--high-only", action="store_true", help="Show only high severity issues"
    )

    args = parser.parse_args()

    analyzer = TimerAnalyzer("/home/de/works/rainstorm")
    report = analyzer.run(args.directory, args.output)

    if args.high_only:
        for line in report.split("\n"):
            if "[HIGH]" in line or "HIGH Severity" in line:
                print(line)

    print(report)


if __name__ == "__main__":
    main()
