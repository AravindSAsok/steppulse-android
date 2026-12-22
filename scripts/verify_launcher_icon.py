#!/usr/bin/env python3
"""Verify StepPulse launcher icon resources before uploading the APK."""
from __future__ import annotations
import struct
import zipfile
import zlib
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
APK = ROOT / "app/build/outputs/apk/debug/app-debug.apk"
ANDROID = "{http://schemas.android.com/apk/res/android}"

def validate_png(data: bytes, label: str) -> None:
    if not data.startswith(b"\x89PNG\r\n\x1a\n"):
        raise SystemExit(f"FAIL: {label} is not a PNG")
    offset, idat = 8, bytearray()
    saw_ihdr = saw_iend = False
    while offset < len(data):
        if offset + 12 > len(data):
            raise SystemExit(f"FAIL: truncated chunk in {label}")
        size = struct.unpack(">I", data[offset:offset+4])[0]
        kind = data[offset+4:offset+8]
        end = offset + 8 + size
        if end + 4 > len(data):
            raise SystemExit(f"FAIL: truncated {kind!r} in {label}")
        payload = data[offset+8:end]
        expected = struct.unpack(">I", data[end:end+4])[0]
        actual = zlib.crc32(kind + payload) & 0xffffffff
        if actual != expected:
            raise SystemExit(f"FAIL: invalid {kind.decode('ascii', 'replace')} CRC in {label}")
        if kind == b"IHDR":
            saw_ihdr = True
        elif kind == b"IDAT":
            idat.extend(payload)
        elif kind == b"IEND":
            saw_iend = True
            offset = end + 4
            break
        offset = end + 4
    if not (saw_ihdr and saw_iend):
        raise SystemExit(f"FAIL: incomplete PNG in {label}")
    try:
        zlib.decompress(bytes(idat))
    except zlib.error as exc:
        raise SystemExit(f"FAIL: invalid PNG pixel stream in {label}: {exc}")

def check_adaptive(path: Path) -> None:
    root = ET.parse(path).getroot()
    if root.tag != "adaptive-icon":
        raise SystemExit(f"FAIL: {path} is not an adaptive icon")
    required = {"background", "foreground", "monochrome"}
    actual = {item.tag for item in root}
    if not required.issubset(actual):
        raise SystemExit(f"FAIL: {path} is missing {required - actual}")

manifest = ET.parse(ROOT / "app/src/main/AndroidManifest.xml").getroot()
application = manifest.find("application")
if application is None:
    raise SystemExit("FAIL: manifest has no application element")
if application.get(ANDROID + "icon") != "@mipmap/ic_launcher":
    raise SystemExit("FAIL: android:icon is not @mipmap/ic_launcher")
if application.get(ANDROID + "roundIcon") != "@mipmap/ic_launcher_round":
    raise SystemExit("FAIL: android:roundIcon is not @mipmap/ic_launcher_round")

res = ROOT / "app/src/main/res"
for name in ("ic_launcher.xml", "ic_launcher_round.xml"):
    check_adaptive(res / "mipmap-anydpi-v26" / name)
for name in ("ic_launcher_background.xml", "ic_launcher_foreground.xml", "ic_launcher_monochrome.xml"):
    if not (res / "drawable" / name).is_file():
        raise SystemExit(f"FAIL: missing drawable/{name}")
for rel in ("drawable/ic_launcher.png", "mipmap-xxxhdpi/ic_launcher.png"):
    validate_png((res / rel).read_bytes(), f"source {rel}")

if not APK.is_file():
    raise SystemExit(f"FAIL: APK missing: {APK}")
with zipfile.ZipFile(APK) as apk:
    names = set(apk.namelist())
    expected = {
        "AndroidManifest.xml", "resources.arsc",
        "res/mipmap-anydpi-v26/ic_launcher.xml",
        "res/mipmap-anydpi-v26/ic_launcher_round.xml",
        "res/drawable/ic_launcher_background.xml",
        "res/drawable/ic_launcher_foreground.xml",
        "res/drawable/ic_launcher_monochrome.xml",
    }
    missing = expected - names
    if missing:
        raise SystemExit(f"FAIL: APK missing icon resources: {sorted(missing)}")
    bitmap_names = [name for name in names if name.endswith("/ic_launcher.png")]
    if not bitmap_names:
        raise SystemExit("FAIL: no legacy launcher bitmap in APK")
    for name in bitmap_names:
        validate_png(apk.read(name), f"APK {name}")
    arsc = apk.read("resources.arsc")
    for name in (b"ic_launcher", b"ic_launcher_round", b"ic_launcher_foreground",
                 b"ic_launcher_background", b"ic_launcher_monochrome"):
        if name not in arsc:
            raise SystemExit(f"FAIL: {name.decode()} missing from resources.arsc")

print("PASS: normal and round launcher icons are declared in the manifest")
print("PASS: adaptive icon XML includes foreground, background and monochrome")
print("PASS: source and APK launcher PNGs have valid CRCs and pixel streams")
print("PASS: built APK includes all launcher icon resource entries")
