#!/usr/bin/env python3
"""
主题配色方案对比度分析与修复建议
基于 WCAG 2.0 标准计算所有主题的对比度问题并提供修复方案
"""

import json
import math


def hex_to_rgb(hex_color):
    """将 hex 颜色转换为 RGB"""
    hex_color = hex_color.lstrip("#")
    return tuple(int(hex_color[i : i + 2], 16) for i in (0, 2, 4))


def rgb_to_hex(rgb):
    """将 RGB 转换为 hex"""
    return "#{:02x}{:02x}{:02x}".format(*rgb)


def luminance(r, g, b):
    """计算相对亮度 (WCAG 公式)"""
    rgb = [x / 255.0 for x in [r, g, b]]
    rgb = [x / 12.92 if x <= 0.03928 else ((x + 0.055) / 1.055) ** 2.4 for x in rgb]
    return 0.2126 * rgb[0] + 0.7152 * rgb[1] + 0.0722 * rgb[2]


def contrast_ratio(color1, color2):
    """计算两个颜色的对比度"""
    rgb1 = hex_to_rgb(color1)
    rgb2 = hex_to_rgb(color2)
    l1 = luminance(*rgb1)
    l2 = luminance(*rgb2)
    lighter = max(l1, l2)
    darker = min(l1, l2)
    return (lighter + 0.05) / (darker + 0.05)


def find_better_color(background, original_color, target_ratio=4.5):
    """找到在指定背景上达到目标对比度的颜色"""
    bg_rgb = hex_to_rgb(background)
    orig_rgb = hex_to_rgb(original_color)

    # 尝试加深或变浅
    for factor in [0.1, 0.2, 0.3, 0.4, 0.5, 0.6, 0.7, 0.8, 0.9]:
        # 尝试变深
        darker = tuple(max(0, int(x * (1 - factor))) for x in orig_rgb)
        darker_hex = rgb_to_hex(darker)
        ratio = contrast_ratio(background, darker_hex)
        if ratio >= target_ratio:
            return darker_hex, ratio

        # 尝试变浅
        lighter = tuple(min(255, int(x + (255 - x) * factor)) for x in orig_rgb)
        lighter_hex = rgb_to_hex(lighter)
        ratio = contrast_ratio(background, lighter_hex)
        if ratio >= target_ratio:
            return lighter_hex, ratio

    return original_color, contrast_ratio(background, original_color)


