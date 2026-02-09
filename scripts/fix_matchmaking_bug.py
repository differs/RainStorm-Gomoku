#!/usr/bin/env python3
"""
修复匹配逻辑 Bug
问题: elo_diff < best_elo_diff 应该改为 elo_diff <= best_elo_diff
"""

import re

# 原始 Rust 代码
original_code = (
    """                    if elo_diff <= elo_threshold && elo_diff < best_elo_diff {"""
)

# 修复后的代码
fixed_code = """                    if elo_diff <= elo_threshold && elo_diff <= best_elo_diff {"""

print("=" * 70)
print("🔧 匹配逻辑 Bug 修复")
print("=" * 70)

print("\n📋 问题分析:")
print("""
在 src/matchmaking/service.rs 第 230 行:

原始代码:
    if elo_diff <= elo_threshold && elo_diff < best_elo_diff {

问题:
    - best_elo_diff 初始化为 elo_threshold
    - 当 elo_diff == elo_threshold 时
    - 条件 elo_diff < best_elo_diff 为 FALSE
    - 导致恰好等于阈值的玩家无法匹配!

修复:
    if elo_diff <= elo_threshold && elo_diff <= best_elo_diff {
""")

# 读取文件并修复
file_path = "/home/de/works/rainstorm/src/matchmaking/service.rs"

with open(file_path, "r") as f:
    content = f.read()

if original_code in content:
    print("\n✅ 找到需要修复的代码")

    # 备份
    backup_path = file_path.replace(".rs", "_backup.rs")
    with open(backup_path, "w") as f:
        f.write(content)
    print(f"   已备份到: {backup_path}")

    # 修复
    new_content = content.replace(original_code, fixed_code)

    with open(file_path, "w") as f:
        f.write(new_content)

    print("   ✅ 修复完成!")
else:
    print("\n⚠️ 代码已经修复或格式不同")

print("\n" + "=" * 70)
print("📝 需要重启服务端才能生效")
print("=" * 70)

# 验证修复
print("\n验证修复后的逻辑:")
print("""
场景: 两个玩家 ELO 1000 和 1100，差距100

修复前:
    - elo_threshold = 100
    - best_elo_diff = 100
    - elo_diff = 100
    - 条件: 100 <= 100 && 100 < 100
    - 结果: FALSE ❌ 无法匹配

修复后:
    - elo_threshold = 100
    - best_elo_diff = 100
    - elo_diff = 100
    - 条件: 100 <= 100 && 100 <= 100
    - 结果: TRUE ✅ 可以匹配
""")
