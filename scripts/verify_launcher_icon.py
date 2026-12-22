#!/usr/bin/env python3
"""Deeply verify StepPulse launcher icon source, compiled manifest and APK resources."""
from __future__ import annotations

import struct
import zipfile
import zlib
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
APK = ROOT / "app/build/outputs/apk/debug/app-debug.apk"
ANDROID = "{http://schemas.android.com/apk/res/android}"


def u16(data: bytes, pos: int) -> int:
    return struct.unpack_from("<H", data, pos)[0]


def u32(data: bytes, pos: int) -> int:
    return struct.unpack_from("<I", data, pos)[0]


def decode_length8(data: bytes, pos: int) -> tuple[int, int]:
    first = data[pos]
    if first & 0x80:
        return ((first & 0x7F) << 8) | data[pos + 1], 2
    return first, 1


def decode_length16(data: bytes, pos: int) -> tuple[int, int]:
    first = u16(data, pos)
    if first & 0x8000:
        return ((first & 0x7FFF) << 16) | u16(data, pos + 2), 4
    return first, 2


def parse_string_pool(data: bytes, offset: int) -> tuple[list[str], int]:
    chunk_type, header_size, chunk_size = struct.unpack_from("<HHI", data, offset)
    if chunk_type != 0x0001:
        raise ValueError("Expected an Android string-pool chunk")
    string_count, _, flags, strings_start, _ = struct.unpack_from("<IIIII", data, offset + 8)
    utf8 = bool(flags & 0x100)
    strings: list[str] = []
    for index in range(string_count):
        relative = u32(data, offset + header_size + index * 4)
        pos = offset + strings_start + relative
        if utf8:
            _, n1 = decode_length8(data, pos)
            pos += n1
            byte_length, n2 = decode_length8(data, pos)
            pos += n2
            strings.append(data[pos:pos + byte_length].decode("utf-8", "replace"))
        else:
            char_length, n = decode_length16(data, pos)
            pos += n
            strings.append(data[pos:pos + char_length * 2].decode("utf-16le", "replace"))
    return strings, offset + chunk_size


def parse_binary_xml(data: bytes) -> list[tuple[str, dict[str, tuple[int, int, str | None]]]]:
    if len(data) < 8 or u16(data, 0) != 0x0003:
        raise ValueError("Expected compiled Android binary XML")
    strings: list[str] = []
    elements: list[tuple[str, dict[str, tuple[int, int, str | None]]]] = []
    offset = 8
    while offset < len(data):
        chunk_type, _, chunk_size = struct.unpack_from("<HHI", data, offset)
        if chunk_size <= 0 or offset + chunk_size > len(data):
            raise ValueError("Invalid binary XML chunk bounds")
        if chunk_type == 0x0001:
            strings, _ = parse_string_pool(data, offset)
        elif chunk_type == 0x0102:
            tag_index = u32(data, offset + 20)
            tag = strings[tag_index]
            attribute_start = u16(data, offset + 24)
            attribute_size = u16(data, offset + 26)
            attribute_count = u16(data, offset + 28)
            attrs: dict[str, tuple[int, int, str | None]] = {}
            first_attr = offset + 16 + attribute_start
            for index in range(attribute_count):
                a = first_attr + index * attribute_size
                _, name_index, raw_index = struct.unpack_from("<III", data, a)
                _, _, value_type, value_data = struct.unpack_from("<HBBI", data, a + 12)
                raw = strings[raw_index] if raw_index != 0xFFFFFFFF else None
                attrs[strings[name_index]] = (value_type, value_data, raw)
            elements.append((tag, attrs))
        offset += chunk_size
    return elements


