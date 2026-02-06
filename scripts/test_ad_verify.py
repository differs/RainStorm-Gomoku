#!/usr/bin/env python3
"""Simple ad bonus ELO verification"""

import asyncio
import json
import time
import hashlib
import websockets


async def main():
    print("\n=== Ad Bonus ELO Test ===\n")

    ws = await asyncio.wait_for(
        websockets.connect("ws://localhost:8765/ws"), timeout=5.0
    )
    print("[1] 连接成功!")

    seed = f"test_{int(time.time())}".encode()
    public_key = hashlib.sha256(seed).hexdigest()

    await ws.send(
        json.dumps(
            {
                "type": "handshake",
                "public_key": public_key + "00" * 32,
                "timestamp": int(time.time()),
            }
        )
    )

    response = await asyncio.wait_for(ws.recv(), timeout=10.0)
    msg = json.loads(response)

    if msg.get("type") == "handshake_ok":
        print(f"[2] 握手成功! Elo: {msg.get('your_elo', 1000)}")
    else:
        print("[2] 握手失败")
        return

    print("[3] 加入快速匹配...")
    await ws.send(json.dumps({"type": "quick_match", "variant": "freestyle"}))

    while True:
        try:
            response = await asyncio.wait_for(ws.recv(), timeout=30.0)
            msg = json.loads(response)
            msg_type = msg.get("type")

            if msg_type == "matchmaking_update":
                print(f"  匹配中... queue={msg.get('queue_size', 0)}")

            elif msg_type == "game_start":
                print(f"[4] 游戏开始! 颜色: {msg.get('your_color')}")

            elif msg_type == "your_turn":
                print("  轮到我了")

            elif msg_type == "opponent_moved":
                x, y = msg.get("x", 0), msg.get("y", 0)
                print(f"  对手落在 ({x}, {y})")

            elif msg_type == "game_over":
                winner = msg.get("winner", "unknown")
                reason = msg.get("reason", "unknown")
                ad_bonus = msg.get("ad_bonus_available", False)
                new_elo_black = msg.get("new_elo_black", 0)
                new_elo_white = msg.get("new_elo_white", 0)

                print(f"\n=== 游戏结束! ===")
                print(f"胜者: {winner}")
                print(f"原因: {reason}")
                print(f"广告奖励可用: {ad_bonus}")
                print(f"Black 新ELO: {new_elo_black}")
                print(f"White 新ELO: {new_elo_white}")

                if winner == "black":
                    print(f"\n胜者(黑)变化: +{new_elo_black - 1000}")
                    print(f"输者(白)变化: {new_elo_white - 1000}")
                else:
                    print(f"\n胜者(白)变化: +{new_elo_white - 1000}")
                    print(f"输者(黑)变化: {new_elo_black - 1000}")

                if ad_bonus:
                    print("\n[5] 请求广告奖励...")
                    await ws.send(json.dumps({"type": "request_ad_bonus"}))

                    try:
                        response = await asyncio.wait_for(ws.recv(), timeout=10.0)
                        msg = json.loads(response)
                        if msg.get("type") == "ad_bonus_applied":
                            print(f"广告奖励成功! 新ELO: {msg.get('new_elo')}")
                        else:
                            print(f"广告奖励失败: {msg}")
                    except:
                        print("广告奖励超时")

                print("\n=== 测试完成 ===")
                break

        except asyncio.TimeoutError:
            print("超时")
            break

    await ws.close()


asyncio.run(main())
