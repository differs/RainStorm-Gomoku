#!/usr/bin/env python3
"""Generate starry night Gomoku icon with lighter background"""

from PIL import Image, ImageDraw
import random
import os


def create_starry_icon(size):
    """Create a Gomoku icon with lighter background"""
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)

    center_x, center_y = size // 2, size // 2

    # Lighter space gradient (center to corner)
    for y in range(size):
        for x in range(size):
            dist = ((x - center_x) ** 2 + (y - center_y) ** 2) ** 0.5
            max_dist = (size**2 * 2) ** 0.5 / 2
            ratio = min(dist / max_dist, 1.0)

            # Lighter purple-blue space colors
            r = int(60 * (1 - ratio * 0.6))  # 60-100
            g = int(70 * (1 - ratio * 0.5))  # 70-115
            b = int(120 * (1 - ratio * 0.4))  # 120-170
            a = 255

            draw.point((x, y), fill=(r, g, b, a))

    # Add stars
    random.seed(42)
    for _ in range(size // 3):
        x = random.randint(0, size - 1)
        y = random.randint(0, size - 1)
        brightness = random.randint(200, 255)
        star_size = random.randint(1, 2)

        for i in range(star_size + 2):
            alpha = max(0, 255 - i * 45)
            color = (brightness, brightness + 20, brightness + 55, alpha)
            draw.ellipse([x - i - 1, y - i - 1, x + i + 1, y + i + 1], fill=color)

    # Draw 6 stones in a circle (3 white, 3 black alternating)
    num_stones = 6
    circle_radius = size * 0.32
    stone_radius = size * 0.1

    positions = [
        (0, -1),  # Top - WHITE
        (0.866, -0.5),  # Top-right - BLACK
        (0.866, 0.5),  # Bottom-right - WHITE
        (0, 1),  # Bottom - BLACK
        (-0.866, 0.5),  # Bottom-left - WHITE
        (-0.866, -0.5),  # Top-left - BLACK
    ]

    for i, (dx, dy) in enumerate(positions):
        x = int(center_x + circle_radius * dx)
        y = int(center_y + circle_radius * dy)

        is_white = i % 2 == 0

        glow_color = (255, 255, 255, 60) if is_white else (0, 0, 0, 80)
        draw.ellipse(
            [
                x - stone_radius - 2,
                y - stone_radius - 2,
                x + stone_radius + 2,
                y + stone_radius + 2,
            ],
            fill=glow_color,
        )

        if is_white:
            draw.ellipse(
                [
                    x - stone_radius,
                    y - stone_radius,
                    x + stone_radius,
                    y + stone_radius,
                ],
                fill=(245, 245, 250, 255),
            )
        else:
            draw.ellipse(
                [
                    x - stone_radius,
                    y - stone_radius,
                    x + stone_radius,
                    y + stone_radius,
                ],
                fill=(20, 20, 25, 255),
            )

    return img


def main():
    sizes = {
        "mdpi": 48,
        "hdpi": 72,
        "xhdpi": 96,
        "xxhdpi": 144,
        "xxxhdpi": 192,
    }

    base_path = "/home/de/works/kotlin-gomoku-android/gomoku-client/app/src/main/res"

    for density, size in sizes.items():
        print(f"Generating {density} icon ({size}x{size})...")

        img = create_starry_icon(size)

        icon_path = f"{base_path}/mipmap-{density}/ic_launcher.png"
        img.save(icon_path, "PNG")

        mask = Image.new("L", (size, size), 0)
        draw = ImageDraw.Draw(mask)
        draw.ellipse((0, 0, size, size), fill=255)

        round_img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        round_img.paste(img, (0, 0), mask=mask)

        round_path = f"{base_path}/mipmap-{density}/ic_launcher_round.png"
        round_img.save(round_path, "PNG")

    print("Icons generated successfully!")


if __name__ == "__main__":
    main()
