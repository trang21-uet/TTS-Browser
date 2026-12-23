"""Anti-aliased rounded rectangles for Tk: corner pieces are rendered once (4x4 supersampling, blended with the
background colour) and copied into a PhotoImage together with solid fills, so the edges are exact pixels."""

from __future__ import annotations

import base64
import math
import struct
import tkinter as tk
import zlib

from . import scaling

SAMPLES = 4


def _rgb(color: str) -> tuple[int, int, int]:
    return int(color[1:3], 16), int(color[3:5], 16), int(color[5:7], 16)


def _png(size: int, rows: list[bytes]) -> bytes:
    def chunk(kind: bytes, data: bytes) -> bytes:
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
    header = struct.pack(">IIBBBBB", size, size, 8, 2, 0, 0, 0)
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header)
            + chunk(b"IDAT", zlib.compress(b"".join(rows))) + chunk(b"IEND", b""))


def _corner(master: tk.Misc, r: int, border: int, fill: str, outline: str, bg: str, left: bool,
            top: bool) -> tk.PhotoImage:
    """The r x r corner piece: outside the arc is [bg], the [border]px ring is [outline], inside is [fill]."""
    root = master._root()
    cache = root.__dict__.setdefault("_rounded_corners", {})  # per Tk instance: image names are per interpreter
    key = (r, border, fill, outline, bg, left, top)
    if key not in cache:
        colors = (_rgb(bg), _rgb(outline), _rgb(fill))
        rows = []
        for j in range(r):
            row = bytearray([0])
            for i in range(r):
                x0, y0 = (i if left else r - 1 - i), (j if top else r - 1 - j)
                total = [0, 0, 0]
                for sy in range(SAMPLES):
                    for sx in range(SAMPLES):
                        d = math.hypot(r - (x0 + (sx + .5) / SAMPLES), r - (y0 + (sy + .5) / SAMPLES))
                        for c, value in enumerate(colors[0] if d > r else colors[1] if d > r - border else colors[2]):
                            total[c] += value
                row += bytes(round(t / SAMPLES ** 2) for t in total)
            rows.append(bytes(row))
        cache[key] = tk.PhotoImage(master=master, data=base64.b64encode(_png(r, rows)))
    return cache[key]


def render(master: tk.Misc, width: int, height: int, radius: int, fill: str, outline: str | None, bg: str) -> tk.PhotoImage:
    """A width x height rounded rectangle on [bg]: [fill] inside, a 1 design-pixel [outline] around (none: just
    the fill). [radius] is in real pixels."""
    outline = outline or fill
    r = max(1, min(radius, width // 2, height // 2))
    border = min(scaling.px(1), r)
    image = tk.PhotoImage(master=master, width=width, height=height)

    def put(color: str, x0: int, y0: int, x1: int, y1: int) -> None:
        if x1 > x0 and y1 > y0:
            image.put(color, to=(x0, y0, x1, y1))

    put(outline, 0, r, width, height - r)
    put(fill, border, r, width - border, height - r)
    put(outline, r, 0, width - r, height)
    put(fill, r, border, width - r, height - border)
    for left in (True, False):
        for top in (True, False):
            piece = _corner(master, r, border, fill, outline, bg, left, top)
            image.tk.call(image.name, "copy", piece.name, "-to", 0 if left else width - r, 0 if top else height - r)
    return image
