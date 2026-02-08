# 五子棋：暴风雨 v1.1.1 发布说明

## 📅 发布日期
2026-02-09

## 🎯 版本亮点

### 主题系统重构
- **全新经典主题**：纯白玻璃风格，简洁优雅
- **统一颜色管理**：所有 UI 组件使用 MaterialTheme 颜色系统
- **10 套主题**：经典、霓虹、热带、星空、糖果、森林、落日、海洋、樱花、黑白
- **渐变背景支持**：海洋和落日主题支持渐变棋盘背景

### UI/UX 改进
- **统计数字颜色**：修复对比度问题，使用黑色提升可读性
- **规则选择器**：支持中英文本地化显示
- **弹窗样式统一**：所有对话框使用主题背景色
- **棋子选择弹窗**：新增直观的黑白棋子可视化展示
- **修复颜色不一致**：全面检查并修复所有页面颜色问题

### 代码质量
- **颜色规范文档**：`COLOR_STANDARD.md` 详细说明颜色使用规范
- **移除硬编码颜色**：全面使用主题感知颜色函数
- **主题辅助函数**：`getStoneColors()`, `getBoardLineColor()`, `getStarPointColor()`

---

## 🐛 问题修复

### 颜色相关
- ✅ 修复主页面背景强制白色问题
- ✅ 修复统计数字浅色导致可读性差的问题
- ✅ 修复弹窗背景与页面背景融合问题
- ✅ 移除所有硬编码颜色值
- ✅ 修复计时器硬编码颜色（使用 Success/Warning/Error）
- ✅ 修复棋子边框金色硬编码

### 国际化
- ✅ 规则选择器显示本地化文本
- ✅ 添加中英文规则描述
- ✅ 修复 "FREESTYLE" / "RENJU" 硬编码问题

---

## ✨ 新增功能

### 主题系统

| 主题 | 描述 | 背景颜色 |
|------|------|----------|
| CLASSIC | 纯白玻璃风 | #FFFFFF 纯白 |
| NEON | 霓虹暗黑风 | #0A0A1A 深蓝黑 |
| TROPICAL | 热带明亮风 | #FFF8E1 暖米色 |
| SPACE | 星空暗黑风 | #121212 浅黑 |
| CANDY | 糖果甜美风 | #FFF0F5 浅粉 |
| FOREST | 森林清新风 | #E8F5E9 浅绿 |
| SUNSET | 落日渐变风 | 渐变橙 |
| OCEAN | 海洋渐变风 | 渐变蓝 |
| SAKURA | 樱花浪漫风 | #FFF0F5 浅粉白 |
| MONOCHROME | 黑白简约风 | #2D2D2D 深灰 |

### 棋子颜色系统
每套主题配有专属棋子配色：
- **黑白棋子**：纯黑/纯白，确保棋盘对比度
- **棋子边框**：根据主题适配的深灰色
- **星位点**：主题主色调
- **最后落子标记**：绿色高亮
- **获胜连线**：金色

---

## 🔧 技术改进

### 文件结构
```
app/src/main/java/com/gomoku/client/presentation/ui/
├── theme/
│   ├── Color.kt          - 所有颜色常量定义
│   ├── Theme.kt          - 主题方案和辅助函数
│   ├── Typography.kt     - 字体规范
│   └── DesignTokens.kt   - 设计令牌
├── components/
│   ├── GameBoard.kt      - 棋盘组件
│   ├── StoneMarker.kt    - 棋子标记
│   └── TurnIndicator.kt  - 回合指示器
└── screens/              - 各功能页面
```

### 新增辅助函数
```kotlin
// 获取棋子颜色（黑子, 白子）
fun getStoneColors(theme: AppTheme): Pair<Color, Color>

// 获取棋子边框颜色
fun getStoneBorderColor(theme: AppTheme): Color

// 获取星位点颜色
fun getStarPointColor(theme: AppTheme): Color

// 获取棋盘线条颜色
fun getBoardLineColor(theme: AppTheme): Color

// 获取棋盘背景
fun getBoardBackground(theme: AppTheme): Color

// 获取棋盘渐变背景（支持渐变的主题）
fun getBoardBackgroundBrush(theme: AppTheme): Brush?
```

