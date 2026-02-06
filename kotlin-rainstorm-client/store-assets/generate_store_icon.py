#!/usr/bin/env python3
"""
生成 Google Play 商店图标 (512x512)
- 与桌面自适应图标风格一致
- 深空渐变背景 + 金色棋盘 + 棋子
"""

from PIL import Image, ImageDraw
import os


def create_store_icon():
    size = 512
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)

    # 深空渐变背景
    for y in range(size):
        ratio = y / size
        r = int(10 + ratio * 20)
        g = int(22 + ratio * 30)
        b = int(40 + ratio * 60)
        draw.line([(0, y), (size, y)], fill=(r, g, b, 255))

    # 星云效果 - 紫色
    cx1, cy1 = int(size * 0.7), int(size * 0.8)
    r1 = int(size * 0.3)
    for i in range(100):
        x = int(cx1 + (i - 50) * 2)
        y = int(cy1 + (i - 50) * 0.5)
        alpha = int(40 * (1 - abs(i - 50) / 50))
        draw.ellipse([x - 5, y - 5, x + 5, y + 5], fill=(74, 32, 112, alpha))

    # 星云效果 - 蓝色
    cx2, cy2 = int(size * 0.3), int(size * 0.5)
    r2 = int(size * 0.25)
    for i in range(80):
        x = int(cx2 + (i - 40) * 1.5)
        y = int(cy2 + (i - 40) * 1.2)
        alpha = int(35 * (1 - abs(i - 40) / 40))
        draw.ellipse([x - 4, y - 4, x + 4, y + 4], fill=(30, 74, 127, alpha))

    # 金色棋盘 - 外圆
    center = size // 2
    draw.ellipse(
        [center - 120, center - 120, center + 120, center + 120],
        outline=(212, 175, 55, 255),
        width=3,
    )

    # 金色棋盘 - 内圆
    draw.ellipse(
        [center - 84, center - 84, center + 84, center + 84],
        outline=(212, 175, 55, 255),
        width=2,
    )

    # 经纬线
    draw.line(
        [(center, center - 120), (center, center + 120)],
        fill=(212, 175, 55, 180),
        width=2,
    )
    draw.line(
        [(center - 120, center), (center + 120, center)],
        fill=(212, 175, 55, 180),
        width=2,
    )

    # 对角线
    draw.line(
        [(center - 84, center - 84), (center + 84, center + 84)],
        fill=(212, 175, 55, 150),
        width=1,
    )
    draw.line(
        [(center + 84, center - 84), (center - 84, center + 84)],
        fill=(212, 175, 55, 150),
        width=1,
    )

    # 6颗棋子 (半径26，中心距离60)
    pieces = [
        (0, -60),  # 上 - 白
        (52, -30),  # 右上 - 黑
        (52, 30),  # 右下 - 白
        (0, 60),  # 下 - 黑
        (-52, 30),  # 左下 - 白
        (-52, -30),  # 左上 - 黑
    ]

    for i, (dx, dy) in enumerate(pieces):
        x = center + dx
        y = center + dy
        is_white = i % 2 == 0

        # 棋子阴影
        draw.ellipse([x - 30, y - 27, x + 30, y + 33], fill=(0, 0, 0, 60))

        # 棋子主体
        if is_white:
            draw.ellipse([x - 28, y - 28, x + 28, y + 28], fill=(245, 245, 250, 255))
        else:
            draw.ellipse([x - 28, y - 28, x + 28, y + 28], fill=(30, 30, 40, 255))

    # 中心金色光晕
    draw.ellipse(
        [center - 8, center - 8, center + 8, center + 8], fill=(255, 224, 102, 180)
    )

    # 小星星点缀
    stars = [(80, 60, 3), (420, 90, 2), (450, 400, 3), (70, 450, 2), (250, 50, 2)]
    for sx, sy, sr in stars:
        draw.ellipse([sx - sr, sy - sr, sx + sr, sy + sr], fill=(255, 248, 220, 150))

    # 圆角遮罩 (Play 商店图标需要圆角)
    mask = Image.new("L", (size, size), 0)
    mask_draw = ImageDraw.Draw(mask)
    mask_draw.rounded_rectangle([(0, 0), (size, size)], radius=96, fill=255)

    # 应用遮罩
    result = Image.new("RGBA", (size, size))
    result.paste(img, (0, 0))
    result.putalpha(mask)

    # 保存
    output_path = os.path.join(os.path.dirname(__file__), "app_icon.png")
    result.save(output_path, "PNG", quality=95)
    print(f"商店图标已生成: {output_path}")
    print(f"尺寸: {size}x{size}")


if __name__ == "__main__":
    os.chdir(os.path.dirname(__file__))
    create_store_icon()
