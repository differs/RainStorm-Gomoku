#!/usr/bin/env python3
"""
生成五子棋应用图标 (512x512)
- 北斗七星布局
- 星空背景
"""

from PIL import Image, ImageDraw, ImageFilter
import math
import random
import os


def create_app_icon():
    size = 512
    img = Image.new("RGBA", (size, size), color=(0, 0, 0, 0))
    draw = ImageDraw.Draw(img)

    # 北斗七星坐标 (相对于图标中心，范围 -200 到 200)
    # 北斗七星勺子形状
    dipper_stars = [
        (-120, -80, 1),  # 天枢 (Dubhe)
        (-60, -120, 1),  # 天璇 (Merak)
        (0, -140, 1),  # 天玑 (Phecda)
        (40, -100, 1),  # 天权 (Megrez)
        (80, -40, 0.8),  # 玉衡 (Alioth)
        (140, 20, 0.8),  # 开阳 (Mizar)
        (200, 100, 0.8),  # 瑶光 (Alkaid)
    ]

    # 绘制星空背景
    # 深蓝色渐变背景
    for y in range(size):
        ratio = y / size
        r = int(10 + ratio * 20)
        g = int(10 + ratio * 30)
        b = int(35 + ratio * 50)
        draw.line([(0, y), (size, y)], fill=(r, g, b, 255))

    # 添加星星
    random.seed(42)  # 固定种子保证一致性
    for _ in range(150):
        x = random.randint(0, size)
        y = random.randint(0, size)
        brightness = random.randint(100, 255)
        radius = random.randint(1, 3)
        color = (brightness, brightness, brightness + 50, 255)
        draw.ellipse([x - radius, y - radius, x + radius, y + radius], fill=color)

    # 添加星云效果
    for i in range(5):
        x = random.randint(100, 400)
        y = random.randint(100, 400)
        r = random.randint(30, 80)
        color = (
            random.randint(50, 100),
            random.randint(30, 80),
            random.randint(80, 150),
            30,
        )
        draw.ellipse([x - r, y - r, x + r, y + r], fill=color)

    # 绘制北斗七星棋子
    center_x, center_y = size // 2, size // 2
    offset_x = -20  # 微调使图案居中
    offset_y = -10

    # 棋子半径
    piece_radius = 28

    for i, (dx, dy, brightness_factor) in enumerate(dipper_stars):
        x = center_x + dx + offset_x
        y = center_y + dy + offset_y

        # 交替黑白棋
        if i % 2 == 0:
            # 黑棋
            # 外发光
            glow_radius = piece_radius + 4
            draw.ellipse(
                [x - glow_radius, y - glow_radius, x + glow_radius, y + glow_radius],
                fill=(100, 100, 150, 100),
            )
            # 主体
            draw.ellipse(
                [
                    x - piece_radius,
                    y - piece_radius,
                    x + piece_radius,
                    y + piece_radius,
                ],
                fill=(20, 20, 25, 255),
                outline=(60, 60, 70, 255),
                width=2,
            )
            # 高光
            highlight_radius = piece_radius // 3
            draw.ellipse(
                [
                    x - highlight_radius - 5,
                    y - highlight_radius - 5,
                    x + highlight_radius - 5,
                    y + highlight_radius - 5,
                ],
                fill=(100, 100, 120, 150),
            )
        else:
            # 白棋
            # 外发光
            glow_radius = piece_radius + 4
            draw.ellipse(
                [x - glow_radius, y - glow_radius, x + glow_radius, y + glow_radius],
                fill=(150, 150, 200, 80),
            )
            # 主体
            draw.ellipse(
                [
                    x - piece_radius,
                    y - piece_radius,
                    x + piece_radius,
                    y + piece_radius,
                ],
                fill=(245, 245, 250, 255),
                outline=(200, 200, 210, 255),
                width=2,
            )
            # 高光
            highlight_radius = piece_radius // 3
            draw.ellipse(
                [
                    x - highlight_radius - 5,
                    y - highlight_radius - 5,
                    x + highlight_radius - 5,
                    y + highlight_radius - 5,
                ],
                fill=(255, 255, 255, 200),
            )

        # 添加星星编号
        draw.ellipse([x - 3, y - 3, x + 3, y + 3], fill=(255, 220, 50, 200))

    # 添加连线显示星座形状（淡淡的效果）
    lines = [(0, 1), (1, 2), (2, 3), (3, 4), (4, 5), (5, 6)]
    for start, end in lines:
        sx = center_x + dipper_stars[start][0] + offset_x
        sy = center_y + dipper_stars[start][1] + offset_y
        ex = center_x + dipper_stars[end][0] + offset_x
        ey = center_y + dipper_stars[end][1] + offset_y
        draw.line([(sx, sy), (ex, ey)], fill=(255, 255, 255, 30), width=2)

    # 添加图标边框（圆角）
    border_radius = 80
    mask = Image.new("L", (size, size), 0)
    mask_draw = ImageDraw.Draw(mask)
    mask_draw.rounded_rectangle([(0, 0), (size, size)], radius=border_radius, fill=255)

    # 应用圆角
    result = Image.new("RGBA", (size, size))
    result.paste(img, (0, 0))
    result.putalpha(mask)

    # 保存
    output_path = os.path.join(os.path.dirname(__file__), "app_icon.png")
    result.save(output_path, "PNG", quality=95)
    print(f"应用图标已生成: {output_path}")
    print(f"尺寸: {size}x{size}")

    # 同时生成圆角方形版本用于 Play 商店
    store_icon = result.copy()
    store_icon = store_icon.resize((512, 512), Image.LANCZOS)
    store_icon.save(output_path, "PNG", quality=95)
    print(f"Play 商店图标版本已更新")


if __name__ == "__main__":
    os.chdir(os.path.dirname(__file__))
    create_app_icon()
