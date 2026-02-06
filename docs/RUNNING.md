# Rainstorm Gomoku Server & Bot 运行指南

## 概述

Rainstorm 是一个五子棋 (Gomoku) 游戏服务器，支持多人在线对战和 AI 机器人对战。本文档介绍如何运行服务端和 Bot 客户端。

## 系统要求

- Rust 1.70+
- PostgreSQL 14+
- Redis 7.0+
- (可选) GeoIP 数据库用于玩家地区检测

## 项目结构

```
rainstorm/
├── src/                      # 服务端源代码
├── rainstorm-auto-bot/       # AI Bot 客户端
├── rainstorm-ai/             # AI 引擎库
├── deploy/                   # 部署配置
├── config.yaml               # 配置文件
└── Cargo.toml               # 主 Cargo 配置文件
```

---

## 第一部分：运行服务端

### 1.1 环境准备

#### 安装依赖

```bash
# Ubuntu/Debian
sudo apt-get update
sudo apt-get install -y postgresql redis-server libpq-dev pkg-config

# macOS (Homebrew)
brew install postgresql redis
```

#### 初始化数据库

```bash
# 创建数据库
sudo -u postgres psql

CREATE DATABASE gomoku_stats;
CREATE USER gomoku WITH PASSWORD 'your_password';
GRANT ALL PRIVILEGES ON DATABASE gomoku_stats TO gomoku;

# 连接数据库并创建表
\c gomoku_stats
\i deploy/schema.sql
```

#### 创建配置文件

```bash
cp config.example.yaml config.yaml
```

编辑 `config.yaml`:

```yaml
server:
  host: "0.0.0.0"
  port: 8765

database:
  host: "localhost"
  port: 5432
  username: "gomoku"
  password: "your_password"
  database: "gomoku_stats"
  pool_size: 10

redis:
  host: "localhost"
  port: 6379
  password: ""
  db: 0
  pool_size: 10

game:
  disconnect_timeout_seconds: 120
  move_timeout_seconds: 300
  forfeit_elo_penalty_multiplier: 1.5

matchmaking:
  max_wait_seconds: 30
  max_elo_diff: 200
  queue_check_interval_ms: 500
```

### 1.2 运行服务端

#### 开发模式

```bash
# 运行服务端
cargo run

# 或指定配置文件
CONFIG_FILE=config.yaml cargo run
```

#### 生产模式

```bash
# 编译发布版本
cargo build --release

# 运行
./target/release/rainstorm-server
```

#### 使用 systemd 服务

创建 `/etc/systemd/system/rainstorm.service`:

```ini
[Unit]
Description=Rainstorm Gomoku Server
After=network.target postgresql.service redis-server.service

[Service]
Type=simple
User=gomoku
WorkingDirectory=/opt/rainstorm
ExecStart=/opt/rainstorm/target/release/rainstorm-server
Restart=always
RestartSec=5
Environment=RUST_ENV=production

[Install]
WantedBy=multi-user.target
```

```bash
sudo systemctl daemon-reload
sudo systemctl enable rainstorm
sudo systemctl start rainstorm
sudo systemctl status rainstorm
```

### 1.3 服务端配置选项

| 配置项 | 默认值 | 说明 |
|--------|--------|------|
| `server.host` | `0.0.0.0` | 绑定地址 |
| `server.port` | `8765` | WebSocket 端口 |
| `database.*` | - | PostgreSQL 连接配置 |
| `redis.*` | - | Redis 连接配置 |
| `game.disconnect_timeout_seconds` | 120 | 断线超时(秒) |
| `game.move_timeout_seconds` | 300 | 落子超时(秒) |
| `matchmaking.max_wait_seconds` | 30 | 匹配最大等待(秒) |
| `matchmaking.max_elo_diff` | 200 | 最大 ELO 差 |

---

## 第二部分：运行 Bot 客户端

### 2.1 编译 Bot

```bash
cd rainstorm-auto-bot

# 开发模式编译
cargo build

# 发布模式编译
cargo build --release
```

