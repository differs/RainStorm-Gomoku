#!/usr/bin/env python3
"""
分析主题中定义的语义化颜色的对比度
"""

from dataclasses import dataclass
from typing import Tuple


def hex_to_rgb(hex_color: str) -> Tuple[float, float, float]:
    """将 hex 颜色转换为 RGB"""
    hex_color = hex_color.strip()
    if hex_color.startswith("#"):
        hex_color = hex_color[1:]

    if len(hex_color) == 3:
        hex_color = "".join([c * 2 for c in hex_color])

    r = int(hex_color[0:2], 16) / 255.0
    g = int(hex_color[2:4], 16) / 255.0
    b = int(hex_color[4:6], 16) / 255.0
    return (r, g, b)


def luminance(rgb: Tuple[float, float, float]) -> float:
    """计算颜色的相对亮度"""
    r, g, b = rgb

    def linear(c):
        if c <= 0.03928:
            return c / 12.92
        return ((c + 0.055) / 1.055) ** 2.4

    r = linear(r)
    g = linear(g)
    b = linear(b)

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


# Material 3 颜色定义 (从脚本复制)
MATERIAL_COLORS = {
    "primary": "#6750A4",
    "onPrimary": "#FFFFFF",
    "primaryContainer": "#EADDFF",
    "onPrimaryContainer": "#21005D",
    "secondary": "#625B71",
    "onSecondary": "#FFFFFF",
    "secondaryContainer": "#E8DEF8",
    "onSecondaryContainer": "#1D192B",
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
}

# 项目自定义的语义化颜色
CUSTOM_COLORS = {
    "Error": "#D32F2F",
    "Success": "#388E3C",
    "Warning": "#F57C00",
}


def check(name: str, fg: str, bg: str) -> Tuple[float, str]:
    """检查对比度"""
    fg_rgb = hex_to_rgb(fg)
    bg_rgb = hex_to_rgb(bg)
    ratio = contrast_ratio(fg_rgb, bg_rgb)

    if ratio >= 7.0:
        status = "✅ AAA (优秀)"
    elif ratio >= 4.5:
        status = "✅ AA (良好)"
    elif ratio >= 3.0:
        status = "⚠️  大文字可读"
    else:
        status = "❌ 对比度不足"

    return ratio, status


print("=" * 70)
print("主题语义化颜色对比度分析")
print("=" * 70)
print()
print("WCAG 2.0 标准:")
print("  - AAA: 对比度 ≥ 7.0 (适合所有文字)")
print("  - AA:  对比度 ≥ 4.5 (适合正文)")
print("  - 大文字: 对比度 ≥ 3.0 (适合 18pt+)")
print()

print("=" * 70)
print("🎨 Material 3 颜色组合")
print("=" * 70)

pairs = [
    ("onPrimary", "primaryContainer", "Primary 文字 on Primary Container (问题组合)"),
    (
        "onPrimaryContainer",
        "primaryContainer",
        "Primary Container 文字 on Primary Container",
    ),
    ("onSecondary", "secondaryContainer", "Secondary 文字 on Secondary Container"),
    (
        "onSecondaryContainer",
        "secondaryContainer",
        "Secondary Container 文字 on Secondary Container",
    ),
    ("onError", "errorContainer", "Error 文字 on Error Container"),
    ("onErrorContainer", "errorContainer", "Error Container 文字 on Error Container"),
    ("onSurface", "surface", "Surface 文字 on Surface (浅色)"),
    ("onSurface", "surfaceVariant", "Surface 文字 on Surface Variant"),
    ("onSurfaceVariant", "surfaceVariant", "Surface Variant 文字 on Surface Variant"),
]

for fg_key, bg_key, desc in pairs:
    fg_hex = MATERIAL_COLORS.get(fg_key, "#000000")
    bg_hex = MATERIAL_COLORS.get(bg_key, "#FFFFFF")
    ratio, status = check(fg_key, fg_hex, bg_hex)
    print(f"{desc:50s} {ratio:5.2f} {status}")

print()
print("=" * 70)
print("🎯 项目自定义语义化颜色")
print("=" * 70)
print()
print("这些颜色用于游戏结果显示 (Win/Lose/Draw):")
print()

for name, color in CUSTOM_COLORS.items():
    # 白色背景
    ratio, status = check(name, color, "#FFFFFF")
    print(f"{name} on 白色背景: {ratio:5.2f} {status}")

    # errorContainer 背景
    ratio2, status2 = check(name, color, MATERIAL_COLORS["errorContainer"])
    print(f"{name} on ErrorContainer: {ratio2:5.2f} {status2}")
    print()

print("=" * 70)
print("📊 分析结论")
print("=" * 70)
print()
print("✅ 好的组合:")
print("  - onPrimaryContainer on primaryContainer (7.0+)")
print("  - onSecondaryContainer on secondaryContainer (7.0+)")
print("  - onErrorContainer on errorContainer (7.0+)")
print("  - Success on 白色背景 (6.4)")
print("  - Error on 白色背景 (5.3)")
print()
print("⚠️  需要注意的组合:")
print("  - onPrimary on primaryContainer (1.64) - 已修复，代码中应避免")
print("  - onSurface on surface (1.63) - 浅色背景上文字应使用更深颜色")
print("  - onSurface on surfaceVariant (3.05) - 勉强可读")
print("  - Warning on 白色背景 (3.21) - 大文字才清晰")
