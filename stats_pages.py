#!/usr/bin/env python3
"""
Android 页面文字和颜色统计 + 问题检测
输出详细报告，包含行号、上下文和建议修复
"""

import os
import re
from pathlib import Path
from typing import Dict, List, Set, Tuple, Optional

# 所有页面文件
SCREENS_DIR = Path(
    "kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens"
)
STRINGS_FILE = Path("kotlin-rainstorm-client/app/src/main/res/values/strings.xml")

# 统计结果
results = {}

# 问题类型定义
ISSUE_TYPES = {
    "HARDCODED_CHINESE": {
        "severity": "ERROR",
        "desc": "硬编码中文",
        "fix": "提取到 strings.xml，使用 stringResource()",
    },
    "TOPBAR_ERROR_COLOR": {
        "severity": "ERROR",
        "desc": "TopAppBar 使用 error 颜色",
        "fix": "改为 MaterialTheme.colorScheme.primary",
    },
    "CONFIRM_BUTTON_ERROR": {
        "severity": "ERROR",
        "desc": "确认按钮使用 error 颜色",
        "fix": "使用 ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)",
    },
    "HARDCODED_COLOR": {
        "severity": "WARNING",
        "desc": "硬编码颜色值",
        "fix": "使用 MaterialTheme.colorScheme 中的颜色",
    },
    "CUSTOM_COLOR_CLASS": {
        "severity": "WARNING",
        "desc": "使用自定义颜色类 (Success/Error/Warning)",
        "fix": "使用 MaterialTheme.colorScheme 中的语义化颜色",
    },
    "DISMISS_BUTTON_PRIMARY": {
        "severity": "WARNING",
        "desc": "取消按钮使用 primary 颜色",
        "fix": "使用默认颜色或 surface",
    },
    "CARD_ERROR_BACKGROUND": {
        "severity": "WARNING",
        "desc": "Card 使用 error/warning 作为背景色",
        "fix": "使用 surfaceVariant 或 primaryContainer",
    },
    "ALERT_TITLE_ERROR": {
        "severity": "WARNING",
        "desc": "AlertDialog 标题使用 error 颜色",
        "fix": "使用 MaterialTheme.colorScheme.onSurface",
    },
}


def get_line_content(lines: List[str], line_num: int, context: int = 2) -> str:
    """获取指定行及其上下文"""
    start = max(0, line_num - context)
    end = min(len(lines), line_num + context + 1)

    result = []
    for i in range(start, end):
        prefix = ">>> " if i == line_num else "    "
        result.append(f"{prefix}{i + 1:4d}: {lines[i].rstrip()}")

    return "\n".join(result)


def count_string_resources(content: str) -> Tuple[int, Set[str]]:
    """统计 stringResource 调用"""
    pattern = r"stringResource\s*\(\s*R\.string\.(\w+)\s*\)"
    matches = re.findall(pattern, content)
    return len(matches), set(matches)


def count_button_colors(content: str) -> Dict[str, int]:
    """统计按钮颜色使用"""
    colors = {
        "primary": 0,
        "error": 0,
        "success": 0,
        "warning": 0,
        "primaryContainer": 0,
        "secondaryContainer": 0,
        "errorContainer": 0,
        "surfaceVariant": 0,
        "surface": 0,
        "secondary": 0,
        "tertiary": 0,
    }

    patterns = {
        "primary": r"MaterialTheme\.colorScheme\.primary",
        "error": r"MaterialTheme\.colorScheme\.error",
        "success": r"Success|success",
        "warning": r"Warning|warning",
        "primaryContainer": r"MaterialTheme\.colorScheme\.primaryContainer",
        "secondaryContainer": r"MaterialTheme\.colorScheme\.secondaryContainer",
        "errorContainer": r"MaterialTheme\.colorScheme\.errorContainer",
        "surfaceVariant": r"MaterialTheme\.colorScheme\.surfaceVariant",
        "surface": r"MaterialTheme\.colorScheme\.surface",
        "secondary": r"MaterialTheme\.colorScheme\.secondary",
        "tertiary": r"MaterialTheme\.colorScheme\.tertiary",
    }

    for color, pattern in patterns.items():
        matches = re.findall(pattern, content)
        colors[color] = len(matches)

    return colors


