#!/usr/bin/env python3
"""
Android 代码逻辑综合分析工具
检测网络连接、容器状态、过度绘制、生命周期等问题
"""

import os
import re
from pathlib import Path
from typing import Dict, List, Tuple, Optional

# 基础路径
BASE_DIR = Path("/home/de/works/rainstorm")
KOTLIN_DIR = (
    BASE_DIR
    / "kotlin-rainstorm-client"
    / "app"
    / "src"
    / "main"
    / "java"
    / "com"
    / "gomoku"
    / "client"
)

# 网络连接相关模式
NETWORK_PATTERNS = {
    "socket_created_not_closed": {
        "pattern": r"Socket\s*\([^)]+\)",
        "risk": "高",
        "description": "Socket 创建后可能未关闭",
        "example": "Socket(serverAddress) 创建后应在 finally 块中关闭",
    },
    "okhttp_without_timeout": {
        "pattern": r"\.connectTimeout\s*\(\s*0\s*\)",
        "risk": "高",
        "description": "连接超时设为 0 可能导致无限等待",
        "example": "应设置合理的超时时间，如 10-30 秒",
    },
    "okhttp_without_read_timeout": {
        "pattern": r"\.readTimeout\s*\(\s*0\s*\)",
        "risk": "高",
        "description": "读取超时设为 0 可能导致无限等待",
        "example": "应设置合理的超时时间，如 30 秒",
    },
    "network_on_main_thread": {
        "pattern": r"runBlocking\s*\{[^}]*(?:httpClient|Retrofit|socket)",
        "risk": "高",
        "description": "主线程中进行网络操作会导致 ANR",
        "example": "应使用 withContext(Dispatchers.IO) 或协程",
    },
    "retry_without_limit": {
        "pattern": r"while\s*\(\s*true\s*\)",
        "risk": "中",
        "description": "无限循环可能造成资源耗尽",
        "example": "应添加最大重试次数限制",
        "false_positive_keywords": ["break", "delay", "delayMillis"],
    },
    "missing_connection_error_handling": {
        "pattern": r"try\s*\{[^}]*(?:send|receive|connect|request)[^}]*\}\s*catch\s*\{[^}]*(?:Exception|Throwable)",
        "risk": "中",
        "description": "网络操作可能缺少特定的连接错误处理",
        "example": "应区分处理 SocketTimeoutException、ConnectException 等",
    },
    "coroutine_without_supervisor": {
        "pattern": r"launch\s*\([^)]*\)",
        "risk": "低",
        "description": "launch 可能传播异常导致整个协程作用域失败",
        "example": "重要操作应使用 supervisorScope 或 try-catch",
    },
    "web_socket_not_closed": {
        "pattern": r"okHttpClient\.newWebSocket",
        "risk": "中",
        "description": "WebSocket 应确保在生命周期结束时关闭",
        "example": "应在 ViewModel 或 Repository 的 clear 方法中调用 disconnect",
    },
}

# 容器状态与UI相关模式
CONTAINER_PATTERNS = {
    "fixed_size_modifier": {
        "pattern": r"\.(width|height|size)\s*\(\s*\d+(\.\d+)?\s*(dp|sp)?\s*\)",
        "risk": "中",
        "description": "固定尺寸可能不适应不同屏幕密度",
        "example": "应使用 fillMaxWidth() 或响应式布局",
    },
    "hardcoded_dimension": {
        "pattern": r"dp\s*\(\s*\d+\s*\)",
        "risk": "低",
        "description": "硬编码尺寸在小屏幕上可能显示不全",
        "example": "应使用软约束如 wrap_content 或 weight",
    },
    "mutable_state_in_composable": {
        "pattern": r"var\s+\w+\s*=\s*mutableStateOf",
        "risk": "低",
        "description": "Composable 中使用 var 可能导致意外重 recomposition",
        "example": "应使用 val + remember 保存状态",
    },
    "derived_state_calculation": {
        "pattern": r"val\s+\w+\s*=\s*(.+)\s*\([^)]*\)\s*\{[^}]*\}",
        "risk": "中",
        "description": "每次 recomposition 都重新计算派生状态",
        "example": "应使用 remember { derivedStateOf { ... } }",
    },
    "key_not_provided_in_list": {
        "pattern": r"(items|LazyListScope\.\w+)\s*\([^)]*\)",
        "risk": "中",
        "description": "LazyList 项目可能缺少 key 参数",
        "example": "应添加 key = item.id 以优化性能",
    },
    "remember_not_used_with_state": {
        "pattern": r"mutableStateOf\s*\([^)]*\)",
        "risk": "中",
        "description": "状态可能在重组时丢失",
        "example": "应使用 remember { mutableStateOf(...) }",
        "false_positive_keywords": ["remember", "LaunchedEffect", "DisposableEffect"],
    },
    "side_effect_without_remember": {
        "pattern": r"LaunchedEffect\s*\([^)]*\)",
        "risk": "中",
        "description": "LaunchedEffect 可能在每次重组时重新触发",
        "example": "应确保 keys 参数正确设置",
    },
}

