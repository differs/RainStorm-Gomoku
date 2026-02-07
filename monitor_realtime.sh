#!/bin/bash
# 实时安全监控 - RealtimeMonitor.sh

ALERT_THRESHOLD_CONNECTIONS=50
BLACKLIST_DOMAINS=("tracking" "analytics" "telemetry")
LOG_DIR="./security_logs"
mkdir -p "$LOG_DIR"

log_alert() {
    echo "[$(date '+%Y-%m-%d %H:%M:%S')] $1" | tee -a "$LOG_DIR/alerts.log"
}

monitor_connections() {
    echo "监控网络连接中..."
    while true; do
        CONNECTIONS=$(adb shell netstat -an 2>/dev/null | grep ESTABLISHED | wc -l)

        if [ "$CONNECTIONS" -gt "$ALERT_THRESHOLD_CONNECTIONS" ]; then
            log_alert "警告: 发现大量网络连接 ($CONNECTIONS)"
        fi

        # 检查黑名单域名
        for domain in "${BLACKLIST_DOMAINS[@]}"; do
            if adb shell netstat -an 2>/dev/null | grep -i "$domain" > /dev/null; then
                log_alert "警告: 检测到可疑域名连接: $domain"
            fi
        done

        sleep 60  # 每分钟检查一次
    done
}

monitor_utrace() {
    echo "监控UTrace行为中..."
    while true; do
        if adb logcat -d 2>/dev/null | grep -i "UTrace" > /dev/null; then
            log_alert "检测到UTrace日志活动"
            adb logcat -d 2>/dev/null | grep -i "UTrace" | tail -5 >> "$LOG_DIR/utrace_activity.log"
        fi
        sleep 30
    done
}

# 并行运行监控
monitor_connections &
monitor_utrace &

wait