def check_hardcoded_chinese(lines: List[str]) -> List[Dict]:
    """检测硬编码中文"""
    issues = []
    chinese_pattern = re.compile(r"[\u4e00-\u9fff]+")

    for i, line in enumerate(lines):
        # 跳过 stringResource 调用
        if "stringResource" in line:
            continue

        # 跳过注释
        stripped = line.strip()
        if stripped.startswith("//"):
            continue

        # 检测中文字符
        matches = chinese_pattern.findall(line)
        if matches:
            # 排除常见英文单词
            exclude_words = {
                "Game",
                "Mode",
                "Player",
                "Online",
                "Local",
                "AI",
                "VIP",
                "Web",
                "API",
                "HTTP",
                "TCP",
                "UDP",
                "SQL",
                "JSON",
                "XML",
            }
            chinese_words = [m for m in matches if m not in exclude_words]

            if chinese_words:
                issues.append(
                    {
                        "line": i + 1,
                        "content": line.strip(),
                        "chinese": chinese_words[:3],
                        "fix_suggestion": f"添加 stringResource 并移除硬编码中文",
                    }
                )

    return issues


def check_topbar_error_color(lines: List[str]) -> List[Dict]:
    """检测 TopAppBar 使用 error 颜色"""
    issues = []

    for i, line in enumerate(lines):
        if "TopAppBar" in line and "containerColor" in line:
            # 检查后面几行是否包含 error
            context = " ".join(lines[i : i + 5])
            if "error" in context.lower():
                issues.append(
                    {
                        "line": i + 1,
                        "content": lines[i].strip(),
                        "context": get_line_content(lines, i, 2),
                        "fix_suggestion": "containerColor = MaterialTheme.colorScheme.primary",
                    }
                )

    return issues


def check_confirm_button_error(lines: List[str]) -> List[Dict]:
    """检测确认按钮使用 error 颜色"""
    issues = []

    for i, line in enumerate(lines):
        if "confirmButton" in line and "Button" in line:
            # 检查后面几行是否包含 error
            context = " ".join(lines[i : i + 8])
            if "error" in context:
                issues.append(
                    {
                        "line": i + 1,
                        "content": lines[i].strip(),
                        "context": get_line_content(lines, i, 3),
                        "fix_suggestion": "改为默认 Button 或使用 primary 颜色",
                    }
                )

    return issues


def check_custom_color_class(lines: List[str]) -> List[Dict]:
    """检测使用 Success/Error/Warning 自定义颜色类（排除从 theme 导入的）"""
    issues = []

    # 检查文件是否有从 theme 导入颜色
    has_theme_import = False
    for line in lines:
        if "import" in line and (
            "theme" in line.lower()
            or "Success" in line
            or "Error" in line
            or "Warning" in line
        ):
            if "presentation.ui.theme" in line:
                has_theme_import = True
                break

    if not has_theme_import:
        for i, line in enumerate(lines):
            # 检测 import（排除从 theme 导入的）
            if "import" in line and (
                "Success" in line or "Error" in line or "Warning" in line
            ):
                if "MaterialTheme" not in line and "theme" not in line.lower():
                    issues.append(
                        {
                            "line": i + 1,
                            "content": line.strip(),
                            "fix_suggestion": "使用 MaterialTheme.colorScheme.primary/error/warning",
                        }
                    )

            # 检测使用
            if (
                re.search(r"\b(Success|Error|Warning)\b", line)
                and "MaterialTheme" not in line
            ):
                if "import" not in line:
                    issues.append(
                        {
                            "line": i + 1,
                            "content": line.strip(),
                            "context": get_line_content(lines, i, 1),
                            "fix_suggestion": "替换为 MaterialTheme.colorScheme 中的对应颜色",
                        }
                    )

    return issues


def check_dismiss_button_primary(lines: List[str]) -> List[Dict]:
    """检测取消按钮使用 primary 颜色"""
    issues = []

    for i, line in enumerate(lines):
        if "dismissButton" in line and "TextButton" in line:
            context = " ".join(lines[i : i + 10])
            if "primary" in context:
                issues.append(
                    {
                        "line": i + 1,
                        "content": lines[i].strip(),
                        "context": get_line_content(lines, i, 3),
                        "fix_suggestion": "移除 containerColor 参数，使用默认颜色",
                    }
                )

    return issues


def check_card_error_background(lines: List[str]) -> List[Dict]:
    """检测 Card 使用 error/warning 作为背景色（排除 errorContainer/warningContainer）"""
    issues = []

    for i, line in enumerate(lines):
        if "Card" in line and "cardColors" in line:
            context = " ".join(lines[i : i + 5])
            # 只检测硬编码的 error/warning，不检测 errorContainer/warningContainer
            if (
                "error" in context.lower() or "warning" in context.lower()
            ) and "Container" not in context:
                issues.append(
                    {
                        "line": i + 1,
                        "content": lines[i].strip(),
                        "context": get_line_content(lines, i, 2),
                        "fix_suggestion": "使用 surfaceVariant 或 primaryContainer",
                    }
                )

    return issues