# 过度绘制相关模式
PERFORMANCE_PATTERNS = {
    "multiple_backgrounds": {
        "pattern": r"background\s*\([^)]*\)[^}]*background\s*\([^)]*\)",
        "risk": "中",
        "description": "多重背景可能导致过度绘制",
        "example": "应合并为一个背景或使用 Surface",
    },
    "nested_scrollContainers": {
        "pattern": r"(LazyColumn|LazyRow|Scrollable|VerticalScroll).*\{[^}]*(LazyColumn|LazyRow|Scrollable|VerticalScroll)",
        "risk": "中",
        "description": "嵌套可滚动容器可能导致滚动冲突",
        "example": "应使用 SingleScrollSource 或禁用内层滚动",
    },
    "unnecessary_alpha": {
        "pattern": r"alpha\s*\(\s*1\.0\s*\)",
        "risk": "低",
        "description": "多余的 alpha(1.0) 可能影响渲染性能",
        "example": "应移除不必要的 alpha 修饰符",
    },
    "box_with_constraints_abuse": {
        "pattern": r"BoxWithConstraints\s*\{[^}]*maxWidth\s*=\s*(\d+)\.dp",
        "risk": "低",
        "description": "BoxWithConstraints 中硬编码约束可能影响响应式设计",
        "example": "应使用 fillMaxSize 或响应式约束",
    },
    "painter_without_content_scale": {
        "pattern": r"Image\s*\([^)]*contentScale\s*=\s*(ContentScale\.)?FillBounds",
        "risk": "低",
        "description": "图片可能未正确缩放导致内存浪费",
        "example": "应使用 ContentScale.Fit 或 Crop",
    },
}

# 内存相关模式
MEMORY_PATTERNS = {
    "large_image_load": {
        "pattern": r"coil.*\.size\s*\(\s*(1080|1920|720)\s*\)",
        "risk": "中",
        "description": "加载大尺寸图片可能占用过多内存",
        "example": "应根据实际显示尺寸加载合适分辨率的图片",
    },
    "context_in_singleton": {
        "pattern": r"(object|companion)\s+\w+\s*\{[^}]*Context",
        "risk": "高",
        "description": "单例中持有 Context 可能导致内存泄漏",
        "example": "应使用 ApplicationContext 或弱引用",
        "false_positive_keywords": ["@Singleton", "Hilt", "Module", "Provides"],
    },
    "non_disposable_resource": {
        "pattern": r"Closeable|AutoCloseable",
        "risk": "中",
        "description": "资源可能未正确关闭",
        "example": "应使用 use{} 块或 try-finally 确保关闭",
    },
    "static_view_reference": {
        "pattern": r"companion\s+object\s*\{[^}]*(View|Activity|Context)[^}]*static",
        "risk": "高",
        "description": "静态引用 View/Activity 可能导致内存泄漏",
        "example": "应使用弱引用或在 onDestroy 中清除",
    },
}

