"""Resolve a stable tag and Android version without reusing a release."""
import os
import re
import sys
from pathlib import Path
from xml.etree import ElementTree as ET

SEMVER = r"(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)"
ANDROID = "{http://schemas.android.com/apk/res/android}"


def version(value, prefix=""):
    m = re.fullmatch(prefix + SEMVER, value, flags=re.ASCII)
    return tuple(int(v) for v in m.groups()) if m else None


def select(manifest, refs, releases, published, head):
    attrib = ET.parse(manifest).getroot().attrib
    requested = version(attrib[ANDROID + "versionName"])
    if requested is None or requested == (0, 0, 0):
        raise ValueError("Manifest versionName must be x.y.z")
    tag_ref = {}
    for line in refs.splitlines():
        sha, ref = line.split("\t")
        if ref.startswith("refs/tags/"):
            tag = ref.removeprefix("refs/tags/")
            if not tag.endswith("^{}"):
                tag_ref.setdefault(tag, sha)
            else:
                tag_ref[tag.removesuffix("^{}")] = sha
    occupied = [v for t in set(tag_ref) | set(releases.splitlines())
                if (v := version(t, "v")) is not None]
    newest = max(occupied, default=(0, 0, 0))
    for tag in published.splitlines():
        if version(tag, "v") is not None and tag_ref.get(tag) == head:
            return {"skip": "true", "tag": tag}
    chosen = requested if requested > newest else (newest[0], newest[1], newest[2] + 1)
    major, minor, patch = chosen
    if minor >= 1000 or patch >= 10000:
        raise ValueError("Version component exceeds Android encoding range")
    code = major * 10_000_000 + minor * 10_000 + patch
    if not int(attrib[ANDROID + "versionCode"]) <= code <= 2_100_000_000:
        raise ValueError("Computed Android versionCode is invalid or lower than the manifest")
    name = ".".join(map(str, chosen))
    return {"skip": "false", "tag": "v" + name, "name": name, "code": str(code)}


if __name__ == "__main__":
    manifest, refs, releases, published = map(Path, sys.argv[1:5])
    result = select(manifest, refs.read_text(), releases.read_text(),
                    published.read_text(), os.environ["GITHUB_SHA"])
    for key, value in result.items():
        print(f"{key}={value}")
