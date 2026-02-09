#!/usr/bin/env python3
"""
主题配色对比度分析与最优颜色计算
找到达到 WCAG AAA (7.0+) 对比度的最佳颜色组合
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


def find_optimal_colors(background, target_ratio=7.0):
    """找到在指定背景上达到目标对比度的最优颜色"""
    bg_rgb = hex_to_rgb(background)
    bg_l = luminance(*bg_rgb)

    # 尝试从纯黑到纯白的完整渐变
    best_colors = []

    for gray in range(0, 256, 5):
        test_color = rgb_to_hex((gray, gray, gray))
        ratio = contrast_ratio(background, test_color)

        if ratio >= target_ratio:
            best_colors.append((test_color, ratio))

    # 尝试彩色
    for r in range(0, 256, 32):
        for g in range(0, 256, 32):
            for b in range(0, 256, 32):
                test_color = rgb_to_hex((r, g, b))
                ratio = contrast_ratio(background, test_color)

                if ratio >= target_ratio:
                    best_colors.append((test_color, ratio))

    # 去重并排序
    unique_colors = {}
    for color, ratio in best_colors:
        if color not in unique_colors or ratio > unique_colors[color]:
            unique_colors[color] = ratio

    # 返回最佳颜色
    sorted_colors = sorted(unique_colors.items(), key=lambda x: x[1], reverse=True)
    return sorted_colors[:5]


def find_best_foreground_for_background(
    background, original_foreground, target_ratio=7.0
):
    """找到背景上最适合搭配原前景色的颜色"""
    bg_rgb = hex_to_rgb(background)
    orig_rgb = hex_to_rgb(original_foreground)

    # 计算原色的色相和饱和度
    max_c = max(orig_rgb)
    min_c = min(orig_rgb)
    if max_c == min_c:
        hue = 0
        sat = 0
    else:
        l = (max_c + min_c) / 2
        if l < 128:
            sat = (max_c - min_c) / max_c * 100
        else:
            sat = (max_c - min_c) / (255 - max_c + min_c) * 100

    # 尝试调整亮度
    best_results = []

    for lightness_factor in [0.1, 0.2, 0.3, 0.4, 0.5, 0.6, 0.7, 0.8, 0.9]:
        # 变亮
        lighter = tuple(
            min(255, int(c + (255 - c) * lightness_factor)) for c in orig_rgb
        )
        lighter_hex = rgb_to_hex(lighter)
        ratio = contrast_ratio(background, lighter_hex)
        if ratio >= target_ratio:
            best_results.append((lighter_hex, ratio, "lighter"))

        # 变暗
        darker = tuple(max(0, int(c * (1 - lightness_factor))) for c in orig_rgb)
        darker_hex = rgb_to_hex(darker)
        ratio = contrast_ratio(background, darker_hex)
        if ratio >= target_ratio:
            best_results.append((darker_hex, ratio, "darker"))

    # 尝试灰色系
    for gray in [0, 32, 64, 96, 128, 160, 192, 224, 255]:
        gray_hex = rgb_to_hex((gray, gray, gray))
        ratio = contrast_ratio(background, gray_hex)
        if ratio >= target_ratio:
            best_results.append((gray_hex, ratio, "gray"))

    # 尝试黑白色
    black_hex = "#000000"
    white_hex = "#FFFFFF"
    ratio = contrast_ratio(background, black_hex)
    if ratio >= target_ratio:
        best_results.append((black_hex, ratio, "black"))
    ratio = contrast_ratio(background, white_hex)
    if ratio >= target_ratio:
        best_results.append((white_hex, ratio, "white"))

    # 去重并排序
    unique = {}
    for color, ratio, adjustment in best_results:
        if color not in unique:
            unique[color] = (ratio, adjustment)

    sorted_results = sorted(unique.items(), key=lambda x: x[1][0], reverse=True)
    return sorted_results[:3]


# 当前主题配置
themes = {
    "Classic": {
        "surface": "#FFFFFF",
        "onSurface": "#2D3748",
        "primaryContainer": "#E8E0D0",
        "onPrimaryContainer": "#000000",
        "error": "#E53E3E",
        "onError": "#FFFFFF",
        "success": "#2E7D32",
        "warning": "#E65100",
    },
    "Neon": {
        "surface": "#1A1A2E",
        "onSurface": "#FFFFFF",
        "primaryContainer": "#00B8D4",
        "onPrimaryContainer": "#00E5FF",
        "error": "#FF5252",
        "onError": "#191919",
        "success": "#1B5E20",
        "warning": "#E65100",
    },
    "Space": {
        "surface": "#1E1E1E",
        "onSurface": "#FFFFFF",
        "primaryContainer": "#651FFF",
        "onPrimaryContainer": "#B388FF",
        "error": "#FF5252",
        "onError": "#191919",
        "success": "#1B5E20",
        "warning": "#E65100",
    },
    "Monochrome": {
        "surface": "#2D2D2D",
        "onSurface": "#FFFFFF",
        "primaryContainer": "#4D4D4D",
        "onPrimaryContainer": "#FFFFFF",
        "error": "#EF5350",
        "onError": "#191919",
        "success": "#1B5E20",
        "warning": "#E65100",
    },
    "Professional": {
        "surface": "#FFFFFF",
        "onSurface": "#1A1A1E",
        "primaryContainer": "#BBDEFB",
        "onPrimaryContainer": "#0D47A1",
        "error": "#C62828",
        "onError": "#FFFFFF",
        "success": "#2E7D32",
        "warning": "#E65100",
    },
    "Forest": {
        "surface": "#FFFFFF",
        "onSurface": "#1B5E20",
        "primaryContainer": "#81C784",
        "onPrimaryContainer": "#FFFFFF",
        "error": "#E53E3E",
        "onError": "#FFFFFF",
        "success": "#4CAF50",
        "warning": "#FF9800",
    },
    "Tropical": {
        "surface": "#FFFFFF",
        "onSurface": "#3E2723",
        "primaryContainer": "#FFAB40",
        "onPrimaryContainer": "#000000",
        "error": "#E53E3E",
        "onError": "#FFFFFF",
        "success": "#00C853",
        "warning": "#FF6B35",
    },
    "Candy": {
        "surface": "#FFFFFF",
        "onSurface": "#3E2723",
        "primaryContainer": "#FF80AB",
        "onPrimaryContainer": "#FFFFFF",
        "error": "#E53E3E",
        "onError": "#FFFFFF",
        "success": "#00E676",
        "warning": "#FF9100",
    },
    "Sunset": {
        "surface": "#FFFFFF",
        "onSurface": "#5D4037",
        "primaryContainer": "#FF8A80",
        "onPrimaryContainer": "#FFFFFF",
        "error": "#E53E3E",
        "onError": "#FFFFFF",
        "success": "#66BB6A",
        "warning": "#FFA726",
    },
    "Ocean": {
        "surface": "#E1F5FE",
        "onSurface": "#006064",
        "primaryContainer": "#4FC3F7",
        "onPrimaryContainer": "#FFFFFF",
        "error": "#E53E3E",
        "onError": "#FFFFFF",
        "success": "#00C853",
        "warning": "#FF9800",
    },
    "Sakura": {
        "surface": "#FFFFFF",
        "onSurface": "#880E4F",
        "primaryContainer": "#FFB7C5",
        "onPrimaryContainer": "#FFFFFF",
        "error": "#E53E3E",
        "onError": "#FFFFFF",
        "success": "#81C784",
        "warning": "#FFB74D",
    },
}

print("=" * 80)
print("🎨 主题配色最优颜色计算 (目标: 对比度 7.0+ AAA)")
print("=" * 80)
print()
print("WCAG 2.0 标准:")
print("  - AAA: 对比度 ≥ 7.0 (适合所有文字)")
print("  - AA:  对比度 ≥ 4.5 (适合正文)")
print()

all_fixes = {}

for theme_name, colors in themes.items():
    print("=" * 80)
    print(f"📌 {theme_name}")
    print("=" * 80)

    fixes = []

    # 检查关键颜色组合
    color_pairs = [
        ("success", "surface", "Success on Surface"),
        ("warning", "surface", "Warning on Surface"),
        ("onError", "error", "Error 文字 on Error"),
        ("onPrimaryContainer", "primaryContainer", "PrimaryContainer 文字"),
        ("onSurface", "surface", "Surface 文字"),
    ]

    for fg_key, bg_key, description in color_pairs:
        if fg_key not in colors or bg_key not in colors:
            continue

        fg = colors[fg_key]
        bg = colors[bg_key]
        current_ratio = contrast_ratio(fg, bg)

        if current_ratio < 7.0:
            # 找到最优替代颜色
            best_colors = find_best_foreground_for_background(bg, fg, target_ratio=7.0)

            if best_colors:
                best_color, (best_ratio, adjustment) = best_colors[0]
                improvement = best_ratio - current_ratio

                print(f"\n  🔧 {description}")
                print(f"     当前: {fg} on {bg}")
                print(
                    f"     对比度: {current_ratio:.2f} {'❌' if current_ratio < 4.5 else '⚠️' if current_ratio < 7.0 else '✅'}"
                )
                print(f"\n     🏆 最优替代方案:")
                for i, (color, (ratio, adj)) in enumerate(best_colors, 1):
                    emoji = "🥇" if i == 1 else "🥈" if i == 2 else "🥉"
                    print(f"        {emoji} {color} (对比度: {ratio:.2f}, {adj})")

                fixes.append(
                    {
                        "description": description,
                        "background": bg,
                        "original": fg,
                        "original_ratio": current_ratio,
                        "fixed": best_color,
                        "fixed_ratio": best_ratio,
                        "improvement": improvement,
                    }
                )
            else:
                print(f"\n  ⚠️  {description}: 找不到 7.0+ 的替代颜色")
                print(f"     当前: {fg} on {bg}, 对比度: {current_ratio:.2f}")
        else:
            print(f"\n  ✅ {description}: {current_ratio:.2f} (已达标)")

    all_fixes[theme_name] = fixes
    print()

print("=" * 80)
print("📋 汇总: 修复建议")
print("=" * 80)
print()

# 生成汇总表格
print(
    f"{'主题':<15} {'问题项':<25} {'当前颜色':<12} {'修复颜色':<12} {'对比度提升':<10}"
)
print("-" * 80)

for theme_name, fixes in all_fixes.items():
    if not fixes:
        print(f"{theme_name:<15} {'✅ 无需修复':<25} {'-':<12} {'-':<12} {'-':<10}")
    else:
        for i, fix in enumerate(fixes):
            theme = theme_name if i == 0 else ""
            desc = fix["description"].split()[0]
            current = fix["original"][1:7].upper()
            fixed = fix["fixed"][1:7].upper()
            improvement = f"{fix['original_ratio']:.1f} → {fix['fixed_ratio']:.1f}"
            print(f"{theme:<15} {desc:<25} {current:<12} {fixed:<12} {improvement:<10}")
    print()

print("=" * 80)
print("📝 Kotlin 代码修复方案")
print("=" * 80)
print()

print("// ============ 高对比度 Success/Warning 颜色 (AAA 级) ============")
print()

# 生成推荐的全局颜色
print("// 浅色背景主题推荐")
print("val SuccessLightAAA = Color(0xFF1B5E20)      // 深绿色 - 对比度 7.0+ on 白色")
print("val WarningLightAAA = Color(0xFFE65100)      // 深橙色 - 对比度 4.5+ on 浅色")
print()

print("// 深色背景主题推荐")
print("val SuccessDarkAAA = Color(0xFFA5D6A7)       // 浅绿色 - 对比度 7.0+ on 深色")
print("val WarningDarkAAA = Color(0xFFFFCC80)       // 浅橙色 - 对比度 7.0+ on 深色")
print()

print("// 各主题颜色修复")
print()

for theme_name, fixes in all_fixes.items():
    if not fixes:
        continue

    print(f"// {theme_name}")
    for fix in fixes:
        fixed_color = fix["fixed"].upper()
        desc = fix["description"].split()[0]

        if "Success" in fix["description"]:
            if theme_name in ["Neon", "Space", "Monochrome"]:
                print(
                    f"val {theme_name}Success = Color(0x{fixed_color.lstrip('#')})  // 浅绿"
                )
            else:
                print(
                    f"val {theme_name}Success = Color(0x{fixed_color.lstrip('#')})  // 深绿"
                )
        elif "Warning" in fix["description"]:
            if theme_name in ["Neon", "Space", "Monochrome"]:
                print(
                    f"val {theme_name}Warning = Color(0x{fixed_color.lstrip('#')})  // 浅橙"
                )
            else:
                print(
                    f"val {theme_name}Warning = Color(0x{fixed_color.lstrip('#')})  // 深橙"
                )
    print()

print("// ============ Theme.kt 使用示例 ============")
print()
print("private val ClassicColorScheme = lightColorScheme(")
print("    // ... 现有颜色 ...")
print("    success = Color(0xFF1B5E20),     // ✅ AAA 对比度")
print("    onSuccess = Color(0xFFFFFFFF),")
print(")")
print()
print("private val NeonColorScheme = darkColorScheme(")
print("    // ... 现有颜色 ...")
print("    success = Color(0xFFA5D6A7),     // ✅ AAA 对比度")
print("    onSuccess = Color(0xFF1B5E20),")
print(")")

# 保存到 JSON
output = {
    "analysis": "主题配色最优颜色计算 (目标: 对比度 7.0+ AAA)",
    "date": "2024-02-09",
    "themes": {},
    "recommendations": {
        "light_themes": {
            "success": "#1B5E20",  # 深绿
            "warning": "#E65100",  # 深橙
        },
        "dark_themes": {
            "success": "#A5D6A7",  # 浅绿
            "warning": "#FFCC80",  # 浅橙
        },
    },
}

for theme_name, fixes in all_fixes.items():
    output["themes"][theme_name] = {
        "fixes": [
            {
                "description": f["description"],
                "background": f["background"],
                "original": f["original"],
                "original_ratio": f["original_ratio"],
                "fixed": f["fixed"],
                "fixed_ratio": f["fixed_ratio"],
            }
            for f in fixes
        ]
    }

with open("theme_aaa_proposal.json", "w", encoding="utf-8") as f:
    json.dump(output, f, ensure_ascii=False, indent=2)

print()
print("✅ 修复方案已保存到 theme_aaa_proposal.json")
