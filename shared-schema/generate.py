#!/usr/bin/env python3
"""
Generate Rust and Kotlin code from JSON Schema.
Proper type handling.
"""

import json
from pathlib import Path


def get_field_type(field_def, is_required=False):
    """Get proper type for a field definition."""
    if isinstance(field_def, str):
        return {
            "string": "String",
            "integer": "i32",
            "boolean": "bool",
            "number": "f32",
        }.get(field_def, "serde_json::Value")

    if not isinstance(field_def, dict):
        return "serde_json::Value"

    # Check for simple types
    field_type = field_def.get("type")

    # Handle simple string types
    if field_type == "string":
        return "String"
    if field_type == "integer":
        return "i32"
    if field_type == "boolean":
        return "bool"
    if field_type == "number":
        return "f32"

    # Handle array
    if field_type == "array":
        items = field_def.get("items", {})
        inner = get_field_type(items)
        return f"Vec<{inner}>"

    # Handle nullable
    if isinstance(field_type, list):
        base_types = [t for t in field_type if t != "null"]
        if len(base_types) == 1:
            base = get_field_type({"type": base_types[0]})
            return f"Option<{base}>"

    # Check for enum values
    if "enum" in field_def:
        return "String"

    # Check for $ref
    if "$ref" in field_def:
        ref = field_def["$ref"].split("/")[-1]
        # Map to proper Rust type
        ref_map = {
            "GameStart": "Box<ServerMessage>",
            "GameOver": "Box<ServerMessage>",
        }
        return ref_map.get(ref, ref)

    # Default
    return "serde_json::Value"


def get_kotlin_type(field_def, is_required=False):
    """Get proper Kotlin type for a field definition."""
    if isinstance(field_def, str):
        return {
            "string": "String",
            "integer": "Int",
            "boolean": "Boolean",
            "number": "Float",
        }.get(field_def, "Any")

    if not isinstance(field_def, dict):
        return "Any"

    field_type = field_def.get("type")

    # Handle nullable FIRST (before checking for array/object)
    if isinstance(field_type, list):
        base_types = [t for t in field_type if t != "null"]
        if len(base_types) == 1:
            base = get_kotlin_type({"type": base_types[0], **field_def})
            return f"{base}?"
        if len(base_types) == 0:
            return "Any?"

    if field_type == "string":
        return "String"
    if field_type == "integer":
        return "Int"
    if field_type == "boolean":
        return "Boolean"
    if field_type == "number":
        return "Float"

    if field_type == "array":
        items = field_def.get("items", {})
        inner = get_kotlin_type(items)
        return f"List<{inner}>"

    if "enum" in field_def:
        return "String"

    if "$ref" in field_def:
        ref = field_def["$ref"].split("/")[-1]
        return ref

    return "Any"


def generate_rust(schema):
    """Generate proper Rust code."""
    definitions = schema.get("definitions", {})

    messages = {}
    for name, defn in definitions.items():
        if name.startswith("=") or name.startswith("_"):
            continue
        if not isinstance(defn, dict):
            continue
        if "properties" not in defn:
            continue

        props = defn.get("properties", {})
        type_field = props.get("type", {})
        type_const = type_field.get("const", "") if isinstance(type_field, dict) else ""

        if not type_const:
            continue

        messages[type_const] = {
            "name": name,
            "props": props,
            "required": set(defn.get("required", [])),
        }

    lines = [
        "// Auto-generated from game-protocol.json",
        "// DO NOT EDIT - regenerate with: python3 generate.py",
        "",
        "use serde::{Deserialize, Serialize};",
        "",
        "#[derive(Serialize, Deserialize, Debug, Clone)]",
        '#[serde(tag = "type")]',
        "pub enum ServerMessage {",
    ]

    for msg_type in sorted(messages.keys()):
        info = messages[msg_type]
        props = info["props"]

        variant_name = "".join(w.title() for w in msg_type.split("_"))

        field_list = []
        for field_name, field_def in props.items():
            if field_name == "type":
                continue
            rust_type = get_field_type(field_def)
            field_list.append((field_name, rust_type))

        if field_list:
            field_str = ", ".join(f"{n}: {t}" for n, t in field_list)
            lines.append(f'    #[serde(rename = "{msg_type}")]')
            lines.append(f"    {variant_name} {{ {field_str} }},")
        else:
            lines.append(f'    #[serde(rename = "{msg_type}")]')
            lines.append(f"    {variant_name},")

    lines.extend(["}", ""])

    # PendingGameInfo
    if "pending_game_info" in messages:
        props = messages["pending_game_info"]["props"]
        lines.extend(
            [
                "#[derive(Serialize, Deserialize, Debug, Clone)]",
                "pub struct PendingGameInfo {",
            ]
        )
        for field_name, field_def in props.items():
            rust_type = get_field_type(field_def)
            lines.append(f"    pub {field_name}: {rust_type},")
        lines.extend(["}", ""])

    return "\n".join(lines)


