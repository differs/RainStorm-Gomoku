#!/usr/bin/env python3
"""
Generate Google Play Store featured images for Gomoku app.
1. 天地棋局 - Golden silk chess board with stones
2. 太极 - Black and white stones arranged in Taiji pattern
Background: 海天一色 (sea and sky as one - blue gradients)
"""

from PIL import Image, ImageDraw, ImageFont
import math


def create_gradient_background(width, height):
    """Create a sea and sky gradient background (海天一色)"""
    img = Image.new("RGB", (width, height), "#1a3a5f")
    draw = ImageDraw.Draw(img)

    # Sea and sky gradient: dark blue at top to cyan at horizon to deep blue at bottom
    for y in range(height):
        ratio = y / height
        if ratio < 0.3:
            # Sky zone - light blue
            r = int(26 + ratio * 100)
            g = int(58 + ratio * 80)
            b = int(95 + ratio * 100)
        elif ratio < 0.5:
            # Horizon zone - cyan blend
            r = int(56 + ratio * 20)
            g = int(98 + ratio * 40)
            b = int(145 + ratio * 30)
        else:
            # Sea zone - deep blue
            r = int(10 + ratio * 30)
            g = int(22 + ratio * 50)
            b = int(40 + ratio * 80)

        draw.line([(0, y), (width, y)], fill=(r, g, b))

    # Add horizon glow
    horizon_y = int(height * 0.45)
    for i in range(100):
        alpha = 1 - (i / 100) ** 2
        glow_color = (150, 200, 230)
        draw.ellipse(
            [
                width / 2 - 200 + i * 2,
                horizon_y - 30 + i * 0.5,
                width / 2 + 200 - i * 2,
                horizon_y + 30 + i * 1.5,
            ],
            fill=glow_color + (int(30 * alpha),),
        )

    return img


def draw_golden_silk_board(draw, center_x, center_y, radius, width, height):
    """Draw golden silk pattern (天地棋局)"""
    gold_color = (212, 175, 55)  # #D4AF37

    # Outer circle
    draw.ellipse(
        [center_x - radius, center_y - radius, center_x + radius, center_y + radius],
        outline=gold_color,
        width=3,
    )

    # Inner circle
    inner_radius = radius * 0.7
    draw.ellipse(
        [
            center_x - inner_radius,
            center_y - inner_radius,
            center_x + inner_radius,
            center_y + inner_radius,
        ],
        outline=gold_color,
        width=2,
    )

    # Cross lines
    draw.line(
        [center_x, center_y - radius, center_x, center_y + radius],
        fill=gold_color,
        width=2,
    )
    draw.line(
        [center_x - radius, center_y, center_x + radius, center_y],
        fill=gold_color,
        width=2,
    )

    # Diagonal lines
    draw.line(
        [
            center_x - radius * 0.7,
            center_y - radius * 0.7,
            center_x + radius * 0.7,
            center_y + radius * 0.7,
        ],
        fill=gold_color,
        width=1,
    )
    draw.line(
        [
            center_x + radius * 0.7,
            center_y - radius * 0.7,
            center_x - radius * 0.7,
            center_y + radius * 0.7,
        ],
        fill=gold_color,
        width=1,
    )

    return radius


def draw_stone(draw, x, y, radius, is_white, shadow=True):
    """Draw a single stone with shadow effect"""
    shadow_color = (20, 20, 30) if is_white else (40, 40, 60)

    if shadow:
        draw.ellipse(
            [x - radius, y - radius + 3, x + radius, y + radius + 3], fill=shadow_color
        )

    if is_white:
        draw.ellipse(
            [x - radius, y - radius, x + radius, y + radius], fill=(248, 248, 252)
        )
    else:
        draw.ellipse(
            [x - radius, y - radius, x + radius, y + radius], fill=(30, 30, 40)
        )


