#!/usr/bin/env python3
"""
Android Container Size Change Detector v2.0

专门检测 Android 容器在生命周期方法中进行大小修改、布局变更等操作，
这些操作可能导致性能问题、布局抖动或内存泄漏。

检测范围：
- Activity、Fragment、Dialog 等容器
- View、ViewGroup 自定义组件
- RecyclerView 等列表组件
- Jetpack Compose 组合函数

使用方法：
    python3 android_size_change_detector.py /path/to/android/project
    python3 android_size_change_detector.py /path/to/project -o report.md --format md

输出示例：
    🔴 [高风险] Activity.onCreate() - layoutParams 硬编码修改
    📍 位移: MyActivity.kt:42
    💻 代码: container.layoutParams.height = 500

    ⚠️  问题描述:
    在 onCreate() 中直接修改视图的 layoutParams.height 为硬编码值 500，
    这会导致以下问题：
    1. 不同屏幕密度下显示效果不一致
    2. 横竖屏切换时可能产生布局抖动
    3. 无法响应系统字体大小变化

    ✅ 修复建议:
    // ❌ 错误示例
    container.layoutParams.height = 500

    // ✅ 正确做法 1: 使用 ConstraintLayout 实现自适应
    ConstraintLayout {
        GuideLine { percent = 0.5f }
    }

    // ✅ 正确做法 2: 使用百分比布局
    val params = container.layoutParams as FrameLayout.LayoutParams
    params.height = (resources.displayMetrics.heightPixels * 0.5f).toInt()

    // ✅ 正确做法 3: XML 中定义约束
    raintlayout.widget.<androidx.constConstraintLayout ...>
        <View
            android:layout_height="0dp"
            app:layout_constraintBottom_toBottomOf="parent"
            app:layout_constraintTop_toTopOf="parent"
            ... />
    </androidx.constraintlayout.widget.ConstraintLayout>

    📚 参考资料:
    - Android 官方性能指南: https://developer.android.com/topic/performance
    - ConstraintLayout 最佳实践: https://developer.android.com/reference/androidx/constraintlayout/widget/ConstraintLayout
"""

import os
import sys
import json
import re
import argparse
from pathlib import Path
from dataclasses import dataclass, field, asdict
from typing import List, Dict, Set, Optional, Tuple, Any
from enum import Enum


class Severity(Enum):
    CRITICAL = "critical"  # 极高风险，必须修复
    HIGH = "high"  # 高风险，建议修复
    MEDIUM = "medium"  # 中等风险，评估后修复
    LOW = "low"  # 低风险，可选优化


@dataclass
class SizeChangeIssue:
    """检测到的大小变化问题"""

    file_path: str
    class_name: str
    container_type: str
    method_name: str
    line_number: int
    code_snippet: str
    severity: Severity
    issue_type: str
    triggered_pattern: str  # 触发检测的具体模式
    description: str  # 问题描述
    impact_analysis: str  # 影响分析
    suggestion: str  # 修复建议
    code_example_bad: str  # 错误代码示例
    code_example_good: str  # 正确代码示例
    reference_link: str  # 参考资料


@dataclass
class AnalysisResult:
    """分析结果汇总"""

    total_files: int = 0
    total_issues: int = 0
    issues_by_severity: Dict[str, int] = field(default_factory=dict)
    issues_by_type: Dict[str, int] = field(default_factory=dict)
    issues_by_container: Dict[str, int] = field(default_factory=dict)
    issues_by_method: Dict[str, int] = field(default_factory=dict)
    issues: List[SizeChangeIssue] = field(default_factory=list)


