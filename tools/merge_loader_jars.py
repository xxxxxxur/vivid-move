#!/usr/bin/env python3
"""Create one Fabric + NeoForge jar without mixing their runtime namespaces.

Fabric production classes reference Intermediary Minecraft names, while
NeoForge production classes reference Mojang names. The NeoForge class tree is
therefore relocated as a complete, isolated copy instead of overwriting the
Fabric classes with identically named but binary-incompatible bytecode.
"""

from __future__ import annotations

import argparse
import struct
import zipfile
from pathlib import Path


SOURCE_INTERNAL = b"com/vividmove"
TARGET_INTERNAL = b"com/vividmove/universal/neoforge"
SOURCE_BINARY = b"com.vividmove"
TARGET_BINARY = b"com.vividmove.universal.neoforge"


def relocate_utf8(value: bytes) -> bytes:
    return value.replace(SOURCE_INTERNAL, TARGET_INTERNAL).replace(
        SOURCE_BINARY, TARGET_BINARY
    )


def relocate_class(data: bytes) -> bytes:
    if data[:4] != b"\xca\xfe\xba\xbe":
        raise ValueError("not a JVM class file")
    constant_pool_count = struct.unpack_from(">H", data, 8)[0]
    cursor = 10
    output = bytearray(data[:10])
    index = 1
    while index < constant_pool_count:
        tag = data[cursor]
        cursor += 1
        output.append(tag)
        if tag == 1:  # CONSTANT_Utf8
            length = struct.unpack_from(">H", data, cursor)[0]
            cursor += 2
            value = relocate_utf8(data[cursor : cursor + length])
            cursor += length
            output.extend(struct.pack(">H", len(value)))
            output.extend(value)
        elif tag in (3, 4):
            output.extend(data[cursor : cursor + 4])
            cursor += 4
        elif tag in (5, 6):
            output.extend(data[cursor : cursor + 8])
            cursor += 8
            index += 1
        elif tag in (7, 8, 16, 19, 20):
            output.extend(data[cursor : cursor + 2])
            cursor += 2
        elif tag in (9, 10, 11, 12, 17, 18):
            output.extend(data[cursor : cursor + 4])
            cursor += 4
        elif tag == 15:
            output.extend(data[cursor : cursor + 3])
            cursor += 3
        else:
            raise ValueError(f"unsupported constant-pool tag {tag}")
        index += 1
    output.extend(data[cursor:])
    return bytes(output)


def clone_info(info: zipfile.ZipInfo, name: str) -> zipfile.ZipInfo:
    result = zipfile.ZipInfo(name, info.date_time)
    result.compress_type = zipfile.ZIP_DEFLATED
    result.comment = info.comment
    result.extra = info.extra
    result.create_system = info.create_system
    result.external_attr = info.external_attr
    return result


def merge(fabric_path: Path, neo_path: Path, output_path: Path) -> None:
    output_path.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(fabric_path) as fabric, zipfile.ZipFile(neo_path) as neo:
        fabric_names = set(fabric.namelist())
        if "fabric.mod.json" not in fabric_names:
            raise ValueError(f"{fabric_path} is not a Fabric mod jar")
        if "META-INF/neoforge.mods.toml" not in neo.namelist():
            raise ValueError(f"{neo_path} is not a NeoForge mod jar")

        with zipfile.ZipFile(output_path, "w") as output:
            # Fabric remains in its original package and supplies shared assets.
            for info in fabric.infolist():
                if info.is_dir():
                    continue
                output.writestr(clone_info(info, info.filename), fabric.read(info))

            # NeoForge gets its own metadata and mixin configuration names.
            neo_toml = neo.read("META-INF/neoforge.mods.toml").decode("utf-8")
            neo_toml = neo_toml.replace(
                'config="vivid_move.mixins.json"',
                'config="vivid_move.neoforge.mixins.json"',
            ).replace(
                'config="vivid_move.client.mixins.json"',
                'config="vivid_move.neoforge.client.mixins.json"',
            )
            output.writestr("META-INF/neoforge.mods.toml", neo_toml)

            for source, target in (
                ("vivid_move.mixins.json", "vivid_move.neoforge.mixins.json"),
                ("vivid_move.client.mixins.json", "vivid_move.neoforge.client.mixins.json"),
            ):
                config = neo.read(source).replace(SOURCE_BINARY, TARGET_BINARY)
                output.writestr(target, config)

            relocated_count = 0
            for info in neo.infolist():
                if not info.filename.endswith(".class"):
                    continue
                target_name = info.filename.replace(
                    "com/vividmove/", "com/vividmove/universal/neoforge/", 1
                )
                if target_name == info.filename:
                    raise ValueError(f"unexpected NeoForge class path: {info.filename}")
                output.writestr(
                    clone_info(info, target_name), relocate_class(neo.read(info))
                )
                relocated_count += 1

    if relocated_count == 0:
        raise ValueError("NeoForge jar contained no relocatable classes")
    print(f"created {output_path} ({relocated_count} NeoForge classes relocated)")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("fabric", type=Path)
    parser.add_argument("neoforge", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    merge(args.fabric, args.neoforge, args.output)


if __name__ == "__main__":
    main()
