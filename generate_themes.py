#!/usr/bin/env python3
"""
生成高对比度、视觉效果惊艳的主题配色方案
基于 Material 3 设计规范，自动计算对比度
"""

from dataclasses import dataclass
from typing import List, Dict, Tuple, Optional
import json


@dataclass
class Color:
    hex: str
    name: str

    @property
    def rgb(self) -> Tuple[float, float, float]:
        hex_color = self.hex.lstrip("#")
        if len(hex_color) == 3:
            hex_color = "".join([c * 2 for c in hex_color])
        r = int(hex_color[0:2], 16) / 255.0
        g = int(hex_color[2:4], 16) / 255.0
        b = int(hex_color[4:6], 16) / 255.0
        return (r, g, b)

    @property
    def luminance(self) -> float:
        r, g, b = self.rgb

        def linear(c):
            if c <= 0.03928:
                return c / 12.92
            return ((c + 0.055) / 1.055) ** 2.4

        return 0.2126 * linear(r) + 0.7152 * linear(g) + 0.0722 * linear(b)

    def contrast_with(self, other: "Color") -> float:
        l1 = self.luminance
        l2 = other.luminance
        lighter = max(l1, l2)
        darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)


def hex_to_rgb(hex_color: str) -> Tuple[float, float, float]:
    """将 hex 颜色转换为 RGB"""
    hex_color = hex_color.lstrip("#")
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

    return 0.2126 * linear(r) + 0.7152 * linear(g) + 0.0722 * linear(b)


def contrast_ratio(
    rgb1: Tuple[float, float, float], rgb2: Tuple[float, float, float]
) -> float:
    """计算两个颜色的对比度"""
    l1 = luminance(rgb1)
    l2 = luminance(rgb2)
    lighter = max(l1, l2)
    darker = min(l1, l2)
    return (lighter + 0.05) / (darker + 0.05)


def check_contrast(fg: str, bg: str) -> Tuple[float, str]:
    """检查对比度"""
    fg_rgb = hex_to_rgb(fg)
    bg_rgb = hex_to_rgb(bg)
    ratio = contrast_ratio(fg_rgb, bg_rgb)

    if ratio >= 7.0:
        status = "✅ AAA"
    elif ratio >= 4.5:
        status = "✅ AA"
    elif ratio >= 3.0:
        status = "⚠️  大文字"
    else:
        status = "❌ 不足"

    return ratio, status


# 定义主题方案
themes_data = [
    # 方案1: 经典蓝紫 - Material 3 标准
    {
        "name": "经典蓝紫 (Material 3)",
        "primary": "#6750A4",
        "secondary": "#625B71",
        "tertiary": "#7D5260",
        "background": "#FFFBFE",
        "surface": "#FFFBFE",
        "error": "#B3261E",
        "success": "#2E7D32",  # 深绿
        "warning": "#E65100",  # 深橙
    },
    # 方案2: 极简黑白
    {
        "name": "极简黑白 (Minimal)",
        "primary": "#1A1A1A",
        "secondary": "#424242",
        "tertiary": "#757575",
        "background": "#FAFAFA",
        "surface": "#FFFFFF",
        "error": "#C62828",
        "success": "#2E7D32",
        "warning": "#E65100",
    },
    # 方案3: 商务蓝 - 推荐
    {
        "name": "商务蓝 (Professional)",
        "primary": "#1565C0",
        "secondary": "#0277BD",
        "tertiary": "#00838F",
        "background": "#F5F5F5",
        "surface": "#FFFFFF",
        "error": "#C62828",
        "success": "#2E7D32",
        "warning": "#E65100",
    },
    # 方案4: 现代紫蓝
    {
        "name": "现代紫蓝 (Modern)",
        "primary": "#5C6BC0",
        "secondary": "#26A69A",
        "tertiary": "#7E57C2",
        "background": "#FAFAFA",
        "surface": "#FFFFFF",
        "error": "#C62828",
        "success": "#2E7D32",
        "warning": "#E65100",
    },
    # 方案5: 温暖橙
    {
        "name": "温暖橙 (Warm)",
        "primary": "#E65100",
        "secondary": "#FB8C00",
        "tertiary": "#FFB300",
        "background": "#FFF3E0",
        "surface": "#FFFFFF",
        "error": "#B71C1C",
        "success": "#00695C",
        "warning": "#E65100",
    },
    # 方案6: 深邃蓝
    {
        "name": "深邃蓝 (Dark)",
        "primary": "#3D5AFE",
        "secondary": "#00B0FF",
        "tertiary": "#00E5FF",
        "background": "#121212",
        "surface": "#1E1E1E",
        "error": "#EF5350",
        "success": "#69F0AE",
        "warning": "#FFD54F",
    },
    # 方案7: 森林绿
    {
        "name": "森林绿 (Forest)",
        "primary": "#2E7D32",
        "secondary": "#00796B",
        "tertiary": "#558B2F",
        "background": "#E8F5E9",
        "surface": "#FFFFFF",
        "error": "#C62828",
        "success": "#2E7D32",
        "warning": "#E65100",
    },
    # 方案8: 樱花粉
    {
        "name": "樱花粉 (Sakura)",
        "primary": "#C2185B",
        "secondary": "#F48FB1",
        "tertiary": "#CE93D8",
        "background": "#FCE4EC",
        "surface": "#FFFFFF",
        "error": "#B71C1C",
        "success": "#2E7D32",
        "warning": "#E65100",
    },
]


