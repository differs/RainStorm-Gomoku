# Gomoku AI 引擎

高性能五子棋人工智能引擎，支持 20 个难度等级，从入门到职业水平。

## 功能特性

### 核心算法
- **位棋盘 (Bitboard)**：使用 128 位无符号整数高效表示 15×15 棋盘
- **Alpha-Beta 剪枝**：优化的极大极小搜索算法
- **MTD-f 搜索**：基于记忆的试探驱动极小化搜索
- **VCF 算杀**：垂直连冲 (Victory of Continuous Four) 战术搜索
- **Zobrist 哈希**：快速局面重复检测和转置表索引

### 评估系统
- **形状识别**：活四、冲四、活三、眠三、活二等棋型检测
- **非线性评分**：双三、双四、四三等组合杀价值评估
- **动态局面分析**：基于位置和方向的特征统计

### 难度设计
| 等级 | ELO 评分 | 标题 | 搜索深度 | 特点 |
|------|----------|------|----------|------|
| 1-3 | 1000-1300 | 入门棋手 | 1 | 随机下法，规则简单 |
| 4-6 | 1300-1600 | 初级棋手 | 2 | 基础进攻和防守 |
| 7-10 | 1600-1900 | 中级棋手 | 3 | 攻守均衡 |
| 11-14 | 1900-2200 | 高级棋手 | 4 | 复杂计算 |
| 15-17 | 2200-2500 | 专家棋手 | 5 | 深度计算 |
| 18-20 | 2500+ | 大师棋手 | 6+ | 职业水平 |

### FFI 接口
- **C 兼容接口**：支持 Android/dart:ffi 集成
- **Panic 防护**：所有 FFI 函数带有 `catch_unwind` 保护
- **内存安全**：自动内存管理，防止泄漏

## 构建方法

```bash
# Debug 构建
cargo build

# Release 构建 (推荐用于生产环境)
cargo build --release

# 运行测试
cargo test --lib
```

## 性能基准

| 操作 | 时间复杂度 | 说明 |
|------|------------|------|
| 落子 | O(1) | 位操作，无循环 |
| 水平位移 | O(1) | 8 次移位+或运算 |
| 垂直位移 | O(1) | 单次移位 |
| 斜向位移 | O(1) | 单次移位+掩码 |
| 连五检测 | O(1) | 位棋盘与运算 |
| 形状评估 | O(1) | 固定方向循环 |

## 项目结构

```
gomoku-ai/
├── src/
│   ├── board.rs       # 位棋盘实现
│   ├── evaluate.rs    # 局面评估系统
│   ├── ffi.rs         # C 兼容接口
│   ├── mvgen.cpp      # 走法生成
│   ├── search.rs      # 搜索算法
│   ├── sequence.rs    # 序列和开局库
│   ├── vcf.rs         # VCF 算杀
│   └── zobrist.rs     # Zobrist 哈希
├── Cargo.toml
└── README.md
```

## 集成到 Android/Flutter

```c
// 初始化 AI
AIContainer* ai = gomoku_ai_new(level);

// 获取最佳走法
MoveResult move = gomoku_aiThink(ai, board, time_limit_ms);

// 释放资源
gomoku_ai_free(ai);
```

## 棋力特点

### 优势
- **快速开局**：基于 1000+ 常见开局库
- **攻杀凌厉**：VCF 算杀深度可达 6 步
- **防守稳健**：双三、双四威胁识别
- **时间控制**：固定时间预算，毫秒级响应

### 局限性
- 不支持禁手规则 (Renju)
- 不含神经网络评估
- 开局库覆盖有限

## 技术亮点

### 位棋盘优化
```rust
// 低 128 位存储棋盘 0-127 位置
// 高 128 位存储棋盘 128-224 位置
pub struct Bitboard {
    low: u128,
    high: u128,
}

// O(1) 水平位移 (带边界掩码)
pub fn shift_horizontal(&self, dc: i8) -> Bitboard {
    let row_pattern: u128 = if dc > 0 {
        (0x7FFF_u128 << dc_abs) & 0x7FFF
    } else {
        0x7FFF_u128 >> dc_abs
    };
    // ... 8 次移位+或运算广播到全盘
}
```

### 组合杀识别
```rust
// 非线性评分：双三、双四、四三价值极高
if eval.open_four >= 2 {
    eval.score += self.config.double_four;  // 双四：+10000分
}
if eval.open_four >= 1 && eval.open_three >= 1 {
    eval.score += self.config.double_four;  // 四三：+10000分
}
if eval.open_three >= 2 {
    eval.score += self.config.double_three; // 双三：+5000分
}
```

## 许可证

MIT License

## 贡献者

Gomoku Classic Team