# 生命周期相关模式
LIFECYCLE_PATTERNS = {
    "viewmodel_scope_issue": {
        "pattern": r"viewModelScope\s*\.\w+\s*\([^)]*\)",
        "risk": "中",
        "description": "viewModelScope 中的协程应在 ViewModel 清除时取消",
        "example": "应确保协程完成或使用 job.cancel()",
    },
    "collect_as_state_with_lifecycle": {
        "pattern": r"collectAsState\s*\(\s*\)",
        "risk": "低",
        "description": "collectAsState 默认在 STARTED 生命周期收集",
        "example": "如需其他生命周期可使用 collectAsStateWithLifecycle",
    },
    " DisposableEffect_without_cleanup": {
        "pattern": r"DisposableEffect\s*\([^)]*\)\s*\{[^}]*\}",
        "risk": "中",
        "description": "DisposableEffect 可能缺少清理逻辑",
        "example": "应在 DisposableEffect 中注册 cleanup 逻辑",
    },
    "remember_updated_state_missing": {
        "pattern": r"LaunchedEffect\s*\([^)]*\)\s*\{[^}]*(?:viewModel|repository|useCase)[^}]*\}",
        "risk": "低",
        "description": "LaunchedEffect 中使用外部参数可能需要 rememberUpdatedState",
        "example": "参数变化时不重启协程时使用 rememberUpdatedState",
    },
    "back_press_handler_without_lifecycle": {
        "pattern": r"BackHandler\s*\(",
        "risk": "低",
        "description": "BackHandler 应考虑生命周期",
        "example": "Compose 1.6+ 自动处理，1.5 需手动管理",
    },
    "dialog_show_outside_composable": {
        "pattern": r"AlertDialog\s*\.\s*show\s*\(",
        "risk": "中",
        "description": "Dialog 应在 Composable 中使用 show() 回调",
        "example": "应使用 AlertDialog composable 或 rememberDialogState",
    },
    "mutable_state_shared_across_instances": {
        "pattern": r"(private|public)\s+val\s+\w+State\s*=\s*mutableStateOf",
        "risk": "中",
        "description": "共享状态可能跨实例导致状态污染",
        "example": "状态应在 Composable 或 ViewModel 中创建",
    },
}


def is_false_positive(content: str, match_start: int, keywords: List[str]) -> bool:
    """检查是否是误报"""
    if not keywords:
        return False

    # 获取匹配位置前后的上下文
    context_start = max(0, match_start - 100)
    context_end = min(len(content), match_start + 200)
    context = content[context_start:context_end]

    for keyword in keywords:
        if keyword in context:
            return True
    return False


def analyze_file(file_path: Path) -> Dict:
    """分析单个 Kotlin 文件"""
    with open(file_path, "r", encoding="utf-8") as f:
        content = f.read()

    results = {
        "file": str(file_path.relative_to(BASE_DIR)),
        "network_issues": [],
        "container_issues": [],
        "performance_issues": [],
        "memory_issues": [],
        "lifecycle_issues": [],
    }

    # 检测网络问题
    for name, config in NETWORK_PATTERNS.items():
        matches = re.finditer(config["pattern"], content, re.MULTILINE)
        for match in matches:
            line_no = content[: match.start()].count("\n") + 1

            # 检查是否是误报
            if "false_positive_keywords" in config:
                if is_false_positive(
                    content, match.start(), config["false_positive_keywords"]
                ):
                    continue

            results["network_issues"].append(
                {
                    "issue": name,
                    "line": line_no,
                    "risk": config["risk"],
                    "description": config["description"],
                    "example": config["example"],
                    "code": match.group(0)[:60],
                }
            )

    # 检测容器问题
    for name, config in CONTAINER_PATTERNS.items():
        matches = re.finditer(config["pattern"], content, re.MULTILINE)
        for match in matches:
            line_no = content[: match.start()].count("\n") + 1

            if "false_positive_keywords" in config:
                if is_false_positive(
                    content, match.start(), config["false_positive_keywords"]
                ):
                    continue

            results["container_issues"].append(
                {
                    "issue": name,
                    "line": line_no,
                    "risk": config["risk"],
                    "description": config["description"],
                    "example": config["example"],
                    "code": match.group(0)[:60],
                }
            )

    # 检测性能问题
    for name, config in PERFORMANCE_PATTERNS.items():
        matches = re.finditer(config["pattern"], content, re.MULTILINE)
        for match in matches:
            line_no = content[: match.start()].count("\n") + 1
            results["performance_issues"].append(
                {
                    "issue": name,
                    "line": line_no,
                    "risk": config["risk"],
                    "description": config["description"],
                    "example": config["example"],
                    "code": match.group(0)[:60],
                }
            )

    # 检测内存问题
    for name, config in MEMORY_PATTERNS.items():
        matches = re.finditer(config["pattern"], content, re.MULTILINE)
        for match in matches:
            line_no = content[: match.start()].count("\n") + 1

            if "false_positive_keywords" in config:
                if is_false_positive(
                    content, match.start(), config["false_positive_keywords"]
                ):
                    continue

            results["memory_issues"].append(
                {
                    "issue": name,
                    "line": line_no,
                    "risk": config["risk"],
                    "description": config["description"],
                    "example": config["example"],
                    "code": match.group(0)[:60],
                }
            )

    # 检测生命周期问题
    for name, config in LIFECYCLE_PATTERNS.items():
        matches = re.finditer(config["pattern"], content, re.MULTILINE)
        for match in matches:
            line_no = content[: match.start()].count("\n") + 1
            results["lifecycle_issues"].append(
                {
                    "issue": name,
                    "line": line_no,
                    "risk": config["risk"],
                    "description": config["description"],
                    "example": config["example"],
                    "code": match.group(0)[:60],
                }
            )

    return results