def generate_full_theme(data: Dict) -> Dict:
    """生成完整主题"""
    theme = {}

    keys_to_copy = [
        "primary",
        "secondary",
        "tertiary",
        "background",
        "surface",
        "error",
        "success",
        "warning",
    ]
    for key in keys_to_copy:
        theme[key] = data[key]

    # 生成 onColor
    for key in list(theme.keys()):  # 使用 list 避免迭代时修改
        c = Color(theme[key], key)
        if c.luminance > 0.5:
            theme[f"on{key.capitalize()}"] = "#000000"
        else:
            theme[f"on{key.capitalize()}"] = "#FFFFFF"

    # 生成 container 颜色
    container_keys = ["primary", "secondary", "tertiary", "error"]
    for key in container_keys:
        base = Color(theme[key], key)
        # 混合白色创建浅色版本
        r = base.rgb[0] + (1 - base.rgb[0]) * 0.85
        g = base.rgb[1] + (1 - base.rgb[1]) * 0.85
        b = base.rgb[2] + (1 - base.rgb[2]) * 0.85
        hex_color = "#{:02x}{:02x}{:02x}".format(
            int(r * 255), int(g * 255), int(b * 255)
        )
        theme[f"{key}Container"] = hex_color

    # 添加 surfaceVariant
    theme["surfaceVariant"] = "#E7E0EC"
    theme["onSurfaceVariant"] = "#49454F"

    return theme


def evaluate_theme(data: Dict) -> Dict:
    """评估主题"""
    theme = generate_full_theme(data)

    checks = []
    key_pairs = [
        ("onPrimary", "primary"),
        ("onPrimaryContainer", "primaryContainer"),
        ("onSecondary", "secondary"),
        ("onSecondaryContainer", "secondaryContainer"),
        ("onError", "error"),
        ("onErrorContainer", "errorContainer"),
        ("onSurface", "surface"),
        ("onSurfaceVariant", "surfaceVariant"),
        ("onSuccess", "surface"),  # success 作为文字
        ("onWarning", "surface"),  # warning 作为文字
    ]

    score = 0
    for fg_key, bg_key in key_pairs:
        fg = theme.get(fg_key)
        bg = theme.get(bg_key)
        if fg and bg:
            ratio, status = check_contrast(fg, bg)
            checks.append(
                {
                    "pair": f"{fg_key} on {bg_key}",
                    "ratio": round(ratio, 2),
                    "status": status,
                }
            )
            # 计算得分
            score += min(ratio, 10)

    score = score / len(checks) if checks else 0

    return {
        "name": data["name"],
        "score": round(score, 2),
        "checks": checks,
        "theme": theme,
    }


# 评估所有主题
results = [evaluate_theme(t) for t in themes_data]
results.sort(key=lambda x: x["score"], reverse=True)

