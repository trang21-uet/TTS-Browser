"""Button with rounded corners drawn on a Canvas: "primary" is filled with the accent, "ghost" is outlined."""

from __future__ import annotations

import tkinter as tk
from collections.abc import Callable

from . import scaling, theme
from .rounded_shapes import render

# kind -> (fill, outline, text, hover fill)
KINDS = {"primary": (theme.ACCENT, theme.ACCENT, theme.ACCENT_TEXT, theme.ACCENT_HOVER),
         "ghost": (None, theme.BORDER_STRONG, theme.TEXT, theme.HOVER_BUTTON)}
DISABLED = (theme.BORDER_STRONG, theme.BORDER_STRONG, theme.OFF_DOT)


class RoundedButton(tk.Canvas):
    """min_width and padx are in design pixels."""

    def __init__(self, parent: tk.Misc, text: str, command: Callable[[], None], kind: str = "ghost",
                 background: str = theme.BG, min_width: int = 0, padx: int = 16):
        super().__init__(parent, bg=background, highlightthickness=0, bd=0)
        self._command, self._kind, self._surface = command, kind, background
        self._min_width, self._padx = min_width, padx
        self._text = text
        self._hover = self._disabled = False
        self._image: tk.PhotoImage | None = None
        self._size = (0, 0)
        self.bind("<Enter>", lambda _e: self._set_hover(True))
        self.bind("<Leave>", lambda _e: self._set_hover(False))
        self.bind("<ButtonRelease-1>", self._click)
        self._draw()
        scaling.register(self)

    def rescale(self) -> None:
        self._draw()

    def set(self, text: str | None = None, kind: str | None = None) -> None:
        """Changes the label and/or the look; the button keeps at least min_width."""
        self._text = self._text if text is None else text
        self._kind = kind or self._kind
        self._draw()

    def state(self, flags: list[str]) -> None:
        """ttk-style: state(["disabled"]) greys the button out, state(["!disabled"]) brings it back."""
        self._disabled = "disabled" in flags
        self._draw()

    def _set_hover(self, hover: bool) -> None:
        self._hover = hover
        self._draw()

    def _click(self, event: tk.Event) -> None:
        if not self._disabled and 0 <= event.x < self._size[0] and 0 <= event.y < self._size[1]:
            self._command()

    def _draw(self) -> None:
        label_font = theme.font(13, bold=self._kind == "primary")
        width = max(scaling.px(self._min_width), label_font.measure(self._text) + 2 * scaling.px(self._padx))
        height = scaling.px(theme.CONTROL_HEIGHT)
        self._size = (width, height)
        fill, outline, color, hover = KINDS[self._kind] if not self._disabled else (*DISABLED, None)
        fill = fill or self._surface
        if self._hover and not self._disabled:
            fill = hover
            outline = hover if self._kind == "primary" else outline
        self.config(width=width, height=height, cursor="" if self._disabled else "hand2")
        self._image = render(self, width, height, scaling.px(theme.RADIUS_CONTROL), fill, outline, self._surface)
        self.delete("all")
        self.create_image(0, 0, anchor="nw", image=self._image)
        self.create_text(width // 2, height // 2, text=self._text, fill=color, font=label_font)
