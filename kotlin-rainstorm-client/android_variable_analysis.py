#!/usr/bin/env python3
"""
Android Variable Lifecycle & Assignment Analyzer v3.1 (Simple & Accurate)

使用方法：
    python3 android_variable_analysis.py /path/to/android/project
"""

import os
import sys
import json
import re
import argparse
from pathlib import Path
from dataclasses import dataclass
from typing import List, Dict, Set
from enum import Enum
from collections import defaultdict


class Severity(Enum):
    CRITICAL = "critical"
    HIGH = "high"
    MEDIUM = "medium"
    LOW = "low"


@dataclass
class VariableIssue:
    issue_type: str
    severity: Severity
    line_number: int
    description: str
    context: str
    code_snippet: str
    suggestion: str
    impact: str


class SimpleVariableAnalyzer:
    """简化版变量分析器 - 只关注真正的 var"""

    def __init__(self, project_path: str, verbose: bool = False):
        self.project_path = Path(project_path)
        self.verbose = verbose
        self.issues: List[VariableIssue] = []
        self.variables: Dict[str, Dict] = {}

    def run(self):
        print("=" * 70)
        print("🔍 Android Variable Lifecycle Analyzer v3.1")
        print("=" * 70)
        print(f"📁 Analyzing: {self.project_path}")
        print()

        kotlin_files = list(self.project_path.rglob("*.kt"))
        print(f"📁 Found {len(kotlin_files)} Kotlin files")
        print("-" * 70)

        # 收集所有 var 声明和赋值
        for f in kotlin_files:
            self._analyze_file(f)

        # 检测问题
        self._detect_issues()
        self._print_summary()
        return self.issues

    def _analyze_file(self, file_path: Path):
        """分析单个文件"""
        try:
            content = file_path.read_text(encoding="utf-8")
        except Exception:
            return

        lines = content.split("\n")
        in_data_class = False
        brace_count = 0
        in_class_body = False

        for i, line in enumerate(lines, 1):
            line_stripped = line.strip()

            # 跳过注释
            if line_stripped.startswith("//"):
                continue

            # 检测 data class 开始
            if "data class" in line_stripped:
                in_data_class = True
                brace_count = 0
                continue

            # 检测普通 class/object 开始（用于确定是否在类体内）
            if re.match(
                r"^(?:public|private|protected|internal)?\s*class\s+\w+", line_stripped
            ):
                in_data_class = False  # 不是 data class
                brace_count = 0
                in_class_body = "{" in line_stripped
                continue

            # 检测 object
            if re.match(
                r"^(?:public|private|protected|internal)?\s*object\s+\w+", line_stripped
            ):
                in_data_class = False
                in_class_body = "{" in line_stripped
                continue

            # 检测 { 增加，} 减少
            if in_class_body or in_data_class:
                brace_count += line_stripped.count("{") - line_stripped.count("}")
                if brace_count <= 0 and "{" not in line_stripped:
                    in_class_body = False
                    in_data_class = False

            # 跳过 data class 内的所有行（data class 字段用 val）
            if in_data_class:
                continue

            # 跳过 class/object 体内的行
            if in_class_body:
                pass  # 继续分析类体内的 var

            # 检测 var 声明 - 只匹配类体内或顶级的 var
            # 格式: @Annotation? modifiers? var name: Type = value
            var_match = re.match(
                r"^\s*(?:@\w+\s+)?"  # 可选注解
                r"(?:public|private|protected|internal)?\s*"  # 可选修饰符
                r"(lateinit\s+)?"  # 可选 lateinit
                r"(var)\s+"  # var 关键字
                r"(\w+)"  # 变量名
                r"(?:\s*:\s*([\w?<>.\[\]]*))?"  # 可选类型
                r"(?:\s*=\s*(.+))?",  # 可选初始化
                line_stripped,
            )

            if var_match:
                # 跳过 if/when/for 内的变量声明
                if re.match(r"^(if|when|for|while)\s*", line_stripped):
                    continue

                groups = var_match.groups()
                if len(groups) >= 4:
                    lateinit_kw, keyword, var_name, var_type, initializer = (
                        groups[0],
                        groups[1],
                        groups[2],
                        groups[3] if len(groups) > 3 else None,
                        groups[4] if len(groups) > 4 else None,
                    )

                    is_lateinit = lateinit_kw is not None and "lateinit" in lateinit_kw
                    file_short = str(file_path).split("/")[-1]
                    key = f"{file_short}:{var_name}"

                    self.variables[key] = {
                        "name": var_name,
                        "file": str(file_path),
                        "declared_type": var_type or "infer",
                        "declared_line": i,
                        "is_lateinit": is_lateinit,
                        "runtime_assignments": [],
                    }

                    if self.verbose:
                        print(f"  📝 {var_name} at {file_short}:{i}")

                    continue

            # 检测运行时赋值
            for key, var_info in self.variables.items():
                var_name = var_info["name"]

                # 直接赋值 (排除声明)
                assign_match = re.match(
                    rf"^\s*(?!.*\b(?:val|var|fun|class|interface|object|companion)\s+)"
                    rf"({re.escape(var_name)})\s*=\s*(.+)",
                    line_stripped,
                )

                if assign_match:
                    value = assign_match.group(2)[:50].strip()
                    var_info["runtime_assignments"].append({"line": i, "value": value})
                    continue

                # 复合赋值
                compound_match = re.match(
                    rf"^\s*({re.escape(var_name)})\s*(\+=|-=|\*=|/=)\s*(.+)",
                    line_stripped,
                )

                if compound_match:
                    op = compound_match.group(2)
                    value = f"{op} {compound_match.group(3)[:30].strip()}"
                    var_info["runtime_assignments"].append({"line": i, "value": value})

    def _detect_issues(self):
        """检测问题"""
        for key, var_info in self.variables.items():
            assigns = var_info["runtime_assignments"]
            count = len(assigns)
            name = var_info["name"]
            file_short = var_info["file"].split("/")[-1]
            line_num = var_info["declared_line"]

            # 过度赋值 (>= 5 次)
            if count >= 5:
                self.issues.append(
                    VariableIssue(
                        issue_type="over_assignment",
                        severity=Severity.HIGH,
                        line_number=assigns[-1]["line"] if assigns else line_num,
                        description=f"Variable '{name}' assigned {count} times at runtime",
                        context=f"{file_short}.{name}",
                        code_snippet=self._format_assignments(assigns[:5]),
                        suggestion="Consider using StateFlow for state management",
                        impact="Frequent mutations make code hard to track",
                    )
                )
            elif count >= 3:
                self.issues.append(
                    VariableIssue(
                        issue_type="over_assignment",
                        severity=Severity.MEDIUM,
                        line_number=assigns[-1]["line"] if assigns else line_num,
                        description=f"Variable '{name}' assigned {count} times",
                        context=f"{file_short}.{name}",
                        code_snippet=self._format_assignments(assigns[:3]),
                        suggestion="Review if StateFlow can help",
                        impact="Multiple assignment points increase complexity",
                    )
                )

            # Lateinit 未初始化
            if var_info["is_lateinit"] and count == 0:
                self.issues.append(
                    VariableIssue(
                        issue_type="lateinit_not_initialized",
                        severity=Severity.HIGH,
                        line_number=line_num,
                        description=f"lateinit var '{name}' may not be initialized",
                        context=f"{file_short}.{name}",
                        code_snippet=f"lateinit var {name}: {var_info['declared_type']}",
                        suggestion="Ensure initialization before use",
                        impact="Throws IllegalStateException",
                    )
                )

            # 只赋值一次的 var
            if count == 1:
                self.issues.append(
                    VariableIssue(
                        issue_type="unnecessary_mutable",
                        severity=Severity.LOW,
                        line_number=line_num,
                        description=f"var '{name}' assigned only once",
                        context=f"{file_short}.{name}",
                        code_snippet=f"var {name}: {var_info['declared_type']}",
                        suggestion="Consider using val",
                        impact="Using val is clearer",
                    )
                )

    def _format_assignments(self, assigns: List[Dict]) -> str:
        if not assigns:
            return ""
        lines = []
        for a in assigns:
            lines.append(f"  [{a['line']}] {a['value']}")
        return "\n".join(lines[:5])

    def _print_summary(self):
        print("\n" + "=" * 70)
        print("📊 ANALYSIS SUMMARY")
        print("=" * 70)

        print(f"📁 Total var variables: {len(self.variables)}")
        print(f"⚠️  Total issues: {len(self.issues)}")
        print()

        by_severity = defaultdict(list)
        for issue in self.issues:
            by_severity[issue.severity.value].append(issue)

        print("By Severity:")
        for severity in ["critical", "high", "medium", "low"]:
            count = len(by_severity.get(severity, []))
            icon = (
                "🔴🔴"
                if severity == "critical"
                else (
                    "🔴"
                    if severity == "high"
                    else ("🟡" if severity == "medium" else "🟢")
                )
            )
            print(f"  {icon} {severity.upper()}: {count}")

        print()

        by_type = defaultdict(list)
        for issue in self.issues:
            by_type[issue.issue_type].append(issue)

        print("By Type:")
        for issue_type, issues in sorted(by_type.items(), key=lambda x: -len(x[1])):
            print(f"  • {issue_type}: {len(issues)}")

        print()

        critical_high = [
            i for i in self.issues if i.severity in [Severity.CRITICAL, Severity.HIGH]
        ]

        if critical_high:
            print("⚠️  ISSUES REQUIRING ATTENTION:")
            print("-" * 70)
            for idx, issue in enumerate(critical_high[:15], 1):
                icon = "🔴🔴" if issue.severity == Severity.CRITICAL else "🔴"
                print(
                    f"\n{idx}. {icon} [{issue.severity.value.upper()}] {issue.issue_type}"
                )
                print(f"   📍 {issue.context}")
                print(f"   📝 {issue.description}")
                print(f"   💻 {issue.code_snippet}")
        else:
            print("✅ No critical/high severity issues found!")

    def export_report(self, output_path: str, format: str = "md"):
        with open(output_path, "w", encoding="utf-8") as f:
            f.write("# Android Variable Analysis Report\n\n")
            f.write(f"- Variables: {len(self.variables)}\n")
            f.write(f"- Issues: {len(self.issues)}\n")
            # ... 简化版报告
        print(f"\n📄 Report saved to: {output_path}")


def main():
    parser = argparse.ArgumentParser(
        description="Analyze Android variable lifecycle",
        formatter_class=argparse.RawDescriptionHelpFormatter,
    )
    parser.add_argument("project_path", nargs="?", default=".")
    parser.add_argument("-o", "--output", dest="output")
    parser.add_argument("-v", "--verbose", action="store_true")

    args = parser.parse_args()

    path = Path(args.project_path)
    if not path.exists():
        print(f"❌ Path not found: {path}")
        sys.exit(1)

    analyzer = SimpleVariableAnalyzer(args.project_path, verbose=args.verbose)
    issues = analyzer.run()

    if args.output:
        analyzer.export_report(args.output)

    # Exit codes
    critical = sum(1 for i in issues if i.severity == Severity.CRITICAL)
    high = sum(1 for i in issues if i.severity == Severity.HIGH)

    if critical > 0:
        print(f"\n🚨 {critical} CRITICAL issues!")
        sys.exit(2)
    elif high > 0:
        print(f"\n⚠️  {high} HIGH severity issues.")
        sys.exit(1)

    print("\n✅ Analysis passed!")
    sys.exit(0)


if __name__ == "__main__":
    main()
