#!/usr/bin/env python3
"""
Android 页面文字和颜色统计 + 问题检测 + 主题对比度分析
分析所有 Kotlin 屏幕文件中的 stringResource 使用情况和颜色配置
"""

import os
import re
import math
from pathlib import Path
from typing import Dict, List, Tuple, Optional

# 基础路径
BASE_DIR = Path("/home/de/works/rainstorm")
KOTLIN_DIR = (
    BASE_DIR
    / "kotlin-rainstorm-client"
    / "app"
    / "src"
    / "main"
    / "java"
    / "com"
    / "gomoku"
    / "client"
    / "presentation"
    / "ui"
    / "screens"
)

# 主题颜色配置 - 基于修复后的 Theme.kt
THEME_COLORS = {
    "Classic": {
        "primary": "#5E7CE2",
        "primaryContainer": "#E8E0D0",
        "onPrimaryContainer": "#000000",
        "secondary": "#20B2AA",
        "onBackground": "#2D3748",
        "onSurface": "#2D3748",
        "error": "#E53E3E",
        "onError": "#FFFFFF",
        # 修复后的 Success/Warning (AAA 级)
        "success": "#A5D6A7",
        "onSuccess": "#000000",
        "successContainer": "#A5D6A7",
        "onSuccessContainer": "#000000",
        "warning": "#FFCC80",
        "onWarning": "#000000",
        "warningContainer": "#FFCC80",
        "onWarningContainer": "#000000",
    },
    "Neon": {
        "primary": "#00E5FF",
        "secondary": "#FF00FF",
        "background": "#0A0A1A",
        "onBackground": "#FFFFFF",
        "surface": "#1A1A2E",
        "onSurface": "#FFFFFF",
        "error": "#FF5252",
        "onError": "#191919",
        # 修复后的 Success/Warning (AAA 级)
        "success": "#1B5E20",
        "onSuccess": "#FFFFFF",
        "successContainer": "#1B5E20",
        "onSuccessContainer": "#FFFFFF",
        "warning": "#C8C8C8",
        "onWarning": "#1A1A1E",
        "warningContainer": "#C8C8C8",
        "onWarningContainer": "#1A1A1E",
    },
    "Space": {
        "primary": "#7C4DFF",
        "secondary": "#FF4081",
        "background": "#121212",
        "onBackground": "#FFFFFF",
        "surface": "#1E1E1E",
        "onSurface": "#FFFFFF",
        "error": "#FF5252",
        "onError": "#191919",
        # 修复后的 Success/Warning (AAA 级)
        "success": "#1B5E20",
        "onSuccess": "#FFFFFF",
        "successContainer": "#1B5E20",
        "onSuccessContainer": "#FFFFFF",
        "warning": "#C8C8C8",
        "onWarning": "#1E1E1E",
        "warningContainer": "#C8C8C8",
        "onWarningContainer": "#1E1E1E",
    },
    "Monochrome": {
        "primary": "#808080",
        "secondary": "#BDBDBD",
        "background": "#1A1A1A",
        "onBackground": "#FFFFFF",
        "surface": "#2D2D2D",
        "onSurface": "#FFFFFF",
        "error": "#EF5350",
        "onError": "#191919",
        # 修复后的 Success/Warning (AAA 级)
        "success": "#1B5E20",
        "onSuccess": "#FFFFFF",
        "successContainer": "#1B5E20",
        "onSuccessContainer": "#FFFFFF",
        "warning": "#C8C8C8",
        "onWarning": "#2D2D2D",
        "warningContainer": "#C8C8C8",
        "onWarningContainer": "#2D2D2D",
    },
    "Tropical": {
        "primary": "#FF6B35",
        "secondary": "#00C853",
        "background": "#FFF8E1",
        "onBackground": "#3E2723",
        "surface": "#FFFFFF",
        "onSurface": "#3E2723",
        "error": "#E53E3E",
        "onError": "#FFFFFF",
        # 修复后的 Success/Warning (AAA 级)
        "success": "#A5D6A7",
        "onSuccess": "#000000",
        "successContainer": "#A5D6A7",
        "onSuccessContainer": "#000000",
        "warning": "#FFCC80",
        "onWarning": "#000000",
        "warningContainer": "#FFCC80",
        "onWarningContainer": "#000000",
    },
    "Space": {
        "primary": "#7C4DFF",
        "secondary": "#FF4081",
        "background": "#121212",
        "onBackground": "#FFFFFF",
        "surface": "#1E1E1E",
        "onSurface": "#FFFFFF",
        "error": "#FF5252",
        "onError": "#191919",
        # 修复后的 Success/Warning (AAA 级)
        "success": "#1B5E20",
        "onSuccess": "#FFFFFF",
        "successContainer": "#1B5E20",
        "onSuccessContainer": "#FFFFFF",
        "warning": "#C8C8C8",
        "onWarning": "#1E1E1E",
        "warningContainer": "#C8C8C8",
        "onWarningContainer": "#1E1E1E",
    },
    "Candy": {
        "primary": "#FF4081",
        "secondary": "#00E5FF",
        "background": "#FFF0F5",
        "onBackground": "#3E2723",
        "surface": "#FFFFFF",
        "onSurface": "#3E2723",
        "error": "#E53E3E",
        "onError": "#FFFFFF",
        # 修复后的 Success/Warning (AAA 级)
        "success": "#A5D6A7",
        "onSuccess": "#000000",
        "successContainer": "#A5D6A7",
        "onSuccessContainer": "#000000",
        "warning": "#FFCC80",
        "onWarning": "#000000",
        "warningContainer": "#FFCC80",
        "onWarningContainer": "#000000",
    },
    "Forest": {
        "primary": "#4CAF50",
        "secondary": "#FF9800",
        "background": "#E8F5E9",
        "onBackground": "#1B5E20",
        "surface": "#FFFFFF",
        "onSurface": "#1B5E20",
        "error": "#E53E3E",
        "onError": "#FFFFFF",
        # 修复后的 Success/Warning (AAA 级)
        "success": "#A5D6A7",
        "onSuccess": "#000000",
        "successContainer": "#A5D6A7",
        "onSuccessContainer": "#000000",
        "warning": "#FFCC80",
        "onWarning": "#000000",
        "warningContainer": "#FFCC80",
        "onWarningContainer": "#000000",
    },
    "Sunset": {
        "primary": "#FF6B6B",
        "secondary": "#4ECDC4",
        "background": "#FFE5D9",
        "onBackground": "#5D4037",
        "surface": "#FFFFFF",
        "onSurface": "#5D4037",
        "error": "#E53E3E",
        "onError": "#FFFFFF",
        # 修复后的 Success/Warning (AAA 级)
        "success": "#A5D6A7",
        "onSuccess": "#000000",
        "successContainer": "#A5D6A7",
        "onSuccessContainer": "#000000",
        "warning": "#FFCC80",
        "onWarning": "#000000",
        "warningContainer": "#FFCC80",
        "onWarningContainer": "#000000",
    },
    "Ocean": {
        "primary": "#0288D1",
        "secondary": "#00BCD4",
        "background": "#01579B",
        "onBackground": "#FFFFFF",
        "surface": "#E1F5FE",
        "onSurface": "#000000",
        "error": "#E53E3E",
        "onError": "#FFFFFF",
        # 修复后的 Success/Warning (AAA 级)
        "success": "#A5D6A7",
        "onSuccess": "#000000",
        "successContainer": "#A5D6A7",
        "onSuccessContainer": "#000000",
        "warning": "#FFCC80",
        "onWarning": "#000000",
        "warningContainer": "#FFCC80",
        "onWarningContainer": "#000000",
    },
    "Sakura": {
        "primary": "#FF69B4",
        "secondary": "#FFB7C5",
        "background": "#FFF0F5",
        "onBackground": "#880E4F",
        "surface": "#FFFFFF",
        "onSurface": "#880E4F",
        "error": "#E53E3E",
        "onError": "#FFFFFF",
        # 修复后的 Success/Warning (AAA 级)
        "success": "#A5D6A7",
        "onSuccess": "#000000",
        "successContainer": "#A5D6A7",
        "onSuccessContainer": "#000000",
        "warning": "#FFCC80",
        "onWarning": "#000000",
        "warningContainer": "#FFCC80",
        "onWarningContainer": "#000000",
    },
    "Monochrome": {
        "primary": "#808080",
        "secondary": "#BDBDBD",
        "background": "#1A1A1A",
        "onBackground": "#FFFFFF",
        "surface": "#2D2D2D",
        "onSurface": "#FFFFFF",
        "error": "#EF5350",
        "onError": "#191919",
        # 修复后的 Success/Warning (AAA 级)
        "success": "#1B5E20",
        "onSuccess": "#FFFFFF",
        "successContainer": "#1B5E20",
        "onSuccessContainer": "#FFFFFF",
        "warning": "#C8C8C8",
        "onWarning": "#2D2D2D",
        "warningContainer": "#C8C8C8",
        "onWarningContainer": "#2D2D2D",
    },
    "Professional": {
        "primary": "#1565C0",
        "secondary": "#0277BD",
        "background": "#F5F5F5",
        "onBackground": "#1A1A1E",
        "surface": "#FFFFFF",
        "onSurface": "#1A1A1E",
        "error": "#C62828",
        "onError": "#FFFFFF",
        # 修复后的 Success/Warning (AAA 级)
        "success": "#A5D6A7",
        "onSuccess": "#000000",
        "successContainer": "#A5D6A7",
        "onSuccessContainer": "#000000",
        "warning": "#FFCC80",
        "onWarning": "#000000",
        "warningContainer": "#FFCC80",
        "onWarningContainer": "#000000",
    },
}