class AndroidSizeChangeDetector:
    """Android 容器大小变化检测器 v2.0"""

    # 容器类型及其特征
    CONTAINER_TYPES = {
        "Activity": {
            "annotations": ["@AndroidEntryPoint", "@SuppressLint"],
            "superclasses": ["Activity", "AppCompatActivity", "FragmentActivity"],
            "lifecycle_methods": [
                "onCreate",
                "onStart",
                "onResume",
                "onPause",
                "onStop",
                "onDestroy",
            ],
        },
        "Fragment": {
            "annotations": ["@AndroidEntryPoint"],
            "superclasses": ["Fragment", "androidx.fragment.app.Fragment"],
            "lifecycle_methods": [
                "onCreate",
                "onCreateView",
                "onViewCreated",
                "onViewStateRestored",
                "onStart",
                "onResume",
                "onPause",
                "onStop",
                "onDestroyView",
                "onDestroy",
                "onDetach",
            ],
        },
        "Dialog": {
            "annotations": [],
            "superclasses": [
                "Dialog",
                "AlertDialog",
                "DialogFragment",
                "BottomSheetDialog",
            ],
            "lifecycle_methods": [
                "onCreate",
                "onStart",
                "onResume",
                "onDismiss",
                "onShow",
            ],
        },
        "ViewGroup": {
            "annotations": ["@Composable"],
            "superclasses": [
                "ViewGroup",
                "LinearLayout",
                "RelativeLayout",
                "ConstraintLayout",
                "FrameLayout",
                "GridLayout",
                "AbsoluteLayout",
            ],
            "lifecycle_methods": [
                "onMeasure",
                "onLayout",
                "onSizeChanged",
                "onAttachedToWindow",
                "onDetachedFromWindow",
            ],
        },
        "View": {
            "annotations": [],
            "superclasses": ["View"],
            "lifecycle_methods": [
                "onMeasure",
                "onSizeChanged",
                "onDraw",
                "onAttachedToWindow",
                "onDetachedFromWindow",
            ],
        },
        "RecyclerView": {
            "annotations": [],
            "superclasses": ["RecyclerView"],
            "lifecycle_methods": [
                "onMeasure",
                "onLayout",
                "onBindViewHolder",
                "onCreateViewHolder",
            ],
        },
        "Composable": {
            "annotations": ["@Composable"],
            "superclasses": [],
            "lifecycle_methods": ["@Composable"],
        },
    }

    # 生命周期方法及其风险等级
    LIFECYCLE_METHODS = {
        "CRITICAL": [
            "onCreate",
            "onCreateView",
            "onViewCreated",
            "onStart",
            "onResume",
            "onAttachedToWindow",
        ],
        "IMPORTANT": [
            "onMeasure",
            "onSizeChanged",
            "onLayout",
            "onDraw",
            "onWindowFocusChanged",
            "onConfigurationChanged",
            "onViewStateRestored",
            "onBindViewHolder",
        ],
        "TRANSITIONAL": [
            "onPause",
            "onStop",
            "onDestroy",
            "onDestroyView",
            "onDetach",
            "onDetachedFromWindow",
            "onRecycle",
        ],
    }

    # 详细的危险操作检测规则
    RISKY_OPERATIONS = {
        # ========== LayoutParams 修改 ==========
        "layout_params_modification": {
            "category": "布局参数修改",
            "patterns": [
                {
                    "pattern": r"(\w+)\.layoutParams\s*=\s*",
                    "trigger": "直接赋值 layoutParams",
                    "severity_modifier": 2.0,  # 风险倍数
                },
                {
                    "pattern": r"(\w+)\.layoutParams\.(width|height)\s*=\s*(\d+)",
                    "trigger": "修改 layoutParams 的宽高为硬编码值",
                    "severity_modifier": 2.5,
                },
                {
                    "pattern": r"(\w+)\.layoutParams\.(width|height)\s*=\s*(match_parent|wrap_content|MATCH_PARENT|WRAP_CONTENT)",
                    "trigger": "修改 layoutParams 为固定模式",
                    "severity_modifier": 1.5,
                },
                {
                    "pattern": r"setLayoutParams\s*\(\s*(new|android\.widget\.FrameLayout\.LayoutParams|android\.widget\.LinearLayout\.LayoutParams)",
                    "trigger": "调用 setLayoutParams 设置新参数",
                    "severity_modifier": 2.0,
                },
            ],
            "default_severity": Severity.HIGH,
            "description": "在生命周期方法中直接修改视图的 LayoutParams",
            "impact_analysis": """
这会导致以下问题：
1. **性能问题**：每次修改都会触发完整的布局重计算
2. **布局抖动**：用户可能看到视图突然改变大小
3. **响应问题**：可能中断用户的输入或触摸操作
4. **内存抖动**：频繁创建新的 LayoutParams 对象""",
            "suggestion": """
推荐做法：
1. **优先使用 ConstraintLayout**：通过约束实现自适应布局
2. **使用百分比布局**：PercentFrameLayout 或 PercentConstraintLayout
3. **响应式设计**：使用 ViewTreeObserver 或 OnGlobalLayoutListener
4. **XML 预定义**：在布局 XML 中定义所有可能的视图状态
5. **Visibility 替代**：使用 View.VISIBLE/GONE/INVISIBLE 替代动态添加/移除""",
            "code_example_bad": """
// ❌ 在 onCreate 中硬编码高度
container.layoutParams.height = 500

// ❌ 频繁创建新的 LayoutParams
container.layoutParams = FrameLayout.LayoutParams(
    FrameLayout.LayoutParams.MATCH_PARENT,
    500  // 硬编码值
)""",
            "code_example_good": """
// ✅ XML 中定义约束
<androidx.constraintlayout.widget.ConstraintLayout>
    <View
        android:id="@+id/container"
        android:layout_width="0dp"
        android:layout_height="0dp"
        app:layout_constraintBottom_toBottomOf="parent"
        app:layout_constraintEnd_toEndOf="parent"
        app:layout_constraintStart_toStartOf="parent"
        app:layout_constraintTop_toTopOf="parent" />
</androidx.constraintlayout.widget.ConstraintLayout>

// ✅ 代码中动态计算百分比
val params = container.layoutParams as ConstraintLayout.LayoutParams
params.height = (parentHeight * 0.6f).toInt()

// ✅ 使用 ConstraintSet
val constraintSet = ConstraintSet()
constraintSet.clone(constraintLayout)
constraintSet.connect(container.id, BOTTOM, parent.id, BOTTOM, 16)
constraintSet.applyTo(constraintLayout)""",
            "reference_link": "https://developer.android.com/reference/android/view/ViewGroup.LayoutParams",
        },
        # ========== RequestLayout 调用 ==========
        "request_layout": {
            "category": "布局请求触发",
            "patterns": [
                {
                    "pattern": r"(\w+)\.requestLayout\s*\(\s*\)",
                    "trigger": "调用 requestLayout()",
                    "severity_modifier": 1.0,
                },
                {
                    "pattern": r"requestLayout\s*\(\s*\)",
                    "trigger": "直接调用 requestLayout",
                    "severity_modifier": 1.5,
                },
                {
                    "pattern": r"for\s*\([^)]*\)\s*\{[^}]*requestLayout",
                    "trigger": "循环中调用 requestLayout",
                    "severity_modifier": 3.0,  # 极高风险
                },
            ],
            "default_severity": Severity.MEDIUM,
            "description": "调用 requestLayout() 触发视图树重新布局",
            "impact_analysis": """
影响分析：
1. **性能开销**：requestLayout 会触发从当前视图到根视图的完整布局计算
2. **连锁反应**：可能触发多次 onMeasure 和 onLayout
3. **帧率影响**：在关键动画或滑动时可能导致掉帧
4. **资源消耗**：频繁调用会浪费 CPU 和电池资源""",
            "suggestion": """
优化策略：
1.修改**：将多个视图 **批量的修改合并为一次 requestLayout
2. **延迟执行**：使用 View.post() 或 postDelayed 批量处理
3. **使用 invalidate**：如果只改变绘制而不改变大小，使用 invalidate()
4. **避免循环**：绝对不要在循环中调用 requestLayout
5. **考虑 ViewPropertyAnimator**：动画场景使用更高效的 API""",
            "code_example_bad": """
// ❌ 循环中多次调用
for (view in views) {
    view.layoutParams.height = newHeight
    view.requestLayout()  // 每次都触发完整布局
}

// ❌ 连续多次调用
view.requestLayout()
view.requestLayout()
view.requestLayout()""",
            "code_example_good": """
// ✅ 批量修改，延迟一次调用
views.forEach { it.layoutParams.height = newHeight }
view.post { view.requestLayout() }  // 只触发一次

// ✅ 使用 ViewPropertyAnimator 动画
view.animate()
    .height(newHeight)
    .setDuration(300)
    .start()

// ✅ 使用 doOnPreDraw 监听
view.doOnPreDraw {
    // 在此修改，确保只触发一次布局
}""",
            "reference_link": "https://developer.android.com/reference/android/view/View#requestLayout()",
        },
        # ========== 视图动态添加/移除 ==========
        "view_add_remove": {
            "category": "动态视图操作",
            "patterns": [
                {
                    "pattern": r"(\w+)\.addView\s*\(",
                    "trigger": "调用 addView() 添加视图",
                    "severity_modifier": 1.5,
                },
                {
                    "pattern": r"(\w+)\.removeView\s*\(",
                    "trigger": "调用 removeView() 移除视图",
                    "severity_modifier": 1.5,
                },
                {
                    "pattern": r"(\w+)\.removeAllViews\s*\(\s*\)",
                    "trigger": "调用 removeAllViews() 清空所有子视图",
                    "severity_modifier": 2.0,
                },
                {
                    "pattern": r"addView\s*\([^,)]+,\s*\d+\s*,\s*\d+\)",
                    "trigger": "带尺寸参数添加视图",
                    "severity_modifier": 2.0,
                },
                {
                    "pattern": r"(\w+)\.addView\s*\([^)]*LayoutParams[^)]*\)",
                    "trigger": "带 LayoutParams 添加视图",
                    "severity_modifier": 1.5,
                },
            ],
            "default_severity": Severity.HIGH,
            "description": "在运行时动态添加或移除视图",
            "impact_analysis": """
影响分析：
1. **布局抖动**：视图突然出现或消失会导致用户界面跳动
2. **性能问题**：每次 addView/removeView 都可能触发父容器的重新测量和布局
3. **状态丢失**：动态添加的视图在配置变更时可能丢失状态
4. **内存管理**：不及时移除可能导致内存泄漏
5. **导航问题**：动态视图可能干扰系统的返回导航""",
            "suggestion": """
替代方案：
1. **ViewStub**：延迟加载，预定义但不占用布局空间
2. **Visibility**：使用 View.VISIBLE/GONE/INVISIBLE 控制可见性
3. **RecyclerView/ListView**：大量动态内容使用列表组件
4. **ConstraintLayout 约束切换**：通过约束变化实现布局切换
5. **FragmentTransaction**：使用 Fragment 管理动态内容
6. **Compose**：使用 LazyColumn/LazyRow 或条件组合""",
            "code_example_bad": """
// ❌ 动态添加带硬编码尺寸的视图
container.addView(
    customView,
    FrameLayout.LayoutParams(500, 300)  // 硬编码
)

// ❌ 频繁添加移除
if (shouldShow) container.addView(contentView)
else container.removeView(contentView)

// ❌ 清空重建
container.removeAllViews()
for (item in items) container.addView(createView(item))""",
            "code_example_good": """
// ✅ 使用 ViewStub 延迟加载
<ViewStub
    android:id="@+id/stub"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:layout="@layout/content_layout" />

// 代码中 inflation
val stub = findViewById<ViewStub>(R.id.stub)
val view = stub.inflate()

// ✅ 使用 Visibility
container.visibility = if (shouldShow) View.VISIBLE else View.GONE

// ✅ 使用 Compose 条件组合
@Composable
fun Content() {
    if (shouldShow) {
        ContentView()
    }
}

// ✅ RecyclerView 用于大量数据
class MyAdapter : RecyclerView.Adapter<ViewHolder>() {
    // 正确的数据驱动视图更新
}""",
            "reference_link": "https://developer.android.com/reference/android/view/ViewGroup#addView(android.view.View)",
        },
        # ========== 窗口尺寸操作 ==========
        "window_size_operation": {
            "category": "窗口操作",
            "patterns": [
                {
                    "pattern": r"(\w+)\.getWindow\s*\(\s*\)\s*\.\s*setLayout\s*\(",
                    "trigger": "调用 window.setLayout()",
                    "severity_modifier": 2.5,
                },
                {
                    "pattern": r"window\.setLayout\s*\([^,)]+,\s*\d+\)",
                    "trigger": "setLayout 使用硬编码尺寸",
                    "severity_modifier": 3.0,
                },
                {
                    "pattern": r"(\w+)\.getWindow\s*\(\s*\)\s*\.\s*setFlags\s*\(",
                    "trigger": "修改窗口标志",
                    "severity_modifier": 1.5,
                },
                {
                    "pattern": r"getWindowManager\s*\(\s*\)\s*\.\s*getDefaultDisplay\s*\(\s*\)",
                    "trigger": "获取默认显示尺寸",
                    "severity_modifier": 1.0,
                },
            ],
            "default_severity": Severity.MEDIUM,
            "description": "对窗口进行尺寸或标志修改操作",
            "impact_analysis": """
影响分析：
1. **兼容性问题**：window.setLayout 在不同 Android 版本表现不一致
2. **状态栏问题**：可能遮挡或错误显示状态栏内容
3. **配置变更**：窗口尺寸修改可能不响应配置变更（如语言切换）
4. **动画问题**：尺寸突变可能导致导航动画异常""",
            "suggestion": """
最佳实践：
1. **避免硬编码**：使用 MATCH_PARENT 或计算百分比
2. **使用 Dialog**：需要特定尺寸时使用 Dialog 或 DialogFragment
3. **正确标志**：使用 WindowManager.LayoutParams 控制标志
4. **响应式设计**：在 onConfigurationChanged 中处理尺寸变化
5. **考虑 DialogStyle**：使用主题控制对话框尺寸""",
            "code_example_bad": """
// ❌ 硬编码窗口尺寸
window.setLayout(500, 800)

// ❌ 不当的标志设置
window.setFlags(
    WindowManager.LayoutParams.FLAG_FULLSCREEN,
    WindowManager.LayoutParams.FLAG_FULLSCREEN
)""",
            "code_example_good": """
// ✅ 使用 DialogFragment 控制尺寸
class MyDialog : DialogFragment() {
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        return activity?.let {
            val builder = AlertDialog.Builder(it)
            builder.setTitle("标题")
                .setMessage("消息")
                .setPositiveButton("确定", null)
            
            // 在 onStart 中设置尺寸
            dialog?.window?.setLayout(
                (resources.displayMetrics.widthPixels * 0.9f).toInt(),
                WindowManager.LayoutParams.WRAP_CONTENT
            )
            
            builder.create()
        } ?: throw IllegalStateException("Activity 不能为空")
    }
}

// ✅ 使用百分比
val width = (resources.displayMetrics.widthPixels * 0.85).toInt()
val height = WindowManager.LayoutParams.WRAP_CONTENT
window.setLayout(width, height)""",
            "reference_link": "https://developer.android.com/reference/android/view/Window#setLayout(int, int)",
        },
        # ========== 视图测量操作 ==========
        "view_measurement": {
            "category": "视图测量",
            "patterns": [
                {
                    "pattern": r"(\w+)\.measure\s*\(\s*(\d+)\s*,\s*(\d+)\s*\)",
                    "trigger": "使用硬编码尺寸调用 measure()",
                    "severity_modifier": 2.0,
                },
                {
                    "pattern": r"(\w+)\.getMeasuredWidth\s*\(\s*\)",
                    "trigger": "读取 measuredWidth",
                    "severity_modifier": 0.5,
                },
                {
                    "pattern": r"(\w+)\.getMeasuredHeight\s*\(\s*\)",
                    "trigger": "读取 measuredHeight",
                    "severity_modifier": 0.5,
                },
                {
                    "pattern": r"(\w+)\.getWidth\s*\(\s*\)",
                    "trigger": "读取 getWidth()",
                    "severity_modifier": 0.5,
                },
                {
                    "pattern": r"(\w+)\.getHeight\s*\(\s*\)",
                    "trigger": "读取 getHeight()",
                    "severity_modifier": 0.5,
                },
                {
                    "pattern": r"(\w+)\.getSize\s*\(\s*(OUT|out)",
                    "trigger": "获取屏幕尺寸",
                    "severity_modifier": 1.0,
                },
            ],
            "default_severity": Severity.LOW,
            "description": "在生命周期中测量或读取视图/屏幕尺寸",
            "impact_analysis": """
影响分析：
1. **时序问题**：在布局完成前获取尺寸可能返回 0 或错误值
2. **精度问题**：硬编码测量规格可能导致显示异常
3. **响应式问题**：不响应配置变更可能导致布局问题
4. **多次测量**：不正确的测量调用可能触发多次测量""",
            "suggestion": """
正确做法：
1. **使用 ViewTreeObserver**：在布局完成后获取尺寸
2. **onGlobalLayoutListener**：监听布局变化
3. **doOnLayout**：使用 KTX 扩展简化监听
4. **避免 onMeasure 中读取**：在 onMeasure 中读取可能不准确
5. **响应配置变更**：使用 OnConfigurationChanged 或重建布局""",
            "code_example_bad": """
// ❌ 在 onCreate 中获取视图尺寸（可能为0）
val width = myView.width  // 此时可能还没完成布局

// ❌ 硬编码测量规格
myView.measure(
    MeasureSpec.makeMeasureSpec(500, MeasureSpec.EXACTLY),
    MeasureSpec.makeMeasureSpec(300, MeasureSpec.EXACTLY)
)""",
            "code_example_good": """
// ✅ 使用 ViewTreeObserver
myView.viewTreeObserver.addOnGlobalLayoutListener {
    val width = myView.width
    myView.viewTreeObserver.removeOnGlobalLayoutListener(this)
}

// ✅ 使用 doOnLayout (Kotlin Android KTX)
myView.doOnLayout {
    val width = it.width
}

// ✅ 使用 doOnPreDraw 监听
view.doOnPreDraw {
    // 布局即将完成，可以安全获取尺寸
}

// ✅ 获取屏幕尺寸的正确方式
val displayMetrics = Resources.getSystem().displayMetrics
val screenWidth = displayMetrics.widthPixels
val screenHeight = displayMetrics.heightPixels""",
            "reference_link": "https://developer.android.com/reference/android/view/View#measure(int, int)",
        },
        # ========== ViewTreeObserver 操作 ==========
        "view_tree_observer": {
            "category": "布局监听",
            "patterns": [
                {
                    "pattern": r"(\w+)\.viewTreeObserver\s*\.\s*addOnGlobalLayoutListener",
                    "trigger": "添加全局布局监听",
                    "severity_modifier": 1.0,
                },
                {
                    "pattern": r"addOnGlobalLayoutListener\s*\(\s*this\s*\)",
                    "trigger": "使用 this 作为监听器",
                    "severity_modifier": 2.0,  # 内存泄漏风险
                },
                {
                    "pattern": r"removeOnGlobalLayoutListener\s*\(\s*this\s*\)",
                    "trigger": "移除监听时使用 this",
                    "severity_modifier": 0.5,
                },
                {
                    "pattern": r"viewTreeObserver\.addOn(Pre|Draw|Layout|PreDraw|Layout)",
                    "trigger": "添加各种视图树监听",
                    "severity_modifier": 1.0,
                },
            ],
            "default_severity": Severity.MEDIUM,
            "description": "使用 ViewTreeObserver 监听布局变化",
            "impact_analysis": """
风险分析：
1. **内存泄漏**：未移除监听器会导致视图无法被 GC 回收
2. **多次触发**：每次布局变化都会触发回调
3. **性能影响**：复杂的回调逻辑会影响布局性能
4. **空指针风险**：在 Fragment 等场景中，回调时可能视图已销毁""",
            "suggestion": """
最佳实践：
1. **及时移除**：在适当生命周期方法中移除监听
2. **使用弱引用**：复杂场景使用 WeakReference
3. **一次性监听**：需要只执行一次时在回调中移除
4. **Kotlin 扩展**：使用 doOnLayout 等安全扩展
5. **Lifecycle 感知**：使用 LifecycleObserver 关联生命周期""",
            "code_example_bad": """
// ❌ 未移除监听器 - 内存泄漏
override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    view.viewTreeObserver.addOnGlobalLayoutListener {
        // 处理布局
    }
}

// ❌ Fragment 中使用 this 可能导致空指针
view.viewTreeObserver.addOnGlobalLayoutListener(this)""",
            "code_example_good": """
// ✅ 使用后移除
view.viewTreeObserver.addOnGlobalLayoutListener(object : ViewTreeObserver.OnGlobalLayoutListener {
    override fun onGlobalLayout() {
        view.viewTreeObserver.removeOnGlobalLayoutListener(this)
        // 处理布局
    }
})

// ✅ 使用 Kotlin 扩展
view.doOnLayout { view ->
    // 安全处理
}

// ✅ Lifecycle 感知
view.viewTreeObserver.addOnGlobalLayoutListener(
    LifecycleOnGlobalLayoutListener(viewLifecycleOwner) {
        // 自动处理生命周期
    }
)

// ✅ OnDestinationChangedListener 导航安全
navController.addOnDestinationChangedListener { _, destination, _ ->
    when (destination.id) {
        R.id.destination -> { /* 处理 */ }
    }
}""",
            "reference_link": "https://developer.android.com/reference/android/view/ViewTreeObserver",
        },
        # ========== 动画大小变化 ==========
        "animation_size_change": {
            "category": "动画操作",
            "patterns": [
                {
                    "pattern": r"(\w+)\.animate\s*\(\s*\)\s*\.(scaleX|scaleY|translationX|translationY)",
                    "trigger": "使用 animate() 进行属性动画",
                    "severity_modifier": 0.5,
                },
                {
                    "pattern": r"ObjectAnimator\.ofFloat\s*\([^,]+,\s*\"(scaleX|scaleY|width|height)",
                    "trigger": "对宽高使用 ObjectAnimator",
                    "severity_modifier": 1.5,
                },
                {
                    "pattern": r"startAnimation\s*\(\s*(Animation|ScaleAnimation|TranslateAnimation)",
                    "trigger": "使用旧版 Animation 类",
                    "severity_modifier": 2.0,
                },
                {
                    "pattern": r"(\w+)\.clearAnimation\s*\(\s*\)",
                    "trigger": "清除动画",
                    "severity_modifier": 0.5,
                },
            ],
            "default_severity": Severity.LOW,
            "description": "使用动画改变视图属性或大小",
            "impact_analysis": """
影响分析：
1. **性能差异**：ViewPropertyAnimator 比 ObjectAnimator 更高效
2. **硬件加速**：新版动画 API 支持硬件加速
3. **废弃 API**：旧版 Animation 类性能较差
4. **内存问题**：未清理的动画可能导致内存泄漏""",
            "suggestion": """
动画优化：
1. **优先使用 ViewPropertyAnimator**：更高效简洁
2. **启用硬件加速**：使用 .withLayer() 或 setLayerType()
3. **避免宽高动画**：scaleX/scaleY 比宽高动画性能更好
4. **及时清理**：在 onDetachedFromWindow 中清除动画
5. **使用 Compose**：Jetpack Compose 动画更高效""",
            "code_example_bad": """
// ❌ 对宽高使用 ObjectAnimator - 性能差
ObjectAnimator.ofFloat(view, "height", 0f, 500f).start()

// ❌ 使用旧版 Animation
val animation = ScaleAnimation(0f, 1f, 0f, 1f)
view.startAnimation(animation)""",
            "code_example_good": """
// ✅ 使用 ViewPropertyAnimator
view.animate()
    .scaleX(1.2f)
    .scaleY(1.2f)
    .setDuration(300)
    .withLayer()  // 硬件加速
    .start()

// ✅ Compose 中的动画
@Composable
fun AnimatedSize() {
    var target by remember { mutableStateOf(false) }
    val animatedSize by animateDpAsState(
        targetValue = if (target) 200.dp else 100.dp,
        animationSpec = tween(300)
    )
    Box(modifier = Modifier.size(animatedSize))
}

// ✅ 清理动画
override fun onDetachedFromWindow() {
    super.onDetachedFromWindow()
    view.clearAnimation()
}""",
            "reference_link": "https://developer.android.com/guide/topics/graphics/prop-animation",
        },
        # ========== 动态尺寸计算 ==========
        "dynamic_size_calculation": {
            "category": "动态计算",
            "patterns": [
                {
                    "pattern": r"(\w+)\.getParent\s*\(\s*\)\s*\.\s*(getWidth|getHeight)",
                    "trigger": "从父容器获取尺寸",
                    "severity_modifier": 1.5,
                },
                {
                    "pattern": r"(\w+)\.getRootView\s*\(\s*\)\s*\.(getWidth|getHeight)",
                    "trigger": "从根视图获取尺寸",
                    "severity_modifier": 1.5,
                },
                {
                    "pattern": r"displayMetrics\.(widthPixels|heightPixels)",
                    "trigger": "使用 displayMetrics 获取屏幕尺寸",
                    "severity_modifier": 1.0,
                },
                {
                    "pattern": r"resources\.displayMetrics\.(widthPixels|heightPixels)",
                    "trigger": "使用 resources.displayMetrics",
                    "severity_modifier": 1.0,
                },
            ],
            "default_severity": Severity.MEDIUM,
            "description": "在代码中动态计算视图或屏幕尺寸",
            "impact_analysis": """
影响分析：
1. **响应式问题**：计算值可能不响应配置变更
2. **密度问题**：像素值需要转换为 dp 才能保证一致性
3. **时序问题**：在布局完成前计算可能不准确
4. **适配问题**：不同屏幕尺寸表现不一致""",
            "suggestion": """
计算规范：
1. **像素转 dp**：使用 TypedValue.applyDimension() 转换
2. **百分比布局**：使用 PercentFrameLayout 或 ConstraintLayout
3. **响应式设计**：使用 ConstraintLayout 约束而非固定值
4. **尺寸单位**：优先使用 dp/sp 而非 px
5. **配置监听**：监听 onConfigurationChanged""",
            "code_example_bad": """
// ❌ 直接使用像素值
val width = parent.width
val height = parent.height

// ❌ 硬编码百分比计算
val headerHeight = displayMetrics.heightPixels / 5

// ❌ 混合单位
container.layoutParams.height = 500  // px? dp? 模糊""",
            "code_example_good": """
// ✅ 像素转 dp
val heightInDp = TypedValue.applyDimension(
    TypedValue.COMPLEX_UNIT_DIP,
    56f,
    resources.displayMetrics
).toInt()

// ✅ 使用百分比约束
<androidx.percentlayout.widget.PercentFrameLayout>
    <View
        app:layout_percentHeight="0.5"
        app:layout_widthPercent="1.0" />
</androidx.percentlayout.widget.PercentFrameLayout>

// ✅ ConstraintLayout 百分比
<androidx.constraintlayout.widget.ConstraintLayout>
    <View
        android:layout_height="0dp"
        app:layout_constraintBottom_toBottomOf="parent"
        app:layout_constraintTop_toTopOf="parent"
        app:layout_constraintHeight_percent="0.6" />
</androidx.constraintlayout.widget.ConstraintLayout>

// ✅ Kotlin 扩展
fun View.dpToPx(dp: Float): Float {
    return dp * resources.displayMetrics.density
}

fun View.pxToDp(px: Int): Float {
    return px / resources.displayMetrics.density
}""",
            "reference_link": "https://developer.android.com/training/multiscreen/screendensities",
        },
    }

    # Compose 特定的危险操作
    COMPOSE_RISKY_PATTERNS = [
        (
            r"Modifier\.(height|width|size)\s*\(\s*(\d+|[\w.]+\s*\.\s*(dp|px|sp))",
            {
                "trigger": "硬编码尺寸修饰符",
                "severity": Severity.MEDIUM,
                "description": "使用硬编码的固定尺寸",
                "impact": "在不同的屏幕配置下可能显示不佳",
                "suggestion": "使用 Modifier.weight()、ConstraintLayout 或响应式布局",
                "bad_example": """Modifier.height(500.dp)
Modifier.width(300.dp)
Modifier.size(100.dp)""",
                "good_example": """// 使用 ConstraintLayout 实现自适应
@Composable
fun AdaptiveContent() {
    ConstraintLayout {
        val (content) = createRefs()
        Box(modifier = Modifier.constrainAs(content) {
            width = Dimension.fillToConstraints
            height = Dimension.fillToConstraints
        }) { Content() }
    }
}

// 或使用 weight
@Composable
fun WeightedContent() {
    Column {
        Box(modifier = Modifier.weight(1f)) { TopContent() }
        Box(modifier = Modifier.weight(2f)) { MainContent() }
    }
}""",
                "link": "https://developer.android.com/jetpack/compose/layouts",
            },
        ),
        (
            r"LocalConfiguration\.current",
            {
                "trigger": "监听配置变化",
                "severity": Severity.LOW,
                "description": "直接使用 LocalConfiguration 可能导致频繁重组",
                "impact": "配置变化会触发 Composable 重组",
                "suggestion": "使用 LocalDensity 进行测量，或使用 DisposableEffect",
                "bad_example": """val config = LocalConfiguration.current
val screenWidth = config.screenWidthDp.dp""",
                "good_example": """// 使用 LocalDensity 安全获取尺寸
@Composable
fun SafeMeasurement() {
    val density = LocalDensity.current
    BoxWithConstraints {
        val widthPx = this.maxWidth
        val widthDp = with(density) { widthPx.toDp() }
        Text("Width: $widthDp")
    }
}""",
                "link": "https://developer.android.com/jetpack/compose/side-effects",
            },
        ),
        (
            r"LaunchedEffect\s*\([^)]*\)",
            {
                "trigger": "副作用中可能修改布局",
                "severity": Severity.MEDIUM,
                "description": "LaunchedEffect 中的操作可能影响布局",
                "impact": "副作用可能导致不必要的重组",
                "suggestion": "确保副作用只做必要的计算，考虑使用 rememberUpdatedState",
                "bad_example": """LaunchedEffect(data) {
    viewModel.updateSize()  // 可能触发布局变化
}""",
                "good_example": """// 使用副作用的正确方式
@Composable
fun CorrectSideEffect(data: Data) {
    val currentData = rememberUpdatedState(data)
    
    LaunchedEffect(data) {
        // 只做数据相关的副作用
        currentData.value.let { safeData ->
            viewModel.processData(safeData)
        }
    }
    
    // 布局相关的使用 LaunchedEffect(Unit) 配合 remember
    var dimensions by remember { mutableStateOf(Dimensions()) }
    
    BoxWithConstraints {
        LaunchedEffect(maxWidth, maxHeight) {
            dimensions = Dimensions(maxWidth, maxHeight)
        }
        Content(dimensions)
    }
}""",
                "link": "https://developer.android.com/jetpack/compose/side-effects#launchedeffect",
            },
        ),
    ]

    def __init__(self, project_path: str, verbose: bool = False):
        self.project_path = Path(project_path)
        self.verbose = verbose
        self.result = AnalysisResult()
        self.issues: List[SizeChangeIssue] = []

    def run(self) -> AnalysisResult:
        """运行分析"""
        print("=" * 70)
        print("🔍 Android Container Size Change Detector v2.0")
        print("=" * 70)
        print(f"📁 Analyzing: {self.project_path}")
        print()

        kotlin_files = list(self.project_path.rglob("*.kt"))
        self.result.total_files = len(kotlin_files)

        print(f"📁 Found {len(kotlin_files)} Kotlin files")
        print("-" * 70)

        for kt_file in kotlin_files:
            self._analyze_file(kt_file)

        # 统计结果
        self.result.issues = self.issues
        self.result.total_issues = len(self.issues)

        for issue in self.issues:
            severity = issue.severity.value
            self.result.issues_by_severity[severity] = (
                self.result.issues_by_severity.get(severity, 0) + 1
            )
            self.result.issues_by_type[issue.issue_type] = (
                self.result.issues_by_type.get(issue.issue_type, 0) + 1
            )
            self.result.issues_by_container[issue.container_type] = (
                self.result.issues_by_container.get(issue.container_type, 0) + 1
            )
            self.result.issues_by_method[issue.method_name] = (
                self.result.issues_by_method.get(issue.method_name, 0) + 1
            )

        self._print_summary()
        return self.result

    def _analyze_file(self, file_path: Path):
        """分析单个 Kotlin 文件"""
        try:
            content = file_path.read_text(encoding="utf-8")
        except (UnicodeDecodeError, IOError) as e:
            if self.verbose:
                print(f"⚠️  Skip {file_path}: {e}")
            return

        # 检测容器类型
        container_info = self._detect_container_type(content, file_path)
        if not container_info:
            return

        class_name, container_type = container_info

        if self.verbose:
            print(f"📱 Analyzing {class_name} ({container_type}) in {file_path.name}")

        # 检测生命周期方法中的危险操作
        lifecycle_methods = self._find_lifecycle_methods(content)

        for method_name, method_body, line_numbers in lifecycle_methods:
            risky_ops = self._detect_risky_operations(
                method_body,
                method_name,
                content,
                file_path,
                line_numbers,
                container_type,
                class_name,
            )

            for op in risky_ops:
                self.issues.append(op)

        # 检测 Compose 特定的危险模式
        if "@Composable" in content:
            compose_issues = self._detect_compose_patterns(
                content, file_path, class_name
            )
            for issue in compose_issues:
                self.issues.append(issue)

    def _detect_container_type(
        self, content: str, file_path: Path
    ) -> Optional[Tuple[str, str]]:
        """检测容器类型"""
        lines = content.split("\n")

        for i, line in enumerate(lines):
            class_match = re.search(r"class\s+(\w+)", line)
            if class_match:
                class_name = class_match.group(1)

                for container_type, info in self.CONTAINER_TYPES.items():
                    # 检查注解
                    if any(ann in line for ann in info.get("annotations", [])):
                        return (class_name, container_type)

                    # 检查父类
                    superclass_match = re.search(r"\s*:\s*(\w+)", line)
                    if superclass_match:
                        superclass = superclass_match.group(1)
                        if superclass in info.get("superclasses", []):
                            return (class_name, container_type)

        return None

    def _find_lifecycle_methods(self, content: str) -> List[Tuple[str, str, List[int]]]:
        """查找所有生命周期方法"""
        methods = []
        lines = content.split("\n")

        # 收集所有要检测的方法名
        all_methods = (
            self.LIFECYCLE_METHODS["CRITICAL"]
            + self.LIFECYCLE_METHODS["IMPORTANT"]
            + self.LIFECYCLE_METHODS["TRANSITIONAL"]
        )

        for i, line in enumerate(lines):
            for lifecycle in all_methods:
                if re.match(
                    rf"\s*(private|public|protected|override)?\s*fun\s+{lifecycle}\s*\(",
                    line,
                ):
                    method_start = i
                    brace_count = 0
                    method_body = []

                    for j in range(i, len(lines)):
                        brace_count += lines[j].count("{") - lines[j].count("}")
                        method_body.append(lines[j])

                        if brace_count == 0 and j > i:
                            break

                    method_name = re.search(rf"fun\s+({lifecycle})\s*\(", lines[i])
                    if method_name:
                        methods.append(
                            (
                                method_name.group(1),
                                "\n".join(method_body),
                                list(range(i + 1, min(j + 1, len(lines)))),
                            )
                        )
                    break

        return methods

    def _detect_risky_operations(
        self,
        method_body: str,
        method_name: str,
        full_content: str,
        file_path: Path,
        line_numbers: List[int],
        container_type: str,
        class_name: str,
    ) -> List[SizeChangeIssue]:
        """检测方法体中的危险操作"""
        issues = []

        # 确定方法风险等级
        is_critical = method_name in self.LIFECYCLE_METHODS["CRITICAL"]
        is_important = method_name in self.LIFECYCLE_METHODS["IMPORTANT"]

        for op_type, op_info in self.RISKY_OPERATIONS.items():
            base_severity = op_info["default_severity"]

            for pattern_info in op_info["patterns"]:
                pattern = pattern_info["pattern"]
                triggered_pattern = pattern_info["trigger"]
                severity_modifier = pattern_info.get("severity_modifier", 1.0)

                matches = list(re.finditer(pattern, method_body, re.IGNORECASE))

                # 根据方法类型调整严重性
                severity = base_severity
                if is_critical:
                    if severity_modifier > 1.0:
                        severity = (
                            Severity.CRITICAL
                            if severity_modifier >= 2.5
                            else Severity.HIGH
                        )
                    else:
                        severity = Severity.HIGH
                elif is_important:
                    severity = Severity.MEDIUM

                for match in matches:
                    match_line = self._find_line_number(match.start(), full_content)

                    # 提取代码片段
                    start_pos = max(0, match.start() - 30)
                    end_pos = min(len(full_content), match.end() + 50)
                    code_snippet = full_content[start_pos:end_pos].strip()
                    code_snippet = code_snippet.replace("\n", " ")

                    if len(code_snippet) > 300:
                        code_snippet = code_snippet[:300] + "..."

                    issue = SizeChangeIssue(
                        file_path=str(file_path),
                        class_name=class_name,
                        container_type=container_type,
                        method_name=method_name,
                        line_number=match_line + 1,
                        code_snippet=code_snippet,
                        severity=severity,
                        issue_type=op_type,
                        triggered_pattern=triggered_pattern,
                        description=op_info["description"],
                        impact_analysis=op_info["impact_analysis"],
                        suggestion=op_info["suggestion"],
                        code_example_bad=op_info["code_example_bad"],
                        code_example_good=op_info["code_example_good"],
                        reference_link=op_info["reference_link"],
                    )

                    issues.append(issue)

                    if self.verbose:
                        icon = (
                            "🔴"
                            if severity == Severity.CRITICAL
                            else (
                                "🔴"
                                if severity == Severity.HIGH
                                else ("🟡" if severity == Severity.MEDIUM else "🟢")
                            )
                        )
                        print(
                            f"  {icon} [{severity.value}] {op_type} at line {match_line + 1}"
                        )

        return issues

    def _find_line_number(self, position: int, content: str) -> int:
        """根据位置找到行号"""
        return content[:position].count("\n")

    def _detect_compose_patterns(
        self, content: str, file_path: Path, class_name: str
    ) -> List[SizeChangeIssue]:
        """检测 Compose 中的危险模式"""
        issues = []
        lines = content.split("\n")

        for i, line in enumerate(lines):
            for pattern, info in self.COMPOSE_RISKY_PATTERNS:
                if re.search(pattern, line):
                    issue = SizeChangeIssue(
                        file_path=str(file_path),
                        class_name=class_name,
                        container_type="Composable",
                        method_name=self._find_composable_method(lines, i),
                        line_number=i + 1,
                        code_snippet=line.strip(),
                        severity=info["severity"],
                        issue_type="compose_pattern",
                        triggered_pattern=info["trigger"],
                        description=info["description"],
                        impact_analysis=info["impact"],
                        suggestion=info["suggestion"],
                        code_example_bad=info["bad_example"],
                        code_example_good=info["good_example"],
                        reference_link=info["link"],
                    )
                    issues.append(issue)

        return issues

    def _find_composable_method(self, lines: List[str], current_line: int) -> str:
        """找到当前行所属的 Composable 方法"""
        for i in range(current_line, -1, -1):
            if "@Composable" in lines[i] or "fun " in lines[i]:
                match = re.search(r"fun\s+(\w+)", lines[i])
                if match:
                    return match.group(1)
        return "unknown"

    def _get_severity_icon(self, severity: str) -> str:
        """获取严重性图标"""
        icons = {
            "critical": "🔴🔴",
            "high": "🔴",
            "medium": "🟡",
            "low": "🟢",
        }
        return icons.get(severity, "⚪")

    def _print_summary(self):
        """打印分析结果摘要"""
        print("\n" + "=" * 70)
        print("📊 ANALYSIS SUMMARY")
        print("=" * 70)
        print(f"📁 Files analyzed: {self.result.total_files}")
        print(f"⚠️  Total issues found: {self.result.total_issues}")
        print()

        if self.result.issues_by_severity:
            print("By Severity:")
            for severity, count in sorted(
                self.result.issues_by_severity.items(),
                key=lambda x: ["critical", "high", "medium", "low"].index(x[0]),
            ):
                icon = self._get_severity_icon(severity)
                print(f"  {icon} {severity.upper()}: {count}")
            print()

        if self.result.issues_by_type:
            print("By Issue Type:")
            for issue_type, count in sorted(
                self.result.issues_by_type.items(), key=lambda x: -x[1]
            ):
                print(f"  • {issue_type}: {count}")
            print()

        if self.result.issues_by_container:
            print("By Container Type:")
            for container, count in sorted(
                self.result.issues_by_container.items(), key=lambda x: -x[1]
            ):
                print(f"  • {container}: {count}")
            print()

        # 打印严重问题
        critical_issues = [i for i in self.issues if i.severity == Severity.CRITICAL]
        high_issues = [i for i in self.issues if i.severity == Severity.HIGH]

        all_important = critical_issues + high_issues

        if all_important:
            print(f"⚠️  ISSUES REQUIRING ATTENTION ({len(all_important)}):")
            print("=" * 70)

            for idx, issue in enumerate(all_important[:15], 1):
                self._print_issue_detail(issue, idx)

            if len(all_important) > 15:
                print(f"\n... and {len(all_important) - 15} more issues")
        else:
            print("✅ No critical issues found!")
            print("🎉 Your code looks good!")

    def _print_issue_detail(self, issue: SizeChangeIssue, idx: int):
        """打印单个问题的详细信息"""
        print(f"\n{'─' * 70}")
        print(
            f"{idx}. {self._get_severity_icon(issue.severity.value)} [{issue.severity.value.upper()}] "
            f"{issue.container_type}.{issue.method_name}()"
        )
        print(f"{'─' * 70}")
        print(f"📍 位置: {issue.file_path.split('/')[-1]}:{issue.line_number}")
        print(f"📝 类型: {issue.issue_type}")
        print(f"🔍 触发: {issue.triggered_pattern}")
        print(f"\n💻 代码:")
        print(f"   {issue.code_snippet}")
        print(f"\n⚠️  问题描述:")
        print(issue.description)
        print(f"\n📉 影响分析:")
        for line in issue.impact_analysis.strip().split("\n"):
            if line.strip():
                print(f"   {line.strip()}")
        print(f"\n✅ 修复建议:")
        print(f"   错误示例:")
        for line in issue.code_example_bad.strip().split("\n"):
            if line.strip():
                print(f"   {line}")
        print(f"\n   正确做法:")
        for line in issue.code_example_good.strip().split("\n"):
            if line.strip():
                print(f"   {line}")
        print(f"\n📚 参考: {issue.reference_link}")

    def export_report(self, output_path: str, format: str = "json"):
        """导出分析报告"""
        report = {
            "summary": {
                "total_files": self.result.total_files,
                "total_issues": self.result.total_issues,
                "issues_by_severity": self.result.issues_by_severity,
                "issues_by_type": self.result.issues_by_type,
                "issues_by_container": self.result.issues_by_container,
                "issues_by_method": self.result.issues_by_method,
            },
            "issues": [asdict(issue) for issue in self.issues],
        }

        if format == "json":
            with open(output_path, "w", encoding="utf-8") as f:
                json.dump(report, f, indent=2, ensure_ascii=False)
            print(f"\n📄 JSON report saved to: {output_path}")
        elif format == "md":
            self._export_markdown(report, output_path)
        else:
            print(f"⚠️  Unsupported format: {format}")

    def _export_markdown(self, report: dict, output_path: str):
        """导出 Markdown 格式报告"""
        with open(output_path, "w", encoding="utf-8") as f:
            f.write("# 🔍 Android Container Size Change Analysis Report\n\n")

            f.write("## 📊 Summary\n\n")
            f.write(f"- **Files analyzed**: {report['summary']['total_files']}\n")
            f.write(f"- **Total issues**: {report['summary']['total_issues']}\n\n")

            f.write("### By Severity\n\n")
            for severity, count in report["summary"]["issues_by_severity"].items():
                icon = self._get_severity_icon(severity)
                f.write(f"- {icon} **{severity.upper()}**: {count}\n")

            f.write("\n### By Type\n\n")
            for issue_type, count in report["summary"]["issues_by_type"].items():
                f.write(f"- `{issue_type}`: {count}\n")

            f.write("\n---\n\n")

            f.write("## ⚠️ Issues Detail\n\n")

            for idx, issue in enumerate(report["issues"], 1):
                f.write(
                    f"### {idx}. [{issue['severity'].upper()}] {issue['class_name']}.{issue['method_name']}()\n\n"
                )
                f.write(f"**File**: `{issue['file_path']}:{issue['line_number']}`\n\n")
                f.write(f"**Type**: `{issue['issue_type']}`\n\n")
                f.write(f"**Trigger**: {issue['triggered_pattern']}\n\n")
                f.write(f"**Description**: {issue['description']}\n\n")
                f.write(f"**Impact**:\n{issue['impact_analysis']}\n\n")
                f.write(f"**Code**:\n```kotlin\n{issue['code_snippet']}\n```\n\n")
                f.write(
                    f"**Bad Example**:\n```kotlin\n{issue['code_example_bad']}\n```\n\n"
                )
                f.write(
                    f"**Good Example**:\n```kotlin\n{issue['code_example_good']}\n```\n\n"
                )
                f.write(f"**Reference**: {issue['reference_link']}\n\n")
                f.write("---\n\n")

        print(f"📄 Markdown report saved to: {output_path}")


