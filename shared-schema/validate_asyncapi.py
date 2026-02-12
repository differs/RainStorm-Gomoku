#!/usr/bin/env python3
"""
AsyncAPI 协议验证工具
====================

验证 AsyncAPI 规范与 Rust、Kotlin 代码定义的一致性。
支持规范验证、代码对比和报告生成。

使用方法：
    python3 validate_asyncapi.py                          # 验证默认文件
    python3 validate_asyncapi.py --asyncapi asyncapi.yaml # 指定 AsyncAPI 文件
    python3 validate_asyncapi.py --rust ../src/messages.rs
    python3 validate_asyncapi.py --kotlin ../kotlin-rainstorm-client/.../dto/ServerMessages.kt
    python3 validate_asyncapi.py --all                    # 完整验证
    python3 validate_asyncapi.py --json                   # JSON 格式输出
"""

import json
import argparse
import sys
import re
from pathlib import Path
from typing import Dict, Set, List, Optional, Any
from dataclasses import dataclass, field
from datetime import datetime

import yaml  # AsyncAPI 规范文件使用 YAML 格式


@dataclass
class MessageInfo:
    """消息信息类"""

    name: str  # 消息名称
    type_value: str  # type 字段值
    direction: str  # 方向：C2S（客户端到服务器）或 S2C（服务器到客户端）
    fields: List[Dict[str, Any]] = field(default_factory=list)  # 字段列表
    required_fields: Set[str] = field(default_factory=set)  # 必需字段集
    description: str = ""  # 消息描述


