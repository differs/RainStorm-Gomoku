#!/usr/bin/env python3
"""Generate splash screen images with random text positions"""

from PIL import Image, ImageDraw, ImageFont
import os
import random


def hex_to_rgb(hex_color):
    hex_color = hex_color.lstrip("#")
    return tuple(int(hex_color[i : i + 2], 16) for i in (0, 2, 4))


def create_splash_image(size, bg_color, stone_colors, text_colors, text_y_offset):
    """Create a splash screen image with configurable text position"""
    img = Image.new("RGBA", size, bg_color)
    draw = ImageDraw.Draw(img)

    w, h = size
    center_x = w // 2
    center_y = h // 2 - 80

    # Draw 6 stones in circle
    circle_radius = min(w, h) * 0.22
    stone_radius = min(w, h) * 0.06

    positions = [
        (0, -1),
        (0.866, -0.5),
        (0.866, 0.5),
        (0, 1),
        (-0.866, 0.5),
        (-0.866, -0.5),
    ]

    for i, (dx, dy) in enumerate(positions):
        x = int(center_x + circle_radius * dx)
        y = int(center_y + circle_radius * dy)
        is_white = i % 2 == 0

        glow_color = (
            (*stone_colors["white_glow"], 80)
            if is_white
            else (*stone_colors["black_glow"], 100)
        )
        draw.ellipse(
            [
                x - stone_radius - 4,
                y - stone_radius - 4,
                x + stone_radius + 4,
                y + stone_radius + 4,
            ],
            fill=glow_color,
        )

        stone_color = stone_colors["white"] if is_white else stone_colors["black"]
        draw.ellipse(
            [x - stone_radius, y - stone_radius, x + stone_radius, y + stone_radius],
            fill=stone_color,
        )

    # Load fonts
    try:
        font_large = ImageFont.truetype(
            "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
            int(min(w, h) * 0.07),
        )
        font_medium = ImageFont.truetype(
            "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
            int(min(w, h) * 0.05),
        )
        font_dot = ImageFont.truetype(
            "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
            int(min(w, h) * 0.07),
        )
        font_org = ImageFont.truetype(
            "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
            int(min(w, h) * 0.09),
        )
    except:
        try:
            font_large = ImageFont.truetype(
                "/System/Library/Fonts/Helvetica.ttc", int(min(w, h) * 0.07)
            )
            font_medium = ImageFont.truetype(
                "/System/Library/Fonts/Helvetica.ttc", int(min(w, h) * 0.05)
            )
            font_dot = ImageFont.truetype(
                "/System/Library/Fonts/Helvetica.ttc", int(min(w, h) * 0.07)
            )
            font_org = ImageFont.truetype(
                "/System/Library/Fonts/Helvetica.ttc", int(min(w, h) * 0.09)
            )
        except:
            font_large = ImageFont.load_default()
            font_medium = ImageFont.load_default()
            font_dot = ImageFont.load_default()
            font_org = ImageFont.load_default()

    # 文字基础位置（往上移）
    base_y = h - 350 + text_y_offset

    # Draw "We"
    text1 = "We"
    bbox1 = draw.textbbox((0, 0), text1, font=font_large)
    text1_w = bbox1[2] - bbox1[0]
    draw.text(
        ((w - text1_w) // 2, base_y), text1, fill=text_colors["we"], font=font_large
    )

    # Draw "devs"
    text2 = "devs"
    bbox2 = draw.textbbox((0, 0), text2, font=font_medium)
    text2_w = bbox2[2] - bbox2[0]
    draw.text(
        ((w - text2_w) // 2, base_y + 70),
        text2,
        fill=text_colors["devs"],
        font=font_medium,
    )

    # Draw "."
    text3 = "."
    bbox3 = draw.textbbox((0, 0), text3, font=font_dot)
    text3_w = bbox3[2] - bbox3[0]
    draw.text(
        ((w - text3_w) // 2, base_y + 130),
        text3,
        fill=text_colors["dot"],
        font=font_dot,
    )

    # Draw "org"
    text4 = "org"
    bbox4 = draw.textbbox((0, 0), text4, font=font_org)
    text4_w = bbox4[2] - bbox4[0]
    draw.text(
        ((w - text4_w) // 2, base_y + 175),
        text4,
        fill=text_colors["org"],
        font=font_org,
    )

    return img


def main():
    output_dir = (
        "/home/de/works/kotlin-gomoku-android/gomoku-client/store-assets/splash"
    )
    os.makedirs(output_dir, exist_ok=True)

    width, height = 1080, 1920

    color_schemes = [
        {
            "name": "cosmic_purple",
            "bg": "#0D0D1A",
            "stones": {
                "white": "#F8F8FF",
                "white_glow": (255, 255, 255),
                "black": "#1A1A2E",
                "black_glow": (0, 0, 0),
            },
            "text": {
                "we": "#A855F7",
                "devs": "#6366F1",
                "dot": "#F472B6",
                "org": "#22D3EE",
            },
        },
        {
            "name": "ocean_blue",
            "bg": "#0A1628",
            "stones": {
                "white": "#F0F9FF",
                "white_glow": (224, 242, 254),
                "black": "#0F172A",
                "black_glow": (15, 23, 42),
            },
            "text": {
                "we": "#38BDF8",
                "devs": "#0EA5E9",
                "dot": "#22D3EE",
                "org": "#06B6D4",
            },
        },
        {
            "name": "sunset_warm",
            "bg": "#1C0A0A",
            "stones": {
                "white": "#FFF5F5",
                "white_glow": (255, 228, 230),
                "black": "#2D1F1F",
                "black_glow": (45, 25, 25),
            },
            "text": {
                "we": "#FB923C",
                "devs": "#F87171",
                "dot": "#FBBF24",
                "org": "#F472B6",
            },
        },
        {
            "name": "forest_green",
            "bg": "#0A1F0A",
            "stones": {
                "white": "#F0FDF4",
                "white_glow": (220, 252, 231),
                "black": "#1A2E1A",
                "black_glow": (0, 30, 0),
            },
            "text": {
                "we": "#4ADE80",
                "devs": "#22C55E",
                "dot": "#10B981",
                "org": "#14B8A6",
            },
        },
        {
            "name": "neon_night",
            "bg": "#050510",
            "stones": {
                "white": "#FAFAFA",
                "white_glow": (255, 255, 255),
                "black": "#12121A",
                "black_glow": (0, 0, 0),
            },
            "text": {
                "we": "#FF00FF",
                "devs": "#00FFFF",
                "dot": "#FFFF00",
                "org": "#FF6B6B",
            },
        },
        {
            "name": "warm_cream",
            "bg": "#FFFAF0",
            "stones": {
                "white": "#FFFFFF",
                "white_glow": (255, 255, 255),
                "black": "#2D2D2D",
                "black_glow": (45, 45, 45),
            },
            "text": {
                "we": "#EA580C",
                "devs": "#D97706",
                "dot": "#059669",
                "org": "#7C3AED",
            },
        },
        {
            "name": "soft_gray",
            "bg": "#F8FAFC",
            "stones": {
                "white": "#FFFFFF",
                "white_glow": (255, 255, 255),
                "black": "#1E293B",
                "black_glow": (30, 41, 59),
            },
            "text": {
                "we": "#6366F1",
                "devs": "#8B5CF6",
                "dot": "#EC4899",
                "org": "#06B6D4",
            },
        },
        {
            "name": "aurora_borealis",
            "bg": "#051015",
            "stones": {
                "white": "#F0FFFF",
                "white_glow": (224, 255, 255),
                "black": "#0A1520",
                "black_glow": (0, 20, 40),
            },
            "text": {
                "we": "#10B981",
                "devs": "#06B6D4",
                "dot": "#22D3EE",
                "org": "#38BDF8",
            },
        },
    ]

    # 5种文字位置偏移（往上移动更多：60-100px）
    position_offsets = [0, -30, -60, -80, -100]

    total_generated = 0
    for scheme in color_schemes:
        for offset in position_offsets:
            variant_name = f"{scheme['name']}_pos{offset}"
            print(f"Generating {variant_name}...")

            bg_color = hex_to_rgb(scheme["bg"])
            stone_colors = scheme["stones"]
            text_colors = scheme["text"]

            img = create_splash_image(
                (width, height), bg_color, stone_colors, text_colors, offset
            )

            png_path = f"{output_dir}/splash_{variant_name}.png"
            img.save(png_path, "PNG")

            rgb_img = img.convert("RGB")
            jpg_path = f"{output_dir}/splash_{variant_name}.jpg"
            rgb_img.save(jpg_path, "JPEG", quality=95)

            total_generated += 1

    print(f"\nGenerated {total_generated} splash screen variants in {output_dir}/")


if __name__ == "__main__":
    main()
