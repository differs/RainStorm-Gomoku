# 颜色使用规范

## 概述

本项目采用 Material Design 3 主题系统，所有 UI 组件的颜色必须通过 `MaterialTheme.colorScheme` 获取，严禁在代码中硬编码颜色值。

## 主题架构

### 支持的主题
- **CLASSIC** - 纯白玻璃风（默认）
- **NEON** - 霓虹暗黑风
- **TROPICAL** - 热带明亮风
- **SPACE** - 星空暗黑风
- **CANDY** - 糖果甜美风
- **FOREST** - 森林清新风
- **SUNSET** - 落日渐变风
- **OCEAN** - 海洋渐变风
- **SAKURA** - 樱花浪漫风
- **MONOCHROME** - 黑白简约风

## 颜色角色定义

### 核心颜色角色

| 角色 | 说明 | 使用场景 |
|------|------|----------|
| `primary` | 主色调 | 主要按钮、图标背景、选中状态 |
| `onPrimary` | 主色文字 | primary 背景上的文字 |
| `primaryContainer` | 主色容器 | 选中卡片、强调元素 |
| `onPrimaryContainer` | 主色容器文字 | primaryContainer 上的文字 |
| `secondary` | 次要色 | 次要按钮、次要图标 |
| `onSecondary` | 次要色文字 | secondary 背景上的文字 |
| `background` | 背景色 | 页面整体背景 |
| `onBackground` | 背景文字 | 页面主体文字 |
| `surface` | 表面色 | 卡片、对话框、导航栏 |
| `onSurface` | 表面文字 | 表面上的主要文字 |
| `surfaceVariant` | 表面变体 | 次级卡片、与 surface 区分 |
| `onSurfaceVariant` | 表面变体文字 | 次级文字、描述文字 |
| `error` | 错误色 | 错误提示、删除按钮 |
| `onError` | 错误色文字 | error 背景上的文字 |

## 经典主题颜色值

```kotlin
// ClassicColorScheme (lightColorScheme)
primary = Color(0xFFFFF8E1)           // 乳白色 - 图标背景
onPrimary = Color.Black                // 黑色文字
primaryContainer = Color(0xFFE8E0D0)   // 稍深乳白 - 选中状态
background = Color(0xFFFFFFFF)         // 纯白背景
surface = Color(0xFFFFFFFF)           // 纯白表面
surfaceVariant = Color(0xFFFAFAFA)     // 极浅灰 - 卡片/弹窗
onBackground = Color.Black             // 黑色文字
onSurface = Color.Black               // 黑色文字
onSurfaceVariant = Black.copy(0.7f)   // 70%黑色 - 次要文字
error = Color(0xFFE53E3E)             // 红色错误
```

## 棋盘专用颜色函数

棋盘组件使用独立的主题颜色函数，定义在 `Theme.kt`：

```kotlin
// 获取棋盘线条颜色
fun getBoardLineColor(theme: AppTheme): Color

// 获取棋子颜色（黑子, 白子）
fun getStoneColors(theme: AppTheme): Pair<Color, Color>

// 获取棋子边框颜色
fun getStoneBorderColor(theme: AppTheme): Color

// 获取星位点颜色
fun getStarPointColor(theme: AppTheme): Color

// 获取棋盘背景
fun getBoardBackground(theme: AppTheme): Color

// 获取棋盘渐变背景（支持渐变的主题）
fun getBoardBackgroundBrush(theme: AppTheme): Brush?
```

## 正确用法

### ✅ 正确的做法

```kotlin
// 1. 文字颜色使用 onSurface 或 onBackground
Text(
    text = "标题",
    color = MaterialTheme.colorScheme.onSurface
)

// 2. 按钮颜色使用 contentColor
TextButton(
    onClick = { /* ... */ },
    colors = ButtonDefaults.textButtonColors(
        contentColor = MaterialTheme.colorScheme.primary
    )
) {
    Text("按钮")
}

// 3. 卡片颜色使用 surface 或 surfaceVariant
Card(
    colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant
    )
)

// 4. 弹窗使用 containerColor
AlertDialog(
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text("标题") },
    text = { Text("内容") },
    confirmButton = { /* ... */ },
    dismissButton = { /* ... */ }
)

// 5. 棋盘元素使用专用函数
val (blackStone, whiteStone) = getStoneColors(theme)
val lineColor = getBoardLineColor(theme)
```

### ❌ 错误的做法

```kotlin
// 1. 严禁硬编码颜色
Text(text = "标题", color = Color.Black)  // 错误
Text(text = "标题", color = Color(0xFF000000))  // 错误

// 2. 避免硬编码十六进制
Box(modifier = Modifier.background(Color(0xFFFFFFFF)))  // 错误

// 3. 不要使用 Color.Red 等命名颜色
Button(onClick = { }) {
    Text("按钮", color = Color.Red)  // 错误
}

// 4. 弹窗没有设置 containerColor
AlertDialog(
    title = { Text("标题") },  // 缺少 containerColor
    // ...
)
```

## 组件颜色速查

### Text / Icon
- 主要文字: `MaterialTheme.colorScheme.onSurface`
- 次要文字: `MaterialTheme.colorScheme.onSurfaceVariant`
- 标题文字: `MaterialTheme.colorScheme.onSurface`

### Button
- 主要按钮: `MaterialTheme.colorScheme.primary`
- 文字按钮: `ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary)`
- 危险按钮: `ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)`

### Card
- 主要卡片: `MaterialTheme.colorScheme.surface`
- 选中卡片: `MaterialTheme.colorScheme.primaryContainer`
- 次级卡片: `MaterialTheme.colorScheme.surfaceVariant`

### Dialog (AlertDialog)
- 背景: `MaterialTheme.colorScheme.surface`
- 标题: `MaterialTheme.colorScheme.onSurface`
- 内容: `MaterialTheme.colorScheme.onSurfaceVariant`

### TopAppBar
- 背景: `MaterialTheme.colorScheme.primary`
- 标题: `MaterialTheme.colorScheme.onPrimary`

## 常见问题

### Q1: 弹窗颜色不匹配怎么办？
确保为每个 `AlertDialog` 添加 `containerColor = MaterialTheme.colorScheme.surface`。

### Q2: 棋盘上的棋子颜色如何适配主题？
使用 `getStoneColors(theme)` 获取当前主题的棋子颜色对。

### Q3: 如何为新主题添加颜色？
1. 在 `Color.kt` 中定义主题颜色常量
2. 在 `Theme.kt` 中创建 `lightColorScheme` / `darkColorScheme`
3. 为棋盘相关函数添加新主题的 case 分支

## 文件结构

```
app/src/main/java/com/gomoku/client/presentation/ui/
├── theme/
│   ├── Color.kt          # 所有颜色常量定义
│   └── Theme.kt          # 主题方案和辅助函数
├── components/
│   └── GameBoard.kt      # 棋盘组件（使用专用颜色函数）
└── screens/              # 各页面（使用 MaterialTheme.colorScheme）
```

## 维护建议

1. **新增页面/组件**: 必须使用 `MaterialTheme.colorScheme` 获取颜色
2. **修改颜色**: 仅在 `Color.kt` 和 `Theme.kt` 中修改
3. **新增主题**: 遵循现有主题的结构，保持一致性
4. **代码审查**: 检查是否存在硬编码颜色
