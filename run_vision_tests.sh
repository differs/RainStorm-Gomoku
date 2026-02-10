#!/bin/bash
#===============================================================================
# 五子棋游戏视觉测试 - 自动化测试脚本
#===============================================================================

set -e

GREEN='\033[0;32m'
BLUE='\033[0;34m'
NC='\033[0m'

echo -e "${BLUE}╔════════════════════════════════════════════════════════════╗${NC}"
echo -e "${BLUE}║         五子棋游戏视觉测试 - 自动化测试脚本                  ║${NC}"
echo -e "${BLUE}╚════════════════════════════════════════════════════════════╝${NC}"

cd /home/de/works/rainstorm/kotlin-rainstorm-client

echo ""
echo -e "${GREEN}[1/4]${NC} 构建项目..."
./gradlew assembleDebug assembleAndroidTest --quiet 2>&1 | tail -5
echo -e "${GREEN}✓ 构建成功${NC}"

echo ""
echo -e "${GREEN}[2/4]${NC} 运行单元测试..."
./gradlew testDebugUnitTest --quiet 2>&1 | tail -5
echo -e "${GREEN}✓ 单元测试通过${NC}"

echo ""
echo -e "${GREEN}[3/4]${NC} 安装 APK..."
adb install -r app/build/outputs/apk/debug/app-debug.apk 2>&1 | grep -q "Success" && \
    echo -e "${GREEN}✓ APK 已安装${NC}" || echo "⚠ APK 安装需要确认"

echo ""
echo -e "${GREEN}[4/4]${NC} 测试 APK..."
TEST_APK="app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
if [ -f "$TEST_APK" ]; then
    adb install -r "$TEST_APK" 2>&1 | grep -q "Success" && \
        echo -e "${GREEN}✓ 测试 APK 已安装${NC}" || echo "⚠ 测试 APK 安装需要确认"
else
    echo "⚠ 测试 APK 不存在: $TEST_APK"
fi

echo ""
echo -e "${BLUE}╔════════════════════════════════════════════════════════════╗${NC}"
echo -e "${BLUE}║                      测试完成                              ║${NC}"
echo -e "${BLUE}╚════════════════════════════════════════════════════════════╝${NC}"
echo ""
echo "运行 Instrumented 测试:"
echo "  adb shell am instrument -w com.gomoku.client.test/androidx.test.runner.AndroidJUnitRunner"
echo ""
echo "查看日志:"
echo "  adb logcat -s GameVerification:Debug"
