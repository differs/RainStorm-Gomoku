#!/usr/bin/env python3
"""
Smart Text Width Jitter Detector
智能检测文本/数字更新导致的布局跳动问题
改进版：减少误报，专注于真正需要修复的问题
"""

import os
import re
from dataclasses import dataclass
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
    suggestion: str


class SmartJitterDetector:
    """智能文本抖动检测器 - 减少误报"""

    def __init__(self, base_path: str):
        self.base_path = Path(base_path)
        self.issues: List[Issue] = []
        self.stats = {
            "total_files": 0,
            "total_issues": 0,
            "false_positives_avoided": 0,
        }

        # 跳过非 UI 目录
        self.skip_dirs = {
            "data/dto/",  # DTO 不是 UI
            "domain/model/",  # 数据模型不是 UI
            "di/",  # 依赖注入
            "crypto/",  # 加密模块
            "util/",  # 工具类
            "ads/",  # 广告
            "test/",  # 测试
            "androidTest/",
            "build/",
        }

        # 真正需要检测的动态内容模式
        self.dynamic_patterns = {
            # 这些变量名表示真正的动态内容
            "truly_dynamic": {
                "timeRemaining",
                "turnTime",
                "remainingTime",
                "timer",
                "countdown",
                "elo",
                "score",
                "points",
                "rank",
                "rating",
                "moveNumber",
                "moveCount",
                "totalMoves",
                "playerName",
                "nickname",
                "userName",
                "count",
                "size",
                "length",
                "percentage",
                "progress",
                "percent",
                "value",
                "result",
                "outcome",
            }
        }

    def _is_ui_file(self, file_path: Path) -> bool:
        """检查是否是 UI 相关文件"""
        rel_path = str(file_path)
        return not any(skip in rel_path for skip in self.skip_dirs)

    def _is_static_string(self, content: str, match_start: int) -> bool:
        """检查是否是静态字符串资源"""
        # 向前查找，检查是否是 stringResource 或静态文本
        context_start = max(0, match_start - 200)
        context = content[context_start:match_start]

        # 匹配静态字符串模式
        static_patterns = [
            r"stringResource\s*\(\s*R\.string\.\w+\s*\)",  # stringResource(R.string.xxx)
            r'text\s*=\s*"[^"{]+"',  # text = "静态文本"
            r"title\s*=\s*\{?\s*Text\s*\([^)]*\)",  # title = { Text(...) }
            r"text\s*=\s*\{?\s*Text\s*\([^)]*\)",  # text = { Text(...) }
        ]

        for pattern in static_patterns:
            if re.search(pattern, context):
                return True
        return False

    def _has_width_constraint(
        self, content: str, match_start: int, context_lines: int = 5
    ) -> bool:
        """检查是否有宽度约束"""
        line_start = content.rfind("\n", 0, match_start)
        line_end = content.find("\n", match_start)

        # 获取前后几行的上下文
        start = max(0, line_start - 1000)
        end = min(len(content), line_end + 1000)
        context = content[start:end]

        # 检查是否有宽度约束
        width_patterns = [
            r"\.width\s*\(\s*\d+",  # width(48.dp)
            r"\.widthIn\s*\(",  # widthIn(min=)
            r"\.fillMaxWidth",  # fillMaxWidth
            r"\.size\s*\(\s*\d+",  # size(48.dp)
            r"\.defaultMinSize",  # defaultMinSize
            r"Modifier\.(?:width|widthIn|size)\s*\(",  # Modifier.width()
        ]

        for pattern in width_patterns:
            if re.search(pattern, context):
                return True
        return False

    def _is_in_box_with_constraint(self, content: str, match_start: int) -> bool:
        """检查是否在有约束的 Box 中"""
        # 查找最近的 Box 或 Card
        context_start = max(0, match_start - 500)
        context = content[context_start:match_start]

        # 检查 Box 是否有背景或填充
        if "Box(" in context or "Card(" in context:
            # 查找是否有 modifier 约束
            modifier_pattern = (
                r"(?:modifier|Modifier)\s*=\s*(?:.*\.)?(?:width|size|fillMaxWidth)"
            )
            if re.search(modifier_pattern, context):
                return True
        return False

    def _is_in_row_with_spacing(self, content: str, match_start: int) -> bool:
        """检查是否在 Row 中且有 spaceBetween/spaceAround"""
        context_start = max(0, match_start - 300)
        context = content[context_start:match_start]

        # 如果 Row 有 spaceBetween，元素不会相互推动
        if (
            "SpaceBetween" in context
            or "SpaceAround" in context
            or "SpaceEvenly" in context
        ):
            return True
        return False

    def _get_dynamic_variables(self, content: str) -> Set[str]:
        """从文件中提取动态变量名"""
        variables = set()

        # 匹配 StateFlow、mutableStateOf、var/val 声明
        patterns = [
            r"(?:val|var|private|public)\s+(\w+)\s*[=:]\s*(?:MutableStateFlow|StateFlow)",
            r"(?:val|var|private|public)\s+(\w+)\s*[=:]\s*mutableStateOf",
            r"(?:val|var)\s+(\w+)\s*:\s*(?:Int|Float|Long|Double|String)",
        ]

        for pattern in patterns:
            for match in re.finditer(pattern, content):
                var_name = match.group(1)
                if any(
                    dynamic in var_name.lower()
                    for dynamic in [
                        "time",
                        "timer",
                        "count",
                        "elo",
                        "score",
                        "rank",
                        "move",
                        "nickname",
                        "name",
                    ]
                ):
                    variables.add(var_name)

        return variables

    def _analyze_timer_display(self, content: str, file_path: Path) -> List[Issue]:
        """专门分析计时器显示"""
        issues = []

        # 查找 Timer Box 并检查内部 Text 是否有宽度约束
        # 模式: Box(...) { Text(...) }
        box_timer_pattern = (
            r"Box\s*\([^)]*timerColor[^)]*\)\s*\{([^}]+Text\s*\([^)]+\))"
        )

        for match in re.finditer(box_timer_pattern, content):
            line_no = content[: match.start()].count("\n") + 1

            # 获取 Box 及其内部内容
            box_content = match.group(1)

            # 检查内部的 Text 是否有宽度约束
            has_width = bool(re.search(r"\.width\s*\(\s*\d+", box_content))
            has_text_align = "textAlign" in box_content

            if not has_width:
                issues.append(
                    Issue(
                        file=str(file_path),
                        line=line_no,
                        severity="HIGH",
                        category="Timer Jitter",
                        title="Timer display without fixed width",
                        description="计时器 Box 中的 Text 没有固定宽度，数字变化时会导致布局跳动",
                        code_snippet=box_content[:100],
                        suggestion="添加 Modifier.width(56.dp) 或 widthIn(min=48.dp)",
                    )
                )
            elif not has_text_align:
                issues.append(
                    Issue(
                        file=str(file_path),
                        line=line_no,
                        severity="LOW",
                        category="Timer Alignment",
                        title="Timer text without textAlign",
                        description="计时器数字没有居中对齐",
                        code_snippet=box_content[:100],
                        suggestion="添加 textAlign = TextAlign.Center 提升视觉效果",
                    )
                )

        # 也检查 TurnIndicator 函数中的直接 Text
        turn_indicator_pattern = r"fun TurnIndicator\s*\([^)]+\)"
        for match in re.finditer(turn_indicator_pattern, content):
            line_no = content[: match.start()].count("\n") + 1
            func_start = match.start()

            # 找到函数结束位置
            brace_count = 0
            func_end = -1
            for i in range(func_start, min(len(content), func_start + 3000)):
                if content[i] == "{":
                    brace_count += 1
                elif content[i] == "}":
                    brace_count -= 1
                    if brace_count == 0:
                        func_end = i
                        break

            if func_end > 0:
                func_content = content[func_start:func_end]

                # 查找 timeRemaining 处理
                time_pattern = r"String\.format\s*\([^)]+\)"
                if re.search(time_pattern, func_content):
                    # 查找格式化后的显示
                    text_pattern = r"Text\s*\([^)]*timeText[^)]*\)"
                    for text_match in re.finditer(text_pattern, func_content):
                        text_start = func_content.rfind("\n", 0, text_match.start())
                        text_line = func_content[text_start : text_match.end()].strip()

                        has_width = "width" in text_line or "widthIn" in text_line

                        if not has_width:
                            issues.append(
                                Issue(
                                    file=str(file_path),
                                    line=line_no,
                                    severity="HIGH",
                                    category="Timer Jitter",
                                    title="Timer display in TurnIndicator without fixed width",
                                    description="TurnIndicator 中的计时器 Text 没有固定宽度",
                                    code_snippet=text_line[:100],
                                    suggestion="添加 Modifier.width(56.dp) 固定宽度",
                                )
                            )

        return issues

    def _analyze_elo_score_display(self, content: str, file_path: Path) -> List[Issue]:
        """分析 ELO/分数显示"""
        issues = []

        # ELO 显示的模式
        elo_patterns = [
            r"Text\s*\([^)]*(?:elo|score|points|rankName)",
        ]

        for pattern in elo_patterns:
            for match in re.finditer(pattern, content):
                line_no = content[: match.start()].count("\n") + 1
                line_start = content.rfind("\n", 0, match.start()) + 1
                line_end = content.find("\n", match.start())
                line_content = content[line_start:line_end].strip()

                # 跳过 AssistChip/Chip 中的 label，风险很低
                if "AssistChip" in line_content or "Chip(" in line_content:
                    continue

                # 跳过 rankName - 变化不大，风险低
                if "rankName" in line_content and "Text(" in line_content:
                    continue

                # 检查是否是真正的动态内容
                if (
                    "elo" in line_content.lower()
                    or "score" in line_content.lower()
                    or "points" in line_content.lower()
                ):
                    # ELO 数字变化较大，需要固定宽度
                    if not re.search(r"\.(?:width|widthIn)\s*\(", line_content):
                        issues.append(
                            Issue(
                                file=str(file_path),
                                line=line_no,
                                severity="MEDIUM",
                                category="Score Jitter",
                                title="ELO/score display without fixed width",
                                description="ELO/分数变化时可能导致宽度跳动",
                                code_snippet=line_content[:100],
                                suggestion="添加 Modifier.width(60.dp) 固定宽度",
                            )
                        )

        return issues

    def _analyze_counter_display(self, content: str, file_path: Path) -> List[Issue]:
        """分析计数器显示"""
        issues = []

        # 计数器模式
        counter_patterns = [
            r"Text\s*\([^)]*moveNumber",
            r"Text\s*\([^)]*moveCount",
            r"Text\s*\([^)]*history_count",
            r"Text\s*\([^)]*moves_count",
        ]

        for pattern in counter_patterns:
            for match in re.finditer(pattern, content):
                line_no = content[: match.start()].count("\n") + 1
                line_start = content.rfind("\n", 0, match.start()) + 1
                line_end = content.find("\n", match.start())
                line_content = content[line_start:line_end].strip()

                # 检查是否在已有约束的容器中
                if self._has_width_constraint(content, match.start()):
                    continue

                if self._is_in_row_with_spacing(content, match.start()):
                    continue

                issues.append(
                    Issue(
                        file=str(file_path),
                        line=line_no,
                        severity="LOW",
                        category="Counter Jitter",
                        title="Counter display without width constraint",
                        description="计数器数字变化时可能轻微抖动",
                        code_snippet=line_content[:100],
                        suggestion="如果计数器在独立行中，添加 Modifier.widthIn(min=48.dp)",
                    )
                )

        return issues

    def _analyze_stat_card(self, content: str, file_path: Path) -> List[Issue]:
        """分析统计卡片数值显示"""
        issues = []

        # 查找 StatCard 函数并分析内部的 Text
        stat_pattern = r"private fun StatCard\s*\("

        for match in re.finditer(stat_pattern, content):
            func_start = match.start()
            line_no = content[: match.start()].count("\n") + 1

            # 找到函数体范围
            brace_count = 0
            func_end = -1
            for i in range(func_start, min(len(content), func_start + 2000)):
                if content[i] == "{":
                    brace_count += 1
                elif content[i] == "}":
                    brace_count -= 1
                    if brace_count == 0:
                        func_end = i
                        break

            if func_end > 0:
                func_content = content[func_start:func_end]

                # 查找 headlineMedium 的 Text
                text_pattern = r"Text\s*\([^)]*headlineMedium[^)]*\)"
                for text_match in re.finditer(text_pattern, func_content):
                    text_line_start = func_content.rfind("\n", 0, text_match.start())
                    text_line = func_content[text_line_start : text_match.end()].strip()

                    # 检查是否有宽度约束
                    has_width = "width" in text_line or "widthIn" in text_line

                    if not has_width:
                        issues.append(
                            Issue(
                                file=str(file_path),
                                line=line_no,
                                severity="MEDIUM",
                                category="Stat Jitter",
                                title="Stat card value without fixed width",
                                description="StatCard 中的数值 Text 没有固定宽度",
                                code_snippet=text_line[:100],
                                suggestion="添加 Modifier.widthIn(min=80.dp) 防止抖动",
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

        # 检查是否是 UI 文件
        if not self._is_ui_file(file_path):
            return

        self.stats["total_files"] += 1

        # 1. 分析计时器显示
        timer_issues = self._analyze_timer_display(content, file_path)
        self.issues.extend(timer_issues)

        # 2. 分析 ELO/分数显示
        elo_issues = self._analyze_elo_score_display(content, file_path)
        self.issues.extend(elo_issues)

        # 3. 分析计数器显示
        counter_issues = self._analyze_counter_display(content, file_path)
        self.issues.extend(counter_issues)

        # 4. 分析统计卡片
        stat_issues = self._analyze_stat_card(content, file_path)
        self.issues.extend(stat_issues)

        self.stats["total_issues"] = len(self.issues)

    def analyze_directory(self, directory: str) -> None:
        """分析整个目录"""
        kotlin_dir = Path(directory)

        for root, dirs, files in os.walk(kotlin_dir):
            # 跳过不需要的目录
            dirs[:] = [
                d
                for d in dirs
                if d
                not in [
                    "test",
                    "androidTest",
                    "build",
                    ".gradle",
                    "build",
                    "dto",
                    "model",
                    "di",
                    "crypto",
                    "util",
                    "ads",
                ]
            ]

            for file in files:
                if file.endswith(".kt"):
                    self.analyze_file(Path(root) / file)

    def generate_report(self) -> str:
        """生成分析报告"""
        report = []
        report.append("=" * 90)
        report.append("📐 Smart Text Width Jitter Detection Report")
        report.append("   智能文本抖动检测 - 专注于真正需要修复的问题")
        report.append("=" * 90)
        report.append("")

        # 统计
        high_count = len([i for i in self.issues if i.severity == "HIGH"])
        medium_count = len([i for i in self.issues if i.severity == "MEDIUM"])
        low_count = len([i for i in self.issues if i.severity == "LOW"])

        report.append("📊 Summary")
        report.append("-" * 50)
        report.append(f"  🔴 HIGH Severity:    {high_count}  ← 需要立即修复")
        report.append(f"  🟡 MEDIUM Severity:  {medium_count}  ← 建议修复")
        report.append(f"  🟢 LOW Severity:     {low_count}   ← 可选改进")
        report.append(f"  📝 Total Issues:     {len(self.issues)}")
        report.append(f"  📁 Files Scanned:    {self.stats['total_files']}")
        report.append("")

        # 按严重性分组
        severity_order = {"HIGH": 0, "MEDIUM": 1, "LOW": 2}
        self.issues.sort(key=lambda x: (severity_order.get(x.severity, 3), x.line))

        # HIGH 优先级问题
        if high_count > 0:
            report.append("")
            report.append("=" * 90)
            report.append("🔴 HIGH Severity Issues (需要立即修复)")
            report.append("=" * 90)
            report.append("")
            report.append("这些是真正会导致明显抖动的计时器问题：")
            report.append("")

            high_issues = [i for i in self.issues if i.severity == "HIGH"]
            for issue in high_issues:
                self._format_issue(report, issue)

        # MEDIUM 优先级问题
        if medium_count > 0:
            report.append("")
            report.append("=" * 90)
            report.append("🟡 MEDIUM Severity Issues (建议修复)")
            report.append("=" * 90)
            report.append("")
            report.append("这些是分数/段位显示，可能会有轻微抖动：")
            report.append("")

            medium_issues = [i for i in self.issues if i.severity == "MEDIUM"]
            for issue in medium_issues:
                self._format_issue(report, issue)

        # LOW 优先级问题
        if low_count > 0:
            report.append("")
            report.append("=" * 90)
            report.append("🟢 LOW Severity Issues (可选改进)")
            report.append("=" * 90)
            report.append("")
            report.append("这些是计数器等，影响较小：")
            report.append("")

            low_issues = [i for i in self.issues if i.severity == "LOW"]
            for issue in low_issues:
                self._format_issue(report, issue)

        # 解决方案
        report.append("")
        report.append("=" * 90)
        report.append("💡 Solutions / 解决方案")
        report.append("=" * 90)
        report.append("""
1. 计时器固定宽度 (HIGH)
   ─────────────────────────────────────────────────────────
   ✅ 正确做法:
      Box(modifier = Modifier.width(56.dp).background(...)) {
          Text(
              text = timeText,
              textAlign = TextAlign.Center  // 居中对齐
          )
      }

2. 统计卡片数值 (MEDIUM)
   ─────────────────────────────────────────────────────────
   ✅ 正确做法:
      Text(
          text = value,
          modifier = Modifier.widthIn(min = 80.dp),
          textAlign = TextAlign.Center
      )

3. ELO/分数固定宽度 (MEDIUM)
   ─────────────────────────────────────────────────────────
   ✅ 正确做法:
      Text(
          text = elo.toString(),
          modifier = Modifier.width(60.dp),  // 4位数字足够
          fontFamily = FontFamily.Monospace  // 等宽数字
      )

4. 计数器可选处理 (LOW)
   ─────────────────────────────────────────────────────────
   • 如果计数器在独立行，添加 widthIn
   • 如果在 Row 的 SpaceBetween 中，可以忽略
""")

        return "\n".join(report)

    def _format_issue(self, report: List[str], issue: Issue) -> None:
        """格式化单个问题"""
        report.append(f"📍 {issue.file}:{issue.line}")
        report.append(f"   {issue.title}")
        report.append(f"   💻 {issue.code_snippet[:80]}...")
        report.append(f"   💡 {issue.suggestion}")
        report.append("")

    def run(self, directory: str, output_file: Optional[str] = None) -> str:
        """运行分析"""
        print(f"🔍 Smart jitter detection in: {directory}")

        self.analyze_directory(directory)
        report = self.generate_report()

        if output_file:
            with open(output_file, "w", encoding="utf-8") as f:
                f.write(report)
            print(f"📄 Report saved to: {output_file}")

        return report


def main():
    import argparse

    parser = argparse.ArgumentParser(description="Smart Text Width Jitter Detector")
    parser.add_argument(
        "directory",
        nargs="?",
        default="/home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java",
        help="Directory to analyze",
    )
    parser.add_argument("-o", "--output", help="Output file path")

    args = parser.parse_args()

    detector = SmartJitterDetector("/home/de/works/rainstorm")
    report = detector.run(args.directory, args.output)

    print(report)


if __name__ == "__main__":
    main()