class AsyncAPIValidator:
    """AsyncAPI 规范验证器"""

    def __init__(self, asyncapi_file: str):
        self.asyncapi_file = asyncapi_file
        self.spec: Optional[Dict] = None
        self.messages: Dict[str, MessageInfo] = {}
        self.issues: Dict[str, Set[str]] = {
            "missing_message": set(),  # 缺失的消息
            "missing_field": set(),  # 缺失的字段
            "type_mismatch": set(),  # 类型不匹配
            "naming_inconsistency": set(),  # 命名不一致
        }

    def load_spec(self) -> bool:
        """加载 AsyncAPI 规范文件"""
        try:
            with open(self.asyncapi_file, "r", encoding="utf-8") as f:
                content = f.read()
                # 处理 YAML 格式（AsyncAPI 规范使用 YAML）
                if content.strip().startswith("asyncapi:"):
                    self.spec = yaml.safe_load(content)
                else:
                    self.spec = json.loads(content)
            return True
        except FileNotFoundError:
            print(f"错误：找不到 AsyncAPI 规范文件：{self.asyncapi_file}")
            return False
        except (json.JSONDecodeError, yaml.YAMLError) as e:
            print(f"错误：解析 AsyncAPI 规范失败：{e}")
            return False

    def parse_messages(self) -> None:
        """解析 AsyncAPI 规范中的所有消息定义"""
        if not self.spec:
            return

        components = self.spec.get("components", {})
        schemas = components.get("schemas", {})

        # 解析 ClientMessage 和 ServerMessage 的 oneOf 定义
        for schema_name, schema_data in schemas.items():
            if schema_name not in ["ClientMessage", "ServerMessage"]:
                continue

            if not isinstance(schema_data, dict):
                continue

            one_of = schema_data.get("oneOf", [])
            direction = "C2S" if schema_name == "ClientMessage" else "S2C"

            for msg_ref in one_of:
                if "$ref" in msg_ref:
                    ref_path = msg_ref["$ref"]
                    ref_name = ref_path.split("/")[-1]

                    if ref_name in schemas:
                        self._parse_message(ref_name, schemas[ref_name], direction)

    def _parse_message(self, name: str, schema: Dict, direction: str) -> None:
        """解析单个消息定义"""
        if not isinstance(schema, dict):
            return

        properties = schema.get("properties", {})
        required = set(schema.get("required", []))

        # 提取 type 字段值
        type_value = None
        if "type" in properties:
            type_prop = properties["type"]
            if isinstance(type_prop, dict) and "const" in type_prop:
                type_value = type_prop["const"]
            elif isinstance(type_prop, str):
                type_value = type_prop

        # 提取字段信息
        fields = []
        for field_name, field_def in properties.items():
            if field_name == "type":
                continue

            field_info = {
                "name": field_name,
                "required": field_name in required,
            }

            # 解析字段类型
            field_type = self._parse_field_type(field_def)
            field_info["type"] = field_type

            fields.append(field_info)

        # 创建消息信息对象
        msg_info = MessageInfo(
            name=name,
            type_value=type_value or name.lower(),
            direction=direction,
            fields=fields,
            required_fields=required,
            description=schema.get("description", ""),
        )

        self.messages[msg_info.type_value] = msg_info

    def _parse_field_type(self, field_def: Any) -> str:
        """解析字段类型定义"""
        if isinstance(field_def, str):
            return field_def

        if isinstance(field_def, dict):
            # 处理数组类型
            if field_def.get("type") == "array":
                items = field_def.get("items", {})
                item_type = self._parse_field_type(items)
                return f"array<{item_type}>"

            # 处理枚举类型
            if "enum" in field_def:
                enum_vals = field_def["enum"]
                return f"enum({', '.join(repr(v) for v in enum_vals)})"

            # 处理引用类型
            if "$ref" in field_def:
                ref = field_def["$ref"]
                return ref.split("/")[-1]

            # 处理可空类型
            if "type" in field_def:
                type_list = field_def["type"]
                if isinstance(type_list, list) and "null" in type_list:
                    base_type = self._parse_field_type(
                        {"type": [t for t in type_list if t != "null"]}
                    )
                    return f"{base_type}?"

            # 获取基本类型
            base_type = field_def.get("type", "unknown")
            return str(base_type)

        return "unknown"

    def validate_rust(self, rust_file: str) -> bool:
        """验证 Rust 代码与 AsyncAPI 规范的一致性"""
        try:
            with open(rust_file, "r", encoding="utf-8") as f:
                content = f.read()
        except FileNotFoundError:
            print(f"警告：找不到 Rust 消息文件：{rust_file}")
            return False

        # 提取 Rust 枚举定义
        rust_messages = {
            "C2S": {},  # ClientMessage
            "S2C": {},  # ServerMessage
        }

        # 匹配 ClientMessage 枚举
        client_match = re.search(
            r"enum\s+ClientMessage\s*\{(.+?)\n\}", content, re.DOTALL
        )
        if client_match:
            variants = re.findall(
                r'#\[serde\(rename\s*=\s*"([^"]+)"\)\]\s*(\w+)', client_match.group(1)
            )
            for rename, name in variants:
                rust_messages["C2S"][rename] = name

        # 匹配 ServerMessage 枚举
        server_match = re.search(
            r"enum\s+ServerMessage\s*\{(.+?)\n\}", content, re.DOTALL
        )
        if server_match:
            variants = re.findall(
                r'#\[serde\(rename\s*=\s*"([^"]+)"\)\]\s*(\w+)', server_match.group(1)
            )
            for rename, name in variants:
                rust_messages["S2C"][rename] = name

        # 验证一致性
        asyncapi_client_msgs = {
            k: v for k, v in self.messages.items() if v.direction == "C2S"
        }
        asyncapi_server_msgs = {
            k: v for k, v in self.messages.items() if v.direction == "S2C"
        }

        # 检查客户端消息
        for msg_type, msg_info in asyncapi_client_msgs.items():
            if msg_type not in rust_messages["C2S"]:
                self.issues["missing_message"].add(
                    f"ClientMessage::{msg_info.name} (type: '{msg_type}') 在 Rust 中未定义"
                )

        # 检查服务端消息
        for msg_type, msg_info in asyncapi_server_msgs.items():
            if msg_type not in rust_messages["S2C"]:
                self.issues["missing_message"].add(
                    f"ServerMessage::{msg_info.name} (type: '{msg_type}') 在 Rust 中未定义"
                )

        # 提取 Rust 字段定义并验证
        self._validate_rust_fields(content, asyncapi_client_msgs, "C2S")
        self._validate_rust_fields(content, asyncapi_server_msgs, "S2C")

        return True

    def _validate_rust_fields(
        self, content: str, asyncapi_msgs: Dict[str, MessageInfo], direction: str
    ) -> None:
        """验证 Rust 消息字段定义"""
        for msg_type, msg_info in asyncapi_msgs.items():
            # 查找对应的 Rust 结构体定义
            struct_pattern = rf"{msg_info.name}\s*\{{([^}}]+)\}}"
            struct_match = re.search(struct_pattern, content, re.DOTALL)

            if struct_match:
                struct_body = struct_match.group(1)
                rust_fields = set()

                # 提取字段名
                field_matches = re.findall(r"(\w+):\s*", struct_body)
                rust_fields = set(field_matches)

                # 检查必需字段（排除 'type'，因为 serde 使用 tag 属性）
                asyncapi_fields = {f["name"] for f in msg_info.fields}
                for field_name in msg_info.required_fields:
                    # type 字段由 serde 的 tag 属性处理，不需要显式定义
                    if field_name == "type":
                        continue
                    if field_name not in rust_fields:
                        self.issues["missing_field"].add(
                            f"{msg_type}: 必需字段 '{field_name}' 在 Rust 中缺失"
                        )

    def validate_kotlin(self, kotlin_file: str) -> bool:
        """验证 Kotlin 代码与 AsyncAPI 规范的一致性"""
        try:
            with open(kotlin_file, "r", encoding="utf-8") as f:
                content = f.read()
        except FileNotFoundError:
            print(f"警告：找不到 Kotlin 消息文件：{kotlin_file}")
            return False

        # 提取 Kotlin 数据类
        kotlin_messages = {}
        pattern = r'@SerialName\("([^"]+)"\)\s*\n(?:data\s+)?class\s+(\w+)'
        matches = re.findall(pattern, content)

        for serial_name, class_name in matches:
            kotlin_messages[serial_name] = class_name

        # 验证消息存在性
        asyncapi_client_msgs = {
            k: v for k, v in self.messages.items() if v.direction == "C2S"
        }
        asyncapi_server_msgs = {
            k: v for k, v in self.messages.items() if v.direction == "S2C"
        }

        for msg_type, msg_info in asyncapi_client_msgs.items():
            if msg_type not in kotlin_messages:
                self.issues["missing_message"].add(
                    f"ClientMessage::{msg_type} 在 Kotlin 中未定义"
                )

        for msg_type, msg_info in asyncapi_server_msgs.items():
            if msg_type not in kotlin_messages:
                self.issues["missing_message"].add(
                    f"ServerMessage::{msg_type} 在 Kotlin 中未定义"
                )

        return True

    def validate_schema(self) -> bool:
        """验证 AsyncAPI 规范本身的完整性"""
        if not self.spec:
            print("错误：未加载 AsyncAPI 规范")
            return False

        # 检查必需的顶层字段
        required_fields = ["asyncapi", "info", "channels"]
        for field_name in required_fields:
            if field_name not in self.spec:
                print(f"错误：AsyncAPI 规范缺少必需的字段：{field_name}")
                return False

        # 检查 asyncapi 版本
        version = self.spec.get("asyncapi", "")
        if not version.startswith("3."):
            print(f"警告：AsyncAPI 版本 {version}，建议使用 3.0.0")

        # 检查 channels 定义
        channels = self.spec.get("channels", {})
        if not channels:
            print("警告：AsyncAPI 规范中没有定义 channels")

        # 检查 components 和 schemas
        components = self.spec.get("components", {})
        schemas = components.get("schemas", {})

        if "ClientMessage" not in schemas:
            print("警告：缺少 ClientMessage schema 定义")

        if "ServerMessage" not in schemas:
            print("警告：缺少 ServerMessage schema 定义")

        print("✅ AsyncAPI 规范结构验证通过")
        return True

    def generate_report(self, rust_file: str = "", kotlin_file: str = "") -> str:
        """生成验证报告"""
        report_lines = []

        report_lines.append("=" * 70)
        report_lines.append("AsyncAPI 协议验证报告")
        report_lines.append(f"生成时间：{datetime.now().strftime('%Y-%m-%d %H:%M:%S')}")
        report_lines.append("=" * 70)
        report_lines.append("")

        # 规范概览
        report_lines.append("【规范概览】")
        if self.spec:
            version = self.spec.get("asyncapi", "未知")
            title = self.spec.get("info", {}).get("title", "未知")
            spec_version = self.spec.get("info", {}).get("version", "未知")
            report_lines.append(f"  规范版本：AsyncAPI {version}")
            report_lines.append(f"  标题：{title}")
            report_lines.append(f"  版本号：{spec_version}")
            report_lines.append(f"  定义消息数：{len(self.messages)}")

            # 统计消息数量
            client_msgs = [m for m in self.messages.values() if m.direction == "C2S"]
            server_msgs = [m for m in self.messages.values() if m.direction == "S2C"]
            report_lines.append(f"    - 客户端消息（C→S）：{len(client_msgs)} 个")
            report_lines.append(f"    - 服务端消息（S→C）：{len(server_msgs)} 个")
        else:
            report_lines.append("  错误：未加载规范文件")
        report_lines.append("")

        # 消息列表
        report_lines.append("【消息列表】")
        report_lines.append("")
        report_lines.append("客户端消息（C→S）：")
        for msg_type, msg_info in sorted(self.messages.items()):
            if msg_info.direction == "C2S":
                fields_count = len(msg_info.fields)
                report_lines.append(
                    f"  • {msg_type} ({msg_info.name}) - {fields_count} 个字段"
                )

        report_lines.append("")
        report_lines.append("服务端消息（S→C）：")
        for msg_type, msg_info in sorted(self.messages.items()):
            if msg_info.direction == "S2C":
                fields_count = len(msg_info.fields)
                report_lines.append(
                    f"  • {msg_type} ({msg_info.name}) - {fields_count} 个字段"
                )
        report_lines.append("")

        # 验证结果
        report_lines.append("【验证结果】")
        report_lines.append("")

        if rust_file:
            report_lines.append(f"Rust 验证（{rust_file}）：")
            if not self.issues["missing_message"] and not self.issues["missing_field"]:
                report_lines.append("  ✅ 所有消息定义完整")
            else:
                if self.issues["missing_message"]:
                    report_lines.append("  ❌ 缺失消息定义：")
                    for issue in sorted(self.issues["missing_message"]):
                        report_lines.append(f"     - {issue}")
                if self.issues["missing_field"]:
                    report_lines.append("  ❌ 缺失字段定义：")
                    for issue in sorted(self.issues["missing_field"])[
                        :10
                    ]:  # 最多显示 10 个
                        report_lines.append(f"     - {issue}")
                    if len(self.issues["missing_field"]) > 10:
                        report_lines.append(
                            f"     ... 共 {len(self.issues['missing_field'])} 个问题"
                        )
        report_lines.append("")

        if kotlin_file:
            report_lines.append(f"Kotlin 验证（{kotlin_file}）：")
            kotlin_issues = [m for m in self.issues["missing_message"] if "Kotlin" in m]
            if not kotlin_issues:
                report_lines.append("  ✅ 所有消息定义完整")
            else:
                report_lines.append("  ❌ 缺失消息定义：")
                for issue in sorted(kotlin_issues):
                    report_lines.append(f"     - {issue}")
        report_lines.append("")

        # 问题汇总
        all_issues = (
            self.issues["missing_message"]
            | self.issues["missing_field"]
            | self.issues["type_mismatch"]
            | self.issues["naming_inconsistency"]
        )

        if all_issues:
            total_issues = len(all_issues)
            report_lines.append(f"【问题汇总】共发现 {total_issues} 个问题")
            report_lines.append("")
        else:
            report_lines.append("【问题汇总】")
            report_lines.append("  ✅ 未发现问题，协议定义完整！")
            report_lines.append("")

        report_lines.append("=" * 70)

        return "\n".join(report_lines)


