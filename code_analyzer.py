#!/usr/bin/env python3
"""
代码质量检查工具
- 检测空实现的函数
- 检测重复的函数
- 显示文件、行号、上下文
- 统计项目代码量
"""

import os
import re
import sys
from collections import defaultdict
from typing import Dict, List, Tuple, Set

# 配置
TARGET_EXTENSIONS = {
    ".py",
    ".kt",
    ".java",
    ".js",
    ".ts",
    ".tsx",
    ".go",
    ".rs",
    ".c",
    ".cpp",
    ".h",
}
IGNORE_DIRS = {
    "build",
    ".gradle",
    "__pycache__",
    ".git",
    "node_modules",
    ".idea",
    "out",
}

# 空函数模式
EMPTY_FUNC_PATTERN = re.compile(
    r"(?:func\s+\w+|def\s+\w+|fun\s+\w+|private\s+fun\s+\w+|public\s+fun\s+\w+|protected\s+fun\s+\w+)\s*\([^)]*\)\s*(?::\s*\w+\s*)?"
    r"\s*\{"
    r"\s*(?:pass|return|//.*|/[*][*]*[*]?[*]?)?\s*\}",
    re.MULTILINE | re.DOTALL,
)

# 函数定义模式 (通用)
FUNC_PATTERN = re.compile(
    r"(?:func\s+|def\s+|fun\s+|private\s+fun\s+|public\s+fun\s+|protected\s+fun\s+|override\s+fun\s+)\s*(\w+)\s*\([^)]*\)"
)


