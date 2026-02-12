#!/usr/bin/env python3
"""
AsyncAPI 协议验证工具
====================

验证 AsyncAPI 规范与 Rust、Kotlin 代码定义的一致性。

使用方法：
    python3 validate_asyncapi.py                              # 基础验证
    python3 validate_asyncapi.py --rust ../src/messages.rs     # 与 Rust 对比
    python3 validate_asyncapi.py --json                        # JSON 格式输出
"""

import json
import argparse
import sys
import re
from pathlib import Path
from typing import Dict, Set, List, Optional, Any
from dataclasses import dataclass, field
from datetime import datetime

import yaml


@dataclass
class MessageInfo:
    """消息信息类"""

    name: str
    type_value: str
    direction: str
    fields: List[Dict[str, Any]] = field(default_factory=list)
    required_fields: Set[str] = field(default_factory=set)
    description: str = ""


class AsyncAPIValidator:
    """AsyncAPI 规范验证器"""

    def __init__(self, asyncapi_file: str):
        self.asyncapi_file = asyncapi_file
        self.spec: Optional[Dict] = None
        self.messages: Dict[str, MessageInfo] = {}
        self.issues: Dict[str, Set[str]] = {
            "missing_message": set(),
            "missing_field": set(),
            "type_mismatch": set(),
            "naming_inconsistency": set(),
            "kotlin_missing": set(),
        }

    def load_spec(self) -> bool:
        """加载 AsyncAPI 规范文件"""
        try:
            with open(self.asyncapi_file, "r", encoding="utf-8") as f:
                content = f.read()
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
        """解析所有消息定义"""
        if not self.spec:
            return

        components = self.spec.get("components", {})
        schemas = components.get("schemas", {})

        for schema_name in ["ClientMessage", "ServerMessage"]:
            if schema_name not in schemas:
                continue

            schema_data = schemas[schema_name]
            direction = "C2S" if schema_name == "ClientMessage" else "S2C"
            one_of = schema_data.get("oneOf", [])

            for msg_ref in one_of:
                if "$ref" in msg_ref:
                    ref_name = msg_ref["$ref"].split("/")[-1]
                    if ref_name in schemas:
                        self._parse_message(ref_name, schemas[ref_name], direction)

    def _parse_message(self, name: str, schema: Dict, direction: str) -> None:
        """解析单个消息"""
        if not isinstance(schema, dict):
            return

        properties = schema.get("properties", {})
        required = set(schema.get("required", []))

        type_value = None
        if "type" in properties:
            type_prop = properties["type"]
            if isinstance(type_prop, dict) and "const" in type_prop:
                type_value = type_prop["const"]
            elif isinstance(type_prop, str):
                type_value = type_prop

        if not type_value:
            return

        fields = []
        for field_name, field_def in properties.items():
            if field_name == "type":
                continue

            field_type = self._parse_field_type(field_def)
            description = field_def.get("description", "")
            if description:
                first_line = description.split("\n")[0].strip()
                if first_line.startswith(("• ", "- ", "* ")):
                    first_line = first_line[2:].strip()
                description = first_line

            fields.append(
                {
                    "name": field_name,
                    "type": field_type,
                    "required": field_name in required,
                    "description": description,
                }
            )

        self.messages[type_value] = MessageInfo(
            name=name,
            type_value=type_value,
            direction=direction,
            fields=fields,
            required_fields=required,
            description=schema.get("description", ""),
        )

    def _parse_field_type(self, field_def: Any) -> str:
        """解析字段类型"""
        if isinstance(field_def, str):
            return field_def

        if isinstance(field_def, dict):
            if field_def.get("type") == "array":
                items = field_def.get("items", {})
                item_type = self._parse_field_type(items)
                return f"Vec<{item_type}>"

            if "enum" in field_def:
                return "String"

            if "$ref" in field_def:
                return field_def["$ref"].split("/")[-1]

            type_field = field_def.get("type", [])
            if isinstance(type_field, list) and "null" in type_field:
                actual_types = [t for t in type_field if t != "null"]
                if actual_types:
                    base_type = self._parse_field_type({"type": actual_types[0]})
                    return f"Option<{base_type}>"
                return "Option<String>"

            if isinstance(type_field, str):
                if type_field == "array":
                    items = field_def.get("items", {})
                    item_type = self._parse_field_type(items)
                    return f"Vec<{item_type}>"
                return type_field

            return field_def.get("type", "unknown")

        return "unknown"

    def validate_rust(self, rust_file: str) -> bool:
        """验证 Rust 代码"""
        try:
            with open(rust_file, "r", encoding="utf-8") as f:
                content = f.read()
        except FileNotFoundError:
            print(f"警告：找不到 Rust 消息文件：{rust_file}")
            return False

        rust_messages = {"C2S": {}, "S2C": {}}

        # 匹配枚举
        for enum_name, direction in [
            ("ClientMessage", "C2S"),
            ("ServerMessage", "S2C"),
        ]:
            pattern = rf"enum\s+{enum_name}\s*\{{(.+?)\n\}}"
            enum_match = re.search(pattern, content, re.DOTALL)
            if enum_match:
                variants = re.findall(
                    r'#\[serde\(rename\s*=\s*"([^"]+)"\)\]\s*(\w+)', enum_match.group(1)
                )
                for rename, name in variants:
                    rust_messages[direction][rename] = name

        # 收集问题
        rust_issues = set()

        asyncapi_client = {
            k: v for k, v in self.messages.items() if v.direction == "C2S"
        }
        asyncapi_server = {
            k: v for k, v in self.messages.items() if v.direction == "S2C"
        }

        for msg_type, msg_info in asyncapi_client.items():
            if msg_type not in rust_messages["C2S"]:
                rust_issues.add(
                    f"ClientMessage::{msg_info.name} (type: '{msg_type}') 在 Rust 中未定义"
                )

        for msg_type, msg_info in asyncapi_server.items():
            if msg_type not in rust_messages["S2C"]:
                rust_issues.add(
                    f"ServerMessage::{msg_info.name} (type: '{msg_type}') 在 Rust 中未定义"
                )

        # 字段验证
        self._validate_rust_fields(content, asyncapi_client, rust_issues)
        self._validate_rust_fields(content, asyncapi_server, rust_issues)

        return True

    def _validate_rust_fields(
        self, content: str, asyncapi_msgs: Dict, issues: set
    ) -> None:
        """验证 Rust 字段"""
        for msg_type, msg_info in asyncapi_msgs.items():
            struct_pattern = rf"{msg_info.name}\s*\{{([^}}]+)\}}"
            struct_match = re.search(struct_pattern, content, re.DOTALL)
            if struct_match:
                struct_body = struct_match.group(1)
                field_matches = re.findall(r"(\w+):\s*", struct_body)
                rust_fields = set(field_matches)

                for field_name in msg_info.required_fields:
                    if field_name == "type":
                        continue
                    if field_name not in rust_fields:
                        issues.add(
                            f"{msg_type}: 必需字段 '{field_name}' 在 Rust 中缺失"
                        )

    def validate_kotlin(self, kotlin_file: str) -> bool:
        """验证 Kotlin 代码"""
        try:
            with open(kotlin_file, "r", encoding="utf-8") as f:
                content = f.read()
        except FileNotFoundError:
            print(f"警告：找不到 Kotlin 消息文件：{kotlin_file}")
            return False

        kotlin_messages = {}
        pattern = r'@SerialName\("([^"]+)"\)\s*\n\s*(?:data\s+)?(class|object)\s+(\w+)'
        matches = re.findall(pattern, content)
        for serial_name, keyword, class_name in matches:
            kotlin_messages[serial_name] = class_name

        asyncapi_client = {
            k: v for k, v in self.messages.items() if v.direction == "C2S"
        }
        asyncapi_server = {
            k: v for k, v in self.messages.items() if v.direction == "S2C"
        }

        for msg_type, msg_info in asyncapi_client.items():
            if msg_type not in kotlin_messages:
                self.issues["kotlin_missing"].add(
                    f"ClientMessage::{msg_type} 在 {kotlin_file} 中未定义"
                )

        for msg_type, msg_info in asyncapi_server.items():
            if msg_type not in kotlin_messages:
                self.issues["kotlin_missing"].add(
                    f"ServerMessage::{msg_type} 在 {kotlin_file} 中未定义"
                )

        return True

    def validate_schema(self) -> bool:
        """验证规范结构"""
        if not self.spec:
            print("错误：未加载 AsyncAPI 规范")
            return False

        required_fields = ["asyncapi", "info", "channels"]
        for field_name in required_fields:
            if field_name not in self.spec:
                print(f"错误：AsyncAPI 规范缺少必需的字段：{field_name}")
                return False

        print("✅ AsyncAPI 规范结构验证通过")
        return True

    def generate_report(self, rust_file: str = "", kotlin_files: list = None) -> str:
        """生成验证报告"""
        if kotlin_files is None:
            kotlin_files = []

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
            report_lines.append(f"  规范版本：AsyncAPI {version}")
            report_lines.append(f"  标题：{title}")
            report_lines.append(f"  定义消息数：{len(self.messages)}")

            client_msgs = [m for m in self.messages.values() if m.direction == "C2S"]
            server_msgs = [m for m in self.messages.values() if m.direction == "S2C"]
            report_lines.append(f"    - 客户端消息：{len(client_msgs)} 个")
            report_lines.append(f"    - 服务端消息：{len(server_msgs)} 个")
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
            rust_issues = {
                i for i in self.issues["missing_message"] if "在 Rust 中" in i
            }
            if not rust_issues:
                report_lines.append("  ✅ 所有消息定义完整")
            else:
                report_lines.append(f"  ❌ 缺失 {len(rust_issues)} 个消息定义")
        report_lines.append("")

        if kotlin_files:
            report_lines.append("Kotlin 验证：")
            kotlin_issues = self.issues.get("kotlin_missing", set())
            if not kotlin_issues:
                report_lines.append("  ✅ 所有消息定义完整")
            else:
                client_issues = [i for i in kotlin_issues if "ClientMessage::" in i]
                server_issues = [i for i in kotlin_issues if "ServerMessage::" in i]
                if client_issues:
                    report_lines.append(
                        f"  ⚠️ ClientMessage 缺失：{len(client_issues)} 个"
                    )
                if server_issues:
                    report_lines.append(
                        f"  ⚠️ ServerMessage 缺失：{len(server_issues)} 个"
                    )
        report_lines.append("")

        # 问题汇总
        all_issues = (
            self.issues["missing_message"]
            | self.issues.get("missing_field", set())
            | self.issues.get("kotlin_missing", set())
        )

        if all_issues:
            report_lines.append(f"【问题汇总】共发现 {len(all_issues)} 个问题")
        else:
            report_lines.append("【问题汇总】")
            report_lines.append("  ✅ 未发现问题，协议定义完整！")
        report_lines.append("")
        report_lines.append("=" * 70)

        return "\n".join(report_lines)


