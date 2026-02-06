#!/usr/bin/env python3
"""
生成各分辨率的 PNG 图标
"""

from PIL import Image
import os


def resize_icon(source_path, output_path, size):
    img = Image.open(source_path)
    resized = img.resize((size, size), Image.LANCZOS)
    resized.save(output_path, "PNG", quality=95)
    print(f"  {output_path} ({size}x{size})")


def main():
    source = "app_icon.png"
    base_path = "/home/de/works/kotlin-gomoku-android/gomoku-client/app/src/main/res"

    densities = {
        "mdpi": 48,
        "hdpi": 72,
        "xhdpi": 96,
        "xxhdpi": 144,
        "xxxhdpi": 192,
    }

    for density, size in densities.items():
        mipmap_dir = f"{base_path}/mipmap-{density}"

        # 覆盖 PNG 文件
        output = f"{mipmap_dir}/ic_launcher.png"
        resize_icon(source, output, size)

        output_round = f"{mipmap_dir}/ic_launcher_round.png"
        resize_icon(source, output_round, size)

    print("\n所有分辨率图标已更新！")


if __name__ == "__main__":
    os.chdir(os.path.dirname(__file__))
    main()
