#!/usr/bin/env python3
"""
Android Compose Performance & Recomposition Analyzer
检测 Jetpack Compose 性能问题、不必要的重组、状态管理问题
"""

import os
import re
from dataclasses import dataclass, field
from enum import Enum
from pathlib import Path
from typing import Dict, List, Optional, Set


class Severity(Enum):
    HIGH = "🔴 HIGH"
    MEDIUM = "🟡 MEDIUM"
    LOW = "🟢 LOW"
    INFO = "ℹ️ INFO"


@dataclass
class Issue:
    file: str
    line: int
    severity: Severity
    category: str
    title: str
    description: str
    code_snippet: str
    suggestion: str
    column: int = 0


@dataclass
class ComposeFunction:
    name: str
    file: str
    line: int
    has_params: bool
    params: List[str]
    return_type: str
    is_composable: bool
    has_stable_annotations: bool
    body_lines: int


class ComposePerformanceAnalyzer:
    """Compose 性能与重组分析器"""

    def __init__(self, base_path: str):
        self.base_path = Path(base_path)
        self.issues: List[Issue] = []
        self.compose_functions: List[ComposeFunction] = []
        self.stats = {
            "total_kotlin_files": 0,
            "total_composable_funcs": 0,
            "total_issues": 0,
            "by_severity": {s: 0 for s in Severity},
            "by_category": {},
        }

        # Compose 性能检测规则
        self.rules = self._init_rules()

    def _init_rules(self) -> Dict:
        return {
            # ==================== 高风险规则 ====================
            "unstable_params": {
                "severity": Severity.HIGH,
                "category": "Recomposition",
                "title": "Composable with unstable parameters",
                "description": "函数参数未使用 @Stable/@Immutable 注解，可能导致不必要的重组",
                "pattern": r"@Composable\s*\n\s*(?:private|public|internal)?\s*(?:inline)?\s*fun\s+(\w+)\s*\(([^)]*)\)",
                "suggestion": "对复杂类型参数添加 @Stable 或 @Immutable 注解，或将参数改为 val 不可变类型",
                "check": self._check_unstable_params,
            },
            "mutable_state_in_composable": {
                "severity": Severity.HIGH,
                "category": "State Management",
                "title": "Mutable state created inside Composable",
                "description": "在 Composable 中直接创建 mutableStateOf 会导致每次重组时重建状态",
                "pattern": r"mutableStateOf\s*\(",
                "suggestion": "使用 remember { mutableStateOf(...) } 包裹，或将状态提升到 ViewModel",
                "check": self._check_unwrapped_state_creation,
            },
            "key_missing_in_lazy_list": {
                "severity": Severity.HIGH,
                "category": "Performance",
                "title": "LazyList items without key parameter",
                "description": "LazyColumn/LazyRow 的 items 缺少 key 参数，导致重组时无法正确复用",
                "pattern": r"(?:LazyColumn|LazyRow|LazyListScope)\s*\.[\s]*items\s*\(",
                "suggestion": "添加 key = item.id 参数: items(items, key = { it.id }) { ... }",
                "check": self._check_lazy_list_keys,
            },
            "heavy_computation_in_composable": {
                "severity": Severity.HIGH,
                "category": "Performance",
                "title": "Heavy computation in Composable body",
                "description": "Composable 函数体重包含耗时计算，会阻塞 UI 渲染",
                "pattern": r"\.(\w+)\s*\([^)]*\{[^}]*\)",
                "suggestion": "使用 remember { compute() } 或将计算移至 ViewModel/Repository",
                "check": self._check_heavy_computation,
            },
            # ==================== 中风险规则 ====================
            "remember_missing_with_state": {
                "severity": Severity.MEDIUM,
                "category": "State Management",
                "title": "State without remember in Composable",
                "description": "mutableStateOf 未被 remember 包裹，状态会在重组时丢失",
                "pattern": r"mutableStateOf\s*\([^)]*\)",
                "suggestion": "使用 remember { mutableStateOf(initialValue) }",
                "check": self._check_state_without_remember,
            },
            "derived_state_not_remembered": {
                "severity": Severity.MEDIUM,
                "category": "Performance",
                "title": "Derived state calculated without remember",
                "description": "派生状态计算未使用 remember，每次重组都会重新计算",
                "pattern": r"derivedStateOf\s*\{",
                "suggestion": "使用 remember { derivedStateOf { ... } } 缓存计算结果",
                "check": self._check_derived_state_remember,
            },
            "modifier_order_wrong": {
                "severity": Severity.MEDIUM,
                "category": "Performance",
                "title": "Modifier ordering may affect performance",
                "description": "Modifier 顺序影响测量/布局/绘制性能，建议按优化顺序排列",
                "pattern": r"\.(\w+)(?:Modifier)?\s*\(",
                "suggestion": "推荐顺序: size -> padding/border -> graphics -> semantics -> clickable",
                "check": self._check_modifier_order,
            },
            "lambda_in_list_creation": {
                "severity": Severity.MEDIUM,
                "category": "Recomposition",
                "title": "Lambda captured in list creation",
                "description": "在 items 回调中创建列表会导致闭包捕获问题",
                "pattern": r"items\s*\(\s*\w+\s*\.\s*map\s*\(",
                "suggestion": "预先计算列表并使用 remember 缓存: val items = remember(data) { data.map { ... } }",
                "check": self._check_lambda_in_list,
            },
            "collect_as_state_without_lifecycle": {
                "severity": Severity.MEDIUM,
                "category": "Lifecycle",
                "title": "collectAsState without lifecycle awareness",
                "description": "collectAsState 默认在 STARTED 状态收集，可能导致内存泄漏",
                "pattern": r"\.collectAsState\s*\(\s*\)",
                "suggestion": "使用 collectAsStateWithLifecycle 在 RESUMED 状态收集",
                "check": self._check_collect_as_state_lifecycle,
            },
            "side_effect_without_LaunchedEffect": {
                "severity": Severity.MEDIUM,
                "category": "Side Effects",
                "title": "Side effects outside LaunchedEffect",
                "description": "副作用代码不在 LaunchedEffect 中，可能在每次重组时执行",
                "pattern": r"(?:Log\\.|println|print|Toast\\.|Context\\.)",
                "suggestion": "使用 LaunchedEffect 包裹副作用代码，或使用 rememberCoroutineScope",
                "check": self._check_side_effects,
            },
            # ==================== 低风险规则 ====================
            "unnecessary_alpha": {
                "severity": Severity.LOW,
                "category": "Performance",
                "title": "Unnecessary alpha(1.0) modifier",
                "description": "alpha(1.0) 是默认值，添加后会影响渲染性能",
                "pattern": r"alpha\s*\(\s*1\\.0\s*\)",
                "suggestion": "移除 alpha(1.0) 修饰符",
                "check": self._check_unnecessary_alpha,
            },
            "box_with_constraints_hardcoded": {
                "severity": Severity.LOW,
                "category": "Responsive Design",
                "title": "Hardcoded constraints in BoxWithConstraints",
                "description": "BoxWithConstraints 中使用硬编码约束影响响应式设计",
                "pattern": r"BoxWithConstraints\s*\{[^}]*(?:maxWidth|maxHeight)\s*=\s*\d+(\.\d+)?",
                "suggestion": "使用相对约束如 fillMaxSize() 或响应式布局",
                "check": self._check_box_constraints,
            },
            "string_resource_hardcoded": {
                "severity": Severity.LOW,
                "category": "Internationalization",
                "title": "Hardcoded string in UI",
                "description": "硬编码字符串影响多语言支持",
                "pattern": r"(?:Text|Button)\s*\([^)]*(?:\"[^\"]{3,}\"|'[^\"']{3,}')",
                "suggestion": "使用 stringResource(R.string.xxx) 引用字符串资源",
                "check": self._check_hardcoded_strings,
            },
            "mutable_state_of_default": {
                "severity": Severity.LOW,
                "category": "State Management",
                "title": "mutableStateOf with default value",
                "description": "使用 mutableStateOf() 默认值，推荐显式指定初始值",
                "pattern": r"mutableStateOf\s*\(\s*\)",
                "suggestion": "使用 mutableStateOf(initialValue) 明确初始状态",
                "check": self._check_state_default_value,
            },
            # ==================== 信息性规则 ====================
            "good_practice_compose_annotation": {
                "severity": Severity.INFO,
                "category": "Best Practice",
                "title": "Good: @Immutable annotation used",
                "description": "正确使用 @Immutable 注解有助于 Compose 优化",
                "pattern": r"@Immutable",
                "suggestion": "继续保持良好的注解习惯",
                "check": None,
            },
            "good_practice_remember_saveable": {
                "severity": Severity.INFO,
                "category": "Best Practice",
                "title": "Good: rememberSaveable for configuration changes",
                "description": "使用 rememberSaveable 可以在配置更改时保存状态",
                "pattern": r"rememberSaveable",
                "suggestion": "适合用于需要在配置更改时保持的状态",
                "check": None,
            },
        }

    def _check_unstable_params(
        self, content: str, line_no: int, match, file_path: str
    ) -> List[Issue]:
        """检查 Composable 函数的不稳定参数"""
        issues = []
        composable_name = match.group(1)
        params_str = match.group(2)

        # 检查是否有未注解的复杂类型参数
        unstable_types = ["List<", "Map<", "Set<", "data class", "interface"]
        unstable_params = []

        for param_match in re.finditer(r"(\w+)\s*:\s*([\w\[\]<>,\s]+)", params_str):
            param_name = param_match.group(1)
            param_type = param_match.group(2)

            for unstable_type in unstable_types:
                if unstable_type in param_type and "Mutable" not in param_type:
                    unstable_params.append(f"{param_name}: {param_type}")
                    break

        if unstable_params:
            issues.append(
                Issue(
                    file=str(file_path),
                    line=line_no,
                    severity=Severity.HIGH,
                    category="Recomposition",
                    title="Composable with unstable parameters",
                    description=f"函数 {composable_name} 的参数可能不稳定: {', '.join(unstable_params)}",
                    code_snippet=f"fun {composable_name}({params_str})",
                    suggestion="对复杂类型参数添加 @Stable 或 @Immutable 注解，或将参数改为 val 不可变类型",
                )
            )

        return issues

    def _check_unwrapped_state_creation(
        self, content: str, line_no: int, match, file_path: str
    ) -> List[Issue]:
        """检查未包裹的 mutableStateOf 创建"""
        issues = []

        # 向前查找是否在 remember 或 rememberSaveable 中
        context_start = max(0, content.rfind("@Composable", 0, match.start()))
        context_end = min(len(content), match.end() + 200)
        context = content[context_start:context_end]

        if "remember" not in context:
            issues.append(
                Issue(
                    file=str(file_path),
                    line=line_no,
                    severity=Severity.HIGH,
                    category="State Management",
                    title="Mutable state created inside Composable",
                    description="mutableStateOf 未被 remember 包裹，状态会在重组时丢失",
                    code_snippet=content[match.start() : match.end() + 50].strip(),
                    suggestion="使用 remember { mutableStateOf(initialValue) } 包裹状态",
                )
            )

        return issues

    def _check_lazy_list_keys(
        self, content: str, line_no: int, match, file_path: str
    ) -> List[Issue]:
        """检查 LazyList items 是否缺少 key"""
        issues = []

        # 查找完整的 items 调用
        items_pattern = r"items\s*\(\s*([^)]+?)\s*(?:,\s*key\s*=\s*\{[^}]+\})?"
        items_match = re.search(
            items_pattern, content[match.start() : match.end() + 300]
        )

        if items_match and "key" not in items_match.group(0):
            issues.append(
                Issue(
                    file=str(file_path),
                    line=line_no,
                    severity=Severity.HIGH,
                    category="Performance",
                    title="LazyList items without key parameter",
                    description="items 调用缺少 key 参数，会影响重组性能",
                    code_snippet=content[match.start() : match.end() + 100].strip()[
                        :100
                    ],
                    suggestion="添加 key 参数: items(items, key = { it.id }) { item -> ... }",
                )
            )

        return issues

    def _check_heavy_computation(
        self, content: str, line_no: int, match, file_path: str
    ) -> List[Issue]:
        """检查Composable中的耗时计算"""
        issues = []

        # 检查是否有排序、过滤、映射等耗时操作
        heavy_ops = [
            ".sorted()",
            ".sortedBy()",
            ".filter()",
            ".map()",
            ".flatMap()",
            ".groupBy()",
        ]
        code_context = content[match.start() : match.end() + 150]

        for op in heavy_ops:
            if (
                op in code_context
                and "remember"
                not in code_context[
                    : match.start() - content.rfind("\n", 0, match.start())
                ]
            ):
                issues.append(
                    Issue(
                        file=str(file_path),
                        line=line_no,
                        severity=Severity.HIGH,
                        category="Performance",
                        title="Heavy computation in Composable body",
                        description=f"Composable 中包含 {op} 等耗时操作",
                        code_snippet=code_context.strip()[:80],
                        suggestion="使用 remember { data.sorted() } 或将计算移至 ViewModel",
                    )
                )
                break

        return issues

    def _check_state_without_remember(
        self, content: str, line_no: int, match, file_path: str
    ) -> List[Issue]:
        """检查未被 remember 包裹的状态"""
        issues = []

        # 向前查找上下文
        context_start = max(0, match.start() - 300)
        context = content[context_start : match.start()]

        # 检查是否在 remember 块中
        if "remember" not in context and "rememberSaveable" not in context:
            # 进一步检查是否在 Composable 中
            composable_context_start = content.rfind("@Composable", 0, match.start())
            if composable_context_start != -1:
                issues.append(
                    Issue(
                        file=str(file_path),
                        line=line_no,
                        severity=Severity.MEDIUM,
                        category="State Management",
                        title="State without remember in Composable",
                        description="mutableStateOf 未被 remember 包裹，状态会在重组时丢失",
                        code_snippet=content[match.start() : match.end() + 30].strip(),
                        suggestion="使用 remember { mutableStateOf(initialValue) }",
                    )
                )

        return issues

    def _check_derived_state_remember(
        self, content: str, line_no: int, match, file_path: str
    ) -> List[Issue]:
        """检查 derivedState 是否被 remember 包裹"""
        issues = []

        # 向前查找上下文
        context_start = max(0, match.start() - 200)
        context = content[context_start : match.start()]

        if "remember" not in context:
            issues.append(
                Issue(
                    file=str(file_path),
                    line=line_no,
                    severity=Severity.MEDIUM,
                    category="Performance",
                    title="Derived state calculated without remember",
                    description="derivedStateOf 未被 remember 包裹，每次重组都会重新计算",
                    code_snippet=content[match.start() : match.end() + 100].strip()[
                        :80
                    ],
                    suggestion="使用 remember { derivedStateOf { ... } }",
                )
            )

        return issues

    def _check_modifier_order(
        self, content: str, line_no: int, match, file_path: str
    ) -> List[Issue]:
        """检查 Modifier 顺序"""
        issues = []

        # 获取完整的 Modifier 链
        modifier_pattern = r"(\.(?:size|width|height|padding|border|background|clickable|alpha|graphicsLayer)[^)]*\))"
        modifier_matches = list(
            re.finditer(modifier_pattern, content[match.start() : match.end() + 200])
        )

        if len(modifier_matches) >= 2:
            # 检查顺序是否合理 (size 应该在前)
            first_modifier = modifier_matches[0].group(1) if modifier_matches else ""
            if (
                "size" in first_modifier
                or "width" in first_modifier
                or "height" in first_modifier
            ):
                issues.append(
                    Issue(
                        file=str(file_path),
                        line=line_no,
                        severity=Severity.MEDIUM,
                        category="Performance",
                        title="Modifier ordering may affect performance",
                        description="Modifier 顺序影响测量/布局/绘制性能",
                        code_snippet=content[match.start() : match.end() + 100].strip()[
                            :80
                        ],
                        suggestion="推荐顺序: size -> padding/border -> graphics -> semantics -> clickable",
                    )
                )

        return issues

    def _check_lambda_in_list(
        self, content: str, line_no: int, match, file_path: str
    ) -> List[Issue]:
        """检查列表创建中的 lambda"""
        issues = []

        # 检查 map 是否在 remember 中
        map_start = max(0, match.start() - 200)
        context = content[map_start : match.start()]

        if "remember" not in context:
            issues.append(
                Issue(
                    file=str(file_path),
                    line=line_no,
                    severity=Severity.MEDIUM,
                    category="Recomposition",
                    title="Lambda captured in list creation",
                    description="在 items 回调中动态创建列表可能导致闭包捕获问题",
                    code_snippet=content[match.start() : match.end() + 80].strip()[:80],
                    suggestion="预先计算列表: val items = remember(data) { data.map { ... } }",
                )
            )

        return issues

    def _check_collect_as_state_lifecycle(
        self, content: str, line_no: int, match, file_path: str
    ) -> List[Issue]:
        """检查 collectAsState 是否考虑生命周期"""
        issues = []

        # 检查是否使用了 collectAsStateWithLifecycle
        code_context = content[match.start() : match.end() + 50]

        if (
            "collectAsState(" in code_context
            and "collectAsStateWithLifecycle" not in code_context
        ):
            issues.append(
                Issue(
                    file=str(file_path),
                    line=line_no,
                    severity=Severity.MEDIUM,
                    category="Lifecycle",
                    title="collectAsState without lifecycle awareness",
                    description="collectAsState 默认在 STARTED 状态收集，可能导致内存泄漏",
                    code_snippet=code_context.strip(),
                    suggestion="使用 collectAsStateWithLifecycle 在 RESUMED 状态收集",
                )
            )

        return issues

    def _check_side_effects(
        self, content: str, line_no: int, match, file_path: str
    ) -> List[Issue]:
        """检查副作用代码"""
        issues = []

        # 检查是否在 LaunchedEffect 或 DisposableEffect 中
        effect_start = max(0, match.start() - 500)
        context = content[effect_start : match.start()]

        if (
            "LaunchedEffect" not in context
            and "DisposableEffect" not in context
            and "SideEffect" not in context
        ):
            issues.append(
                Issue(
                    file=str(file_path),
                    line=line_no,
                    severity=Severity.MEDIUM,
                    category="Side Effects",
                    title="Side effects outside effect handlers",
                    description="副作用代码不在 effect handler 中，可能在每次重组时执行",
                    code_snippet=content[match.start() : match.end() + 30].strip(),
                    suggestion="使用 LaunchedEffect/DisposableEffect/SideEffect 包裹副作用",
                )
            )

        return issues

    def _check_unnecessary_alpha(
        self, content: str, line_no: int, match, file_path: str
    ) -> List[Issue]:
        """检查不必要的 alpha(1.0)"""
        issues = []

        # 检查 alpha(1.0) 或 alpha(1f)
        code_context = content[match.start() : match.end() + 20]

        if (
            "alpha(1.0)" in code_context
            or "alpha(1f)" in code_context
            or "alpha(1F)" in code_context
        ):
            issues.append(
                Issue(
                    file=str(file_path),
                    line=line_no,
                    severity=Severity.LOW,
                    category="Performance",
                    title="Unnecessary alpha(1.0) modifier",
                    description="alpha(1.0) 是默认值，添加后会影响渲染性能",
                    code_snippet=code_context.strip(),
                    suggestion="移除 alpha(1.0) 修饰符",
                )
            )

        return issues

    def _check_box_constraints(
        self, content: str, line_no: int, match, file_path: str
    ) -> List[Issue]:
        """检查 BoxWithConstraints 中的硬编码约束"""
        issues = []

        # 检查是否有硬编码的 maxWidth/maxHeight
        code_context = content[match.start() : match.end() + 150]

        if re.search(
            r"maxWidth\s*=\s*\d+(\.\d+)?\s*(\.dp)?", code_context
        ) or re.search(r"maxHeight\s*=\s*\d+(\.\d+)?\s*(\.dp)?", code_context):
            issues.append(
                Issue(
                    file=str(file_path),
                    line=line_no,
                    severity=Severity.LOW,
                    category="Responsive Design",
                    title="Hardcoded constraints in BoxWithConstraints",
                    description="BoxWithConstraints 中使用硬编码约束影响响应式设计",
                    code_snippet=code_context.strip()[:80],
                    suggestion="使用相对约束如 fillMaxSize() 或响应式布局",
                )
            )

        return issues

    def _check_hardcoded_strings(
        self, content: str, line_no: int, match, file_path: str
    ) -> List[Issue]:
        """检查硬编码字符串"""
        issues = []

        # 检查 Text 或 Button 中的硬编码字符串
        text_pattern = r"(?:Text|Button)\s*\([^)]*\"([^\"]{3,})\""
        text_match = re.search(text_pattern, content[match.start() : match.end() + 200])

        if text_match:
            string_content = text_match.group(1)
            # 排除已知的常量引用
            if (
                not string_content.startswith("${")
                and "stringResource" not in content[match.start() : match.end() + 200]
            ):
                issues.append(
                    Issue(
                        file=str(file_path),
                        line=line_no,
                        severity=Severity.LOW,
                        category="Internationalization",
                        title="Hardcoded string in UI",
                        description=f'硬编码字符串: "{string_content}"',
                        code_snippet=content[match.start() : match.end() + 50].strip(),
                        suggestion="使用 stringResource(R.string.xxx) 引用字符串资源",
                    )
                )

        return issues

    def _check_state_default_value(
        self, content: str, line_no: int, match, file_path: str
    ) -> List[Issue]:
        """检查 mutableStateOf 是否指定默认值"""
        issues = []

        code_snippet = content[match.start() : match.end() + 5]
        if code_snippet == "mutableStateOf()":
            issues.append(
                Issue(
                    file=str(file_path),
                    line=line_no,
                    severity=Severity.LOW,
                    category="State Management",
                    title="mutableStateOf with no default value",
                    description="mutableStateOf() 未指定初始值",
                    code_snippet=code_snippet,
                    suggestion="使用 mutableStateOf(initialValue) 明确初始状态",
                )
            )

        return issues

    def analyze_file(self, file_path: Path) -> None:
        """分析单个 Kotlin 文件"""
        try:
            with open(file_path, "r", encoding="utf-8") as f:
                content = f.read()
        except (UnicodeDecodeError, FileNotFoundError):
            return

        self.stats["total_kotlin_files"] += 1

        # 提取所有 @Composable 函数
        composable_pattern = r"@Composable\s*\n\s*(?:private|public|internal)?\s*(?:inline)?\s*fun\s+(\w+)\s*\(([^)]*)\)\s*(?::\s*[\w\?<>]+)?"
        for match in re.finditer(composable_pattern, content):
            func_name = match.group(1)
            params_str = match.group(2)

            # 提取参数列表
            params = []
            for param_match in re.finditer(r"(\w+)\s*:\s*[\w\[\]<>,\s?]+", params_str):
                params.append(param_match.group(1))

            line_no = content[: match.start()].count("\n") + 1

            # 检查是否有 @Stable/@Immutable 注解
            has_stable = (
                "@Stable" in content[max(0, match.start() - 200) : match.start()]
                or "@Immutable" in content[max(0, match.start() - 200) : match.start()]
            )

            self.compose_functions.append(
                ComposeFunction(
                    name=func_name,
                    file=str(file_path),
                    line=line_no,
                    has_params=len(params) > 0,
                    params=params,
                    return_type="Unit",
                    is_composable=True,
                    has_stable_annotations=has_stable,
                    body_lines=0,
                )
            )

        self.stats["total_composable_funcs"] = len(self.compose_functions)

        # 应用检测规则
        for rule_name, rule in self.rules.items():
            if rule["check"] is None:
                # 只做模式匹配
                pattern = rule["pattern"]
                for match in re.finditer(pattern, content, re.MULTILINE):
                    line_no = content[: match.start()].count("\n") + 1
                    self.issues.append(
                        Issue(
                            file=str(file_path),
                            line=line_no,
                            severity=rule["severity"],
                            category=rule["category"],
                            title=rule["title"],
                            description=rule["description"],
                            code_snippet=content[
                                match.start() : match.end() + 50
                            ].strip()[:80],
                            suggestion=rule["suggestion"],
                        )
                    )
            else:
                # 使用自定义检查
                for match in re.finditer(rule["pattern"], content, re.MULTILINE):
                    line_no = content[: match.start()].count("\n") + 1
                    issues = rule["check"](content, line_no, match, file_path)
                    self.issues.extend(issues)

        # 更新统计
        self.stats["total_issues"] = len(self.issues)
        for issue in self.issues:
            self.stats["by_severity"][issue.severity] = (
                self.stats["by_severity"].get(issue.severity, 0) + 1
            )
            self.stats["by_category"][issue.category] = (
                self.stats["by_category"].get(issue.category, 0) + 1
            )

    def analyze_directory(self, directory: str) -> None:
        """分析整个目录"""
        kotlin_dir = Path(directory)

        for root, dirs, files in os.walk(kotlin_dir):
            # 跳过测试和构建目录
            dirs[:] = [
                d
                for d in dirs
                if d not in ["test", "androidTest", "build", ".gradle", "build"]
            ]

            for file in files:
                if file.endswith(".kt"):
                    self.analyze_file(Path(root) / file)

    def generate_report(self) -> str:
        """生成分析报告"""
        report = []
        report.append("=" * 90)
        report.append("📊 Compose Performance & Recomposition Analysis Report")
        report.append("=" * 90)
        report.append("")

        # 统计概览
        report.append("📈 Statistics Overview")
        report.append("-" * 50)
        report.append(
            f"  Total Kotlin files analyzed: {self.stats['total_kotlin_files']}"
        )
        report.append(
            f"  Total @Composable functions: {self.stats['total_composable_funcs']}"
        )
        report.append(f"  Total issues found: {self.stats['total_issues']}")
        report.append("")

        # 风险分布
        report.append("⚠️  Risk Distribution")
        report.append("-" * 50)
        for severity in [Severity.HIGH, Severity.MEDIUM, Severity.LOW, Severity.INFO]:
            count = self.stats["by_severity"].get(severity, 0)
            if count > 0:
                report.append(f"  {severity.value}: {count} issues")
        report.append("")

        # 分类统计
        report.append("📂 Issues by Category")
        report.append("-" * 50)
        for category, count in sorted(
            self.stats["by_category"].items(), key=lambda x: -x[1]
        ):
            report.append(f"  {category}: {count}")
        report.append("")

        # 按风险等级排序问题
        severity_order = {
            Severity.HIGH: 0,
            Severity.MEDIUM: 1,
            Severity.LOW: 2,
            Severity.INFO: 3,
        }
        self.issues.sort(key=lambda x: (severity_order.get(x.severity, 4), x.line))

        # 详细问题列表
        report.append("")
        report.append("=" * 90)
        report.append("🔍 Detailed Issues")
        report.append("=" * 90)

        current_category = None
        for issue in self.issues:
            if issue.category != current_category:
                current_category = issue.category
                report.append("")
                report.append(f"\n{'─' * 70}")
                report.append(f"📁 Category: {current_category}")
                report.append(f"{'─' * 70}")

            report.append("")
            report.append(f"{issue.severity.value} [{issue.category}] {issue.title}")
            report.append(f"   📍 File: {issue.file}:{issue.line}")
            report.append(f"   📝 {issue.description}")
            report.append(f"   💻 Code: {issue.code_snippet}")
            report.append(f"   💡 Suggestion: {issue.suggestion}")

        # Compose 函数统计
        report.append("")
        report.append("=" * 90)
        report.append("🎨 Composable Functions Summary")
        report.append("=" * 90)
        report.append("")

        # 统计有参数但没有 @Stable 注解的函数
        unstable_funcs = [
            f
            for f in self.compose_functions
            if f.has_params and not f.has_stable_annotations
        ]

        report.append(f"Total @Composable functions: {len(self.compose_functions)}")
        report.append(
            f"Functions with parameters (potential instability): {len(unstable_funcs)}"
        )
        report.append("")

        if unstable_funcs:
            report.append("⚠️  Functions with unstable parameters:")
            report.append("-" * 50)
            for func in unstable_funcs[:10]:  # 只显示前10个
                report.append(f"  • {func.name}() at {func.file}:{func.line}")
            if len(unstable_funcs) > 10:
                report.append(f"  ... and {len(unstable_funcs) - 10} more")
            report.append("")

        # 建议
        report.append("")
        report.append("=" * 90)
        report.append("💡 Recommendations")
        report.append("=" * 90)
        report.append("""
1. High Priority (🔴):
   • Add @Stable/@Immutable annotations to data classes used as Composable parameters
   • Always use remember { mutableStateOf(...) } for state creation
   • Provide key parameter for all LazyList items

2. Medium Priority (🟡):
   • Use remember for derivedStateOf calculations
   • Replace collectAsState with collectAsStateWithLifecycle
   • Move heavy computations out of Composable functions

3. Low Priority (🟢):
   • Remove unnecessary alpha(1.0) modifiers
   • Use stringResource for all user-facing strings
   • Add explicit default values to mutableStateOf

4. Best Practices:
   • Use ImmutableCollections for List/Map parameters
   • Consider using StableMarker for marker interfaces
   • Use rememberSaveable for state that survives configuration changes
""")

        return "\n".join(report)

    def run(self, directory: str, output_file: Optional[str] = None) -> str:
        """运行分析并生成报告"""
        print(f"🔍 Analyzing Compose code in: {directory}")

        self.analyze_directory(directory)
        report = self.generate_report()

        if output_file:
            with open(output_file, "w", encoding="utf-8") as f:
                f.write(report)
            print(f"📄 Report saved to: {output_file}")

        return report


def main():
    import argparse

    parser = argparse.ArgumentParser(
        description="Android Compose Performance & Recomposition Analyzer"
    )
    parser.add_argument(
        "directory",
        nargs="?",
        default="/home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java",
        help="Directory to analyze",
    )
    parser.add_argument("-o", "--output", help="Output file path")
    parser.add_argument(
        "--high-only", action="store_true", help="Show only high severity issues"
    )

    args = parser.parse_args()

    analyzer = ComposePerformanceAnalyzer("/home/de/works/rainstorm")
    report = analyzer.run(args.directory, args.output)

    if args.high_only:
        # 只显示高风险问题
        for line in report.split("\n"):
            if "🔴 HIGH" in line or "HIGH Severity" in line or "High Priority" in line:
                print(line)

    print(report)


if __name__ == "__main__":
    main()
