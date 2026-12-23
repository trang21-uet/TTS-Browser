"""Small drawn widgets: the status dot and the rounded pill label."""

from __future__ import annotations

import tkinter as tk

from . import scaling, theme
from .rounded_shapes import render


class Dot(tk.Canvas):
    SIZE = 8

    def __init__(self, parent: tk.Misc, color: str = theme.OFF_DOT, background: str = theme.SURFACE):
        super().__init__(parent, bg=background, highlightthickness=0, bd=0)
        self._color = color
        self._draw()
        scaling.register(self)

    def _draw(self) -> None:
        size = scaling.px(self.SIZE)
        self.config(width=size, height=size)
        self.delete("all")
        self.create_oval(0, 0, size - 1, size - 1, fill=self._color, outline=self._color)

    def rescale(self) -> None:
        self._draw()

    def set(self, color: str) -> None:
        self._color = color
        self._draw()

    def set_surface(self, color: str) -> None:
        self.config(bg=color)


class Pill(tk.Canvas):
    """Text on a fully rounded background: `Pill(parent, "Cho phép", theme.PILL_OK, surface)`."""

    HEIGHT = 22  # design pixels

    def __init__(self, parent: tk.Misc, text: str, colors: tuple[str, str], background: str):
        super().__init__(parent, bg=background, highlightthickness=0, bd=0)
        self._text, self._colors, self._surface = text, colors, background
        self._font = theme.font(12, bold=True)
        self._image: tk.PhotoImage | None = None
        self._paint()
        scaling.register(self)

    @staticmethod
    def height() -> int:
        return scaling.px(Pill.HEIGHT)

    def _paint(self) -> None:
        bg, fg = self._colors
        width, height = self._font.measure(self._text) + scaling.px(20), self.height()
        self.config(width=width, height=height, bg=self._surface)
        self._image = render(self, width, height, height // 2, bg, None, self._surface)
        self.delete("all")
        self.create_image(0, 0, anchor="nw", image=self._image)
        self.create_text(width // 2, height // 2, text=self._text, fill=fg, font=self._font)

    def rescale(self) -> None:
        self._paint()

    def set_surface(self, color: str) -> None:
        self._surface = color
        self._paint()
