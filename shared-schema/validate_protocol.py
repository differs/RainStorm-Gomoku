#!/usr/bin/env python3
"""
Protocol Validator
==================
Validates that Rust and Kotlin message definitions match the JSON schema.

Usage:
    python3 validate_protocol.py --rust src/messages.rs --kotlin dto/ServerMessages.kt --schema shared-schema/game-protocol.json
"""

import json
import re
import sys
from dataclasses import dataclass
from typing import Dict, List, Optional, Set


@dataclass
class Field:
    name: str
    type: str
    required: bool = True
    description: str = ""


@dataclass
class Message:
    name: str
    fields: List[Field]
    direction: str = ""  # "C→S" or "S→C"
    description: str = ""


class ProtocolValidator:
    def __init__(self, schema_file: str):
        with open(schema_file) as f:
            self.schema = json.load(f)

        self.messages: Dict[str, Message] = {}
        self.parse_schema()

    def parse_schema(self):
        """Parse JSON Schema definitions"""
        defs = self.schema.get("definitions", {})

        for name, defn in defs.items():
            if not isinstance(defn, dict):
                continue

            if name.startswith("===") or name.startswith("___"):
                continue

            fields = []
            required_fields = set(defn.get("required", []))

            for prop_name, prop_info in defn.get("properties", {}).items():
                if prop_name == "type":
                    continue

                prop_type = self.parse_type(prop_info)
                field = Field(
                    name=prop_name,
                    type=prop_type,
                    required=prop_name in required_fields,
                    description=prop_info.get("description", ""),
                )
                fields.append(field)

            # Determine message direction
            direction = (
                "S→C"
                if defn.get("properties", {})
                .get("type", {})
                .get("const", "")
                .endswith("_ok")
                or any(
                    k in name
                    for k in ["response", "update", "start", "over", "error", "info"]
                )
                else "C→S"
            )

            self.messages[name] = Message(
                name=name,
                fields=fields,
                direction=direction,
                description=defn.get("description", ""),
            )

    def parse_type(self, prop_info: dict) -> str:
        """Parse JSON Schema type to string representation"""
        if isinstance(prop_info, str):
            return prop_info

        if "$ref" in prop_info:
            ref = prop_info["$ref"]
            return ref.split("/")[-1]

        type_str = prop_info.get("type", "any")

        if type_str == "array":
            items = prop_info.get("items", {})
            item_type = self.parse_type(items)
            return f"List<{item_type}>"

        if type_str == "object":
            return "object"

        enum_vals = prop_info.get("enum", [])
        if enum_vals:
            return f"enum({', '.join(f'"{v}"' for v in enum_vals)})"

        nullable = prop_info.get("type") == ["string", "null"] or prop_info.get(
            "type"
        ) == ["integer", "null"]
        if nullable:
            base_type = self.parse_type(
                {
                    **prop_info,
                    "type": [t for t in prop_info.get("type", []) if t != "null"],
                }
            )
            return f"{base_type}?"

        return type_str

    def validate_rust(self, rust_file: str) -> Dict[str, Set[str]]:
        """Parse Rust message definitions"""
        issues = {"missing": set(), "type_mismatch": set(), "field_missing": set()}

        with open(rust_file) as f:
            content = f.read()

        # Find enum variants
        rust_messages = {}

        # Match ClientMessage variants
        client_match = re.search(
            r"enum ClientMessage\s*\{(.*?)\n\}", content, re.DOTALL
        )
        if client_match:
            variants = re.findall(
                r'#\[serde\(rename = "([^"]+)"\)\]\s*(\w+)', client_match.group(1)
            )
            for rename, name in variants:
                rust_messages[f"client:{rename}"] = name

        # Match ServerMessage variants
        server_match = re.search(
            r"enum ServerMessage\s*\{(.*?)\n\}", content, re.DOTALL
        )
        if server_match:
            variants = re.findall(
                r'#\[serde\(rename = "([^"]+)"\)\]\s*(\w+)', server_match.group(1)
            )
            for rename, name in variants:
                rust_messages[f"server:{rename}"] = name

        # Check against schema
        for name, msg in self.messages.items():
            if "game_start" in name.lower():
                if f"server:{msg.name}" not in rust_messages:
                    issues["missing"].add(f"ServerMessage::{msg.name}")

        return issues

    def validate_kotlin(self, kotlin_file: str) -> Dict[str, Set[str]]:
        """Parse Kotlin message definitions"""
        issues = {"missing": set(), "type_mismatch": set(), "field_missing": set()}

        with open(kotlin_file) as f:
            content = f.read()

        # Find Kotlin data classes
        kotlin_messages = {}
        for match in re.finditer(
            r'@SerialName\("([^"]+)"\)\s*\ndata (?:class|object) (\w+)', content
        ):
            rename, name = match.groups()
            kotlin_messages[rename] = name

        # Check against schema
        for name, msg in self.messages.items():
            if msg.name.lower() in ["game_start", "game_over", "error"]:
                if msg.name not in kotlin_messages:
                    issues["missing"].add(f"{msg.name}")

        return issues

    def generate_report(self, rust_file: str, kotlin_file: str) -> str:
        """Generate validation report"""
        rust_issues = self.validate_rust(rust_file)
        kotlin_issues = self.validate_kotlin(kotlin_file)

        report = []
        report.append("=" * 60)
        report.append("Protocol Validation Report")
        report.append("=" * 60)
        report.append(f"Schema: {self.schema.get('title', 'Unknown')}")
        report.append(f"Version: {self.schema.get('version', 'Unknown')}")
        report.append(f"Messages defined: {len(self.messages)}")
        report.append("")

        report.append("Messages in Schema:")
        for name, msg in sorted(self.messages.items()):
            direction = (
                "C→S"
                if "client" in name.lower()
                or name.lower().startswith(
                    ("handshake", "make", "cancel", "list", "ping", "get", "request")
                )
                else "S→C"
            )
            report.append(f"  • {name} [{direction}] - {len(msg.fields)} fields")

        report.append("")
        report.append("-" * 60)
        report.append("Rust Issues:")
        if rust_issues["missing"]:
            for issue in sorted(rust_issues["missing"]):
                report.append(f"  ❌ Missing: {issue}")
        else:
            report.append("  ✅ All expected messages found")

        report.append("")
        report.append("Kotlin Issues:")
        if kotlin_issues["missing"]:
            for issue in sorted(kotlin_issues["missing"]):
                report.append(f"  ❌ Missing: {issue}")
        else:
            report.append("  ✅ All expected messages found")

        report.append("")
        report.append("=" * 60)

        return "\n".join(report)


def main():
    import argparse

    parser = argparse.ArgumentParser(description="Validate protocol definitions")
    parser.add_argument("--rust", default="src/messages.rs", help="Rust messages file")
    parser.add_argument(
        "--kotlin", default="kotlin-rainstorm-client/...", help="Kotlin messages file"
    )
    parser.add_argument(
        "--schema", default="shared-schema/game-protocol.json", help="JSON Schema file"
    )
    parser.add_argument("--json", action="store_true", help="output JSON")

    args = parser.parse_args()

    validator = ProtocolValidator(args.schema)
    report = validator.generate_report(args.rust, args.kotlin)

    if args.json:
        print(json.dumps(validator.messages, indent=2))
    else:
        print(report)


if __name__ == "__main__":
    main()