def generate_kotlin(schema):
    """Generate proper Kotlin code."""
    definitions = schema.get("definitions", {})

    messages = {}
    for name, defn in definitions.items():
        if name.startswith("=") or name.startswith("_"):
            continue
        if not isinstance(defn, dict):
            continue
        if "properties" not in defn:
            continue

        props = defn.get("properties", {})
        type_field = props.get("type", {})
        type_const = type_field.get("const", "") if isinstance(type_field, dict) else ""

        if not type_const:
            continue

        messages[type_const] = {
            "name": name,
            "props": props,
            "required": set(defn.get("required", [])),
        }

    lines = [
        "// Auto-generated from game-protocol.json",
        "// DO NOT EDIT - regenerate with: python3 generate.py",
        "",
        "package com.gomoku.client.data.dto.protocol",
        "",
        "import kotlinx.serialization.SerialName",
        "import kotlinx.serialization.Serializable",
        "",
    ]

    for msg_type in sorted(messages.keys()):
        info = messages[msg_type]
        props = info["props"]

        class_name = "".join(w.title() for w in msg_type.split("_"))

        lines.append(f"@Serializable")
        lines.append(f'@SerialName("{msg_type}")')
        lines.append(f"data class {class_name}(")

        for field_name, field_def in props.items():
            if field_name == "type":
                continue
            kt = get_kotlin_type(field_def)
            # Check if type already includes nullable (avoid double nullable)
            field_type = field_def.get("type") if isinstance(field_def, dict) else None
            is_type_nullable = isinstance(field_type, list) and "null" in field_type
            nullable = (
                "?"
                if (field_name not in info["required"] and not is_type_nullable)
                else ""
            )
            lines.append(f"    val {field_name}: {kt}{nullable},")

        lines.append(")")
        lines.append("")

    lines.extend(
        [
            "// Sealed class for reconnect game_state",
            "@Serializable",
            "sealed class GameState {",
            '    @SerialName("game_start")',
            "    data class GameStartState(val data: GameStart) : GameState()",
            '    @SerialName("game_over")',
            "    data class GameOverState(val data: GameOver) : GameState()",
            "}",
        ]
    )

    return "\n".join(lines)


def main():
    import os
    import json
    import codecs

    schema_file = "/home/de/works/rainstorm/shared-schema/game-protocol.json"
    output_dir = "/home/de/works/rainstorm/shared-schema/generated"

    print(f"Loading schema from: {schema_file}")
    with codecs.open(schema_file, "r", encoding="utf-8-sig") as f:
        content = f.read()
    schema = json.loads(content)

    rust_code = generate_rust(schema)
    Path(
        "/home/de/works/rainstorm/shared-schema/generated/rust/protocol.rs"
    ).write_text(rust_code)
    print(
        "✅ Generated: /home/de/works/rainstorm/shared-schema/generated/rust/protocol.rs"
    )

    kotlin_code = generate_kotlin(schema)
    Path(
        "/home/de/works/rainstorm/shared-schema/generated/kotlin/GameProtocol.kt"
    ).write_text(kotlin_code)
    print(
        "✅ Generated: /home/de/works/rainstorm/shared-schema/generated/kotlin/GameProtocol.kt"
    )

    print(f"\n📁 Output: /home/de/works/rainstorm/shared-schema/generated/")


if __name__ == "__main__":
    main()
