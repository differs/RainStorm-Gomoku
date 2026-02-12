#!/usr/bin/env python3
"""
AsyncAPI 代码生成器

从 asyncapi.yaml 生成 Rust 和 Kotlin 代码。
"""

import json
import argparse
import sys
import yaml
from pathlib import Path
from typing import Dict, List, Any, Optional
from dataclasses import dataclass, field


@dataclass
class FieldInfo:
    name: str
    type_name: str
    required: bool = False
    description: str = ""


@dataclass
class MessageInfo:
    type_value: str
    name: str
    direction: str
    fields: List[FieldInfo] = field(default_factory=list)
    description: str = ""


class CodeGenerator:
    def __init__(self, asyncapi_file: str):
        self.asyncapi_file = asyncapi_file
        self.spec: Optional[Dict] = None
        self.messages: Dict[str, MessageInfo] = {}
        self._load_spec()

    def _load_spec(self):
        with open(self.asyncapi_file, "r", encoding="utf-8") as f:
            content = f.read()
            if content.strip().startswith("asyncapi:"):
                self.spec = yaml.safe_load(content)
            else:
                self.spec = json.loads(content)

    def parse_messages(self):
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

    def _parse_message(self, name: str, schema: Dict, direction: str):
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
            # 清理描述（只保留第一行）
            description = field_def.get("description", "")
            if description:
                # 只取第一行作为描述
                first_line = description.split("\n")[0].strip()
                # 移除 Markdown 列表格式
                if first_line.startswith(("• ", "- ", "* ")):
                    first_line = first_line[2:].strip()
                description = first_line

            fields.append(
                FieldInfo(
                    name=field_name,
                    type_name=field_type,
                    required=field_name in required,
                    description=description,
                )
            )

        self.messages[type_value] = MessageInfo(
            type_value=type_value,
            name=name,
            direction=direction,
            fields=fields,
            description=schema.get("description", ""),
        )

    def _parse_field_type(self, field_def: Any) -> str:
        if isinstance(field_def, str):
            return field_def

        if isinstance(field_def, dict):
            # 处理数组
            if field_def.get("type") == "array":
                items = field_def.get("items", {})
                item_type = self._parse_field_type(items)
                return f"Vec<{item_type}>"

            # 处理枚举
            if "enum" in field_def:
                return "String"

            # 处理引用
            if "$ref" in field_def:
                return field_def["$ref"].split("/")[-1]

            # 处理可空类型 - 多种格式
            type_field = field_def.get("type", [])

            # 格式1: type: ["string", "null"]
            if isinstance(type_field, list) and "null" in type_field:
                actual_types = [t for t in type_field if t != "null"]
                if actual_types:
                    base_type = self._parse_field_type({"type": actual_types[0]})
                    return f"Option<{base_type}>"
                else:
                    return "Option<String>"

            # 格式2: type: "array" + additionalProperties 或 items
            if isinstance(type_field, str):
                if type_field == "array":
                    items = field_def.get("items", {})
                    item_type = self._parse_field_type(items)
                    return f"Vec<{item_type}>"

                return type_field

            return field_def.get("type", "unknown")

        return "unknown"

    def _rust_field_type(self, type_str: str) -> str:
        type_map = {
            "string": "String",
            "integer": "i32",
            "number": "f64",
            "boolean": "bool",
        }

        if type_str.startswith("Option<"):
            inner = type_str[7:-1]
            return f"Option<{self._rust_field_type(inner)}>"

        if type_str.startswith("Vec<"):
            inner = type_str[4:-1]
            return f"Vec<{self._rust_field_type(inner)}>"

        return type_map.get(type_str, type_str)

    def _kotlin_field_type(self, type_str: str) -> str:
        type_map = {
            "string": "String",
            "integer": "Int",
            "number": "Double",
            "boolean": "Boolean",
        }

        # 处理 Option
        if type_str.startswith("Option<"):
            inner = type_str[7:-1]
            return f"{self._kotlin_field_type(inner)}?"

        # 处理 Vec
        if type_str.startswith("Vec<"):
            inner = type_str[4:-1]
            return f"List<{self._kotlin_field_type(inner)}>"

        return type_map.get(type_str, type_str)

    def _kotlin_field_name(self, name: str) -> str:
        parts = name.split("_")
        return parts[0] + "".join(p.title() for p in parts[1:])

    def generate_rust(self, output_dir: str = "generated/rust"):
        """生成 Rust 代码"""
        output_path = Path(output_dir)
        output_path.mkdir(parents=True, exist_ok=True)

        # 生成 mod.rs
        mod_content = """// AsyncAPI 生成的 Rust 协议代码
// 此文件由 generate_code.py 自动生成

pub mod protocol;
"""
        (output_path / "mod.rs").write_text(mod_content)

        # 生成 protocol.rs
        lines = [
            "//! AsyncAPI 生成的 Rust 协议代码",
            "//!",
            "//! 此文件由 generate_code.py 自动生成",
            "//! 根据 asyncapi.yaml 定义的消息格式生成",
            "",
            "use serde::{Deserialize, Serialize};",
            "",
            "/// 客户端消息枚举（C → S）",
            "#[derive(Serialize, Deserialize, Debug, Clone)]",
            '#[serde(tag = "type")]',
            "pub enum ClientMessage {",
        ]

        for msg_type, msg in sorted(self.messages.items()):
            if msg.direction == "C2S":
                if not msg.fields:
                    lines.append(f'    #[serde(rename = "{msg_type}")]')
                    lines.append(f"    {msg.name},")
                else:
                    lines.append(f'    #[serde(rename = "{msg_type}")]')
                    lines.append(f"    {msg.name} {{")
                    for field in msg.fields:
                        field_type = self._rust_field_type(field.type_name)
                        lines.append(f"        /// {field.description}")
                        lines.append(f"        {field.name}: {field_type},")
                    lines.append("    },")

        lines.extend(
            [
                "}",
                "",
                "/// 服务端消息枚举（S → C）",
                "#[derive(Serialize, Deserialize, Debug, Clone)]",
                '#[serde(tag = "type")]',
                "pub enum ServerMessage {",
            ]
        )

        for msg_type, msg in sorted(self.messages.items()):
            if msg.direction == "S2C":
                if not msg.fields:
                    lines.append(f'    #[serde(rename = "{msg_type}")]')
                    lines.append(f"    {msg.name},")
                else:
                    lines.append(f'    #[serde(rename = "{msg_type}")]')
                    lines.append(f"    {msg.name} {{")
                    for field in msg.fields:
                        field_type = self._rust_field_type(field.type_name)
                        lines.append(f"        /// {field.description}")
                        lines.append(f"        {field.name}: {field_type},")
                    lines.append("    },")

        lines.append("}")

        (output_path / "protocol.rs").write_text("\n".join(lines))
        print(f"✅ Rust 代码已生成到: {output_dir}")

    def generate_kotlin(self, output_dir: str = "generated/kotlin"):
        """生成 Kotlin 代码"""
        output_path = Path(output_dir)
        output_path.mkdir(parents=True, exist_ok=True)

        # 生成 ServerMessages.kt
        lines = [
            "package com.gomoku.client.data.dto",
            "",
            "import kotlinx.serialization.SerialName",
            "import kotlinx.serialization.Serializable",
            "",
            "sealed class ServerMessage {",
            "    abstract val type: String",
            "}",
            "",
        ]

        for msg_type, msg in sorted(self.messages.items()):
            if msg.direction == "S2C":
                if not msg.fields:
                    lines.extend(
                        [
                            "@Serializable",
                            f'@SerialName("{msg_type}")',
                            f"data object {msg.name} : ServerMessage() {{",
                            f'    override val type: String = "{msg_type}"',
                            "}",
                            "",
                        ]
                    )
                else:
                    lines.append(f"@Serializable")
                    lines.append(f'@SerialName("{msg_type}")')
                    lines.append(f"data class {msg.name}(")
                    for field in msg.fields:
                        type_str = self._kotlin_field_type(field.type_name)
                        # 如果类型已经包含可空标记，不再添加
                        if "?" in type_str:
                            nullable = ""
                        else:
                            nullable = "?" if not field.required else ""
                        lines.append(
                            f'    @SerialName("{field.name}") val {self._kotlin_field_name(field.name)}: {type_str}{nullable} = null,'
                        )
                    lines.extend(
                        [
                            ") : ServerMessage() {",
                            f'    override val type: String = "{msg_type}"',
                            "}",
                            "",
                        ]
                    )

        (output_path / "ServerMessages.kt").write_text("\n".join(lines))

        # 生成 ClientMessages.kt
        lines = [
            "package com.gomoku.client.data.dto",
            "",
            "import kotlinx.serialization.SerialName",
            "import kotlinx.serialization.Serializable",
            "",
            "sealed class ClientMessage {",
            "    abstract val type: String",
            "}",
            "",
        ]

        for msg_type, msg in sorted(self.messages.items()):
            if msg.direction == "C2S":
                if not msg.fields:
                    lines.extend(
                        [
                            "@Serializable",
                            f'@SerialName("{msg_type}")',
                            f"data object {msg.name} : ClientMessage() {{",
                            f'    override val type: String = "{msg_type}"',
                            "}",
                            "",
                        ]
                    )
                else:
                    lines.append(f"@Serializable")
                    lines.append(f'@SerialName("{msg_type}")')
                    lines.append(f"data class {msg.name}(")
                    for field in msg.fields:
                        type_str = self._kotlin_field_type(field.type_name)
                        # 如果类型已经包含可空标记，不再添加
                        if "?" in type_str:
                            nullable = ""
                        else:
                            nullable = "?" if not field.required else ""
                        lines.append(
                            f'    @SerialName("{field.name}") val {self._kotlin_field_name(field.name)}: {type_str}{nullable} = null,'
                        )
                    lines.extend(
                        [
                            ") : ClientMessage() {",
                            f'    override val type: String = "{msg_type}"',
                            "}",
                            "",
                        ]
                    )

        (output_path / "ClientMessages.kt").write_text("\n".join(lines))
        print(f"✅ Kotlin 代码已生成到: {output_dir}")


def main():
    parser = argparse.ArgumentParser(description="AsyncAPI 代码生成器")
    parser.add_argument(
        "--asyncapi", "-a", default="asyncapi.yaml", help="AsyncAPI 规范文件"
    )
    parser.add_argument("--rust", "-r", action="store_true", help="只生成 Rust 代码")
    parser.add_argument(
        "--kotlin", "-k", action="store_true", help="只生成 Kotlin 代码"
    )
    parser.add_argument("--output", "-o", default="generated", help="输出目录")

    args = parser.parse_args()

    generator = CodeGenerator(args.asyncapi)
    generator.parse_messages()

    if not args.rust and not args.kotlin:
        generator.generate_rust(f"{args.output}/rust")
        generator.generate_kotlin(f"{args.output}/kotlin")
    else:
        if args.rust:
            generator.generate_rust(f"{args.output}/rust")
        if args.kotlin:
            generator.generate_kotlin(f"{args.output}/kotlin")


if __name__ == "__main__":
    main()