def find_kotlin_files() -> List[Path]:
    """查找所有 Kotlin 文件"""
    kotlin_files = []
    for root, dirs, files in os.walk(KOTLIN_DIR):
        # 跳过测试和 build 目录
        dirs[:] = [
            d for d in dirs if d not in ["test", "androidTest", "build", ".gradle"]
        ]
        for file in files:
            if file.endswith(".kt"):
                kotlin_files.append(Path(root) / file)
    return kotlin_files


def print_issue_group(title: str, issues: List[Dict], color: str = "🔍"):
    """打印问题组"""
    if not issues:
        return

    print(f"\n{'=' * 80}")
    print(f"{color} {title} ({len(issues)} 个)")
    print(f"{'=' * 80}")

    # 按风险排序
    risk_order = {"高": 0, "中": 1, "低": 2}
    issues.sort(key=lambda x: (risk_order.get(x["risk"], 3), x["line"]))

    for issue in issues:
        risk_emoji = (
            "🔴" if issue["risk"] == "高" else "🟡" if issue["risk"] == "中" else "🟢"
        )
        print(f"\n{risk_emoji} [{issue['risk']}风险] {issue['issue']}")
        print(f"   📍 第 {issue['line']} 行 - {issue['file']}")
        print(f"   📝 {issue['description']}")
        print(f"   💻 {issue['code']}")
        print(f"   💡 {issue['example']}")


def calculate_health_score(results: Dict) -> Tuple[float, str, List[str]]:
    """计算代码健康度评分"""
    score = 100.0
    issues = []
    suggestions = []

    # 高风险问题扣分
    high_risk = sum(1 for r in results["network"] if r["risk"] == "高")
    high_risk += sum(1 for r in results["memory"] if r["risk"] == "高")

    if high_risk > 0:
        score -= high_risk * 15
        issues.append(f"🔴 发现 {high_risk} 个高风险网络/内存问题")
        suggestions.append("优先处理高风险问题：检查 Socket 关闭和 Context 生命周期")

    # 中风险问题扣分
    medium_risk = sum(1 for r in results["network"] if r["risk"] == "中")
    medium_risk += sum(1 for r in results["container"] if r["risk"] == "中")
    medium_risk += sum(1 for r in results["memory"] if r["risk"] == "中")
    medium_risk += sum(1 for r in results["lifecycle"] if r["risk"] == "中")

    if medium_risk > 0:
        score -= medium_risk * 2
        issues.append(f"🟡 发现 {medium_risk} 个中风险问题")

    # 低风险问题扣分
    low_risk = sum(1 for r in results["performance"] if r["risk"] == "低")
    low_risk += sum(1 for r in results["lifecycle"] if r["risk"] == "低")

    if low_risk > 0:
        score -= low_risk * 0.5

    # 好的实践加分
    good_practices = []

    # 检查是否有正确的超时设置
    if any(
        "Timeout(10" in r["code"] or "Timeout(30" in r["code"]
        for r in results["network"]
    ):
        good_practices.append("✅ 网络超时设置合理")

    # 检查是否使用协程
    if any(
        "viewModelScope" in r["file"] or "LaunchedEffect" in r["code"]
        for r in results["lifecycle"]
    ):
        good_practices.append("✅ 正确使用协程处理异步操作")

    # 检查是否有状态管理
    if results["container"]:
        good_practices.append("✅ 使用 Compose 状态管理")

    # 计算最终分数
    score = max(0, min(100, score))

    # 评分等级
    if score >= 90:
        grade = "优秀"
    elif score >= 75:
        grade = "良好"
    elif score >= 60:
        grade = "一般"
    elif score >= 40:
        grade = "需改进"
    else:
        grade = "紧急"

    return score, grade, issues + good_practices + suggestions