class CodeAnalyzer:
    def __init__(self, root_dir: str):
        self.root_dir = root_dir
        self.files_checked = 0
        self.total_lines = 0
        self.code_lines = 0
        self.comment_lines = 0
        self.empty_lines = 0

        self.empty_functions: List[Dict] = []
        self.function_signatures: Dict[str, List[Tuple[str, int, str]]] = defaultdict(
            list
        )

    def should_ignore(self, path: str) -> bool:
        """检查是否应该忽略该路径"""
        for ignore_dir in IGNORE_DIRS:
            if ignore_dir in path.split(os.sep):
                return True
        return False

    def get_file_extension(self, filepath: str) -> str:
        """获取文件扩展名"""
        return os.path.splitext(filepath)[1].lower()

    def is_target_file(self, filepath: str) -> bool:
        """检查是否为目标文件类型"""
        return self.get_file_extension(filepath) in TARGET_EXTENSIONS

    def read_file_content(self, filepath: str) -> Tuple[str, List[str]]:
        """读取文件内容"""
        try:
            with open(filepath, "r", encoding="utf-8", errors="ignore") as f:
                lines = f.readlines()
            return "".join(lines), lines
        except Exception as e:
            return "", []

    def count_lines(self, lines: List[str]) -> Tuple[int, int, int]:
        """统计代码行数"""
        total = len(lines)
        code = 0
        comment = 0

        in_multiline_comment = False

        for line in lines:
            stripped = line.strip()

            # 多行注释检测
            if "/*" in stripped and "*/" in stripped:
                comment += 1
                continue
            elif "/*" in stripped:
                in_multiline_comment = True
                comment += 1
                continue
            elif "*/" in stripped:
                in_multiline_comment = False
                comment += 1
                continue

            if in_multiline_comment:
                comment += 1
                continue

            # 单行注释
            if (
                stripped.startswith("//")
                or stripped.startswith("#")
                or stripped.startswith("*")
            ):
                comment += 1
                continue

            # 空行
            if not stripped:
                continue

            code += 1

        return total, code, comment

    def detect_empty_functions(self, filepath: str, content: str, lines: List[str]):
        """检测空函数实现"""
        ext = self.get_file_extension(filepath)

        # Kotlin 空函数模式
        if ext == ".kt":
            patterns = [
                # fun xxx() { }
                re.compile(
                    r"(fun\s+\w+(?:\s*<[^>]*>)?\s*\([^)]*\)\s*(?::\s*[\w?<>,\s]+)?\s*)\{\s*(?:\s*return\s*)?\s*\}"
                ),
                # private fun xxx() { }
                re.compile(
                    r"(private\s+fun\s+\w+(?:\s*<[^>]*>)?\s*\([^)]*\)\s*(?::\s*[\w?<>,\s]+)?\s*)\{\s*(?:\s*return\s*)?\s*\}"
                ),
                # public fun xxx() { }
                re.compile(
                    r"(public\s+fun\s+\w+(?:\s*<[^>]*>)?\s*\([^)]*\)\s*(?::\s*[\w?<>,\s]+)?\s*)\{\s*(?:\s*return\s*)?\s*\}"
                ),
                # override fun xxx() { }
                re.compile(
                    r"(override\s+fun\s+\w+(?:\s*<[^>]*>)?\s*\([^)]*\)\s*(?::\s*[\w?<>,\s]+)?\s*)\{\s*(?:\s*return\s*)?\s*\}"
                ),
                # fun xxx() = Unit / null
                re.compile(
                    r"(fun\s+\w+(?:\s*<[^>]*>)?\s*\([^)]*\)\s*(?::\s*[\w?<>,\s]+)?\s*)=\s*(?:Unit|null|true|false)"
                ),
            ]
        # Python 空函数模式
        elif ext == ".py":
            patterns = [
                re.compile(r"(def\s+\w+\s*\([^)]*\)\s*):\s*pass"),
                re.compile(r"(def\s+\w+\s*\([^)]*\)\s*):\s*(?:\s*#.*)?$"),
                re.compile(r"(def\s+\w+\s*\([^)]*\)\s*):\s*return\s*(?:None)?"),
            ]
        # Java/JS 空函数模式
        elif ext in {".java", ".js", ".ts"}:
            patterns = [
                re.compile(
                    r"((?:public|private|protected|static|\s)*\s*(?:void|\w+)\s+\w+\s*\([^)]*\)\s*)\{\s*\}"
                ),
            ]
        else:
            patterns = []

        for pattern in patterns:
            for match in pattern.finditer(content):
                func_def = match.group(1).strip()

                # 找到函数在文件中的行号
                func_start = content[: match.start()].count("\n") + 1

                # 获取上下文 (前后几行)
                start_line = max(0, func_start - 2)
                end_line = min(len(lines), func_start + 3)
                context = lines[start_line:end_line]
                context_str = "".join(context).strip()

                self.empty_functions.append(
                    {
                        "file": filepath,
                        "line": func_start,
                        "function": func_def,
                        "context": context_str,
                        "extension": ext,
                    }
                )

    def detect_duplicate_functions(self, filepath: str, content: str, lines: List[str]):
        """检测重复函数"""
        ext = self.get_file_extension(filepath)

        if ext == ".kt":
            # Kotlin 函数签名
            pattern = re.compile(
                r"(?:fun|private\s+fun|public\s+fun|override\s+fun|protected\s+fun)\s+"
                r"(\w+)\s*(?:<[^>]*>)?\s*\(([^)]*)\)\s*(?::\s*[\w?\s<>,\[\]]+)?"
            )
        elif ext == ".py":
            # Python 函数签名
            pattern = re.compile(r"def\s+(\w+)\s*\(([^)]*)\)")
        elif ext == ".java":
            # Java 函数签名
            pattern = re.compile(
                r"(?:public|private|protected|static|\s)*\s+(?:void|[\w<>?,\[\]]+)\s+(\w+)\s*\(([^)]*)\)"
            )
        else:
            return

        for match in pattern.finditer(content):
            func_name = match.group(1)
            func_params = match.group(2).strip()

            # 创建标准化的签名
            normalized_sig = f"{func_name}({func_params})"

            # 找到行号
            line_num = content[: match.start()].count("\n") + 1

            self.function_signatures[normalized_sig].append((filepath, line_num, ext))

    def analyze_file(self, filepath: str):
        """分析单个文件"""
        if self.should_ignore(filepath):
            return

        if not self.is_target_file(filepath):
            return

        self.files_checked += 1

        content, lines = self.read_file_content(filepath)
        if not content:
            return

        # 统计行数
        total, code, comment = self.count_lines(lines)
        self.total_lines += total
        self.code_lines += code
        self.comment_lines += comment
        self.empty_lines += total - code - comment

        # 检测空函数
        self.detect_empty_functions(filepath, content, lines)

        # 检测重复函数
        self.detect_duplicate_functions(filepath, content, lines)

    def walk_directory(self):
        """遍历目录"""
        for root, dirs, files in os.walk(self.root_dir):
            # 移除忽略的目录
            dirs[:] = [d for d in dirs if d not in IGNORE_DIRS]

            for filename in files:
                filepath = os.path.join(root, filename)
                self.analyze_file(filepath)

    def print_empty_functions_report(self):
        """打印空函数报告"""
        print("\n" + "=" * 80)
        print("🔴 空实现函数检测报告")
        print("=" * 80)

        if not self.empty_functions:
            print("✅ 未检测到空实现函数")
            return

        print(f"⚠️  检测到 {len(self.empty_functions)} 个空实现函数:\n")

        for i, func in enumerate(self.empty_functions, 1):
            print(f"{i}. 文件: {func['file']}")
            print(f"   行号: {func['line']}")
            print(f"   函数: {func['function']}")
            print(f"   上下文:")
            for line in func["context"].split("\n"):
                print(f"   │ {line}")
            print()

    def print_duplicate_functions_report(self):
        """打印重复函数报告"""
        print("\n" + "=" * 80)
        print("🟡 重复函数检测报告")
        print("=" * 80)

        duplicates = {
            sig: locs for sig, locs in self.function_signatures.items() if len(locs) > 1
        }

        if not duplicates:
            print("✅ 未检测到重复函数")
            return

        print(f"⚠️  检测到 {len(duplicates)} 个重复函数签名:\n")

        for i, (sig, locations) in enumerate(duplicates.items(), 1):
            print(f"{i}. 函数签名: {sig}")
            for filepath, line_num, ext in locations:
                print(f"   └── {filepath}:{line_num}")
            print()

    def print_statistics(self):
        """打印统计信息"""
        print("\n" + "=" * 80)
        print("📊 项目代码统计")
        print("=" * 80)
        print(f"  分析文件数:     {self.files_checked}")
        print(f"  总行数:         {self.total_lines:,}")
        print(f"  代码行:         {self.code_lines:,}")
        print(f"  注释行:         {self.comment_lines:,}")
        print(f"  空行:           {self.empty_lines:,}")
        print(
            f"  代码占比:       {self.code_lines / max(1, self.total_lines) * 100:.1f}%"
        )
        print()

    def run(self):
        """运行分析"""
        print("🔍 开始分析代码...")
        print(f"   根目录: {self.root_dir}")
        print()

        self.walk_directory()

        self.print_statistics()
        self.print_empty_functions_report()
        self.print_duplicate_functions_report()

        print("\n" + "=" * 80)
        print("✅ 分析完成!")
        print("=" * 80)


def main():
    # 默认分析当前目录
    root_dir = sys.argv[1] if len(sys.argv) > 1 else "."

    if not os.path.isdir(root_dir):
        print(f"❌ 错误: 目录不存在: {root_dir}")
        sys.exit(1)

    analyzer = CodeAnalyzer(os.path.abspath(root_dir))
    analyzer.run()


if __name__ == "__main__":
    main()
