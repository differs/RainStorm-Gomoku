#!/usr/bin/env python3
"""
Device Test Setup - 设备测试设置

自动检测设备并安装APK
"""

import subprocess
import time


def run_cmd(cmd):
    return subprocess.run(cmd, shell=True, capture_output=True, text=True)


def get_devices():
    result = run_cmd("adb devices | grep -E 'device$'")
    devices = []
    for line in result.stdout.strip().split("\n"):
        if line:
            parts = line.split()
            if len(parts) >= 2:
                devices.append(parts[0])
    return devices


def get_device_info(serial):
    result = run_cmd(f"adb -s {serial} shell wm size")
    size = "Unknown"
    if "Physical size:" in result.stdout:
        size = result.stdout.split("Physical size:")[1].strip()

    result = run_cmd(f"adb -s {serial} shell getprop ro.product.model")
    model = result.stdout.strip() or "Unknown"

    return f"{model} ({size})"


print("""
╔════════════════════════════════════════════════════╗
║      Gomoku Device Test - 设备测试              ║
╚════════════════════════════════════════════════════╝
""")

devices = get_devices()

if not devices:
    print("❌ 未检测到设备")
    print("\n请连接手机并启用USB调试:")
    print("  1. 设置 → 关于手机 → 连续点击版本号7次")
    print("  2. 设置 → 开发者选项 → 启用USB调试")
    print("  3. 连接USB线 → 在手机上授权")
    exit(1)

for dev in devices:
    info = get_device_info(dev)
    print(f"📱 设备: {dev}")
    print(f"   型号: {info}")

# Install on first device
dev = devices[0]
apk_path = "/home/de/works/rainstorm/kotlin-rainstorm-client/app/build/outputs/apk/debug/app-debug.apk"

print(f"\n📦 在 {dev} 上安装APK...")
result = run_cmd(f"adb -s {dev} install -r {apk_path}")
print(f"   {result.stdout}")

# Start app
print(f"\n🚀 启动应用...")
run_cmd(
    f"adb -s {dev} shell am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER"
)
time.sleep(3)

print(f"\n✅ {dev} 已就绪")
print("\n请在设备上测试:")
print("  1. 首次使用: 生成密钥")
print("  2. 点击 'Play Online'")
print("  3. 点击 'Quick Match' → 'Freestyle'")
print("  4. 等待匹配后开始游戏")
print("  5. 测试落子、观战等功能")

# Check server
print(f"\n🌐 服务器状态:")
result = run_cmd("curl -s http://localhost:8765/health")
if "healthy" in result.stdout:
    print("   ✅ 服务器正常")
else:
    print("   ⚠️ 服务器可能未运行")
