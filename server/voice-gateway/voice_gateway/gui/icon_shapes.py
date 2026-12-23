"""Line icons on a 24x24 grid, as polylines ("l") and closed outlines ("p"); smooth ones round their corners."""

from __future__ import annotations

import math

Point = tuple[float, float]
Stroke = tuple[str, list[Point], bool]  # (kind, points, smooth)


def arc(cx: float, cy: float, r: float, start: float, end: float, steps: int = 12) -> list[Point]:
    """Points of a circle arc, angles in degrees counter-clockwise from the right (y points down on screen)."""
    return [(cx + r * math.cos(math.radians(a)), cy - r * math.sin(math.radians(a)))
            for a in (start + (end - start) * i / steps for i in range(steps + 1))]


def _rect(x0: float, y0: float, x1: float, y1: float) -> Stroke:
    return "p", [(x0, y0), (x1, y0), (x1, y1), (x0, y1)], False


_EYE: list[Stroke] = [("p", [(2, 12), (7, 7), (12, 5), (17, 7), (22, 12), (17, 17), (12, 19), (7, 17)], True),
                      ("p", arc(12, 12, 3, 0, 360, 16)[:-1], True)]

ICONS: dict[str, list[Stroke]] = {
    "edit": [("p", [(4, 20), (8, 20), (19, 9), (15, 5), (4, 16)], False), ("l", [(13.5, 6.5), (17.5, 10.5)], False)],
    "lock": [_rect(5, 11, 19, 20), ("l", [(8, 11), (8, 8)] + arc(12, 8, 4, 180, 0) + [(16, 11)], False)],
    "lock_open": [_rect(5, 11, 19, 20), ("l", [(8, 11), (8, 8)] + arc(12, 8, 4, 180, 30), False)],
    "trash": [("l", [(4, 7), (20, 7)], False), ("l", [(9, 7), (9, 4), (15, 4), (15, 7)], False),
              ("l", [(6, 7), (7, 20), (17, 20), (18, 7)], False)],
    "play": [("p", [(8, 5), (19, 12), (8, 19)], False)],
    "waveform": [("l", [(x, 12 - h), (x, 12 + h)], False) for x, h in ((4, 2), (8, 5), (12, 8), (16, 4), (20, 2))],
    "rename": [("l", [(7, 5), (10, 5)], False), ("l", [(14, 5), (17, 5)], False), ("l", [(12, 5), (12, 19)], False),
               ("l", [(7, 19), (10, 19)], False), ("l", [(14, 19), (17, 19)], False)],
    "eye": _EYE,
    "eye_off": _EYE + [("l", [(4, 4), (20, 20)], False)],
}