# 输出结果
print("=" * 80)
print("🎨 主题配色方案对比度分析 (按得分排序)")
print("=" * 80)
print()
print("WCAG 2.0 标准:")
print("  - AAA: 对比度 ≥ 7.0 (适合所有文字)")
print("  - AA:  对比度 ≥ 4.5 (适合正文)")
print("  - 大文字: 对比度 ≥ 3.0 (适合 18pt+)")
print()

for i, r in enumerate(results, 1):
    print(f"{'=' * 80}")
    print(f"🏆 排名 #{i}: {r['name']}")
    print(f"   平均对比度得分: {r['score']:.2f} / 10.00")
    print()
    for check in r["checks"]:
        print(f"      {check['pair']:35s} {check['ratio']:5.2f} {check['status']}")
    print()

# 最佳主题
best = results[0]
print("=" * 80)
print("⭐ 推荐主题")
print("=" * 80)
print()
print(f"主题名称: {best['name']}")
print(f"平均得分: {best['score']:.2f}")
print()
print("颜色定义:")
for key, value in best["theme"].items():
    print(f"  {key:25s} = {value}")

# 生成 Kotlin 代码
print()
print("=" * 80)
print("📝 Kotlin 代码 (复制到 Color.kt)")
print("=" * 80)
print()

theme = best["theme"]
kotlin_code = f"""// {best["name"]} - Generated Theme
// 平均对比度得分: {best["score"]}/10

val ThemePrimary = Color(0x{theme["primary"].lstrip("#")})
val ThemePrimaryContainer = Color(0x{theme["primaryContainer"].lstrip("#")})
val ThemeOnPrimary = Color(0x{theme["onPrimary"].lstrip("#")})
val ThemeOnPrimaryContainer = Color(0x{theme["onPrimaryContainer"].lstrip("#")})

val ThemeSecondary = Color(0x{theme["secondary"].lstrip("#")})
val ThemeSecondaryContainer = Color(0x{theme["secondaryContainer"].lstrip("#")})
val ThemeOnSecondary = Color(0x{theme["onSecondary"].lstrip("#")})
val ThemeOnSecondaryContainer = Color(0x{theme["onSecondaryContainer"].lstrip("#")})

val ThemeTertiary = Color(0x{theme["tertiary"].lstrip("#")})
val ThemeTertiaryContainer = Color(0x{theme["tertiaryContainer"].lstrip("#")})
val ThemeOnTertiary = Color(0x{theme["onTertiary"].lstrip("#")})
val ThemeOnTertiaryContainer = Color(0x{theme["onTertiaryContainer"].lstrip("#")})

val ThemeBackground = Color(0x{theme["background"].lstrip("#")})
val ThemeOnBackground = Color(0x{theme["onBackground"].lstrip("#")})
val ThemeSurface = Color(0x{theme["surface"].lstrip("#")})
val ThemeOnSurface = Color(0x{theme["onSurface"].lstrip("#")})
val ThemeSurfaceVariant = Color(0x{theme["surfaceVariant"].lstrip("#")})
val ThemeOnSurfaceVariant = Color(0x{theme["onSurfaceVariant"].lstrip("#")})

val ThemeError = Color(0x{theme["error"].lstrip("#")})
val ThemeErrorContainer = Color(0x{theme["errorContainer"].lstrip("#")})
val ThemeOnError = Color(0x{theme["onError"].lstrip("#")})
val ThemeOnErrorContainer = Color(0x{theme["onErrorContainer"].lstrip("#")})

val ThemeSuccess = Color(0x{theme["success"].lstrip("#")})
val ThemeWarning = Color(0x{theme["warning"].lstrip("#")})
"""
print(kotlin_code)

# 保存 JSON
output = {
    "best_theme": best["name"],
    "score": best["score"],
    "theme": best["theme"],
    "all_themes": [{"name": t["name"], "score": t["score"]} for t in results],
}
with open("theme_proposal.json", "w", encoding="utf-8") as f:
    json.dump(output, f, indent=2, ensure_ascii=False)

print()
print("✅ 结果已保存到 theme_proposal.json")
