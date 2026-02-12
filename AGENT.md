# Agent Notes

## Android APK 安装问题

### 问题描述
使用 `adb uninstall` 卸载应用后安装新版本时报错：
```
Failure [INSTALL_FAILED_UPDATE_INCOMPATIBLE: Existing package signatures do not match]
```

### 解决方案
使用 `adb shell pm uninstall -k` 代替 `adb uninstall`：

```bash
adb shell pm uninstall -k org.wedevs.gomokurainstorm && adb install -r app-debug.apk
```

`-k` 参数表示保留数据目录，这样安装新版本时系统会正确处理签名匹配问题。

---

## 服务端运维

### 服务端重启

```bash
# 1. 强制杀掉旧进程（确保完全关闭）
kill -9 $(pgrep -f rainstorm-server)

# 2. 启动新进程（后台运行，日志输出到文件）
nohup /home/de/works/rainstorm/target/release/rainstorm-server > /home/de/works/rainstorm/logs/server.log 2>&1 &

# 3. 验证重启成功
sleep 2 && ss -tlnp | grep 8765
```

### 检查服务端是否重启成功

```bash
# 检查端口是否监听
ss -tlnp | grep 8765

# 预期输出类似：
# LISTEN 0 1024 *:8765 *:* users:(("rainstorm-serve",pid=XXX,fd=XX))
```

### 服务端日志位置

- **日志文件**: `/home/de/works/rainstorm/logs/server.log`
- **配置文件**: `/home/de/works/rainstorm/config.yaml`
- **默认端口**: `8765`

### 检查服务端状态

```bash
# 查看运行中的进程
ps aux | grep rainstorm-server | grep -v grep

# 查看端口是否监听
netstat -tlnp | grep 8765
# 或
ss -tlnp | grep 8765
```

---

## Android 调试

### 查看应用日志

```bash
# 清除日志缓存
adb logcat -c

# 等待几秒后获取日志
adb logcat -d | grep -E "(gomoku|WebSocket|WS|handshake|matchmaking|quick_match|Game)" | head -50
```

### 常用过滤关键词

- `gomoku` - 应用日志
- `WebSocket` / `WS` - WebSocket 连接
- `matchmaking` / `quick_match` - 匹配相关
- `Game` - 游戏状态
- `handshake` - 握手认证

### ADB 设备连接（WiFi）

```bash
# 确保手机通过 USB 连接后开启 TCPIP 模式
adb tcpip 5555

# 断开 USB，通过 IP 连接
adb connect <手机IP>:5555

# 检查连接设备
adb devices
```

### 服务器地址配置

Android 客户端默认连接地址在以下文件配置：

- `kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameNetworkRepository.kt`
- `kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/preferences/PreferencesManager.kt`

修改后需要重新编译安装：
```bash
./gradlew assembleDebug
adb shell pm uninstall -k org.wedevs.gomokurainstorm && adb install -r app/build/outputs/apk/debug/app-debug.apk
```
