#!/usr/bin/env python3
"""
Android 页面文字和颜色统计 + 问题检测 + 主题对比度检测
输出详细报告，包含行号、上下文和建议修复
"""

import os
import re
from pathlib import Path
from typing import Dict, List, Set, Tuple, Optional
from dataclasses import dataclass

# 所有页面文件
SCREENS_DIR = Path(
    "kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens"
)
STRINGS_FILE = Path("kotlin-rainstorm-client/app/src/main/res/values/strings.xml")

# 统计结果
results = {}

# 问题类型定义
ISSUE_TYPES = {
    "HARDCODED_CHINESE_INFO": {
        "severity": "INFO",
        "desc": "硬编码中文（建议提取到 strings.xml）",
        "fix": "添加 stringResource 以保持代码一致性",
    },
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
    "LOW_CONTRAST_TEXT": {
        "severity": "WARNING",
        "desc": "文字和背景对比度不足",
        "fix": "调整颜色搭配确保可读性",
    },
    "LOW_CONTRAST_BUTTON": {
        "severity": "WARNING",
        "desc": "按钮颜色和背景对比度不足",
        "fix": "确保按钮有足够的视觉层次",
    },
}


@dataclass
class ColorPair:
    """颜色对，用于对比度检测"""

    fg: str  # 前景色（文字）
    bg: str  # 背景色
    component: str  # 组件类型
    line: int
    context: str


def hex_to_rgb(hex_color: str) -> Tuple[float, float, float]:
    """将 hex 颜色转换为 RGB"""
    hex_color = hex_color.strip()
    if hex_color.startswith("#"):
        hex_color = hex_color[1:]

    if len(hex_color) == 3:
        hex_color = "".join([c * 2 for c in hex_color])

    try:
        r = int(hex_color[0:2], 16) / 255.0
        g = int(hex_color[2:4], 16) / 255.0
        b = int(hex_color[4:6], 16) / 255.0
        return (r, g, b)
    except:
        return (0.5, 0.5, 0.5)


def luminance(rgb: Tuple[float, float, float]) -> float:
    """计算颜色的相对亮度"""
    r, g, b = rgb

    # 转换到线性 RGB
    def linear(c):
        if c <= 0.03928:
            return c / 12.92
        return ((c + 0.055) / 1.055) ** 2.4

    r = linear(r)
    g = linear(g)
    g = linear(g)

    return 0.2126 * r + 0.7152 * g + 0.0722 * b


def contrast_ratio(
    rgb1: Tuple[float, float, float], rgb2: Tuple[float, float, float]
) -> float:
    """计算两个颜色的对比度"""
    l1 = luminance(rgb1)
    l2 = luminance(rgb2)

    lighter = max(l1, l2)
    darker = min(l1, l2)

    return (lighter + 0.05) / (darker + 0.05)


# 常见 Material 3 颜色定义
MATERIAL_COLORS = {
    "primary": "#6750A4",
    "onPrimary": "#FFFFFF",
    "primaryContainer": "#EADDFF",
    "onPrimaryContainer": "#21005D",
    "secondary": "#625B71",
    "onSecondary": "#FFFFFF",
    "secondaryContainer": "#E8DEF8",
    "onSecondaryContainer": "#1D192B",
    "tertiary": "#7D5260",
    "onTertiary": "#FFFFFF",
    "tertiaryContainer": "#FFD8E4",
    "onTertiaryContainer": "#31111D",
    "error": "#B3261E",
    "onError": "#FFFFFF",
    "errorContainer": "#F9DEDC",
    "onErrorContainer": "#410E0B",
    "background": "#FFFBFE",
    "onBackground": "#1C1B1F",
    "surface": "#FFFBFE",
    "onSurface": "#1C1B1F",
    "surfaceVariant": "#E7E0EC",
    "onSurfaceVariant": "#49454F",
    "outline": "#79747E",
    "outlineVariant": "#CAC4D0",
    "success": "#388E3C",
    "warning": "#F57C00",
}


