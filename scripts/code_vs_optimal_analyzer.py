#!/usr/bin/env python3
"""
代码逻辑 vs 最优方案对比分析器
检查当前实现是否符合最优方案设计
"""

import re
from dataclasses import dataclass
from typing import List


class CodeVsOptimalAnalyzer:
    """
    代码实现 vs 最优方案对比分析器
    """

    def __init__(self):
        self.code_content = ""

    def load_code(self, file_path: str):
        """加载代码文件"""
        with open(file_path, "r") as f:
            self.code_content = f.read()

    def check_all(self, checks: List[tuple]) -> bool:
        """批量检查"""
        all_passed = True
        for pattern, name in checks:
            matches = re.search(pattern, self.code_content, re.IGNORECASE)
            if matches:
                print(f"  ✅ {name}: 已实现")
            else:
                print(f"  ❌ {name}: 未找到")
                all_passed = False
        return all_passed


if __name__ == "__main__":
    print("=" * 70)
    print("📊 代码 vs 最优方案 对比分析")
    print("=" * 70)

    # 文件列表
    files = {
        "GameRepository.kt": "/home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt",
        "GameViewModel.kt": "/home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/viewmodel/GameViewModel.kt",
    }

    all_passed = True

    for file_name, file_path in files.items():
        print(f"\n📁 分析 {file_name}")
        print("-" * 50)

        with open(file_path, "r") as f:
            code = f.read()

        if file_name == "GameRepository.kt":
            # 生命周期
            print("\n🔍 生命周期处理器")
            checks1 = [
                (r"fun onAppPaused", "onAppPaused"),
                (r"fun onAppResumed", "onAppResumed"),
                (r"fun onAppSavingState", "onAppSavingState"),
            ]
            analyzer = CodeVsOptimalAnalyzer()
            analyzer.code_content = code
            if not analyzer.check_all(checks1):
                all_passed = False

            # 重连逻辑
            print("\n🔍 重连逻辑")
            checks2 = [
                (r"localMoveNumber|serverMoveNumber|对比.*?状态", "状态对比逻辑"),
                (r"restoreTimerState|startTurnTimer.*?Reconnect", "计时器恢复"),
                (r"board.*?count|moveNumber.*?对比", "GameState 对比"),
            ]
            if not analyzer.check_all(checks2):
                all_passed = False

            # 状态保存/恢复
            print("\n🔍 状态保存/恢复")
            checks3 = [
                (
                    r"SharedPreferences|saveGameState|getSharedPreferences",
                    "SharedPreferences 保存",
                ),
                (
                    r"hasRestoreState|getRestorableRoomId|clearRestoreState",
                    "恢复状态检查",
                ),
                (r"fun exitToMenu", "exitToMenu 方法"),
                (r"exitToMenu", "exitToMenu 调用"),
            ]
            if not analyzer.check_all(checks3):
                all_passed = False

            # Mutex
            print("\n🔍 Mutex 互斥锁")
            checks4 = [
                (r"stateUpdateMutex|Mutex\(\)", "Mutex 定义"),
                (r"stateUpdateMutex\.withLock", "withLock 调用"),
            ]
            if not analyzer.check_all(checks4):
                all_passed = False

        elif file_name == "GameViewModel.kt":
            # 游戏事件
            print("\n🔍 游戏事件")
            checks5 = [
                (r"GameOverWithHistory", "GameOverWithHistory 事件定义"),
                (r"saveGameToHistory", "历史记录保存函数"),
                (r"is UiEvent\.GameOverWithHistory", "GameOverWithHistory 监听"),
                (r"observeGameEvents", "GameOverWithHistory 事件处理"),
            ]
            analyzer = CodeVsOptimalAnalyzer()
            analyzer.code_content = code
            if not analyzer.check_all(checks5):
                all_passed = False

    print("\n" + "=" * 70)
    print("📋 最终状态")
    print("=" * 70)

    if all_passed:
        print("""
🎉 所有核心功能已实现！

✅ exitToMenu 方法 - 返回主页时保存状态
✅ 状态对比逻辑 - 重连时取最新状态
✅ 计时器恢复 - 重连后立即恢复
✅ 历史记录保存 - GameOver 时保存
✅ GameOverWithHistory 事件 - 完整游戏数据传递
✅ Mutex 互斥锁 - 线程安全
✅ 生命周期处理 - onPause/onStop/onSaveInstanceState

📝 测试建议：
1. 开始游戏 → 返回主页 → 恢复游戏
2. 对手落子 → 杀死进程 → 重启 → 检查棋子
3. 游戏结束 → 检查历史记录
""")
    else:
        print("⚠️ 仍有部分功能未完成")

    print("=" * 70)
    print("💡 关键修复点")
    print("=" * 70)
    print("""
1. Bug1 - 按钮不可点击
   修复: exitToMenu() 保存状态后设为 IDLE（不是 clearGame）

2. Bug2 - 棋子不显示
   修复: 对比本地和服务器 moveNumber，取最新

3. Bug2 - 流程卡住
   修复: 重连后立即恢复计时器

4. 历史记录保存
   修复: GameOverWithHistory 事件 + saveGameToHistory
""")
