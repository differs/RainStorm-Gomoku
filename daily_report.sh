#!/bin/bash
# DailyReportGenerator.sh - 每日安全报告

REPORT_DIR="./daily_reports"
mkdir -p "$REPORT_DIR"

generate_report() {
    DATE=$1
    REPORT="$REPORT_DIR/security_report_${DATE}.html"

    echo "<html><head><title>每日安全报告 - $DATE</title>" > "$REPORT"
    echo "<style>
        body { font-family: Arial; margin: 20px; background: #1a1a2e; color: #eee; }
        .warning { color: #ff6b6b; }
        .safe { color: #51cf66; }
        .info { color: #74c0fc; }
        table { border-collapse: collapse; width: 100%; }
        th, td { border: 1px solid #495057; padding: 8px; text-align: left; }
        th { background: #339af0; }
    </style></head><body>" >> "$REPORT"

    echo "<h1>📱 每日安全报告 - $DATE</h1>" >> "$REPORT"

    # 连接统计
    echo "<h2>🌐 网络连接统计</h2>" >> "$REPORT"
    TCP_COUNT=$(adb shell netstat -an 2>/dev/null | grep tcp | wc -l)
    UDP_COUNT=$(adb shell netstat -an 2>/dev/null | grep udp | wc -l)
    echo "<p>TCP连接数: $TCP_COUNT</p>" >> "$REPORT"
    echo "<p>UDP连接数: $UDP_COUNT</p>" >> "$REPORT"

    # UTrace状态
    echo "<h2>🔍 UTrace/追踪服务</h2>" >> "$REPORT"
    UTRACE_STATUS=$(adb shell ps -A 2>/dev/null | grep -iE "utrace|oplus|pantanal" | wc -l)
    if [ "$UTRACE_STATUS" -gt 0 ]; then
        echo "<p class='warning'>⚠️ 检测到 $UTRACE_STATUS 个追踪相关进程</p>" >> "$REPORT"
        adb shell ps -A 2>/dev/null | grep -iE "utrace|oplus|pantanal" >> "$REPORT"
    else
        echo "<p class='safe'>✅ 未检测到明显追踪进程</p>" >> "$REPORT"
    fi

    # 流量统计
    echo "<h2>📊 网络流量</h2>" >> "$REPORT"
    adb shell cat /proc/net/dev 2>/dev/null | head -10 >> "$REPORT"

    # 活跃应用
    echo "<h2>📱 最近活跃应用</h2>" >> "$REPORT"
    adb shell dumpsys activity activities 2>/dev/null | grep -A2 "ACTIVITY" | head -20 >> "$REPORT"

    echo "</body></html>" >> "$REPORT"

    echo "报告已生成: $REPORT"
}

# 使用示例
generate_report $(date +%Y%m%d)