def check_contrast(pair: ColorPair) -> Tuple[float, str]:
    """检查颜色对比度，返回 (对比度, 状态)"""
    fg_rgb = MATERIAL_COLORS.get(pair.fg, (0.5, 0.5, 0.5))
    bg_rgb = MATERIAL_COLORS.get(pair.bg, (0.5, 0.5, 0.5))

    if isinstance(fg_rgb, str):
        fg_rgb = hex_to_rgb(fg_rgb)
    if isinstance(bg_rgb, str):
        bg_rgb = hex_to_rgb(bg_rgb)

    ratio = contrast_ratio(fg_rgb, bg_rgb)

    if ratio >= 7.0:
        return ratio, "✅ 优秀 (AAA)"
    elif ratio >= 4.5:
        return ratio, "✅ 良好 (AA)"
    elif ratio >= 3.0:
        return ratio, "⚠️  勉强可读 (大文字)"
    else:
        return ratio, "❌ 对比度不足"


def analyze_theme_contrast() -> List[Dict]:
    """分析主题颜色对比度"""
    issues = []

    # 检测常见颜色组合（只检测可能有问题的组合）
    # 注意：以下组合在实际代码中应该避免使用
    problematic_pairs = [
        # 这些是设计时应该避免的组合
        (
            "onPrimary",
            "primaryContainer",
            "Primary 文字 on Primary Container (代码中已修复)",
        ),
        ("onSurface", "surface", "Surface 文字 on Surface (对比度低，仅标题可用)"),
    ]

    for fg, bg, description in problematic_pairs:
        fg_rgb = MATERIAL_COLORS.get(fg, (0.5, 0.5, 0.5))
        bg_rgb = MATERIAL_COLORS.get(bg, (0.5, 0.5, 0.5))

        if isinstance(fg_rgb, str):
            fg_rgb = hex_to_rgb(fg_rgb)
        if isinstance(bg_rgb, str):
            bg_rgb = hex_to_rgb(bg_rgb)

        ratio = contrast_ratio(fg_rgb, bg_rgb)

        # 只标记严重问题
        if ratio < 3.0:
            issues.append(
                {
                    "type": "LOW_CONTRAST_TEXT",
                    "component": description,
                    "fg": fg,
                    "bg": bg,
                    "ratio": round(ratio, 2),
                    "status": f"❌ 对比度 {ratio:.2f} (代码中应避免此组合)",
                    "fix_suggestion": f"在 {bg} 上使用 on{''.join([c for c in bg if c.isupper()]).lower()}Container 颜色",
                }
            )

    return issues


