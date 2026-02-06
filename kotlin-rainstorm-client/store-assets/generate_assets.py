#!/usr/bin/env python3
"""
生成 Google Play Feature Graphic (1024x500)
"""

from PIL import Image, ImageDraw, ImageFont
import os


def create_feature_graphic():
    width, height = 1024, 500

    # 创建渐变背景
    img = Image.new("RGB", (width, height), color="#1a1a2e")
    draw = ImageDraw.Draw(img)

    # 绘制渐变效果
    for y in range(height):
        ratio = y / height
        r = int(26 + ratio * 50)
        g = int(26 + ratio * 80)
        b = int(46 + ratio * 100)
        draw.line([(0, y), (width, y)], fill=(r, g, b))

    # 添加装饰性圆形
    draw.ellipse([700, -100, 900, 100], fill=(255, 107, 107, 50))
    draw.ellipse([800, 300, 1100, 500], fill=(78, 205, 196, 30))
    draw.ellipse([100, 350, 400, 550], fill=(255, 107, 107, 30))

    # 绘制棋盘格子
    grid_size = 30
    start_x, start_y = 100, 100
    cols, rows = 10, 8

    for i in range(cols + 1):
        x = start_x + i * grid_size
        draw.line(
            [(x, start_y), (x, start_y + rows * grid_size)], fill="#ffffff", width=2
        )

    for j in range(rows + 1):
        y = start_y + j * grid_size
        draw.line(
            [(start_x, y), (start_x + cols * grid_size, y)], fill="#ffffff", width=2
        )

    # 绘制棋子
    # 黑棋
    center_x = start_x + 5 * grid_size
    center_y = start_y + 4 * grid_size
    draw.ellipse(
        [center_x - 12, center_y - 12, center_x + 12, center_y + 12],
        fill="#000000",
        outline="#333333",
        width=1,
    )

    # 白棋
    draw.ellipse(
        [
            center_x - grid_size - 12,
            center_y - 12,
            center_x - grid_size + 12,
            center_y + 12,
        ],
        fill="#ffffff",
        outline="#cccccc",
        width=1,
    )

    # 绘制文字
    try:
        # 尝试使用系统字体
        title_font = ImageFont.truetype(
            "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 56
        )
        subtitle_font = ImageFont.truetype(
            "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 28
        )
    except:
        # 使用默认字体
        title_font = ImageFont.load_default()
        subtitle_font = ImageFont.load_default()

    # 应用标题
    draw.text((550, 120), "Five in a Row", font=title_font, fill="#ffffff")

    # 副标题
    draw.text((550, 200), "Brain Battle", font=subtitle_font, fill="#4ecdc4")

    # 特性标签
    features = ["♟️ Online PvP", "🤖 AI Challenge", "📶 Cross-platform"]
    for i, feature in enumerate(features):
        draw.text(
            (550, 280 + i * 45), f"• {feature}", font=subtitle_font, fill="#cccccc"
        )

    # 保存图片
    output_path = os.path.join(os.path.dirname(__file__), "feature_graphic.png")
    img.save(output_path, "PNG", quality=95)
    print(f"Feature Graphic 已生成: {output_path}")
    print(f"尺寸: {width}x{height}")


def create_screenshot_placeholder(name, text):
    """创建截图占位符 (1080x1920)"""
    width, height = 1080, 1920

    img = Image.new("RGB", (width, height), color="#1a1a2e")
    draw = ImageDraw.Draw(img)

    # 顶部状态栏区域
    draw.rectangle([(0, 0), (width, 80)], fill="#16213e")

    # 应用标题
    try:
        title_font = ImageFont.truetype(
            "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 48
        )
        body_font = ImageFont.truetype(
            "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 32
        )
    except:
        title_font = ImageFont.load_default()
        body_font = ImageFont.load_default()

    draw.text((40, 150), "Five in a Row", font=title_font, fill="#ffffff")
    draw.text((40, 220), "Brain Battle", font=body_font, fill="#4ecdc4")

    # 截图说明
    draw.text((40, 350), text, font=body_font, fill="#888888")

    # 手机边框效果
    draw.rectangle([(20, 20), (width - 20, height - 20)], outline="#4ecdc4", width=4)

    # 保存
    output_path = os.path.join(os.path.dirname(__file__), f"{name}.png")
    img.save(output_path, "PNG", quality=95)
    print(f"截图占位符已生成: {output_path}")


if __name__ == "__main__":
    os.chdir(os.path.dirname(__file__))

    print("生成 Google Play 商店素材...")
    print("=" * 50)

    # 生成 Feature Graphic
    create_feature_graphic()
    print()

    # 生成截图占位符
    create_screenshot_placeholder("screenshot_1_mode_selection", "游戏模式选择界面")
    create_screenshot_placeholder("screenshot_2_gameplay", "游戏进行中画面")

    print()
    print("=" * 50)
    print("素材生成完成！")
    print("\n注意: 这些是占位符图片，建议:")
    print("1. 用真实的应用截图替换")
    print("2. 截取 1080x1920 尺寸的屏幕截图")
    print("3. Feature Graphic 可用 Canva 等工具美化")