def main():
    print("=" * 80)
    print("🔬 Android 代码逻辑综合分析")
    print("=" * 80)
    print()
    print("分析范围:")
    print("  - 🌐 网络连接逻辑")
    print("  - 📦 容器状态变化")
    print("  - ⚡ 过度绘制/性能")
    print("  - 💾 内存泄漏风险")
    print("  - 🔄 生命周期管理")
    print()

    kotlin_files = find_kotlin_files()
    print(f"扫描 {len(kotlin_files)} 个 Kotlin 文件...")

    all_results = {
        "network": [],
        "container": [],
        "performance": [],
        "memory": [],
        "lifecycle": [],
    }

    for file_path in kotlin_files:
        result = analyze_file(file_path)

        if result["network_issues"]:
            for issue in result["network_issues"]:
                issue["file"] = result["file"]
                all_results["network"].append(issue)

        if result["container_issues"]:
            for issue in result["container_issues"]:
                issue["file"] = result["file"]
                all_results["container"].append(issue)

        if result["performance_issues"]:
            for issue in result["performance_issues"]:
                issue["file"] = result["file"]
                all_results["performance"].append(issue)

        if result["memory_issues"]:
            for issue in result["memory_issues"]:
                issue["file"] = result["file"]
                all_results["memory"].append(issue)

        if result["lifecycle_issues"]:
            for issue in result["lifecycle_issues"]:
                issue["file"] = result["file"]
                all_results["lifecycle"].append(issue)

    # 打印各分类问题
    print_issue_group("网络连接问题", all_results["network"], "🌐")
    print_issue_group("容器状态问题", all_results["container"], "📦")
    print_issue_group("过度绘制/性能问题", all_results["performance"], "⚡")
    print_issue_group("内存泄漏风险", all_results["memory"], "💾")
    print_issue_group("生命周期管理问题", all_results["lifecycle"], "🔄")

    # 计算健康度评分
    score, grade, feedback = calculate_health_score(all_results)

    print("\n" + "=" * 80)
    print("📊 综合健康度评估")
    print("=" * 80)
    print()
    print(f"   分数: {score:.1f} / 100")
    print(f"   等级: {grade}")
    print()
    print("反馈:")
    for item in feedback:
        print(f"   {item}")

    # 汇总
    print("\n" + "=" * 80)
    print("📋 问题汇总")
    print("=" * 80)
    print()
    print(f"🌐 网络连接问题: {len(all_results['network'])}")
    print(f"📦 容器状态问题: {len(all_results['container'])}")
    print(f"⚡ 过度绘制问题: {len(all_results['performance'])}")
    print(f"💾 内存泄漏风险: {len(all_results['memory'])}")
    print(f"🔄 生命周期问题: {len(all_results['lifecycle'])}")
    print(f"\n总计: {sum(len(v) for v in all_results.values())} 个问题")

    # 按风险统计
    risk_counts = {"高": 0, "中": 0, "低": 0}
    for category in all_results.values():
        for issue in category:
            risk_counts[issue["risk"]] = risk_counts.get(issue["risk"], 0) + 1

    print(f"\n风险分布:")
    print(f"  🔴 高风险: {risk_counts.get('高', 0)} 个")
    print(f"  🟡 中风险: {risk_counts.get('中', 0)} 个")
    print(f"  🟢 低风险: {risk_counts.get('低', 0)} 个")

    print("\n" + "=" * 80)
    print("💡 验证建议")
    print("=" * 80)
    print("""
1. 网络问题验证:
   - 在模拟器中切换网络状态测试
   - 使用 Stetho 或 Charles 抓包分析
   - 在弱网环境下测试超时行为

2. 容器问题验证:
   - 在不同屏幕尺寸设备上测试
   - 使用 Layout Inspector 检查重组次数
   - 观察配置变化(如旋转)时的行为

3. 过度绘制验证:
   - 启用开发者选项中的"调试GPU过度绘制"
   - 红色区域应尽量减少
   - 使用 Profile GPU Rendering 分析

4. 内存问题验证:
   - 使用 Android Profiler 监控内存
   - 触发 GC 后检查内存是否释放
   - 在 MAT 中分析 hprof 文件

5. 生命周期验证:
   - 使用 DisposableEffect 注册生命周期回调
   - 使用 collectAsStateWithLifecycle 确保生命周期安全
   - ViewModel 中使用 rememberSavedStateHandle 保存状态
""")


if __name__ == "__main__":
    main()
