#!/bin/bash
# 手机安全监控脚本 - PhoneSecurityMonitor

MONITOR_DIR="/sdcard/security_monitor"
DATE=$(date +%Y%m%d)
TIME=$(date +%H%M%S)
LOG_FILE="$MONITOR_DIR/daily_report_${DATE}.txt"
ALERT_LOG="$MONITOR_DIR/alerts_${DATE}.log"

mkdir -p "$MONITOR_DIR"

echo "========================================" | tee -a "$LOG_FILE"
echo "手机安全监控报告" | tee -a "$LOG_FILE"
echo "时间: $DATE $TIME" | tee -a "$LOG_FILE"
echo "========================================" | tee -a "$LOG_FILE"

# 1. 网络连接监控
echo "" | tee -a "$LOG_FILE"
echo "=== 网络连接监控 ===" | tee -a "$LOG_FILE"
adb shell netstat -an 2>/dev/null | tee -a "$LOG_FILE"

# 统计连接数
adb shell netstat -an 2>/dev/null | grep ESTABLISHED | wc -l | tee -a "$LOG_FILE"
echo "当前活跃TCP连接数" | tee -a "$LOG_FILE"

# 2. DNS查询监控
echo "" | tee -a "$LOG_FILE"
echo "=== DNS查询监控 ===" | tee -a "$LOG_FILE"
adb shell cat /etc/resolv.conf 2>/dev/null | tee -a "$LOG_FILE"

# 3. 后台进程监控
echo "" | tee -a "$LOG_FILE"
echo "=== 后台进程监控 ===" | tee -a "$LOG_FILE"
adb shell ps -A 2>/dev/null | tee -a "$LOG_FILE"

# 4. 敏感权限使用监控
echo "" | tee -a "$LOG_FILE"
echo "=== 权限使用监控 ===" | tee -a "$LOG_FILE"
adb shell dumpsys appops 2>/dev/null | head -100 | tee -a "$LOG_FILE"

# 5. 网络统计
echo "" | tee -a "$LOG_FILE"
echo "=== 网络流量统计 ===" | tee -a "$LOG_FILE"
adb shell cat /proc/net/dev 2>/dev/null | tee -a "$LOG_FILE"

# 6. 检查UTrace相关进程
echo "" | tee -a "$LOG_FILE"
echo "=== UTrace/追踪服务状态 ===" | tee -a "$LOG_FILE"
adb shell ps -A 2>/dev/null | grep -iE "utrace|oplus|pantanal|ums" | tee -a "$LOG_FILE"
adb shell dumpsys activity services 2>/dev/null | grep -iE "utrace|oplus" | tee -a "$LOG_FILE"

# 7. 检查未知网络连接
echo "" | tee -a "$LOG_FILE"
echo "=== 异常连接检测 ===" | tee -a "$LOG_FILE"
adb shell netstat -an 2>/dev/null | grep ESTABLISHED | grep -vE "google|android|localhost" | tee -a "$LOG_FILE"

# 8. 传感器使用监控
echo "" | tee -a "$LOG_FILE"
echo "=== 传感器活跃状态 ===" | tee -a "$LOG_FILE"
adb shell dumpsys sensorservice 2>/dev/null | head -50 | tee -a "$LOG_FILE"

# 9. 定位服务监控
echo "" | tee -a "$LOG_FILE"
echo "=== 定位服务状态 ===" | tee -a "$LOG_FILE"
adb shell dumpsys location 2>/dev/null | head -30 | tee -a "$LOG_FILE"

# 10. 每日行为统计摘要
echo "" | tee -a "$LOG_FILE"
echo "=== 每日统计摘要 ===" | tee -a "$LOG_FILE"
echo "TCP连接数: $(adb shell netstat -an 2>/dev/null | grep ESTABLISHED | wc -l)" | tee -a "$LOG_FILE"
echo "UDP连接数: $(adb shell netstat -an 2>/dev/null | grep udp | wc -l)" | tee -a "$LOG_FILE"
echo "运行进程数: $(adb shell ps -A 2>/dev/null | wc -l)" | tee -a "$LOG_FILE"
echo "活跃服务数: $(adb shell dumpsys activity services 2>/dev/null | grep -c 'Service' || echo 0)" | tee -a "$LOG_FILE"

# 复制报告到本地
adb pull "$LOG_FILE" ./ 2>/dev/null

echo "" | tee -a "$LOG_FILE"
echo "报告已保存至: $LOG_FILE" | tee -a "$LOG_FILE"