### 颜色使用规范

#### ✅ 正确用法
```kotlin
// 文字颜色使用 onSurface
Text(
    text = "标题",
    color = MaterialTheme.colorScheme.onSurface
)

// 按钮颜色
Button(
    colors = ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.primary
    )
)

// 弹窗背景
AlertDialog(
    containerColor = MaterialTheme.colorScheme.surface,
    // ...
)

// 卡片颜色
Card(
    colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant
    )
)
```

#### ❌ 错误用法
```kotlin
// 严禁硬编码颜色
Text(text = "标题", color = Color.Black)
Box(modifier = Modifier.background(Color(0xFFFFFFFF)))
```

---

## 📱 屏幕截图

### 经典主题 - 寻找对局
```
┌─────────────────────────────────┐
│        寻找对局        [✕]     │
├─────────────────────────────────┤
│  ☁ 已连接到服务器                  │
├─────────────────────────────────┤
│  👤 你的资料              [Beginner]│
│  ─────────────────────────────── │
│    1800    13     30     0       │
│    ELO     胜     负     平      │
│                                 │
│    +24      最高连胜: 4          │
│    连胜                最高     │
├─────────────────────────────────┤
│  选择规则                      │
│  ┌─────────┐  ┌─────────┐     │
│  │ 自由棋  │  │ 有禁手  │     │
│  └─────────┘  └─────────┘     │
│  黑白双方均可随意落子...          │
├─────────────────────────────────┤
│     [📺 未完成的游戏]           │
├─────────────────────────────────┤
│      [🔍 寻找对手]              │
├─────────────────────────────────┤
│     广告 banner                   │
└─────────────────────────────────┘
```

### 海洋主题 - 渐变棋盘
```
┌─────────────────────────────────┐
│  🌊  五子棋：暴风雨    [⚙️]    │
├─────────────────────────────────┤
│     渐变蓝色棋盘背景              │
│    ┌─────────────────────┐     │
│    │ ○ ● ○ ● ○ ● ○     │     │
│    │ ● ○ ● ○ ● ○ ●     │     │
│    │ ○ ● ○ ● ○ ● ○     │     │
│    └─────────────────────┘     │
│                                 │
│    你执白          对方执黑       │
│    ⏱️ 剩余 45秒    ⏱️ 剩余 43秒  │
├─────────────────────────────────┤
│     广告 banner                   │
└─────────────────────────────────┘
```

---

## 🔄 更新日志

### v1.1.1 (1011) - 2026-02-09
- ✅ 主题系统重构完成
- ✅ 统一所有页面颜色管理
- ✅ 修复统计数字可读性问题
- ✅ 修复语言混用问题
- ✅ 添加颜色规范文档
- ✅ 新增 5 个主题辅助函数

### v1.1.0 (1010) - 2026-02-09
- 初始主题重构版本

### v1.0.1 (1005)
- 初始稳定版本

---

## 📦 下载信息

| 项目 | 值 |
|------|-----|
| APK | `app/build/outputs/apk/debug/app-debug.apk` |
| 包名 | `org.wedevs.gomokurainstorm` |
| 版本号 | 1.1.1 (1011) |
| 最低 SDK | 26 (Android 8.0) |
| 目标 SDK | 36 |

---

## 💾 系统要求

- **最低版本**: Android 8.0 (API 26)
- **支持架构**: ARMv8, ARMv7, x86, x64
- **屏幕**: 支持各种尺寸（手机/平板）

---

## 📄 许可证

MIT License

---

## 👨‍💻 开发信息

- **主开发**: Rainstorm Team
- **源码**: https://github.com/theteam-do/RainStorm-Gomoku
- **问题反馈**: 通过应用内反馈渠道

---

## 🙏 感谢

感谢所有测试用户和反馈问题的小伙伴！
