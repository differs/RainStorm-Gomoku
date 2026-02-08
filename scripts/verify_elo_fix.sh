#!/bin/bash
# ELO 修复验证脚本
# 用于验证 ELO 计算和显示是否正确

set -e

echo "╔════════════════════════════════════════════════╗"
echo "║        Gomoku ELO 修复验证脚本                ║"
echo "╚════════════════════════════════════════════════╝"
echo ""

# 检查依赖
check_dependencies() {
    local deps=("adb" "git")
    for cmd in "${deps[@]}"; do
        if ! command -v "$cmd" &> /dev/null; then
            echo "❌ 错误：未安装 $cmd"
            exit 1
        fi
    done
    echo "✓ 依赖检查通过"
}

# 检查服务器修复
check_server_fix() {
    echo ""
    echo "检查服务器端修复..."
    
    if grep -q "(l_change, w_change)" src/room/service.rs; then
        echo "✓ 服务器修复已应用：src/room/service.rs"
    else
        echo "❌ 服务器修复未应用"
        exit 1
    fi
}

# 检查客户端改进
check_client_improvements() {
    echo ""
    echo "检查客户端改进..."
    
    local client_dir="kotlin-rainstorm-client/app/src/main/java/com/gomoku/client"
    
    # 检查 ELO 验证逻辑
    if grep -q "ELO CHANGE VALIDATION" "$client_dir/data/repository/GameRepository.kt"; then
        echo "✓ ELO 变化验证逻辑已添加"
    else
        echo "❌ ELO 变化验证逻辑未找到"
        exit 1
    fi
    
    # 检查 StatsResponse 过滤
    if grep -q "GAME_OVER\|SKIPPED.*game just ended" "$client_dir/data/repository/GameRepository.kt"; then
        echo "✓ StatsResponse 过滤逻辑已添加"
    else
        echo "❌ StatsResponse 过滤逻辑未找到"
        exit 1
    fi
}

# 检查日志输出
check_adb_logs() {
    echo ""
    echo "检查客户端日志..."
    
    if ! command -v adb &> /dev/null; then
        echo "⚠️  adb 未找到，跳过日志检查"
        return
    fi
    
    # 检查是否连接设备
    if ! adb devices | grep -q "device$"; then
        echo "⚠️  未连接 Android 设备，跳过日志检查"
        return
    fi
    
    echo "✓ 已连接 Android 设备"
    echo ""
    echo "实时日志监听（10秒）..."
    echo "查找关键词：'ELO CHANGE VALIDATION' 或 'matches outcome correctly'"
    echo ""
    timeout 10 adb logcat | grep -i "ELO CHANGE VALIDATION\|matches outcome" || true
}

# 打印部署指南
print_deployment_guide() {
    echo ""
    echo "╔════════════════════════════════════════════════╗"
    echo "║              部署和测试指南                    ║"
    echo "╚════════════════════════════════════════════════╝"
    echo ""
    
    echo "1️⃣  服务器部署："
    echo "   cd /home/de/works/rainstorm"
    echo "   cargo build --release"
    echo "   # 停止旧服务器，启动新服务器"
    echo "   ./target/release/rainstorm-server"
    echo ""
    
    echo "2️⃣  客户端部署："
    echo "   cd kotlin-rainstorm-client"
    echo "   ./gradlew assembleDebug"
    echo "   adb install -r app/build/outputs/apk/debug/app-debug.apk"
    echo ""
    
    echo "3️⃣  验证测试："
    echo "   # 清除日志并开始监听"
    echo "   adb logcat -c && adb logcat | grep -i 'GameRepository'"
    echo ""
    echo "   # 在设备上进行游戏"
    echo "   # 赢了应该显示 +ELO，输了应该显示 -ELO"
    echo ""
    
    echo "4️⃣  检查日志中是否出现："
    echo "   ✓ ELO change matches outcome correctly"
    echo ""
    
    echo "相关文档："
    echo "  - docs/fixes/ELO_BUG_FIX.md"
    echo ""
}

# 主函数
main() {
    check_dependencies
    check_server_fix
    check_client_improvements
    check_adb_logs
    print_deployment_guide
    
    echo "╔════════════════════════════════════════════════╗"
    echo "║           所有检查完成！✓                      ║"
    echo "╚════════════════════════════════════════════════╝"
}

main "$@"
