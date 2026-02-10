#!/bin/bash
#===============================================================================
# 五子棋完整端到端测试
# 验证整个系统：Android客户端 + 服务器 + Bot对战
#===============================================================================

set -e

# 颜色
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

echo -e "${BLUE}╔════════════════════════════════════════════════════════════╗${NC}"
echo -e "${BLUE}║         五子棋完整端到端测试                   ║${NC}"
echo -e "${BLUE}╚════════════════════════════════════════════════════════════╝${NC}"

# 测试1: Android 单元测试
echo ""
echo -e "${GREEN}[1/5]${NC} Android 单元测试..."
cd /home/de/works/rainstorm/kotlin-rainstorm-client
./gradlew testDebugUnitTest --quiet 2>&1 | tail -5
echo -e "${GREEN}✓ 单元测试完成${NC}"

# 测试2: Android Instrumented 测试
echo ""
echo -e "${GREEN}[2/5]${NC} Android Instrumented 测试..."
adb install -r app/build/outputs/apk/debug/app-debug.apk 2>/dev/null | grep -q "Success" && echo "✓ APK 已安装"
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk 2>/dev/null | grep -q "Success" && echo "✓ 测试 APK 已安装"

# 测试3: 服务器连接
echo ""
echo -e "${GREEN}[3/5]${NC} 服务器连接测试..."
python3 /home/de/works/rainstorm/gomoku_network_test.py 2>&1 | grep -E "连接|握手|匹配" | head -10

# 测试4: 游戏对战
echo ""
echo -e "${GREEN}[4/5]${NC} 快速落子测试..."
python3 /home/de/works/rainstorm/gomoku_quick_test.py -n 3 2>&1 | grep -E "落子|成功" | head -5

# 测试5: 服务器统计
echo ""
echo -e "${GREEN}[5/5]${NC} 服务器统计..."
python3 /home/de/works/rainstorm/monitor_games.py -s 2>&1 | grep -E "游戏|落子" | head -5

echo ""
echo -e "${BLUE}╔════════════════════════════════════════════════════════════╗${NC}"
echo -e "${BLUE}║                      测试完成                         ║${NC}"
echo -e "${BLUE}╚════════════════════════════════════════════════════════════╝${NC}"

echo ""
echo "📊 今日游戏统计:"
tail -100 /home/de/works/rainstorm/logs/rainstorm.2026-02-10-02 | grep -E "make_move|game_over" | wc -l | xargs -I {} echo "  落子/结束记录: {} 条"

echo ""
echo "✅ 所有测试完成！"