def main():
    parser = argparse.ArgumentParser(
        description="Detect size change issues in Android containers during lifecycle",
        formatter_class=argparse.RawDescriptionHelpFormatter,
        epilog="""
Examples:
  %(prog)s /path/to/android/project
  %(prog)s /path/to/android/project -o report.md --format md
  %(prog)s /path/to/android/project -v

Risk Levels:
  🔴🔴 CRITICAL - Must fix immediately
  🔴 HIGH      - Should fix
  🟡 MEDIUM    - Consider fixing
  🟢 LOW       - Optional optimization
        """,
    )

    parser.add_argument(
        "project_path",
        nargs="?",
        default=".",
        help="Path to Android project (default: current directory)",
    )

    parser.add_argument(
        "-o",
        "--output",
        dest="output",
        help="Output file for report (json or md format)",
    )

    parser.add_argument(
        "-f",
        "--format",
        dest="format",
        choices=["json", "md"],
        default="md",
        help="Output format (default: md)",
    )

    parser.add_argument(
        "-v", "--verbose", action="store_true", help="Enable verbose output"
    )

    args = parser.parse_args()

    project_path = Path(args.project_path)
    if not project_path.exists():
        print(f"❌ Error: Path does not exist: {project_path}")
        sys.exit(1)

    if not project_path.is_dir():
        print(f"❌ Error: Path is not a directory: {project_path}")
        sys.exit(1)

    detector = AndroidSizeChangeDetector(args.project_path, verbose=args.verbose)
    result = detector.run()

    if args.output:
        detector.export_report(args.output, format=args.format)

    # Exit codes
    critical_count = result.issues_by_severity.get("critical", 0)
    high_count = result.issues_by_severity.get("high", 0)

    if critical_count > 0:
        print(f"\n🚨 Found {critical_count} CRITICAL issues that MUST be fixed!")
        sys.exit(2)
    elif high_count > 0:
        print(f"\n⚠️  Found {high_count} HIGH severity issues to review.")
        sys.exit(1)

    print("\n✅ Code review passed!")
    sys.exit(0)


if __name__ == "__main__":
    main()