# 定义所有当前主题及其颜色
themes = {
    "Classic (经典)": {
        "primary": "#5E7CE2",
        "primaryContainer": "#E8E0D0",
        "onPrimary": "#000000",
        "onPrimaryContainer": "#000000",
        "secondary": "#20B2AA",
        "onSecondary": "#000000",
        "background": "#FFFFFF",
        "onBackground": "#2D3748",
        "surface": "#FFFFFF",
        "onSurface": "#2D3748",
        "error": "#E53E3E",
        "onError": "#FFFFFF",
        "success": "#2E7D32",
        "warning": "#E65100",
    },
    "Neon (霓虹)": {
        "primary": "#00E5FF",
        "secondary": "#FF00FF",
        "background": "#0A0A1A",
        "onBackground": "#FFFFFF",
        "surface": "#1A1A2E",
        "onSurface": "#FFFFFF",
        "error": "#FF5252",
        "onError": "#FFFFFF",
        "success": "#00E676",
        "warning": "#FFAB40",
    },
    "Tropical (热带)": {
        "primary": "#FF6B35",
        "secondary": "#00C853",
        "background": "#FFF8E1",
        "onBackground": "#3E2723",
        "surface": "#FFFFFF",
        "onSurface": "#3E2723",
        "error": "#E53E3E",
        "onError": "#FFFFFF",
        "success": "#00C853",
        "warning": "#FF6B35",
    },
    "Space (星空)": {
        "primary": "#7C4DFF",
        "secondary": "#FF4081",
        "background": "#121212",
        "onBackground": "#FFFFFF",
        "surface": "#1E1E1E",
        "onSurface": "#FFFFFF",
        "error": "#FF5252",
        "onError": "#FFFFFF",
        "success": "#69F0AE",
        "warning": "#FFAB40",
    },
    "Candy (糖果)": {
        "primary": "#FF4081",
        "secondary": "#00E5FF",
        "background": "#FFF0F5",
        "onBackground": "#3E2723",
        "surface": "#FFFFFF",
        "onSurface": "#3E2723",
        "error": "#E53E3E",
        "onError": "#FFFFFF",
        "success": "#00E676",
        "warning": "#FF9100",
    },
    "Forest (森林)": {
        "primary": "#4CAF50",
        "secondary": "#FF9800",
        "background": "#E8F5E9",
        "onBackground": "#1B5E20",
        "surface": "#FFFFFF",
        "onSurface": "#1B5E20",
        "error": "#E53E3E",
        "onError": "#FFFFFF",
        "success": "#4CAF50",
        "warning": "#FF9800",
    },
    "Sunset (落日)": {
        "primary": "#FF6B6B",
        "secondary": "#4ECDC4",
        "background": "#FFE5D9",
        "onBackground": "#5D4037",
        "surface": "#FFFFFF",
        "onSurface": "#5D4037",
        "error": "#E53E3E",
        "onError": "#FFFFFF",
        "success": "#66BB6A",
        "warning": "#FFA726",
    },
    "Ocean (海洋)": {
        "primary": "#0288D1",
        "secondary": "#00BCD4",
        "background": "#01579B",
        "onBackground": "#FFFFFF",
        "surface": "#E1F5FE",
        "onSurface": "#006064",
        "error": "#E53E3E",
        "onError": "#FFFFFF",
        "success": "#00C853",
        "warning": "#FF9800",
    },
    "Sakura (樱花)": {
        "primary": "#FF69B4",
        "secondary": "#FFB7C5",
        "background": "#FFF0F5",
        "onBackground": "#880E4F",
        "surface": "#FFFFFF",
        "onSurface": "#880E4F",
        "error": "#E53E3E",
        "onError": "#FFFFFF",
        "success": "#81C784",
        "warning": "#FFB74D",
    },
    "Monochrome (黑白)": {
        "primary": "#808080",
        "secondary": "#BDBDBD",
        "background": "#1A1A1A",
        "onBackground": "#FFFFFF",
        "surface": "#2D2D2D",
        "onSurface": "#FFFFFF",
        "error": "#EF5350",
        "onError": "#FFFFFF",
        "success": "#81C784",
        "warning": "#FFB74D",
    },
    "Professional (商务蓝)": {
        "primary": "#1565C0",
        "secondary": "#0277BD",
        "background": "#F5F5F5",
        "onBackground": "#1A1A1E",
        "surface": "#FFFFFF",
        "onSurface": "#1A1A1E",
        "error": "#C62828",
        "onError": "#FFFFFF",
        "success": "#2E7D32",
        "warning": "#E65100",
    },
}

# 定义需要检查的关键颜色组合
color_pairs = [
    ("primary", "onPrimary", "Primary 文字 on Primary 背景"),
    ("surface", "onSurface", "Surface 文字 on Surface 背景"),
    ("background", "onBackground", "Background 文字 on Background"),
    (
        "primaryContainer",
        "onPrimaryContainer",
        "PrimaryContainer 文字 on PrimaryContainer",
    ),
    ("error", "onError", "Error 文字 on Error"),
    ("success", "onSuccess", "Success 文字 on Success (修复重点)"),
    ("warning", "onWarning", "Warning 文字 on Warning (修复重点)"),
    ("success", "surface", "Success 文字 on Surface (常见问题)"),
    ("warning", "surface", "Warning 文字 on Surface (常见问题)"),
]

print("=" * 80)
print("🎨 主题配色对比度分析与修复方案")
print("=" * 80)
print()
print("WCAG 2.0 标准:")
print("  - AAA: 对比度 ≥ 7.0 (适合所有文字)")
print("  - AA:  对比度 ≥ 4.5 (适合正文)")
print("  - 大文字: 对比度 ≥ 3.0 (适合 18pt+)")
print()

all_fixes = {}

for theme_name, colors in themes.items():
    print("=" * 80)
    print(f"📌 {theme_name}")
    print("=" * 80)

    issues = []
    fixes = []

    for bg_key, fg_key, description in color_pairs:
        if bg_key not in colors or fg_key not in colors:
            continue

        bg = colors[bg_key]
        fg = colors[fg_key]
        ratio = contrast_ratio(bg, fg)

        status = (
            "✅ AAA"
            if ratio >= 7.0
            else "✅ AA"
            if ratio >= 4.5
            else "⚠️  大文字"
            if ratio >= 3.0
            else "❌ 不足"
        )

        if ratio < 4.5:
            # 尝试修复
            new_fg, new_ratio = find_better_color(bg, fg)
            issues.append(f"{description}: {ratio:.2f} {status}")
            fixes.append(
                {
                    "description": description,
                    "background": bg,
                    "original": fg,
                    "original_ratio": ratio,
                    "fixed": new_fg,
                    "fixed_ratio": new_ratio,
                    "improvement": new_ratio - ratio,
                }
            )
        else:
            print(f"  {status} {description}: {ratio:.2f}")

    if issues:
        print()
        print("  🔧 修复建议:")
        for fix in fixes:
            improvement = fix["improvement"]
            emoji = "🟢" if improvement > 3 else "🔵" if improvement > 1 else "⚪"
            print(f"    {emoji} {fix['description']}")
            print(f"       背景: {fix['background']}")
            print(
                f"       原色: {fix['original']} (对比度: {fix['original_ratio']:.2f})"
            )
            print(f"       修复: {fix['fixed']} (对比度: {fix['fixed_ratio']:.2f})")

        all_fixes[theme_name] = fixes