def check_alert_title_error(lines: List[str]) -> List[Dict]:
    """检测 AlertDialog 标题使用 error 颜色"""
    issues = []

    for i, line in enumerate(lines):
        if "AlertDialog" in line:
            context = " ".join(lines[i : i + 15])
            if "color.*error" in context or "error.*color" in context:
                issues.append(
                    {
                        "line": i + 1,
                        "content": lines[i].strip(),
                        "context": get_line_content(lines, i, 5),
                        "fix_suggestion": "标题使用默认颜色",
                    }
                )

    return issues


def analyze_screen(file_path: Path) -> Dict:
    """分析单个页面文件"""
    with open(file_path, "r", encoding="utf-8") as f:
        content = f.read()

    lines = content.split("\n")
    rel_path = file_path.relative_to(SCREENS_DIR)
    screen_name = rel_path.parent.name + "/" + rel_path.stem

    string_count, resources = count_string_resources(content)
    colors = count_button_colors(content)

    # 检测各种问题
    all_issues = []

    hardcoded_chinese = check_hardcoded_chinese(lines)
    for issue in hardcoded_chinese:
        all_issues.append({"type": "HARDCODED_CHINESE", **issue})

    topbar_error = check_topbar_error_color(lines)
    for issue in topbar_error:
        all_issues.append({"type": "TOPBAR_ERROR_COLOR", **issue})

    confirm_error = check_confirm_button_error(lines)
    for issue in confirm_error:
        all_issues.append({"type": "CONFIRM_BUTTON_ERROR", **issue})

    custom_color = check_custom_color_class(lines)
    for issue in custom_color:
        all_issues.append({"type": "CUSTOM_COLOR_CLASS", **issue})

    dismiss_primary = check_dismiss_button_primary(lines)
    for issue in dismiss_primary:
        all_issues.append({"type": "DISMISS_BUTTON_PRIMARY", **issue})

    card_error = check_card_error_background(lines)
    for issue in card_error:
        all_issues.append({"type": "CARD_ERROR_BACKGROUND", **issue})

    alert_title = check_alert_title_error(lines)
    for issue in alert_title:
        all_issues.append({"type": "ALERT_TITLE_ERROR", **issue})

    return {
        "name": screen_name,
        "file": str(file_path),
        "string_count": string_count,
        "strings": resources,
        "colors": colors,
        "issues": all_issues,
    }


def generate_fix_patch(screen: Dict, issue: Dict) -> str:
    """生成修复补丁"""
    issue_type = issue["type"]
    info = ISSUE_TYPES.get(issue_type, {})
    fix = info.get("fix", "")

    lines = []
    lines.append(f"  文件: {screen['file']}")
    lines.append(f"  行号: {issue.get('line', 'N/A')}")
    lines.append(f"  问题: {info.get('desc', 'Unknown')}")
    lines.append(f"  建议修复: {fix}")
    if "content" in issue:
        lines.append(f"  当前代码: {issue['content'][:100]}")

    return "\n".join(lines)