def hex_to_rgb(hex_color: str) -> Tuple[int, int, int]:
    """将 hex 颜色转换为 RGB"""
    hex_color = hex_color.lstrip("#")
    return tuple(int(hex_color[i : i + 2], 16) for i in (0, 2, 4))


def luminance(r: int, g: int, b: int) -> float:
    """计算相对亮度 (WCAG 公式)"""
    rgb = [x / 255.0 for x in [r, g, b]]
    rgb = [x / 12.92 if x <= 0.03928 else ((x + 0.055) / 1.055) ** 2.4 for x in rgb]
    return 0.2126 * rgb[0] + 0.7152 * rgb[1] + 0.0722 * rgb[2]


def contrast_ratio(color1: str, color2: str) -> float:
    """计算两个颜色的对比度"""
    rgb1 = hex_to_rgb(color1)
    rgb2 = hex_to_rgb(color2)
    l1 = luminance(*rgb1)
    l2 = luminance(*rgb2)
    lighter = max(l1, l2)
    darker = min(l1, l2)
    return (lighter + 0.05) / (darker + 0.05)


def analyze_theme_contrast(theme_name: str, colors: Dict[str, str]) -> Dict:
    """分析单个主题的对比度"""
    pairs = [
        ("primary", "primary", "Primary 文字 on Primary 背景"),
        (
            "onPrimaryContainer",
            "primaryContainer",
            "PrimaryContainer 文字 on PrimaryContainer",
        ),
        ("onBackground", "background", "Background 文字 on Background"),
        ("onSurface", "surface", "Surface 文字 on Surface 背景"),
        ("onError", "error", "Error 文字 on Error 背景"),
        ("onSuccess", "success", "Success 文字 on Success 背景"),
        (
            "onSuccessContainer",
            "successContainer",
            "SuccessContainer 文字 on SuccessContainer",
        ),
        ("onWarning", "warning", "Warning 文字 on Warning 背景"),
        (
            "onWarningContainer",
            "warningContainer",
            "WarningContainer 文字 on WarningContainer",
        ),
    ]

    results = []
    total_ratio = 0
    count = 0

    for fg_key, bg_key, description in pairs:
        if fg_key not in colors or bg_key not in colors:
            continue

        fg = colors[fg_key]
        bg = colors[bg_key]
        ratio = contrast_ratio(fg, bg)
        total_ratio += ratio
        count += 1

        if ratio >= 7.0:
            status = "✅ AAA"
        elif ratio >= 4.5:
            status = "✅ AA"
        elif ratio >= 3.0:
            status = "⚠️  大文字"
        else:
            status = "❌ 不足"

        results.append(
            {
                "description": description,
                "foreground": fg,
                "background": bg,
                "ratio": ratio,
                "status": status,
            }
        )

    avg_ratio = total_ratio / count if count > 0 else 0
    return {"name": theme_name, "results": results, "average_ratio": avg_ratio}


