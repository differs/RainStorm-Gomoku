#!/bin/bash
# 定时任务设置脚本 - SetupCrontab.sh

# 安装定时任务
echo "正在安装定时任务..."

# 写入crontab配置
cat << 'CRON' | crontab -
# 手机安全监控定时任务
# 每天早上8点生成安全报告
0 8 * * * /home/de/works/rainstorm/daily_report.sh

# 每小时检查一次异常连接
0 * * * * /home/de/works/rainstorm/monitor.sh
CRON

echo "定时任务已安装"
echo "当前定时任务列表:"
crontab -l