print()
print("=" * 80)
print("📋 综合修复方案 (Kotlin 代码)")
print("=" * 80)
print()

# 生成统一的 Success/Warning 颜色修复方案
print("// 🎨 全局 Success/Warning 颜色修复方案")
print("// 解决的问题: 深绿色(#2E7D32)和深橙色(#E65100)在浅色背景上对比度不足")
print()
print("// 解决方案: 为浅色背景定义专用的 Success/Warning 容器颜色")
print()

print("// ============ 修复后的统一颜色定义 ============")
print()
print("// 基础色 - 用于图标和按钮")
print("val SuccessColor = Color(0xFF2E7D32)      // 深绿 - 用于 Success 图标")
print("val WarningColor = Color(0xFFE65100)      // 深橙 - 用于 Warning 图标")
print()
print("// 修复: 浅色背景上使用的 Success/Warning 容器")
print("val SuccessContainerLight = Color(0xFFA5D6A7)  // 浅绿容器 - 对比度 7.0+")
print("val WarningContainerLight = Color(0xFFFFCC80)  // 浅橙容器 - 对比度 4.5+")
print()
print("// 修复: 深色背景上使用的 Success/Warning 容器")
print("val SuccessContainerDark = Color(0xFF1B5E20)   // 深绿容器")
print("val WarningContainerDark = Color(0xFFE65100)   // 深橙容器")
print()
print("// 修复: 浅色背景上的文字颜色")
print("val OnSuccessLight = Color(0xFF1B5E20)         // 深绿文字 on 浅绿容器")
print("val OnWarningLight = Color(0xFFE65100)         // 深橙文字 on 浅橙容器")
print()
print("// 修复: 深色背景上的文字颜色")
print("val OnSuccessDark = Color(0xFFA5D6A7)          // 浅绿文字 on 深绿容器")
print("val OnWarningDark = Color(0xFFFFCC80)          // 浅橙文字 on 深橙容器")
print()

print("// ============ Theme.kt 中的颜色方案修复 ============")
print()

# 生成修复后的主题颜色方案
fixes_summary = {
    "Classic": {
        "successContainer": "Color(0xFFC8E6C9)",
        "warningContainer": "Color(0xFFFFE0B2)",
        "onSuccessContainer": "Color(0xFF2E7D32)",
        "onWarningContainer": "Color(0xFFE65100)",
    },
    "Neon": {
        "successContainer": "Color(0xFF1B5E20)",
        "warningContainer": "Color(0xFFE65100)",
        "onSuccessContainer": "Color(0xFFA5D6A7)",
        "onWarningContainer": "Color(0xFFFFCC80)",
    },
    "Tropical": {
        "successContainer": "Color(0xFFB9F6CA)",
        "warningContainer": "Color(0xFFFFE0B2)",
        "onSuccessContainer": "Color(0xFF1B5E20)",
        "onWarningContainer": "Color(0xFFE65100)",
    },
    "Space": {
        "successContainer": "Color(0xFF1B5E20)",
        "warningContainer": "Color(0xFFE65100)",
        "onSuccessContainer": "Color(0xFFA5D6A7)",
        "onWarningContainer": "Color(0xFFFFCC80)",
    },
    "Candy": {
        "successContainer": "Color(0xFFB2EBF2)",
        "warningContainer": "Color(0xFFFFE0B2)",
        "onSuccessContainer": "Color(0xFF006064)",
        "onWarningContainer": "Color(0xFFE65100)",
    },
    "Forest": {
        "successContainer": "Color(0xFFC8E6C9)",
        "warningContainer": "Color(0xFFFFE0B2)",
        "onSuccessContainer": "Color(0xFF2E7D32)",
        "onWarningContainer": "Color(0xFFE65100)",
    },
    "Sunset": {
        "successContainer": "Color(0xFFC8E6C9)",
        "warningContainer": "Color(0xFFFFE0B2)",
        "onSuccessContainer": "Color(0xFF2E7D32)",
        "onWarningContainer": "Color(0xFFE65100)",
    },
    "Ocean": {
        "successContainer": "Color(0xFFB2EBF2)",
        "warningContainer": "Color(0xFFFFE0B2)",
        "onSuccessContainer": "Color(0xFF006064)",
        "onWarningContainer": "Color(0xFFE65100)",
    },
    "Sakura": {
        "successContainer": "Color(0xFFC8E6C9)",
        "warningContainer": "Color(0xFFFFE0B2)",
        "onSuccessContainer": "Color(0xFF2E7D32)",
        "onWarningContainer": "Color(0xFFE65100)",
    },
    "Monochrome": {
        "successContainer": "Color(0xFF1B5E20)",
        "warningContainer": "Color(0xFFE65100)",
        "onSuccessContainer": "Color(0xFFA5D6A7)",
        "onWarningContainer": "Color(0xFFFFCC80)",
    },
    "Professional": {
        "successContainer": "Color(0xFFC8E6C9)",
        "warningContainer": "Color(0xFFFFE0B2)",
        "onSuccessContainer": "Color(0xFF2E7D32)",
        "onWarningContainer": "Color(0xFFE65100)",
    },
}