def validate_png(data: bytes, label: str) -> tuple[int, int, int, int]:
    if not data.startswith(b"\x89PNG\r\n\x1a\n"):
        raise SystemExit(f"FAIL: {label} is not a PNG")
    offset = 8
    idat = bytearray()
    dimensions: tuple[int, int, int, int] | None = None
    saw_iend = False
    while offset < len(data):
        if offset + 12 > len(data):
            raise SystemExit(f"FAIL: truncated PNG chunk in {label}")
        length = struct.unpack_from(">I", data, offset)[0]
        kind = data[offset + 4:offset + 8]
        end = offset + 8 + length
        if end + 4 > len(data):
            raise SystemExit(f"FAIL: truncated {kind!r} chunk in {label}")
        payload = data[offset + 8:end]
        expected_crc = struct.unpack_from(">I", data, end)[0]
        actual_crc = zlib.crc32(kind + payload) & 0xFFFFFFFF
        if actual_crc != expected_crc:
            raise SystemExit(f"FAIL: invalid {kind.decode('ascii', 'replace')} CRC in {label}")
        if kind == b"IHDR":
            if len(payload) != 13:
                raise SystemExit(f"FAIL: invalid IHDR in {label}")
            width, height, bit_depth, color_type, compression, filtering, interlace = struct.unpack(">IIBBBBB", payload)
            if not width or not height or compression != 0 or filtering != 0 or interlace != 0:
                raise SystemExit(f"FAIL: unsupported or invalid PNG header in {label}")
            dimensions = (width, height, bit_depth, color_type)
        elif kind == b"IDAT":
            idat.extend(payload)
        elif kind == b"IEND":
            saw_iend = True
            offset = end + 4
            break
        offset = end + 4
    if dimensions is None or not saw_iend:
        raise SystemExit(f"FAIL: incomplete PNG in {label}")
    try:
        pixels = zlib.decompress(bytes(idat))
    except zlib.error as exc:
        raise SystemExit(f"FAIL: corrupt compressed pixel data in {label}: {exc}")
    width, height, bit_depth, color_type = dimensions
    channels = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}.get(color_type)
    if channels is None or bit_depth not in (1, 2, 4, 8, 16):
        raise SystemExit(f"FAIL: unsupported PNG color format in {label}")
    expected_raw = height * (1 + (width * channels * bit_depth + 7) // 8)
    if len(pixels) != expected_raw:
        raise SystemExit(f"FAIL: invalid decompressed pixel length in {label}")
    return dimensions


def parse_resource_table(data: bytes):
    if u16(data, 0) != 0x0002:
        raise ValueError("Expected Android resource table")
    global_strings: list[str] = []
    records: dict[int, list[dict[str, object]]] = {}
    offset = u16(data, 2)
    while offset < len(data):
        chunk_type, header_size, chunk_size = struct.unpack_from("<HHI", data, offset)
        if chunk_type == 0x0001:
            global_strings, _ = parse_string_pool(data, offset)
        elif chunk_type == 0x0200:
            package_id = u32(data, offset + 8)
            type_names, _ = parse_string_pool(data, offset + u32(data, offset + 268))
            key_names, _ = parse_string_pool(data, offset + u32(data, offset + 276))
            type_id_offset = u32(data, offset + 284) if header_size >= 288 else 0
            child = offset + header_size
            package_end = offset + chunk_size
            while child < package_end:
                child_type, child_header, child_size = struct.unpack_from("<HHI", data, child)
                if child_type == 0x0201:
                    local_type_id = data[child + 8]
                    type_id = local_type_id + type_id_offset
                    entry_count = u32(data, child + 12)
                    entries_start = u32(data, child + 16)
                    config = child + 20
                    config_size = u32(data, config)
                    density = u16(data, config + 14) if config_size >= 16 else 0
                    sdk_version = u16(data, config + 24) if config_size >= 26 else 0
                    type_name = type_names[local_type_id - 1]
                    for entry_index in range(entry_count):
                        entry_offset = u32(data, child + child_header + entry_index * 4)
                        if entry_offset == 0xFFFFFFFF:
                            continue
                        entry_pos = child + entries_start + entry_offset
                        entry_size, entry_flags, key_index = struct.unpack_from("<HHI", data, entry_pos)
                        if entry_flags & 0x0001:
                            continue
                        _, _, value_type, value_data = struct.unpack_from("<HBBI", data, entry_pos + entry_size)
                        value = global_strings[value_data] if value_type == 0x03 and value_data < len(global_strings) else None
                        resource_id = (package_id << 24) | (type_id << 16) | entry_index
                        records.setdefault(resource_id, []).append({
                            "type": type_name, "name": key_names[key_index], "density": density,
                            "sdk": sdk_version, "value_type": value_type, "value_data": value_data,
                            "value": value,
                        })
                child += child_size
        offset += chunk_size
    return records


def main() -> None:
    source_manifest = ET.parse(ROOT / "app/src/main/AndroidManifest.xml").getroot()
    source_app = source_manifest.find("application")
    if source_app is None:
        raise SystemExit("FAIL: source manifest has no application element")
    if source_app.get(ANDROID + "icon") != "@mipmap/ic_launcher":
        raise SystemExit("FAIL: source android:icon is not @mipmap/ic_launcher")
    if source_app.get(ANDROID + "roundIcon") != "@mipmap/ic_launcher_round":
        raise SystemExit("FAIL: source android:roundIcon is not @mipmap/ic_launcher_round")

    res = ROOT / "app/src/main/res"
    for filename in ("ic_launcher.xml", "ic_launcher_round.xml"):
        node = ET.parse(res / "mipmap-anydpi-v26" / filename).getroot()
        if node.tag != "adaptive-icon":
            raise SystemExit(f"FAIL: {filename} is not an adaptive icon")
        children = {child.tag: child.get(ANDROID + "drawable") for child in node}
        if set(children) != {"background", "foreground", "monochrome"}:
            raise SystemExit(f"FAIL: {filename} does not define exactly three adaptive layers")
        if children["background"] != "@drawable/ic_launcher_background":
            raise SystemExit(f"FAIL: {filename} background resource is incorrect")
        if children["foreground"] != "@drawable/ic_launcher_foreground_art":
            raise SystemExit(f"FAIL: {filename} foreground resource is incorrect")
        if children["monochrome"] != "@drawable/ic_launcher_foreground_art":
            raise SystemExit(f"FAIL: {filename} monochrome resource is incorrect")

    for relative in ("mipmap-xxxhdpi/ic_launcher.png", "mipmap-xxxhdpi/ic_launcher_round.png", "drawable-nodpi/ic_launcher_foreground_art.png"):
        validate_png((res / relative).read_bytes(), f"source {relative}")
    if not APK.is_file():
        raise SystemExit(f"FAIL: APK missing: {APK}")

    with zipfile.ZipFile(APK) as apk:
        names = set(apk.namelist())
        if "AndroidManifest.xml" not in names or "resources.arsc" not in names:
            raise SystemExit("FAIL: APK has no compiled manifest or resource table")
        manifest_elements = parse_binary_xml(apk.read("AndroidManifest.xml"))
        uses_sdk = next((attrs for tag, attrs in manifest_elements if tag == "uses-sdk"), None)
        min_sdk = uses_sdk.get("minSdkVersion") if uses_sdk else None
        if min_sdk is None or min_sdk[0] != 0x10 or min_sdk[1] < 26:
            raise SystemExit("FAIL: compiled manifest does not establish minSdkVersion >= 26")
        app_element = next((attrs for tag, attrs in manifest_elements if tag == "application"), None)
        if app_element is None:
            raise SystemExit("FAIL: compiled manifest has no application element")
        if app_element.get("icon", (None, None, None))[0] != 0x01:
            raise SystemExit("FAIL: compiled manifest android:icon is not a resource reference")
        if app_element.get("roundIcon", (None, None, None))[0] != 0x01:
            raise SystemExit("FAIL: compiled manifest android:roundIcon is not a resource reference")
        icon_id = app_element["icon"][1]
        round_icon_id = app_element["roundIcon"][1]
        if icon_id == round_icon_id:
            raise SystemExit("FAIL: normal and round launcher resources are not defined separately")

        resources = parse_resource_table(apk.read("resources.arsc"))
        for resource_id, expected_name in ((icon_id, "ic_launcher"), (round_icon_id, "ic_launcher_round")):
            entries = resources.get(resource_id, [])
            if not any(e["type"] == "mipmap" and e["name"] == expected_name and e["density"] == 0xFFFE and (e["sdk"] == 0 or e["sdk"] >= 26) and str(e["value"]).endswith(f"/{expected_name}.xml") for e in entries):
                raise SystemExit(f"FAIL: {expected_name} does not resolve to its anydpi-v26 adaptive XML")
            if not any(e["type"] == "mipmap" and e["name"] == expected_name and e["value"] and str(e["value"]).endswith(f"/{expected_name}.png") for e in entries):
                raise SystemExit(f"FAIL: {expected_name} is missing its legacy bitmap fallback")

        for xml_name in ("ic_launcher.xml", "ic_launcher_round.xml"):
            path = f"res/mipmap-anydpi-v26/{xml_name}"
            if path not in names:
                raise SystemExit(f"FAIL: APK is missing {path}")
            xml_elements = parse_binary_xml(apk.read(path))
            if not xml_elements or xml_elements[0][0] != "adaptive-icon":
                raise SystemExit(f"FAIL: packaged {xml_name} root is not adaptive-icon")
            refs = {}
            for tag, attrs in xml_elements:
                if tag in ("background", "foreground", "monochrome"):
                    item = attrs.get("drawable")
                    if item is None or item[0] != 0x01:
                        raise SystemExit(f"FAIL: {xml_name} {tag} drawable is not a resource reference")
                    refs[tag] = item[1]
            if set(refs) != {"background", "foreground", "monochrome"}:
                raise SystemExit(f"FAIL: {xml_name} is missing an adaptive icon layer")
            bg = resources.get(refs["background"], [])
            fg = resources.get(refs["foreground"], [])
            mono = resources.get(refs["monochrome"], [])
            if not any(e["type"] == "drawable" and e["name"] == "ic_launcher_background" for e in bg):
                raise SystemExit(f"FAIL: {xml_name} background reference does not resolve")
            expected_art = lambda values: any(e["type"] == "drawable" and e["name"] == "ic_launcher_foreground_art" and e["value"] and "ic_launcher_foreground_art.png" in str(e["value"]) for e in values)
            if not expected_art(fg) or refs["foreground"] != refs["monochrome"] or not expected_art(mono):
                raise SystemExit(f"FAIL: {xml_name} foreground/monochrome do not resolve to the matching shoe-and-pulse artwork")

        bitmap_paths = [n for n in names if n.endswith("/ic_launcher.png") or n.endswith("/ic_launcher_round.png") or n.endswith("/ic_launcher_foreground_art.png")]
        if not any("mipmap-xxxhdpi" in n and n.endswith("/ic_launcher.png") for n in bitmap_paths):
            raise SystemExit("FAIL: APK is missing the highest-density normal legacy icon")
        if not any("mipmap-xxxhdpi" in n and n.endswith("/ic_launcher_round.png") for n in bitmap_paths):
            raise SystemExit("FAIL: APK is missing the highest-density round legacy icon")
        if not any("drawable-nodpi" in n and n.endswith("/ic_launcher_foreground_art.png") for n in bitmap_paths):
            raise SystemExit("FAIL: APK is missing the adaptive foreground bitmap")
        for path in bitmap_paths:
            width, height, _, _ = validate_png(apk.read(path), f"APK {path}")
            if path.endswith("ic_launcher_foreground_art.png") and (width, height) != (216, 216):
                raise SystemExit("FAIL: adaptive foreground bitmap dimensions changed")

    print("PASS: compiled manifest uses explicit normal and round launcher resource IDs")
    print("PASS: resource table maps both icons to adaptive resources for API 26+")
    print("PASS: both compiled adaptive XMLs resolve background, foreground and monochrome")
    print("PASS: foreground and monochrome resolve to the matching shoe-and-pulse artwork")
    print("PASS: valid high-density legacy icon fallback is packaged")
    print("PASS: all packaged PNG chunk checksums and decompressed pixel lengths are valid")


if __name__ == "__main__":
    main()