def find_all_screen_files() -> List[Path]:
    """查找所有 Kotlin 屏幕文件"""
    screens = []
    for root, dirs, files in os.walk(KOTLIN_DIR):
        for file in files:
            if file.endswith("Screen.kt"):
                screens.append(Path(root) / file)
    return screens


def analyze_screen_file(file_path: Path) -> Dict:
    """分析单个屏幕文件"""
    with open(file_path, "r", encoding="utf-8") as f:
        content = f.read()

    # 统计 stringResource 使用
    string_resources = len(re.findall(r"stringResource\(R\.string\.\w+\)", content))

    # 统计颜色使用
    color_patterns = {
        "primary": len(re.findall(r"\.primary\b", content)),
        "surface": len(re.findall(r"\.surface\b", content)),
        "error": len(re.findall(r"\.error\b", content)),
        "secondary": len(re.findall(r"\.secondary\b", content)),
        "background": len(re.findall(r"\.background\b", content)),
    }

    # 检测硬编码中文
    chinese_pattern = re.findall(r"\"[\u4e00-\u9fff]+\"", content)
    hardcoded_chinese = len(chinese_pattern)

    # 检测自定义颜色类
    custom_color_patterns = {
        "Success": len(re.findall(r"\bSuccess\b", content)),
        "Warning": len(re.findall(r"\bWarning\b", content)),
        "Error": len(re.findall(r"(?<!\.)\bError\b(?!Container)", content)),
    }

    # 检测 Card 背景颜色问题
    card_bg_issues = len(
        re.findall(r"Card\s*\(.*?backgroundColor\s*=\s*\w+Container", content)
    )

    # 检测 TopAppBar 错误颜色问题
    topappbar_error = len(
        re.findall(
            r"TopAppBar.*?colors\s*=\s*\(\s*containerColor\s*=\s*\w*Error",
            content,
            re.DOTALL,
        )
    )

    return {
        "file_path": str(file_path),
        "file_name": file_path.name,
        "string_resources": string_resources,
        "color_usage": color_patterns,
        "hardcoded_chinese": hardcoded_chinese,
        "custom_color_patterns": custom_color_patterns,
        "card_bg_issues": card_bg_issues,
        "topappbar_error": topappbar_error,
        "chinese_texts": chinese_pattern[:5] if hardcoded_chinese > 0 else [],
    }