def main():
    print("=" * 80)
    print("Android 页面文字和颜色统计 + 详细问题检测报告")
    print("=" * 80)
    print()

    kt_files = list(SCREENS_DIR.rglob("*.kt"))

    total_strings = 0
    total_colors = {}
    all_issues = []

    for color in [
        "primary",
        "error",
        "success",
        "warning",
        "primaryContainer",
        "secondaryContainer",
        "errorContainer",
        "surfaceVariant",
        "surface",
        "secondary",
        "tertiary",
    ]:
        total_colors[color] = 0

    for kt_file in kt_files:
        content = open(kt_file, "r", encoding="utf-8").read()
        if "@Composable" not in content:
            continue

        result = analyze_screen(kt_file)
        results[result["name"]] = result

        total_strings += result["string_count"]
        for color, count in result["colors"].items():
            total_colors[color] += count

        if result["issues"]:
            for issue in result["issues"]:
                all_issues.append(
                    {"screen": result["name"], "file": result["file"], **issue}
                )

    sorted_results = sorted(results.values(), key=lambda x: x["name"])

    # ============================================================
    # 详细问题报告
    # ============================================================
    print("=" * 80)
    print("🔍 详细问题报告")
    print("=" * 80)

    if not all_issues:
        print("\n✅ 没有检测到问题!")
    else:
        # 按严重程度分组
        errors = [
            i
            for i in all_issues
            if ISSUE_TYPES.get(i["type"], {}).get("severity") == "ERROR"
        ]
        warnings = [
            i
            for i in all_issues
            if ISSUE_TYPES.get(i["type"], {}).get("severity") == "WARNING"
        ]

        print(f"\n❌ 严重问题 ({len(errors)} 个)")
        print("-" * 80)
        for issue in errors:
            print(f"\n📱 {issue['screen']}")
            print(
                f"   行 {issue.get('line', 'N/A')}: {ISSUE_TYPES[issue['type']]['desc']}"
            )
            if "content" in issue:
                print(f"   代码: {issue['content'][:80]}")
            if "fix_suggestion" in issue:
                print(f"   修复: {issue['fix_suggestion']}")

        print(f"\n⚠️  警告 ({len(warnings)} 个)")
        print("-" * 80)
        for issue in warnings:
            print(f"\n📱 {issue['screen']}")
            print(
                f"   行 {issue.get('line', 'N/A')}: {ISSUE_TYPES[issue['type']]['desc']}"
            )
            if "content" in issue:
                print(f"   代码: {issue['content'][:80]}")
            if "fix_suggestion" in issue:
                print(f"   修复: {issue['fix_suggestion']}")

    # ============================================================
    # 每个页面的详细报告
    # ============================================================
    print("\n" + "=" * 80)
    print("📋 各页面详细报告")
    print("=" * 80)

    for screen in sorted_results:
        print(f"\n{'=' * 80}")
        print(f"📱 {screen['name']}")
        print(f"   文件: {screen['file']}")
        print(f"   文字: {screen['string_count']} 处 stringResource")
        print(
            f"   颜色: primary={screen['colors']['primary']}, error={screen['colors']['error']}"
        )

        if screen["issues"]:
            print(f"   问题: {len(screen['issues'])} 个")
            for issue in screen["issues"]:
                issue_info = ISSUE_TYPES.get(issue["type"], {})
                severity_icon = "❌" if issue_info.get("severity") == "ERROR" else "⚠️"
                print(
                    f"      {severity_icon} [{issue['type']}] 行{issue.get('line', '?')}: {issue_info.get('desc', 'Unknown')}"
                )
        else:
            print(f"   ✅ 无问题")

    # ============================================================
    # 汇总统计
    # ============================================================
    print("\n" + "=" * 80)
    print("📊 汇总统计")
    print("=" * 80)
    print(f"页面总数: {len(results)}")
    print(f"文字总数: {total_strings}")
    print(f"问题总数: {len(all_issues)}")
    print(f"  - 严重: {len(errors)}")
    print(f"  - 警告: {len(warnings)}")
    print()
    print("颜色使用频率:")
    sorted_colors = sorted(total_colors.items(), key=lambda x: x[1], reverse=True)
    for color, count in sorted_colors:
        if count > 0:
            bar = "█" * min(count // 2, 35)
            print(f"  {color:20s}: {count:3d} {bar}")

    # ============================================================
    # 修复建议
    # ============================================================
    if all_issues:
        print("\n" + "=" * 80)
        print("🔧 修复建议")
        print("=" * 80)

        # 按文件分组
        by_file = {}
        for issue in all_issues:
            f = issue["file"]
            if f not in by_file:
                by_file[f] = []
            by_file[f].append(issue)

        for file_path, issues in by_file.items():
            screen_name = Path(file_path).stem
            print(f"\n📄 {file_path}")
            print("-" * 80)

            for i, issue in enumerate(issues, 1):
                issue_info = ISSUE_TYPES.get(issue["type"], {})
                print(
                    f"\n  [{i}] {issue_info.get('desc', 'Unknown')} (行{issue.get('line', '?')})"
                )
                print(f"      修复: {issue_info.get('fix', 'N/A')}")
                if "context" in issue:
                    print(f"      上下文:")
                    for line in issue["context"].split("\n"):
                        print(f"        {line}")

    # ============================================================
    # 生成修复脚本
    # ============================================================
    print("\n" + "=" * 80)
    print("📝 快速修复脚本")
    print("=" * 80)
    print("""
# 以下命令可以快速修复常见问题:

# 1. 提取硬编码中文到 strings.xml
# 手动处理：查找硬编码中文，添加到 strings.xml

# 2. 修复 TopAppBar error 颜色
sed -i 's/containerColor = MaterialTheme.colorScheme.error/containerColor = MaterialTheme.colorScheme.primary/g' \\
    kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/*/*.kt

# 3. 修复确认按钮 error 颜色
sed -i 's/Button.*containerColor.*error/Button/g' \\
    kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/*/*.kt

# 4. 替换自定义颜色类为 MaterialTheme
sed -i 's/Success/MaterialTheme.colorScheme.primary/g' \\
    kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/*/*.kt
sed -i 's/Error/MaterialTheme.colorScheme.error/g' \\
    kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/*/*.kt
sed -i 's/Warning/MaterialTheme.colorScheme.onSurface/g' \\
    kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/*/*.kt
""")


if __name__ == "__main__":
    main()
