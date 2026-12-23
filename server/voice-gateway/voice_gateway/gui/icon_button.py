"""Square icon button drawn on a Canvas: coloured line icon, rounded hover background, dimmed when disabled."""

from __future__ import annotations

import tkinter as tk
from collections.abc import Callable

from . import scaling, theme
from .icon_shapes import ICONS
from .rounded_shapes import render
from .tooltip import Tooltip

SIZE = 32  # design pixels
ICON = 18  # drawn size of the 24-unit icon grid


def size() -> int:
    return scaling.px(SIZE)


class IconButton(tk.Canvas):
    def __init__(self, parent: tk.Misc, icon: str, color: str, command: Callable[[], None],
                 tip: str = "", enabled: bool = True, background: str = theme.SURFACE):
        super().__init__(parent, bg=background, highlightthickness=0, bd=0)
        self._icon, self._color, self._command, self._enabled = icon, color, command, enabled
        self._surface = background
        self._hover = False
        self._image: tk.PhotoImage | None = None
        self.tooltip = Tooltip(self, lambda: tip)
        self.bind("<Enter>", lambda _e: self._set_hover(True), add="+")
        self.bind("<Leave>", lambda _e: self._set_hover(False), add="+")
        self.bind("<ButtonRelease-1>", self._click)
        self._draw()
        scaling.register(self)

    def rescale(self) -> None:
        self._draw()

    def set_surface(self, color: str) -> None:
        self._surface = color
        self.config(bg=color)
        self._draw()

    def _set_hover(self, hover: bool) -> None:
        self._hover = hover and self._enabled
        self._draw()

    def _click(self, event: tk.Event) -> None:
        if self._enabled and 0 <= event.x < size() and 0 <= event.y < size():
            self.tooltip.hide()
            self._command()

    def _draw(self) -> None:
        total = size()
        self.config(width=total, height=total, cursor="hand2" if self._enabled else "")
        self.delete("all")
        if self._hover:
            self._image = render(self, total, total, scaling.px(theme.RADIUS_CONTROL), theme.HOVER_BUTTON, None,
                                 self._surface)
            self.create_image(0, 0, anchor="nw", image=self._image)
        color = self._color if self._enabled else theme.blend(self._color, theme.SURFACE, 0.28)
        icon = scaling.px(ICON)
        scale, offset = icon / 24, (total - icon) / 2
        for kind, points, smooth in ICONS[self._icon]:
            flat = [c for x, y in points for c in (offset + x * scale, offset + y * scale)]
            if kind == "p":
                flat += flat[:2]
            self.create_line(*flat, fill=color, width=scaling.px(2), capstyle="round", joinstyle="round",
                             smooth=smooth)