def draw_taiji_stones(center_x, center_y, outer_radius, inner_radius):
    """Draw stones arranged in Taiji pattern"""
    stones = []

    # Outer circle - 12 stones alternating black and white
    for i in range(12):
        angle = math.radians(i * 30 - 90)
        x = center_x + outer_radius * math.cos(angle)
        y = center_y + outer_radius * math.sin(angle)
        is_white = i % 2 == 0
        stones.append((x, y, 22, is_white))

    # Inner circle - 6 stones
    for i in range(6):
        angle = math.radians(i * 60 - 90)
        x = center_x + inner_radius * math.cos(angle)
        y = center_y + inner_radius * math.sin(angle)
        is_white = i % 2 == 0
        stones.append((x, y, 18, is_white))

    # Center - sun/moon symbol
    stones.append((center_x, center_y, 25, True))  # Center white

    return stones


def generate_titled_image(title, subtitle, stones_config, output_path):
    """Generate a store image with title and stones"""
    width, height = 1024, 500

    # Create gradient background
    img = create_gradient_background(width, height)
    draw = ImageDraw.Draw(img)

    # Add stars
    star_positions = [
        (100, 80, 3, (255, 230, 102)),
        (200, 50, 2, (255, 248, 220)),
        (800, 70, 3, (255, 215, 0)),
        (900, 120, 2, (255, 248, 220)),
        (150, 400, 2, (255, 230, 102)),
        (850, 380, 3, (255, 215, 0)),
        (500, 450, 2, (255, 248, 220)),
    ]
    for x, y, size, color in star_positions:
        draw.ellipse([x - size, y - size, x + size, y + size], fill=color)

    # Draw title
    try:
        title_font = ImageFont.truetype(
            "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 64
        )
        subtitle_font = ImageFont.truetype(
            "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 36
        )
    except:
        title_font = ImageFont.load_default()
        subtitle_font = ImageFont.load_default()

    draw.text(
        (width // 2, 60), title, fill=(255, 255, 255), anchor="mm", font=title_font
    )
    draw.text(
        (width // 2, 130),
        subtitle,
        fill=(200, 220, 255),
        anchor="mm",
        font=subtitle_font,
    )

    # Draw stones
    center_x, center_y = width // 2, height // 2 + 30
    if isinstance(stones_config, tuple) and len(stones_config) == 3:
        # Taiji pattern
        outer_radius, inner_radius = stones_config[1], stones_config[2]
        stones = draw_taiji_stones(center_x, center_y, outer_radius, inner_radius)
    else:
        # Regular pattern with radius
        radius = stones_config if isinstance(stones_config, (int, float)) else 150
        stones = []
        for i in range(6):
            angle = math.radians(i * 60 - 90)
            x = center_x + radius * math.cos(angle)
            y = center_y + radius * math.sin(angle)
            is_white = i % 2 == 0
            stones.append((x, y, 32, is_white))

    for x, y, radius, is_white in stones:
        draw_stone(draw, x, y, radius, is_white)

    # Add app name at bottom
    draw.text(
        (width // 2, 470),
        "Gomoku: RainStorm",
        fill=(255, 255, 255, 180),
        anchor="mm",
        font=subtitle_font,
    )

    img.save(output_path)
    print(f"Generated: {output_path}")


def main():
    # Image 1: 天地棋局 (Heaven and Earth Chess Board)
    generate_titled_image(
        "天地棋局",
        "Heaven and Earth Chess Board",
        160,  # radius
        "play_featured_tiandiqiju.png",
    )

    # Image 2: 太极 (Taiji)
    generate_titled_image(
        "太极",
        "Yin and Yang Balance",
        (1024, 500, 180),  # (width, height, outer_radius)
        "play_featured_taiji.png",
    )

    print("\nGenerated 2 featured images:")
    print("1. play_featured_tiandiqiju.png - 天地棋局")
    print("2. play_featured_taiji.png - 太极")


if __name__ == "__main__":
    main()
