"""Regenerate the desktop icons from the SVG masters with librsvg."""
from pathlib import Path
import re
import shutil
import struct
import subprocess


ROOT = Path(__file__).resolve().parents[1]
SIZES = (16, 24, 32, 48, 64, 128, 256)


def stamp_version(svg, version):
    """Keep the standalone SVG and its desktop renditions on the same release."""
    source = svg.read_text(encoding="utf-8")
    # Preserve the hand-edited SVG layout and namespace prefixes.
    def label(match):
        size = 17 if "hub" in svg.stem else 19
        # Reserve room for two-digit components within the monitor and page.
        size = min(size, round(size * 7 / (len(version) + 1), 2))
        opening = re.sub(r'font-size="[^"]+"', f'font-size="{size}"', match[1])
        return f"{opening}v{version}</text>"

    updated, count = re.subn(r'(<text id="app-version"[^>]*>)[^<]*</text>', label, source)
    if count != 1:
        raise ValueError(f"Expected one app-version label in {svg}")
    if updated != source:
        svg.write_text(updated, encoding="utf-8")


def rasterize(svg, size):
    return subprocess.check_output([
        "rsvg-convert", "--width", str(size), "--height", str(size), str(svg),
    ])


def write_windows_icon(svg):
    # Vista and later support lossless PNG frames inside ICO directories.
    frames = [rasterize(svg, size) for size in SIZES]
    directory = bytearray(struct.pack("<HHH", 0, 1, len(frames)))
    offset = 6 + 16 * len(frames)
    for size, frame in zip(SIZES, frames):
        dimension = size % 256  # Zero denotes 256 pixels in an ICO entry.
        directory.extend(struct.pack("<BBBBHHII", dimension, dimension, 0, 0,
                                     1, 32, len(frame), offset))
        offset += len(frame)
    svg.with_suffix(".ico").write_bytes(directory + b"".join(frames))


def main():
    properties = (ROOT / "gradle.properties").read_text(encoding="utf-8")
    release = re.search(r"^jvnVersion\s*=\s*(\d+\.\d+\.\d+)\s*$", properties, re.MULTILINE)
    if not release:
        raise ValueError("Expected jvnVersion=major.minor.patch in gradle.properties")
    for app in ("hub", "editor"):
        images = ROOT / f"modules/{app}/src/main/resources/com/jvn/{app}/images"
        svg = images / f"jvn_{app}_icon.svg"
        stamp_version(svg, release[1])
        svg.with_suffix(".png").write_bytes(rasterize(svg, 1024))
        write_windows_icon(svg)
        if app == "hub":
            # Preserve the public documentation URL for the Hub artwork.
            shutil.copyfile(svg, ROOT / "docs/assets/images/jvn_app_icon.svg")

    puppeteer = ROOT / "modules/editor/src/main/resources/com/jvn/editor/images/jvn_puppeteer_icon.svg"
    puppeteer.with_suffix(".png").write_bytes(rasterize(puppeteer, 512))


if __name__ == "__main__":
    main()
