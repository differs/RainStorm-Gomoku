#!/usr/bin/env python3
"""
Gomoku Bot vs Bot 自动化测试脚本

功能:
1. 自动启动服务端
2. 自动启动多个 Bot
3. 观察游戏流程
4. 检测是否有问题（超时、卡住）
5. 自动清理

用法:
    python3 test_game.py                    # 默认测试
    python3 test_game.py --count 4          # 4 个 Bot 同时游戏
    python3 test_game.py --verbose          # 详细输出
    python3 test_game.py --no-cleanup       # 测试后不清理
"""

import asyncio
import json
import subprocess
import sys
import time
import argparse
import os
from pathlib import Path
from datetime import datetime
from typing import Optional, Dict, List
import signal

# ANSI 颜色
GREEN = "\033[92m"
YELLOW = "\033[93m"
RED = "\033[91m"
BLUE = "\033[94m"
RESET = "\033[0m"
BOLD = "\033[1m"


class GameTest:
    def __init__(
        self, bot_count: int = 2, verbose: bool = False, no_cleanup: bool = False
    ):
        self.bot_count = bot_count
        self.verbose = verbose
        self.no_cleanup = no_cleanup
        self.server_proc: Optional[subprocess.Popen] = None
        self.bots: List[subprocess.Popen] = []
        self.log_dir = Path("test_logs")
        self.log_dir.mkdir(exist_ok=True)
        self.timestamp = datetime.now().strftime("%Y%m%d_%H%M%S")
        self.test_passed = False
        self.game_completed = False

    def log(self, msg: str, color: str = RESET):
        """带颜色的日志输出"""
        ts = datetime.now().strftime("%H:%M:%S.%f")[:-3]
        print(f"{color}[{ts}] {msg}{RESET}")
        sys.stdout.flush()

    def log_section(self, title: str):
        """日志分段"""
        print()
        print(f"{BOLD}{'=' * 60}{RESET}")
        print(f"{BOLD}{title:^60}{RESET}")
        print(f"{BOLD}{'=' * 60}{RESET}")

    def check_server_binary(self) -> bool:
        """检查服务器二进制文件是否存在"""
        server_path = Path("target/release/rainstorm-server")
        bot_path = Path("rainstorm-auto-bot/target/release/gomoku-bot")

        if not server_path.exists():
            self.log(f"服务器二进制文件不存在: {server_path}", RED)
            return False
        if not bot_path.exists():
            self.log(f"Bot 二进制文件不存在: {bot_path}", RED)
            return False

        self.log(f"服务器: {server_path}", GREEN)
        self.log(f"Bot: {bot_path}", GREEN)
        return True

    def start_server(self) -> bool:
        """启动服务器"""
        self.log_section("启动服务端")

        env = os.environ.copy()
        env["RUST_LOG"] = "info"

        log_file = self.log_dir / f"server_{self.timestamp}.log"
        self.log(f"服务端日志: {log_file}")

        try:
            # 先检查端口是否被占用
            import socket

            sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
            try:
                sock.connect(("localhost", 8765))
                sock.close()
                self.log("端口 8765 已被占用，尝试停止现有进程...", YELLOW)
                os.system("pkill -f rainstorm-server 2>/dev/null")
                time.sleep(2)
            except:
                sock.close()

            self.server_proc = subprocess.Popen(
                ["./target/release/rainstorm-server"],
                stdout=subprocess.PIPE,
                stderr=subprocess.STDOUT,
                text=True,
                env=env,
                bufsize=1,
            )

            # 等待服务器启动
            time.sleep(2)

            if self.server_proc.poll() is not None:
                # 读取错误信息
                output = self.server_proc.stdout.read()
                self.log(f"服务器启动失败! 输出: {output[:500]}", RED)
                return False

            self.log("服务器启动成功", GREEN)
            return True

        except Exception as e:
            self.log(f"启动服务器失败: {e}", RED)
            return False

            self.log("服务器启动成功", GREEN)
            return True

        except Exception as e:
            self.log(f"启动服务器失败: {e}", RED)
            return False

    def start_bot(self, index: int) -> subprocess.Popen:
        """启动一个 Bot"""
        env = os.environ.copy()
        env["RUST_LOG"] = "info"

        log_file = self.log_dir / f"bot_{index}_{self.timestamp}.log"

        proc = subprocess.Popen(
            [
                "./rainstorm-auto-bot/target/release/gomoku-bot",
                "--server",
                "ws://localhost:8765",
            ],
            stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT,
            text=True,
            env=env,
            bufsize=1,
        )

        self.log(f"Bot {index} 启动，日志: {log_file}")
        return proc

    def parse_bot_log(self, line: str) -> Optional[Dict]:
        """解析 Bot 日志行"""
        try:
            # 提取时间戳和消息
            if "INFO gomoku_bot:" not in line:
                return None

            parts = line.split("INFO gomoku_bot:")
            if len(parts) < 2:
                return None

            msg = parts[1].strip()

            # 游戏开始
            if "Game started!" in msg:
                return {"type": "game_start", "raw": msg}

            # 轮到回合
            if "It's our turn!" in msg:
                return {"type": "our_turn", "raw": msg}

            # 等待对手
            if "Waiting for opponent" in msg:
                return {"type": "waiting", "raw": msg}

            # 落子
            if "Move sent successfully" in msg:
                return {"type": "move_sent", "raw": msg}

            # 游戏结束
            if "Game over" in msg or "Winner" in msg:
                return {"type": "game_over", "raw": msg}

            # 错误
            if "403" in msg or "error" in msg.lower():
                return {"type": "error", "raw": msg}

            return None

        except Exception as e:
            if self.verbose:
                self.log(f"解析错误: {e}")
            return None

    def run_test(self):
        """运行测试"""
        self.log_section("Gomoku Bot vs Bot 自动化测试")
        self.log(f"Bot 数量: {self.bot_count}")
        self.log(f"时间戳: {self.timestamp}")

        # 检查二进制文件
        if not self.check_server_binary():
            self.test_passed = False
            return

        # 启动服务器
        if not self.start_server():
            self.test_passed = False
            return

        # 启动 Bots
        self.log_section(f"启动 {self.bot_count} 个 Bot")
        bots_data = []
        for i in range(self.bot_count):
            try:
                proc = self.start_bot(i)
                self.bots.append(proc)
                bots_data.append(
                    {"index": i, "pid": proc.pid, "color": None, "state": "connecting"}
                )
                time.sleep(0.5)  # 避免同时连接
            except Exception as e:
                self.log(f"启动 Bot {i} 失败: {e}", RED)

        # 等待并监控游戏
        self.log_section("监控游戏流程")

        start_time = time.time()
        last_activity = time.time()
        timeout_seconds = 30
        check_interval = 0.5

        move_count = 0
        game_started = False
        game_over = False

        self.log(f"开始监控... 超时: {timeout_seconds} 秒")

        while time.time() - start_time < timeout_seconds:
            all_dead = True

            for i, proc in enumerate(self.bots):
                if proc.poll() is None:
                    all_dead = False

                    # 读取输出
                    line = proc.stdout.readline()
                    if not line:
                        break

                        # 解析日志
                        parsed = self.parse_bot_log(line)
                        if parsed:
                            msg_type = parsed["type"]

                            # 更新最后活动时间
                            last_activity = time.time()

                            if msg_type == "game_start":
                                if not game_started:
                                    game_started = True
                                    self.log(f"Bot {i}: 🎮 游戏开始!", GREEN)

                            elif msg_type == "our_turn":
                                self.log(f"Bot {i}: ⚫ 轮到回合 #{move_count}", BLUE)
                                move_count += 1

                            elif msg_type == "waiting":
                                if self.verbose:
                                    self.log(f"Bot {i}: ⏳ 等待对手", YELLOW)

                            elif msg_type == "move_sent":
                                self.log(f"Bot {i}: ✅ 落子 #{move_count}", GREEN)

                            elif msg_type == "game_over":
                                if not game_over:
                                    game_over = True
                                    self.log(f"Bot {i}: 🏆 游戏结束!", GREEN)

                            elif msg_type == "error":
                                self.log(f"Bot {i}: ❌ 错误: {parsed['raw']}", RED)

            # 检查游戏是否结束
            if game_over:
                self.test_passed = True
                self.log_section("✅ 测试通过 - 游戏正常结束")
                break

            # 检查是否有进展
            if move_count > 0:
                elapsed = time.time() - start_time
                rate = move_count / elapsed if elapsed > 0 else 0
                self.log(f"进度: {move_count} 步, 速率: {rate:.1f}/秒", YELLOW)

            # 检查是否卡住
            if time.time() - last_activity > 5:
                if move_count > 0:
                    self.log(f"⚠️  可能有 race condition! 5秒无进展", RED)
                else:
                    self.log("⚠️  游戏未开始或卡住", YELLOW)

            time.sleep(check_interval)

        else:
            # 超时
            elapsed = time.time() - start_time
            if game_over:
                self.test_passed = True
                self.log_section(f"✅ 测试通过 - 游戏在 {elapsed:.1f} 秒内结束")
            elif game_started and move_count > 0:
                self.log_section(f"❌ 测试失败 - 超时 (游戏开始但卡住)")
                self.log(f"游戏已开始，进行了 {move_count} 步", RED)
                self.test_passed = False
            else:
                self.log_section(f"❌ 测试失败 - 超时 (游戏未开始)")
                self.test_passed = False

        # 统计
        self.log_section("测试统计")
        self.log(f"Bot 数量: {self.bot_count}")
        self.log(f"落子数: {move_count}")
        self.log(f"游戏开始: {game_started}")
        self.log(f"游戏结束: {game_over}")
        self.log(f"测试结果: {'✅ 通过' if self.test_passed else '❌ 失败'}")

        # 清理
        self.cleanup()

    def cleanup(self):
        """清理进程"""
        if self.no_cleanup:
            self.log("跳过清理 (--no-cleanup)", YELLOW)
            return

        self.log_section("清理")

        # 停止 Bots
        for i, proc in enumerate(self.bots):
            if proc.poll() is None:
                self.log(f"停止 Bot {i} (PID: {proc.pid})")
                try:
                    proc.terminate()
                    proc.wait(timeout=5)
                except Exception as e:
                    self.log(f"强制终止 Bot {i}: {e}", YELLOW)
                    proc.kill()

        # 停止服务器
        if self.server_proc and self.server_proc.poll() is None:
            self.log("停止服务器")
            try:
                self.server_proc.terminate()
                self.server_proc.wait(timeout=5)
            except Exception as e:
                self.log(f"强制终止服务器: {e}", YELLOW)
                self.server_proc.kill()

        self.log("清理完成", GREEN)


def main():
    parser = argparse.ArgumentParser(description="Gomoku Bot vs Bot 自动化测试")
    parser.add_argument("--count", type=int, default=2, help="Bot 数量 (默认: 2)")
    parser.add_argument("--verbose", "-v", action="store_true", help="详细输出")
    parser.add_argument("--no-cleanup", action="store_true", help="测试后不清理进程")

    args = parser.parse_args()

    test = GameTest(
        bot_count=args.count, verbose=args.verbose, no_cleanup=args.no_cleanup
    )

    try:
        test.run_test()
    except KeyboardInterrupt:
        print("\n测试被中断")
        test.cleanup()
    except Exception as e:
        print(f"测试错误: {e}")
        test.cleanup()
        sys.exit(1)

    sys.exit(0 if test.test_passed else 1)


if __name__ == "__main__":
    main()
