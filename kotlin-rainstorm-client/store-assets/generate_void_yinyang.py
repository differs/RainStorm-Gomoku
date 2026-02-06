#!/usr/bin/env python3
"""
Generate proper yin-yang using mathematical construction.
Based on Taijitu: circle with two smaller circles of radius R/2,
forming the S-curve boundary.
"""

from PIL import Image, ImageDraw
import math
import random


def create_cosmic_bg(w, h):
    """Create cosmic void background."""
    img = Image.new("RGBA", (w, h), (6, 2, 12, 255))
    draw = ImageDraw.Draw(img)
    for i in range(max(w, h), 0, -4):
        r = int(10 + (i / max(w, h)) * 40)
        g = int(5 + (i / max(w, h)) * 35)
        b = int(20 + (i / max(w, h)) * 80)
        a = int(255 - (i / max(w, h)) * 250)
        draw.ellipse([w / 2 - i, h / 2 - i, w / 2 + i, h / 2 + i], fill=(r, g, b, a))
    return img


def draw_grid(draw, w, h):
    """Draw purple Gomoku grid."""
    purple = (160, 70, 200, 140)
    purple_light = (210, 150, 230, 60)
    size = min(w, h) * 0.68
    cs = size / 15
    ox = (w - size) / 2
    oy = (h - size) / 2
    for i in range(15):
        x, y = ox + i * cs, oy + i * cs
        mj = i in [3, 7, 11]
        draw.line(
            [x, oy, x, oy + 14 * cs],
            fill=purple if mj else purple_light,
            width=2 if mj else 1,
        )
        draw.line(
            [ox, y, ox + 14 * cs, y],
            fill=purple if mj else purple_light,
            width=2 if mj else 1,
        )
    return cs, ox, oy


def taiji_mathematical():
    """
    Construct yin-yang using proper mathematical formulas:
    - Outer circle: radius R
    - Two internal circles: radius R/2 at (R/2, 0) and (-R/2, 0) relative to center
    - White fish (left): left half + inside right small circle
    - Black fish (right): right half + inside left small circle
    - S-curve is formed by the boundaries
    """
    stones = []
    cx, cy = 7, 7
    R = 6.0
    r = R / 2

    warm_colors = [
        (255, 80, 80),
        (255, 140, 60),
        (255, 200, 80),
        (255, 220, 120),
        (255, 180, 100),
    ]
    cool_colors = [
        (80, 180, 255),
        (120, 100, 220),
        (200, 120, 200),
        (100, 200, 180),
        (140, 160, 220),
    ]

    for row in range(15):
        for col in range(15):
            dx = col - cx
            dy = row - cy
            d = math.sqrt(dx * dx + dy * dy)

            if d > R + 0.2:
                continue

            d_right = math.sqrt((dx - r) ** 2 + dy**2)
            d_left = math.sqrt((dx + r) ** 2 + dy**2)

            in_left_small = d_left < r
            in_right_small = d_right < r

            if in_left_small:
                in_white = False
            elif in_right_small:
                in_white = True
            else:
                in_white = dx < 0

            if in_white:
                color_idx = (row + col * 2) % len(warm_colors)
                stones.append((row, col, warm_colors[color_idx]))
            else:
                color_idx = (row + col * 2) % len(cool_colors)
                stones.append((row, col, cool_colors[color_idx]))

    for dr in range(-1, 2):
        for dc in range(-1, 2):
            r, c = 7 + dr, 4 + dc
            if 0 <= r < 15 and 0 <= c < 15:
                if (r - 7) ** 2 + (c - 4) ** 2 < 1:
                    stones[:] = [
                        (x, y, z) for x, y, z in stones if not (x == r and y == c)
                    ]
                    stones.append((r, c, (30, 30, 50)))

    for dr in range(-1, 2):
        for dc in range(-1, 2):
            r, c = 7 + dr, 10 + dc
            if 0 <= r < 15 and 0 <= c < 15:
                if (r - 7) ** 2 + (c - 10) ** 2 < 1:
                    stones[:] = [
                        (x, y, z) for x, y, z in stones if not (x == r and y == c)
                    ]
                    stones.append((r, c, (255, 255, 220)))

    return stones


def draw_stone(draw, x, y, radius, color):
    """Draw stone with subtle shading."""
    # Shadow
    draw.ellipse(
        [x - radius + 2, y - radius + 2, x + radius + 2, y + radius + 2],
        fill=(color[0] - 30, color[1] - 30, color[2] - 30),
    )
    # Main stone
    draw.ellipse([x - radius, y - radius, x + radius, y + radius], fill=color)
    # Highlight
    highlight = (
        min(255, color[0] + 60),
        min(255, color[1] + 60),
        min(255, color[2] + 60),
    )
    draw.ellipse([x - radius * 0.5, y - radius * 0.5, x, y], fill=highlight)


def draw_all_stones(stones, cs, ox, oy, draw):
    """Draw all stones."""
    r = cs * 0.42
    for row, col, color in stones:
        x = ox + col * cs + cs / 2
        y = oy + row * cs + cs / 2
        draw_stone(draw, x, y, r, color)


def generate(path):
    w, h = 1024, 500
    img = create_cosmic_bg(w, h)
    draw = ImageDraw.Draw(img)
    cs, ox, oy = draw_grid(draw, w, h)

    # Stars
    random.seed(42)
    for _ in range(400):
        x, y = random.randint(0, w), random.randint(0, h)
        s = random.uniform(0.3, 2.5)
        b = random.randint(150, 255)
        draw.ellipse(
            [x - s, y - s, x + s, y + s],
            fill=(b, b + 40, min(255, b + 80), random.randint(80, 180)),
        )

    # Yin-yang stones
    stones = taiji_mathematical()
    draw_all_stones(stones, cs, ox, oy, draw)

    img.save(path)
    print(f"{path}: {len(stones)} stones")


def main():
    print("Generating mathematical yin-yang...")
    generate("play/play_featured_taiji_void.png")
    generate("play/play_featured_yinyang.png")
    generate("play/feature_graphic_void.png")
    print("Done!")


if __name__ == "__main__":
    main()
