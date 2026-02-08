# 五子棋：暴风雨 v1.1.0 发布说明

## 📅 发布日期
2026-02-09

## 🎯 版本亮点

### 主题系统重构
- **全新经典主题**：纯白玻璃风格，简洁优雅
- **统一颜色管理**：所有 UI 组件使用 MaterialTheme 颜色系统
- **10 套主题**：经典、霓虹、热带、星空、糖果、森林、落日、海洋、樱花、黑白
- **渐变背景支持**：海洋和落日主题支持渐变棋盘背景

### UI/UX 改进
- **统计数字颜色**：修复对比度问题，提升可读性
- **规则选择器**：支持中英文本地化显示
- **弹窗样式统一**：所有对话框使用主题背景色
- **棋子选择弹窗**：新增直观的黑白棋子可视化展示

### 代码质量
- **颜色规范文档**：`COLOR_STANDARD.md` 详细说明颜色使用规范
- **移除硬编码颜色**：全面使用主题感知颜色函数
- **主题辅助函数**：`getStoneColors()`, `getBoardLineColor()`, `getStarPointColor()` 等

---

## 🐛 问题修复

### 颜色相关
- 修复主页面背景强制白色问题
- 修复统计数字浅色导致可读性差的问题
- 修复弹窗背景与页面背景融合问题
- 移除所有硬编码颜色值

### 国际化
- 规则选择器显示本地化文本
- 添加中英文规则描述

---

## ✨ 新增功能

### 主题系统
| 主题 | 描述 | 背景 |
|------|------|------|
| CLASSIC | 纯白玻璃风 | 纯白 |
| NEON | 霓虹暗黑风 | 深蓝黑 |
| TROPICAL | 热带明亮风 | 暖米色 |
| SPACE | 星空暗黑风 | 浅黑 |
| CANDY | 糖果甜美风 | 浅粉 |
| FOREST | 森林清新风 | 浅绿 |
| SUNSET | 落日渐变风 | 渐变橙 |
| OCEAN | 海洋渐变风 | 渐变蓝 |
| SAKURA | 樱花浪漫风 | 浅粉白 |
| MONOCHROME | 黑白简约风 | 深灰 |

### 棋子颜色系统
每套主题配有专属棋子配色，确保在棋盘背景上有良好的视觉对比度。

---

## 🔧 技术改进

### 颜色架构
```
Color.kt          - 所有颜色常量定义
Theme.kt          - 主题方案和辅助函数
COLOR_STANDARD.md  - 颜色使用规范文档
```

### 新增辅助函数
```kotlin
// 获取棋子颜色（黑子, 白子）
fun getStoneColors(theme: AppTheme): Pair<Color, Color>

// 获取棋子边框颜色
fun getStoneBorderColor(theme: AppTheme): Color

// 获取星位点颜色
fun getStarPointColor(theme: AppTheme): Color

// 获取棋盘背景
fun getBoardBackground(theme: AppTheme): Color

// 获取棋盘渐变背景
fun getBoardBackgroundBrush(theme: AppTheme): Brush?
```

---

## 📱 屏幕截图

### 经典主题 - 寻找对局
- 纯白背景，卡片使用极浅灰 (#FAFAFA)
- 统计数字使用黑色，提升可读性
- 规则选择器显示中文

### 海洋主题 - 渐变棋盘
- 渐变蓝色棋盘背景
- 适配的主题色棋子

---

## 🔄 更新日志

### v1.1.0 (1010)
- 主题系统重构
- 统一颜色管理
- 修复可访问性问题
- 添加颜色规范文档

### v1.0.1 (1005)
- 初始稳定版本
- 基础游戏功能
- 在线对战
- 10 套主题

---

## 📦 下载

- **APK**: `app/build/outputs/apk/debug/app-debug.apk`
- **包名**: `org.wedevs.gomokurainstorm`
- **最低 SDK**: 26 (Android 8.0)

---

## 💾 系统要求

- Android 8.0 (API 26) 或更高版本
- 支持 ARMv8, ARMv7, x86, x64 架构

---

## 📄 许可证

本项目遵循 MIT 许可证。

---

## 👨‍💻 开发团队

- 主开发：Rainstorm Team
- 反馈：请通过应用内反馈渠道提交
