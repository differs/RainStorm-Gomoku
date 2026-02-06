#!/usr/bin/env python3
"""
生成 Google Play 商店资源
- 应用图标: 512x512
- 置顶大图: 1024x500
- 6颗棋子，3黑3白
- 浅黑背景 + 金色定位圆
"""

from PIL import Image, ImageDraw
import math
import os


def draw_simple_piece(base_img, x, y, radius, is_white):
    """绘制简洁棋子"""
    if is_white:
        fill_color = (245, 245, 245, 255)
    else:
        fill_color = (30, 30, 35, 255)

    temp = Image.new("RGBA", (radius * 2, radius * 2), (0, 0, 0, 0))
    temp_draw = ImageDraw.Draw(temp)
    temp_draw.ellipse([0, 0, radius * 2, radius * 2], fill=fill_color)

    result = base_img.copy()
    result.paste(temp, (x - radius, y - radius), mask=temp)
    return result


def create_app_icon():
    """生成 512x512 应用图标"""
    size = 512
    # 浅黑背景
    img = Image.new("RGBA", (size, size), (40, 40, 45, 255))
    draw = ImageDraw.Draw(img)

    # 金色定位圆 (透明，保留用于定位)
    center = size // 2
    circle_radius = int(size * 0.28)
    draw.ellipse(
        [
            center - circle_radius,
            center - circle_radius,
            center + circle_radius,
            center + circle_radius,
        ],
        outline=(212, 175, 55, 0),
        width=3,
    )

    # 棋子半径
    stone_radius = int(size * 0.10)

    # 根据角度分布6颗棋子
    for i in range(6):
        angle_deg = i * 60 - 90
        angle_rad = angle_deg * math.pi / 180
        x = int(center + circle_radius * math.cos(angle_rad))
        y = int(center + circle_radius * math.sin(angle_rad))
        is_white = i % 2 == 0
        img = draw_simple_piece(img, x, y, stone_radius, is_white)

    # 圆角遮罩
    mask = Image.new("L", (size, size), 0)
    mask_draw = ImageDraw.Draw(mask)
    mask_draw.rounded_rectangle(
        [(0, 0), (size, size)], radius=int(size * 0.18), fill=255
    )

    result = Image.new("RGBA", (size, size))
    result.paste(img, (0, 0))
    result.putalpha(mask)

    output_path = os.path.join(os.path.dirname(__file__), "app_icon.png")
    result.save(output_path, "PNG", quality=95)
    print(f"应用图标已生成: {output_path} ({size}x{size})")


def create_feature_graphic():
    """生成 1024x500 置顶大图"""
    width, height = 1024, 500
    # 浅黑背景
    img = Image.new("RGBA", (width, height), (40, 40, 45, 255))
    draw = ImageDraw.Draw(img)

    # 金色定位圆 (透明，保留用于定位)
    cx, cy = width // 2, height // 2
    circle_radius = int(height * 0.30)
    draw.ellipse(
        [
            cx - circle_radius,
            cy - circle_radius,
            cx + circle_radius,
            cy + circle_radius,
        ],
        outline=(212, 175, 55, 0),
        width=3,
    )

    # 棋子半径
    stone_radius = int(height * 0.11)

    # 根据角度分布6颗棋子
    for i in range(6):
        angle_deg = i * 60 - 90
        angle_rad = angle_deg * math.pi / 180
        x = int(cx + circle_radius * math.cos(angle_rad))
        y = int(cy + circle_radius * math.sin(angle_rad))
        is_white = i % 2 == 0
        img = draw_simple_piece(img, x, y, stone_radius, is_white)

    output_path = os.path.join(os.path.dirname(__file__), "feature_graphic.png")
    img.save(output_path, "PNG", quality=95)
    print(f"置顶大图已生成: {output_path} ({width}x{height})")


def main():
    print("=" * 50)
    print("生成 Google Play 商店资源")
    print("=" * 50)
    print()
    create_app_icon()
    print()
    create_feature_graphic()
    print()
    print("完成！")


if __name__ == "__main__":
    os.chdir(os.path.dirname(__file__))
    main()
