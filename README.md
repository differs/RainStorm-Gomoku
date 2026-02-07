# 手机安全监控工具

## 简介
用于监控Android手机上的网络连接、追踪服务行为的ADB工具集。

## 脚本说明

### 1. monitor.sh
**功能：** 完整的安全监控报告
- 网络连接监控
- 后台进程检测
- UTrace/追踪服务状态
- 权限使用监控
- 传感器/定位服务状态

**使用：**
```bash
chmod +x monitor.sh
./monitor.sh
```

### 2. monitor_realtime.sh
**功能：** 实时监控 + 警报
- 持续监控网络连接数
- 检测可疑域名连接
- UTrace行为日志记录

**使用：**
```bash
chmod +x monitor_realtime.sh
nohup ./monitor_realtime.sh > monitor.log 2>&1 &
```

### 3. daily_report.sh
**功能：** 生成HTML格式的每日安全报告

**使用：**
```bash
chmod +x daily_report.sh
./daily_report.sh
```

### 4. setup_crontab.sh
**功能：** 自动安装定时任务

**使用：**
```bash
chmod +x setup_crontab.sh
./setup_crontab.sh
```

## 前置条件
1. Android手机已启用USB调试
2. 安装ADB工具
3. 手机通过USB连接到电脑

## 监控目标
- UTrace.Core (OPPO/一加追踪服务)
- ColorOS系统遥测
- 后台网络连接
- 异常行为检测

## 输出目录
- `security_logs/` - 实时监控日志
- `daily_reports/` - HTML安全报告
- 手机本地 `/sdcard/security_monitor/`

## 注意事项
- 需要保持USB调试开启
- 部分功能需要root权限
- 建议在可信环境下使用