def detect_color_usage_in_code(content: str) -> List[ColorPair]:
    """检测代码中的颜色使用情况"""
    pairs = []

    # 检测 Card 背景色
    card_pattern = r"CardDefaults\.cardColors\([^)]*containerColor\s*=\s*(\w+)\s*\)"
    for match in re.finditer(card_pattern, content):
        bg_color = match.group(1)
        line_num = content[: match.start()].count("\n") + 1

        # 检测同一行或附近的文字颜色
        context_start = max(0, match.start() - 200)
        context = content[context_start : match.end() + 200]

        # 常见文字颜色组合
        if "primaryContainer" in bg_color:
            pairs.append(
                ColorPair("onPrimaryContainer", bg_color, "Card", line_num, context)
            )
        elif "secondaryContainer" in bg_color:
            pairs.append(
                ColorPair("onSecondaryContainer", bg_color, "Card", line_num, context)
            )
        elif "surfaceVariant" in bg_color:
            pairs.append(
                ColorPair("onSurfaceVariant", bg_color, "Card", line_num, context)
            )
        elif "errorContainer" in bg_color:
            pairs.append(
                ColorPair("onErrorContainer", bg_color, "Card", line_num, context)
            )

    # 检测 TopAppBar 颜色
    topbar_pattern = r"TopAppBar.*?\{"
    for match in re.finditer(topbar_pattern, content):
        line_num = content[: match.start()].count("\n") + 1
        context_start = max(0, match.start() - 100)
        context = content[context_start : match.end() + 300]

        if "containerColor.*primary" in context:
            pairs.append(
                ColorPair("onPrimary", "primary", "TopAppBar", line_num, context)
            )
        elif "containerColor.*surface" in context:
            pairs.append(
                ColorPair("onSurface", "surface", "TopAppBar", line_num, context)
            )

    # 检测 Button 颜色
    button_pattern = r"ButtonDefaults\.buttonColors\([^)]*containerColor\s*=\s*(\w+)"
    for match in re.finditer(button_pattern, content):
        bg_color = match.group(1)
        line_num = content[: match.start()].count("\n") + 1

        if bg_color in ["primary", "secondary", "tertiary", "error"]:
            fg_map = {
                "primary": "onPrimary",
                "secondary": "onSecondary",
                "tertiary": "onTertiary",
                "error": "onError",
            }
            pairs.append(
                ColorPair(
                    fg_map.get(bg_color, "onPrimary"), bg_color, "Button", line_num, ""
                )
            )

    return pairs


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
    """检测硬编码中文（仅检测实际显示的文本，忽略注释）"""
    issues = []
    chinese_pattern = re.compile(r"[\u4e00-\u9fff]+")

    for i, line in enumerate(lines):
        # 跳过 stringResource 调用
        if "stringResource" in line:
            continue

        stripped = line.strip()

        # 跳过纯注释行
        if stripped.startswith("//"):
            continue

        # 检测行内注释
        if "//" in stripped:
            comment_pos = stripped.find("//")
            before_comment = stripped[:comment_pos].strip()
            # 如果 // 前面没有非空字符，跳过
            if (
                not before_comment
                or before_comment.endswith(",")
                or before_comment.endswith("(")
            ):
                continue
            # 如果 // 前面是代码（如 color = xxx），跳过
            if "=" in before_comment or ":" in before_comment:
                continue

        matches = chinese_pattern.findall(line)
        if matches:
            # 排除常见的英文单词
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
                "primary",
                "secondary",
                "surface",
                "background",
                "onSurface",
                "color",
                "Container",
                "dark",
                "light",
                "text",
                "background",
                "onPrimary",
                "onSecondary",
                "onError",
                "onTertiary",
            }

            chinese_words = [m for m in matches if m not in exclude_words]

            # 跳过纯技术术语（中文+英文混合的术语）
            english_count = len(re.findall(r"[a-zA-Z]", line))
            chinese_count = sum(len(m) for m in matches)
            if english_count > chinese_count * 2:
                continue

            # 检测是否是注释（// 后面全是中文）
            if "//" in line:
                comment_start = line.find("//")
                after_comment = line[comment_start + 2 :].strip()
                # 如果 // 后面全是中文，则是注释
                if after_comment and not any(
                    c.isalpha() and c.isascii() for c in after_comment
                ):
                    continue  # 这是注释，跳过

            if chinese_words:
                # 降级为 INFO 级别，不是 ERROR 或 WARNING
                issues.append(
                    {
                        "type": "HARDCODED_CHINESE_INFO",
                        "severity": "INFO",
                        "line": i + 1,
                        "content": line.strip(),
                        "chinese": chinese_words[:3],
                        "fix_suggestion": "建议提取到 strings.xml，保持代码一致性",
                    }
                )

    return issues


def check_topbar_error_color(lines: List[str]) -> List[Dict]:
    """检测 TopAppBar 使用 error 颜色"""
    issues = []

    for i, line in enumerate(lines):
        if "TopAppBar" in line and "containerColor" in line:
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