def main():
    print("=" * 80)
    print("Android 页面文字和颜色统计 + 问题检测 + 主题对比度分析")
    print("=" * 80)
    print()

    # 分析主题对比度
    print("=" * 80)
    print("🎨 主题颜色对比度分析 (修复后)")
    print("=" * 80)
    print()
    print("根据 WCAG 2.0 标准:")
    print("  - AAA: 对比度 ≥ 7.0 (适合所有文字)")
    print("  - AA:  对比度 ≥ 4.5 (适合正文)")
    print("  - 大文字: 对比度 ≥ 3.0 (适合 18pt+ 或 14pt 粗体)")
    print()

    theme_results = []
    for theme_name, colors in THEME_COLORS.items():
        result = analyze_theme_contrast(theme_name, colors)
        theme_results.append(result)

    # 按平均得分排序
    theme_results.sort(key=lambda x: x["average_ratio"], reverse=True)

    for i, result in enumerate(theme_results, 1):
        print("=" * 80)
        print(f"🏆 排名 #{i}: {result['name']}")
        print(f"   平均对比度得分: {result['average_ratio']:.2f} / 10.00")
        print("-" * 80)

        for item in result["results"]:
            emoji = (
                "✅"
                if "AAA" in item["status"]
                else "✅"
                if "AA" in item["status"]
                else "⚠️"
                if "大文字" in item["status"]
                else "❌"
            )
            print(
                f"   {emoji} {item['description']}: {item['ratio']:.2f} {item['status']}"
            )

        print()

    # 汇总
    print("=" * 80)
    print("📊 修复后主题对比度排名")
    print("=" * 80)
    print()
    print(f"{'排名':<4} {'主题':<15} {'平均得分':<10} {'AA标准通过率':<15}")
    print("-" * 50)

    for i, result in enumerate(theme_results, 1):
        aa_count = sum(1 for r in result["results"] if r["ratio"] >= 4.5)
        total = len(result["results"])
        aa_rate = f"{aa_count}/{total} ({aa_count / total * 100:.0f}%)"
        print(
            f"{i:<4} {result['name']:<15} {result['average_ratio']:.2f}      {aa_rate}"
        )

    print()
    print("=" * 80)
    print("📱 屏幕文件分析")
    print("=" * 80)
    print()

    screen_files = find_all_screen_files()
    total_stats = {
        "string_resources": 0,
        "color_usage": {},
        "hardcoded_chinese": 0,
        "card_bg_issues": 0,
        "topappbar_error": 0,
    }

    for screen_file in sorted(screen_files):
        result = analyze_screen_file(screen_file)

        # 提取屏幕名称
        relative_path = screen_file.relative_to(KOTLIN_DIR)
        screen_name = str(relative_path).replace("/", " / ").replace(".kt", "")

        print(f"📱 {screen_name}")
        print(f"   文件: {result['file_path']}")
        print(f"   文字: {result['string_resources']} 处 stringResource")
        print(
            f"   颜色: primary={result['color_usage'].get('primary', 0)}, "
            + f"error={result['color_usage'].get('error', 0)}, "
            + f"secondary={result['color_usage'].get('secondary', 0)}"
        )

        if result["hardcoded_chinese"] > 0:
            print(f"   ⚠️  警告: 发现 {result['hardcoded_chinese']} 处硬编码中文")
            for text in result["chinese_texts"]:
                print(f"      - {text}")

        if result["card_bg_issues"] > 0:
            print(
                f"   ⚠️  警告: {result['card_bg_issues']} 处可能存在 Card 背景颜色对比度问题"
            )

        if result["topappbar_error"] > 0:
            print(
                f"   ⚠️  警告: {result['topappbar_error']} 处 TopAppBar 使用了错误颜色"
            )

        print()

        # 汇总统计
        total_stats["string_resources"] += result["string_resources"]
        total_stats["hardcoded_chinese"] += result["hardcoded_chinese"]
        total_stats["card_bg_issues"] += result["card_bg_issues"]
        total_stats["topappbar_error"] += result["topappbar_error"]

        for key, value in result["color_usage"].items():
            if key not in total_stats["color_usage"]:
                total_stats["color_usage"][key] = 0
            total_stats["color_usage"][key] += value

    print("=" * 80)
    print("📋 汇总统计")
    print("=" * 80)
    print()
    print(f"页面总数: {len(screen_files)}")
    print(f"stringResource 总数: {total_stats['string_resources']}")
    print(f"硬编码中文: {total_stats['hardcoded_chinese']}")
    print(f"Card 背景问题: {total_stats['card_bg_issues']}")
    print(f"TopAppBar 错误颜色: {total_stats['topappbar_error']}")

    print()
    print("颜色使用频率:")
    sorted_colors = sorted(
        total_stats["color_usage"].items(), key=lambda x: x[1], reverse=True
    )
    for color, count in sorted_colors:
        bar = "█" * min(count // 5, 30)
        print(f"  {color:<15} {count:>3} {bar}")


if __name__ == "__main__":
    main()
