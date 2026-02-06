#!/usr/bin/env python3
"""
Multi-Device Test Runner - 多设备测试

同时测试模拟器和真机
"""

import subprocess
import time
import sys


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


def get_device_name(serial):
    result = run_cmd(f"adb -s {serial} shell wm size")
    if "Physical size:" in result.stdout:
        return f"({result.stdout.split('Physical size:')[1].strip()})"
    return ""


print("""
╔════════════════════════════════════════════════════╗
║      Multi-Device Test Runner - 多设备测试       ║
╚════════════════════════════════════════════════════╝
""")

devices = get_devices()

if not devices:
    print("❌ 未检测到设备")
    print("\n请连接手机并启用USB调试:")
    print("1. 设置 → 关于手机 → 连续点击版本号7次")
    print("2. 设置 → 开发者选项 → 启用USB调试")
    print("3. 连接USB线 → 在手机上授权")
    sys.exit(1)

print(f"📱 检测到 {len(devices)} 个设备:")
for i, dev in enumerate(devices):
    name = get_device_name(dev)
    print(f"   {i + 1}. {dev} {name}")

print("\n选择测试模式:")
print("  1. 测试所有设备")
print("  2. 测试第一个设备")
print("  3. 退出")

choice = input("\n请选择 (1-3): ").strip()

if choice == "3":
    sys.exit(0)

test_devices = devices if choice == "1" else [devices[0]]

print(f"\n将测试 {len(test_devices)} 个设备")

for dev in test_devices:
    print(f"\n{'=' * 50}")
    print(f"📱 测试设备: {dev}")
    print(f"{'=' * 50}")

    # 安装APK
    print("\n📦 安装APK...")
    result = run_cmd(
        f"adb -s {dev} install -r /home/de/works/rainstorm/kotlin-rainstorm-client/app/build/outputs/apk/debug/app-debug.apk"
    )
    if "Success" in result.stdout:
        print("   ✅ 安装成功")
    else:
        print(f"   ⚠️ {result.stdout}")

    # 启动应用
    print("\n🚀 启动应用...")
    run_cmd(
        f"adb -s {dev} shell am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER"
    )
    time.sleep(3)

    print(f"\n✅ 设备 {dev} 测试完成")
    print("   请手动操作测试以下功能:")
    print("   - 密钥生成")
    print("   - 在线匹配")
    print("   - 游戏进行")
    print("   - 观战模式")

print("\n" + "=" * 50)
print("多设备测试准备完成")
print("=" * 50)
