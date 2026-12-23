"""A frame with rounded corners and a thin border, drawn behind it; children go in `.body`."""

from __future__ import annotations

import tkinter as tk

from . import scaling, theme
from .rounded_shapes import render


class RoundedFrame(tk.Frame):
    """As tall as its content, or as tall as pack/grid makes it; the body is inset so the corners stay round."""

    def __init__(self, parent: tk.Misc, fill: str = theme.SURFACE, outline: str | None = theme.BORDER,
                 radius: int = theme.RADIUS_CARD, background: str = theme.BG):
        super().__init__(parent, bg=background)
        self._fill, self._outline, self._radius, self._background = fill, outline, radius, background
        self._canvas = tk.Canvas(self, width=1, height=1, bg=background, highlightthickness=0, bd=0)
        self._canvas.place(x=0, y=0, relwidth=1, relheight=1)
        self._image: tk.PhotoImage | None = None
        self._size = (2, 2)
        self.body = tk.Frame(self, bg=fill)
        self.body.pack(fill="both", expand=True)
        self._inset()
        self._canvas.bind("<Configure>", self._draw)
        scaling.register(self)

    def _inset(self) -> None:
        pad = round(scaling.px(self._radius) * 0.35)
        self.body.pack_configure(padx=pad, pady=pad)

    def rescale(self) -> None:
        self._inset()
        self._paint()

    def set_outline(self, outline: str | None) -> None:
        self._outline = outline
        self._paint()

    def _draw(self, event: tk.Event) -> None:
        self._size = (max(2, event.width), max(2, event.height))
        self._paint()

    def _paint(self) -> None:
        self._image = render(self, *self._size, scaling.px(self._radius), self._fill, self._outline,
                             self._background)
        self._canvas.delete("frame")
        self._canvas.create_image(0, 0, anchor="nw", image=self._image, tags="frame")
