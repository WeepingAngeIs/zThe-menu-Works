#!/usr/bin/env python3
"""Create The Menu Works' original deterministic geometric animation fixture.

This is asset authoring, not a build or test. No image, font or network input is
used. Reproduce with Python 3 and Pillow; the GIF writer's byte output is pinned
by the Pillow version documented in docs/ASSET_LICENSES.md.

Copyright (c) 2026 anya6666. All rights reserved.
"""

from __future__ import annotations

import hashlib
import math
from pathlib import Path

from PIL import Image, ImageDraw, __version__ as pillow_version


SIZE = 128
FRAME_COUNT = 12
FRAME_DURATION_MS = 160
OUTPUT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/themenuworks/demo/orbit.gif"

# Palette index zero is transparent. A fixed palette avoids quantization choices.
COLORS = [
    (0, 0, 0),        # transparent
    (44, 38, 77),     # outline
    (190, 168, 239),  # lavender moon
    (244, 187, 210),  # blush details
    (157, 225, 236),  # cyan orbiting star
    (255, 239, 216),  # cream highlights
    (107, 91, 155),   # muted orbit line
    (247, 243, 255),  # pale sparkle
]
PALETTE = [component for color in COLORS for component in color] + [0] * (768 - 3 * len(COLORS))


def star(cx: float, cy: float, radius: float, rotation: float = -math.pi / 2) -> list[tuple[int, int]]:
    points = []
    for vertex in range(10):
        distance = radius if vertex % 2 == 0 else radius * .44
        angle = rotation + vertex * math.pi / 5
        points.append((round(cx + math.cos(angle) * distance), round(cy + math.sin(angle) * distance)))
    return points


def make_frame(index: int) -> Image.Image:
    frame = Image.new("P", (SIZE, SIZE), color=0)
    frame.putpalette(PALETTE)
    draw = ImageDraw.Draw(frame)

    # An asymmetric crescent and fixed blush diamond make accidental stretching
    # or rotation visible in a screenshot; the orbital motion exposes stale frames.
    draw.ellipse((17, 28, 111, 102), outline=6, width=2)
    draw.ellipse((29, 31, 86, 93), fill=1)
    draw.ellipse((32, 34, 84, 90), fill=2)
    draw.ellipse((47, 24, 100, 79), fill=0)
    draw.arc((36, 39, 78, 86), 93, 178, fill=5, width=3)
    draw.polygon([(89, 102), (93, 108), (89, 114), (85, 108)], fill=3)
    draw.line([(25, 13), (25, 23)], fill=7, width=2)
    draw.line([(20, 18), (30, 18)], fill=7, width=2)

    angle = index * 2 * math.pi / FRAME_COUNT
    cx = 64 + 47 * math.cos(angle)
    cy = 65 + 37 * math.sin(angle)
    draw.polygon(star(cx, cy, 10, angle - math.pi / 2), fill=1)
    draw.polygon(star(cx, cy, 7, angle - math.pi / 2), fill=4)
    return frame


def main() -> None:
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    frames = [make_frame(index) for index in range(FRAME_COUNT)]
    frames[0].save(
        OUTPUT,
        format="GIF",
        save_all=True,
        append_images=frames[1:],
        duration=FRAME_DURATION_MS,
        loop=0,
        transparency=0,
        background=0,
        disposal=2,
        optimize=False,
    )
    data = OUTPUT.read_bytes()
    print(f"Fixture: {OUTPUT}")
    print(f"Pillow: {pillow_version}")
    print(f"Bytes: {len(data)}")
    print(f"SHA-256: {hashlib.sha256(data).hexdigest()}")


if __name__ == "__main__":
    main()