def main():
    """主函数"""
    parser = argparse.ArgumentParser(
        description="AsyncAPI 协议验证工具",
        formatter_class=argparse.RawDescriptionHelpFormatter,
        epilog="""
示例：
  python3 validate_asyncapi.py                                    # 验证默认文件
  python3 validate_asyncapi.py --asyncapi asyncapi.yaml          # 指定规范文件
  python3 validate_asyncapi.py --rust ../src/messages.rs         # 验证 Rust 代码
  python3 validate_asyncapi.py --all                             # 完整验证
  python3 validate_asyncapi.py --json                            # JSON 格式输出
        """,
    )

    parser.add_argument(
        "--asyncapi",
        "-a",
        default="asyncapi.yaml",
        help="AsyncAPI 规范文件路径（默认：asyncapi.yaml）",
    )
    parser.add_argument("--rust", "-r", default="", help="Rust 消息文件路径")
    parser.add_argument("--kotlin", "-k", default="", help="Kotlin 消息文件路径")
    parser.add_argument(
        "--all", action="store_true", help="完整验证模式（验证规范、Rust 和 Kotlin）"
    )
    parser.add_argument("--json", action="store_true", help="以 JSON 格式输出结果")
    parser.add_argument("--verbose", "-v", action="store_true", help="显示详细输出")

    args = parser.parse_args()

    # 初始化验证器
    validator = AsyncAPIValidator(args.asyncapi)

    # 加载规范
    if not validator.load_spec():
        sys.exit(1)

    # 验证规范结构
    if not validator.validate_schema():
        sys.exit(1)

    # 解析消息
    validator.parse_messages()

    # 如果指定了 Rust 文件，进行验证
    if args.rust or args.all:
        rust_file = args.rust if args.rust else "../src/messages.rs"
        if args.all:
            rust_file = "src/messages.rs"
        validator.validate_rust(rust_file)

    # 如果指定了 Kotlin 文件，进行验证
    if args.kotlin or args.all:
        kotlin_file = (
            args.kotlin
            if args.kotlin
            else "kotlin-rainstorm-client/.../dto/ServerMessages.kt"
        )
        if args.all:
            kotlin_file = "kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/dto/ServerMessages.kt"
        validator.validate_kotlin(kotlin_file)

    # 生成报告
    report = validator.generate_report(
        rust_file=args.rust or ("src/messages.rs" if args.all else ""),
        kotlin_file=args.kotlin or ("kotlin-..." if args.all else ""),
    )

    if args.json:
        # JSON 格式输出
        result = {
            "valid": True,
            "spec_version": validator.spec.get("asyncapi", "")
            if validator.spec
            else "",
            "title": validator.spec.get("info", {}).get("title", "")
            if validator.spec
            else "",
            "messages_count": len(validator.messages),
            "issues": {k: list(v) for k, v in validator.issues.items()},
            "messages": {
                msg_type: {
                    "name": msg.name,
                    "direction": msg.direction,
                    "fields_count": len(msg.fields),
                }
                for msg_type, msg in validator.messages.items()
            },
        }
        print(json.dumps(result, indent=2, ensure_ascii=False))
    else:
        print(report)

    # 返回退出码
    all_issues = (
        validator.issues["missing_message"]
        | validator.issues["missing_field"]
        | validator.issues["type_mismatch"]
        | validator.issues["naming_inconsistency"]
    )

    if all_issues:
        sys.exit(1)
    else:
        sys.exit(0)


if __name__ == "__main__":
    main()