### 2.2 Bot 命令行选项

```bash
# 基本用法
./target/debug/gomoku-bot --server ws://localhost:8765

# 指定颜色和模式
./target/debug/gomoku-bot \
    --server ws://localhost:8765 \
    --color black \
    --variant freestyle

# 快速匹配模式
./target/debug/gomoku-bot \
    --server ws://localhost:8765 \
    --quick-match \
    --variant freestyle

# 加入指定房间
./target/debug/gomoku-bot \
    --server ws://localhost:8765 \
    --room-id ROOM_ID_HERE

# 设置落子超时
./target/debug/gomoku-bot \
    --server ws://localhost:8765 \
    --timeout 5000
```

### 2.3 Bot 参数说明

| 参数 | 短参数 | 默认值 | 说明 |
|------|--------|--------|------|
| `--server` | `-s` | `ws://localhost:8765` | 服务器地址 |
| `--color` | `-c` | `black` | 执黑/白 (`black`/`white`) |
| `--variant` | `-a` | `freestyle` | 规则 (`freestyle`/`renju`) |
| `--timeout` | 无 | `5000` | AI 思考超时(毫秒) |
| `--quick-match` | 无 | `false` | 启用快速匹配 |
| `--room-id` | 无 | - | 加入指定房间 |
| `--verbose` | `-V` | `false` | 详细日志输出 |
| `--board-size` | 无 | `15` | 棋盘大小 |

### 2.4 使用 Rapfi 引擎 (可选)

```bash
# 启用 Rapfi AI 引擎
cargo build --release --features rapfi

# 指定 Rapfi 资源目录
./target/release/gomoku-bot \
    --server ws://localhost:8765 \
    --features rapfi \
    # Rapfi 会自动查找 assets/ 目录下的模型文件
```

---

## 第三部分：快速开始示例

### 场景 1：本地测试

**终端 1 - 启动服务端**
```bash
cd /home/de/works/rainstorm
cargo run
```

**终端 2 - 启动 Bot (执黑)**
```bash
cd /home/de/works/rainstorm/rainstorm-auto-bot
cargo run -- \
    --server ws://localhost:8765 \
    --color black \
    --variant freestyle
```

**终端 3 - 启动另一个 Bot (执白)**
```bash
cd /home/de/works/rainstorm/rainstorm-auto-bot
cargo run -- \
    --server ws://localhost:8765 \
    --color white \
    --variant freestyle
```

### 场景 2：快速匹配对战

```bash
# Bot A
cargo run -- --quick-match --variant freestyle

# Bot B (在同一服务器)
cargo run -- --quick-match --variant freestyle
```

两个 Bot 会自动配对开始游戏。

### 场景 3：人机对战

```bash
# 人类玩家使用客户端连接到 ws://localhost:8765
# Bot 自动匹配或加入房间对战
```

---

## 第四部分：Docker 部署

### 4.1 使用 Docker Compose

创建 `docker-compose.yml`:

```yaml
version: '3.8'

services:
  postgres:
    image: postgres:15
    environment:
      POSTGRES_USER: gomoku
      POSTGRES_PASSWORD: password
      POSTGRES_DB: gomoku_stats
    volumes:
      - postgres_data:/var/lib/postgresql/data
      - ./deploy/schema.sql:/docker-entrypoint-initdb.d/schema.sql
    ports:
      - "5432:5432"

  redis:
    image: redis:7-alpine
    ports:
      - "6379:6379"

  rainstorm:
    build: .
    ports:
      - "8765:8765"
    depends_on:
      - postgres
      - redis
    environment:
      DATABASE_HOST: postgres
      REDIS_HOST: redis
    volumes:
      - ./config.yaml:/app/config.yaml

volumes:
  postgres_data:
```

运行:

```bash
docker-compose up -d
docker-compose logs -f rainstorm
```

### 4.2 手动 Docker 构建

```bash
# 构建镜像
docker build -t rainstorm-server .

# 运行容器
docker run -d \
    --name rainstorm \
    -p 8765:8765 \
    -v $(pwd)/config.yaml:/app/config.yaml \
    rainstorm-server
```

