"""One row of a DataTable: text and pill cells on the left, the icon buttons pinned to the right."""

from __future__ import annotations

import tkinter as tk
from collections.abc import Callable
from dataclasses import dataclass

from . import scaling, theme
from .icon_button import IconButton, size as icon_size
from .status_widgets import Pill

ROW_HEIGHT = 50   # design pixels, like the rest
PAD = 16
GAP = 12
BUTTON_GAP = 2

PILLS = {"pill_ok": theme.PILL_OK, "pill_off": theme.PILL_OFF, "pill_muted": theme.PILL_MUTED}
# style -> (colour, bold, mono)
TEXTS = {"name": (theme.TEXT, True, False), "name_dim": (theme.DIM, True, False),
         "muted": (theme.TEXT_SOFT, False, False), "mono": (theme.MONO_TEXT, False, True),
         "danger": (theme.PILL_OFF[1], False, False)}


@dataclass(frozen=True)
class Cell:
    text: str
    style: str = "muted"


@dataclass(frozen=True)
class Action:
    """An icon button; `command` receives the row id (a bound method, so equal rows compare equal)."""
    icon: str
    color: str
    tip: str
    command: Callable[[str], None]
    enabled: bool = True


@dataclass(frozen=True)
class Row:
    iid: str
    cells: tuple[Cell, ...]
    actions: tuple[Action, ...] = ()


class RowView(tk.Frame):
    def __init__(self, parent: tk.Misc, row: Row, on_double: Callable[[str], None] | None):
        super().__init__(parent, height=scaling.px(ROW_HEIGHT), bg=theme.SURFACE)
        self.pack_propagate(False)
        self.grid_propagate(False)
        self._line = tk.Frame(self, height=scaling.px(1), bg=theme.BORDER)
        self._line.place(x=0, y=0, relwidth=1)
        self._widths: list[int] = []
        self.cells: list[tk.Misc] = [self._cell(c) for c in row.cells]
        self.buttons = [IconButton(self, a.icon, a.color, lambda a=a: a.command(row.iid), a.tip, a.enabled)
                        for a in row.actions]
        self.bind("<Configure>", lambda _e: self.layout(), add="+")
        scaling.register(self)
        for widget in [self, *self.winfo_children()]:
            widget.bind("<Enter>", self._enter, add="+")
            widget.bind("<Leave>", self._maybe_leave, add="+")
            if on_double:
                widget.bind("<Double-1>", lambda _e: on_double(row.iid), add="+")

    def _cell(self, cell: Cell) -> tk.Misc:
        if cell.style in PILLS:
            return Pill(self, cell.text, PILLS[cell.style], theme.SURFACE)
        color, bold, mono = TEXTS[cell.style]
        label_font = theme.font(12, mono=True) if mono else theme.font(13, bold=bold)
        return tk.Label(self, text=cell.text, fg=color, bg=theme.SURFACE, anchor="w", font=label_font)

    def rescale(self) -> None:
        self.config(height=scaling.px(ROW_HEIGHT))
        self._line.config(height=scaling.px(1))
        self.layout()

    def set_widths(self, widths: list[int]) -> None:
        self._widths = widths
        self.layout()

    def layout(self) -> None:
        body_top = scaling.px(1)  # below the hairline
        body_height = scaling.px(ROW_HEIGHT) - body_top
        pad, gap, button = scaling.px(PAD), scaling.px(GAP), icon_size()
        x = pad
        for widget, width in zip(self.cells, self._widths):
            if isinstance(widget, Pill):
                widget.place(x=x, y=body_top + (body_height - Pill.height()) // 2)
            else:
                widget.place(x=x, y=body_top, width=max(1, width - gap), height=body_height)
            x += width
        right = self.winfo_width() - pad
        for widget in reversed(self.buttons):
            right -= button
            widget.place(x=right, y=body_top + (body_height - button) // 2)
            right -= scaling.px(BUTTON_GAP)

    def _enter(self, _event: tk.Event) -> None:
        self._paint(theme.HOVER_ROW)

    def _maybe_leave(self, _event: tk.Event) -> None:
        self.after_idle(self._check_pointer)

    def _check_pointer(self) -> None:
        if not self.winfo_exists():
            return
        under = self.winfo_containing(*self.winfo_pointerxy())
        if under is None or not str(under).startswith(str(self)):
            self._paint(theme.SURFACE)

    def _paint(self, color: str) -> None:
        self.config(bg=color)
        for widget in self.cells + self.buttons:
            if hasattr(widget, "set_surface"):
                widget.set_surface(color)
            else:
                widget.config(bg=color)