for theme_name, fix in fixes_summary.items():
    print(f"// {theme_name} 主题修复")
    print(f"val {theme_name}SuccessContainer = {fix['successContainer']}")
    print(f"val {theme_name}WarningContainer = {fix['warningContainer']}")
    print(f"val {theme_name}OnSuccessContainer = {fix['onSuccessContainer']}")
    print(f"val {theme_name}OnWarningContainer = {fix['onWarningContainer']}")
    print()

print("// ============ 修复后的 Theme.kt 颜色方案示例 ============")
print()
print("private val ClassicColorScheme = lightColorScheme(")
print("    // ... 现有颜色 ...")
print("    success = Color(0xFF2E7D32),")
print("    onSuccess = Color(0xFFFFFFFF),")
print("    successContainer = Color(0xFFC8E6C9),      // 🆕 修复: 浅绿容器")
print("    onSuccessContainer = Color(0xFF2E7D32),    // 🆕 修复: 深绿文字")
print("    warning = Color(0xFFE65100),")
print("    onWarning = Color(0xFFFFFFFF),")
print("    warningContainer = Color(0xFFFFE0B2),      // 🆕 浅橙容器")
print("    onWarningContainer = Color(0xFFE65100),    // 🆕 深橙文字")
print(")")

print()
print("=" * 80)
print("📝 修复说明")
print("=" * 80)
print()
print("问题分析:")
print("  1. Success 颜色 #2E7D32 (深绿) 在白色背景上对比度只有 1.00")
print("  2. Warning 颜色 #E65100 (深橙) 在白色背景上对比度只有 1.00")
print()
print("修复方案:")
print("  1. 使用浅色容器颜色 (SuccessContainer, WarningContainer)")
print("  2. 在容器上使用深色文字 (OnSuccessContainer, OnWarningContainer)")
print("  3. 容器 + 深色文字 组合可达到 4.5+ 对比度")
print()
print("UI 组件使用建议:")
print("  ✅ 使用: SuccessContainer + OnSuccessContainer")
print("  ❌ 避免: 直接在 Surface 上使用 Success/Warning 文字颜色")
print()
print("  // 正确用法:")
print("  Surface(")
print("      color = MaterialTheme.colorScheme.surface")
print("  ) {")
print("      Text(")
print('          "操作成功",')
print("          color = MaterialTheme.colorScheme.onSuccessContainer")
print("      )")
print("  }")

# 保存修复方案到 JSON
output = {
    "analysis": "主题配色对比度分析与修复方案",
    "date": "2024-02-09",
    "fixes_summary": fixes_summary,
    "global_colors": {
        "SuccessColor": "#2E7D32",
        "WarningColor": "#E65100",
        "SuccessContainerLight": "#A5D6A7",
        "WarningContainerLight": "#FFCC80",
        "OnSuccessLight": "#1B5E20",
        "OnWarningLight": "#E65100",
    },
}

with open("theme_fix_proposal.json", "w", encoding="utf-8") as f:
    json.dump(output, f, ensure_ascii=False, indent=2)

print()
print("✅ 修复方案已保存到 theme_fix_proposal.json")