def main():
    print("=" * 80)
    print("Android 页面文字和颜色统计 + 问题检测 + 主题对比度分析")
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
    # 主题对比度分析
    # ============================================================
    print("=" * 80)
    print("🎨 主题颜色对比度分析")
    print("=" * 80)
    print()
    print("根据 WCAG 2.0 标准:")
    print("  - AAA: 对比度 ≥ 7.0 (适合所有文字)")
    print("  - AA: 对比度 ≥ 4.5 (适合正文)")
    print("  - 大文字: 对比度 ≥ 3.0 (适合 18pt+ 或 14pt 粗体)")
    print("  - 不足: 对比度 < 3.0 (不推荐)")
    print()

    contrast_issues = analyze_theme_contrast()

    print("常用颜色组合对比度:")
    print("-" * 80)
    for item in contrast_issues:
        print(
            f"  {item['component']:30s} {item['fg']:20s} on {item['bg']:20s} {item['ratio']:5.2f} {item['status']}"
        )

    # ============================================================
    # 详细问题报告
    # ============================================================
    print("\n" + "=" * 80)
    print("🔍 详细问题报告")
    print("=" * 80)

    if not all_issues:
        print("\n✅ 没有检测到代码问题!")
    else:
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

        if errors:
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

        if warnings:
            print(f"\n⚠️  警告 ({len(warnings)} 个)")
            print("-" * 80)
            for issue in warnings[:20]:  # 只显示前20个
                print(f"\n📱 {issue['screen']}")
                print(
                    f"   行 {issue.get('line', 'N/A')}: {ISSUE_TYPES[issue['type']]['desc']}"
                )
                if "content" in issue:
                    print(f"   代码: {issue['content'][:80]}")

            if len(warnings) > 20:
                print(f"\n   ... 还有 {len(warnings) - 20} 个警告")

    # ============================================================
    # 各页面详细报告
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
            # 分类统计
            errors = [
                i
                for i in screen["issues"]
                if ISSUE_TYPES.get(i["type"], {}).get("severity") == "ERROR"
            ]
            warnings = [
                i
                for i in screen["issues"]
                if ISSUE_TYPES.get(i["type"], {}).get("severity") == "WARNING"
            ]
            infos = [
                i
                for i in screen["issues"]
                if ISSUE_TYPES.get(i["type"], {}).get("severity") == "INFO"
            ]

            if errors:
                print(f"   ❌ 严重: {len(errors)}")
            if warnings:
                print(f"   ⚠️  警告: {len(warnings)}")
            if infos:
                print(f"   💡 建议: {len(infos)}")

            # 显示前几个问题
            all_printed = False
            for issue in screen["issues"][:5]:
                issue_info = ISSUE_TYPES.get(issue["type"], {})
                severity = issue_info.get("severity", "INFO")
                if severity == "ERROR":
                    severity_icon = "❌"
                elif severity == "WARNING":
                    severity_icon = "⚠️"
                else:
                    severity_icon = "💡"
                print(
                    f"      {severity_icon} [{issue['type']}] 行{issue.get('line', '?')}: {issue_info.get('desc', 'Unknown')}"
                )

            if len(screen["issues"]) > 5:
                print(f"      ... 还有 {len(screen['issues']) - 5} 个")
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

    error_count = len(
        [
            i
            for i in all_issues
            if ISSUE_TYPES.get(i["type"], {}).get("severity") == "ERROR"
        ]
    )
    warning_count = len(
        [
            i
            for i in all_issues
            if ISSUE_TYPES.get(i["type"], {}).get("severity") == "WARNING"
        ]
    )
    info_count = len(
        [
            i
            for i in all_issues
            if ISSUE_TYPES.get(i["type"], {}).get("severity") == "INFO"
        ]
    )

    print(f"代码问题: {len(all_issues)}")
    print(f"  - 严重: {error_count}")
    print(f"  - 警告: {warning_count}")
    print(f"  - 建议: {info_count}")
    print(f"对比度问题: {len([i for i in contrast_issues if i['ratio'] < 4.5])}")
    print()
    print("颜色使用频率:")
    sorted_colors = sorted(total_colors.items(), key=lambda x: x[1], reverse=True)
    for color, count in sorted_colors:
        if count > 0:
            bar = "█" * min(count // 2, 35)
            print(f"  {color:20s}: {count:3d} {bar}")


if __name__ == "__main__":
    main()