def main():
    parser = argparse.ArgumentParser(
        description="AsyncAPI 协议验证工具",
        formatter_class=argparse.RawDescriptionHelpFormatter,
        epilog="""
示例：
  python3 validate_asyncapi.py
  python3 validate_asyncapi.py --rust ../src/messages.rs
  python3 validate_asyncapi.py --kotlin /path/to/ClientMessages.kt --kotlin /path/to/ServerMessages.kt
  python3 validate_asyncapi.py --json
        """,
    )

    parser.add_argument(
        "--asyncapi", "-a", default="asyncapi.yaml", help="AsyncAPI 规范文件"
    )
    parser.add_argument("--rust", "-r", default="", help="Rust 消息文件")
    parser.add_argument(
        "--kotlin", "-k", action="append", default=[], help="Kotlin 消息文件"
    )
    parser.add_argument("--json", action="store_true", help="JSON 格式输出")

    args = parser.parse_args()

    # 初始化验证器
    validator = AsyncAPIValidator(args.asyncapi)

    if not validator.load_spec():
        sys.exit(1)

    if not validator.validate_schema():
        sys.exit(1)

    validator.parse_messages()

    if args.rust:
        validator.validate_rust(args.rust)

    for kotlin_file in args.kotlin:
        validator.validate_kotlin(kotlin_file)

    report = validator.generate_report(
        rust_file=args.rust,
        kotlin_files=args.kotlin,
    )

    print(report)

    if args.json:
        result = {
            "valid": True,
            "messages_count": len(validator.messages),
            "issues": {k: list(v) for k, v in validator.issues.items() if v},
        }
        print(json.dumps(result, indent=2, ensure_ascii=False))

    # 退出码
    all_issues = (
        validator.issues["missing_message"]
        | validator.issues.get("missing_field", set())
        | validator.issues.get("kotlin_missing", set())
    )
    sys.exit(1 if all_issues else 0)


if __name__ == "__main__":
    main()
