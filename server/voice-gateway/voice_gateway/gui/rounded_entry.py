"""Single-line input with rounded corners: a tk.Entry (`.field`) inside a drawn border that lights up on focus."""

from __future__ import annotations

import tkinter as tk

from . import scaling, theme
from .rounded_shapes import render

PAD = 10  # design pixels between the border and the text


class RoundedEntry(tk.Canvas):
    def __init__(self, parent: tk.Misc, textvariable: tk.StringVar, width: int = 20, background: str = theme.BG,
                 field: str = theme.SURFACE, mono: bool = False):
        super().__init__(parent, bg=background, highlightthickness=0, bd=0)
        self._surface, self._field_color = background, field
        self.field = tk.Entry(self, textvariable=textvariable, width=width, font=theme.font(12 if mono else 13, mono=mono),
                              bd=0, highlightthickness=0, relief="flat", bg=field, fg=theme.TEXT,
                              insertbackground=theme.TEXT, disabledbackground=field, disabledforeground=theme.MUTED,
                              selectbackground=theme.BORDER_STRONG, selectforeground=theme.TEXT)
        self._window = self.create_window(0, 0, anchor="w", window=self.field)
        self._focused = False
        self._image: tk.PhotoImage | None = None
        self._size = (1, 1)
        self.field.bind("<FocusIn>", lambda _e: self._focus(True), add="+")
        self.field.bind("<FocusOut>", lambda _e: self._focus(False), add="+")
        self.bind("<Configure>", self._on_resize)
        self.bind("<Button-1>", lambda _e: self.field.focus_set())
        self._fit()
        scaling.register(self)

    def set_state(self, state: str) -> None:
        self.field.config(state=state)

    def rescale(self) -> None:
        self._fit()

    def _fit(self) -> None:
        """The wanted size follows the font; the window item follows the actual size."""
        self.config(width=self.field.winfo_reqwidth() + 2 * scaling.px(PAD), height=scaling.px(theme.CONTROL_HEIGHT))
        self._layout(self.winfo_width() or self.winfo_reqwidth(), scaling.px(theme.CONTROL_HEIGHT))

    def _focus(self, focused: bool) -> None:
        self._focused = focused
        self._paint()

    def _on_resize(self, event: tk.Event) -> None:
        self._layout(event.width, event.height)

    def _layout(self, width: int, height: int) -> None:
        pad = scaling.px(PAD)
        self._size = (max(2, width), max(2, height))
        self.coords(self._window, pad, height // 2)
        self.itemconfigure(self._window, width=max(1, width - 2 * pad))
        self._paint()

    def _paint(self) -> None:
        outline = theme.ACCENT if self._focused else theme.BORDER_STRONG
        self._image = render(self, *self._size, scaling.px(theme.RADIUS_CONTROL), self._field_color, outline,
                             self._surface)
        self.delete("frame")
        self.create_image(0, 0, anchor="nw", image=self._image, tags="frame")
        self.tag_lower("frame")
