#!/usr/bin/env python3
"""
五子棋游戏实时监控
实时显示服务器上的游戏状态
"""

import subprocess
from datetime import datetime


def tail_log(log_file, lines=50):
    """查看日志最后N行"""
    try:
        result = subprocess.run(
            ["tail", "-n", str(lines), log_file], capture_output=True, text=True
        )
        return result.stdout
    except Exception as e:
        return f"Error: {e}"


def parse_game_logs(log_content):
    """解析游戏日志"""
    games = []

    for line in log_content.split("\n"):
        if "game_over" in line or "Game" in line and "ended" in line:
            # 游戏结束
            parts = line.split("Game ")
            if len(parts) > 1:
                game_info = parts[1].split(" ended")[0]
                games.append({"status": "已结束", "info": game_info})
        elif "started quick match" in line or "joined queue" in line:
            # 新游戏开始
            if "started quick match" in line:
                player = line.split("Player ")[1].split(" started")[0]
                games.append({"status": "匹配中", "player": player[:16] + "..."})
        elif "make_move" in line:
            # 落子
            if "WS received" in line:
                continue  # 跳过收到的消息

    return games


def monitor_realtime():
    """实时监控"""
    log_file = "/home/de/works/rainstorm/logs/rainstorm.2026-02-10-02"

    print("=" * 80)
    print("五子棋游戏实时监控")
    print("=" * 80)
    print(f"监控日志: {log_file}")
    print("按 Ctrl+C 退出")
    print("=" * 80)

    import time

    last_lines = ""

    try:
        while True:
            # 获取最后100行日志
            current = tail_log(log_file, 100)

            if current != last_lines:
                print("\n" + "=" * 80)
                print(f"时间: {datetime.now().strftime('%H:%M:%S')}")
                print("=" * 80)

                # 显示最近的落子
                for line in current.split("\n"):
                    if "make_move" in line and "handle_make_move" in line:
                        try:
                            # 提取坐标
                            if "x=" in line and "y=" in line:
                                x = line.split("x=")[1].split(",")[0]
                                y = line.split("y=")[1].split(",")[0]
                                player = line.split("player_id=")[1].split(",")[0]
                                player_short = player[:16] + "..."

                                color = "⚫ 黑" if "1" in player else "⚪ 白"
                                print(f"  {color} 落子: ({x}, {y}) - {player_short}")
                        except:
                            pass

                last_lines = current

            time.sleep(2)

    except KeyboardInterrupt:
        print("\n\n监控已停止")


def show_game_summary():
    """显示游戏总结"""
    log_file = "/home/de/works/rainstorm/logs/rainstorm.2026-02-10-02"

    print("=" * 80)
    print("今日游戏统计")
    print("=" * 80)

    # 获取今天所有日志
    log_content = tail_log(log_file, 10000)

    games_ended = 0
    games_in_progress = 0
    moves_count = 0

    for line in log_content.split("\n"):
        if "game_over" in line or ("Game" in line and "ended" in line):
            games_ended += 1
        elif "make_move" in line:
            moves_count += 1

    print(f"今日游戏结束: {games_ended} 局")
    print(f"总落子数: {moves_count} 次")
    print("=" * 80)


def main():
    import argparse

    parser = argparse.ArgumentParser(description="五子棋游戏监控")
    parser.add_argument("-m", "--monitor", action="store_true", help="实时监控")
    parser.add_argument("-s", "--summary", action="store_true", help="显示统计")
    args = parser.parse_args()

    if args.monitor:
        monitor_realtime()
    elif args.summary:
        show_game_summary()
    else:
        # 默认显示统计
        show_game_summary()
        print("\n使用 -m 参数进行实时监控:")
        print("  python3 monitor_games.py -m")


if __name__ == "__main__":
    main()