---

## 第五部分：日志与监控

### 5.1 日志级别

```bash
# 详细日志
RUST_LOG=debug cargo run

# 只显示警告
RUST_LOG=warn cargo run

# 生产环境日志
RUST_LOG=info cargo run --release
```

### 5.2 日志文件

默认日志输出到 `/tmp/rainstorm.log`。可在 `config.yaml` 中配置:

```yaml
logging:
  level: "info"
  file: "/var/log/rainstorm/rainstorm.log"
  colors: true
  timestamp_format: "%Y-%m-%d %H:%M:%S"
```

### 5.3 健康检查

服务端提供健康检查端点 (如有配置):

```bash
curl http://localhost:8080/health
# 返回: {"status": "healthy"}
```

---

## 第六部分：故障排查

### 6.1 常见问题

**问题 1：连接数据库失败**
```bash
# 检查 PostgreSQL 服务
sudo systemctl status postgresql

# 检查连接
psql -h localhost -U gomoku -d gomoku_stats
```

**问题 2：Redis 连接被拒绝**
```bash
# 检查 Redis 服务
redis-cli ping
# 应该返回 PONG
```

**问题 3：Bot 连接超时**
```bash
# 确认服务端正在运行
netstat -tlnp | grep 8765

# 检查防火墙
sudo ufw status
```

**问题 4：数据库迁移**
```bash
# 查看当前数据库版本
SELECT * FROM schema_version;

# 运行迁移脚本
psql -U gomoku -d gomoku_stats -f deploy/migrations/*.sql
```

### 6.2 调试模式

```bash
# 启用完整日志
RUST_LOG=trace cargo run

# 使用 gdb 调试
cargo build --debug
gdb ./target/debug/rainstorm-server
```

### 6.3 查看 Bot 日志

```bash
# Bot 默认输出到 stderr
./target/debug/gomoku-bot 2>&1 | tee bot.log

# 使用文件记录
./target/debug/gomoku-bot >> bot.log 2>&1
```

---

## 第七部分：API 参考

### 7.1 WebSocket 消息

**客户端发送消息:**

| 类型 | 字段 | 说明 |
|------|------|------|
| `handshake` | `public_key`, `timestamp` | 认证握手 |
| `create_room` | `variant` | 创建房间 |
| `join_room` | `room_id` | 加入房间 |
| `quick_match` | `variant` | 快速匹配 |
| `move` | `room_id`, `x`, `y` | 落子 |
| `resign` | `room_id` | 认输 |

**服务端响应消息:**

| 类型 | 字段 | 说明 |
|------|------|------|
| `handshake_ok` | `server_public_key`, `your_id`, `your_elo` | 握手成功 |
| `game_state` | `room_id`, `board`, `next_player` | 游戏状态 |
| `game_over` | `winner`, `reason`, `new_elo_*` | 游戏结束 |
| `error` | `code`, `message` | 错误信息 |

### 7.2 REST API (可选)

```
GET  /health              - 健康检查
GET  /stats/:player_id   - 玩家统计
GET  /leaderboard        -排行榜
GET  /game/:game_id      - 游戏详情
```

---

## 第八部分：性能优化

### 8.1 数据库优化

```sql
-- 添加索引
CREATE INDEX idx_games_player ON games(player_black, player_white);
CREATE INDEX idx_games_created ON games(created_at DESC);

-- 分析表
ANALYZE games;
ANALYZE players;
```

### 8.2 Redis 配置优化

```yaml
redis:
  pool_size: 20  # 增加连接池大小
```

### 8.3 系统参数

```bash
# 增加文件描述符限制
sudo ulimit -n 65535

# 优化网络
sudo sysctl -w net.core.somaxconn=65535
```

---

## 联系与支持

- **问题报告**: https://github.com/anomalyco/rainstorm/issues
- **文档**: https://github.com/anomalyco/rainstorm/wiki
- **讨论**: https://github.com/anomalyco/rainstorm/discussions
