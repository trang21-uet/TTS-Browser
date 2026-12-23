"""Scrollable dark table: a header, 50px rows with a hairline between them and, optionally, a column of
icon buttons pinned to the right edge (so it never scrolls out of sight)."""

from __future__ import annotations

import tkinter as tk
from collections.abc import Callable
from dataclasses import dataclass
from tkinter import ttk

from . import scaling, theme
from .icon_button import size as icon_size
from .rounded_frame import RoundedFrame
from .table_row import BUTTON_GAP, GAP, PAD, Row, RowView

HEADER_HEIGHT = 38  # design pixels


@dataclass(frozen=True)
class Column:
    title: str
    weight: float = 1.0


class DataTable(RoundedFrame):
    def __init__(self, parent: tk.Misc, columns: list[Column], action_slots: int = 0, action_title: str = "Thao tác",
                 on_double: Callable[[str], None] | None = None):
        super().__init__(parent)
        self.columns = columns
        self.on_double = on_double
        self._action_slots = action_slots
        self._rows: list[Row] | None = None
        self._views: list[RowView] = []
        self._widths: list[int] = []
        body = self.body
        body.columnconfigure(0, weight=1)
        body.rowconfigure(1, weight=1)

        self.header = tk.Frame(body, height=scaling.px(HEADER_HEIGHT), bg=theme.SURFACE)
        self.header.grid(row=0, column=0, sticky="ew")
        self.header.grid_propagate(False)
        self._titles = [tk.Label(self.header, text=c.title, fg=theme.MUTED, bg=theme.SURFACE, anchor="w",
                                 font=theme.font(12, bold=True)) for c in columns]
        self._action_title = tk.Label(self.header, text=action_title if action_slots else "", fg=theme.MUTED,
                                      bg=theme.SURFACE, anchor="e", font=theme.font(12, bold=True))
        self.canvas = tk.Canvas(body, bg=theme.SURFACE, highlightthickness=0, bd=0,
                                yscrollincrement=scaling.px(25))
        self.canvas.grid(row=1, column=0, sticky="nsew")
        self.scrollbar = ttk.Scrollbar(body, orient="vertical", command=self.canvas.yview)
        self.canvas.configure(yscrollcommand=self.scrollbar.set)
        self.rows_frame = tk.Frame(self.canvas, bg=theme.SURFACE)
        self._window = self.canvas.create_window(0, 0, anchor="nw", window=self.rows_frame)
        self.canvas.bind("<Configure>", self._on_canvas_resize)
        self.rows_frame.bind("<Configure>", lambda _e: self._update_scroll())
        self.bind_all("<MouseWheel>", self._wheel, add="+")

    # -- content ---------------------------------------------------------------------------

    def set_rows(self, rows: list[Row]) -> None:
        """Shows [rows]; does nothing (keeps the scroll position) when they equal what is shown."""
        if rows == self._rows:
            return
        self._rows = rows
        top = self.canvas.yview()[0]
        for view in self._views:
            view.destroy()
        self._views = [RowView(self.rows_frame, row, self.on_double) for row in rows]
        for view in self._views:
            view.pack(fill="x")
            view.set_widths(self._widths)
        self.update_idletasks()
        self._update_scroll()
        self.canvas.yview_moveto(top)

    # -- layout ----------------------------------------------------------------------------

    @property
    def _action_width(self) -> int:
        return self._action_slots * (icon_size() + scaling.px(BUTTON_GAP)) - scaling.px(BUTTON_GAP) \
            if self._action_slots else 0

    def rescale(self) -> None:
        super().rescale()
        self.header.config(height=scaling.px(HEADER_HEIGHT))
        self.canvas.config(yscrollincrement=scaling.px(25))
        self._layout(self.canvas.winfo_width())

    def _on_canvas_resize(self, event: tk.Event) -> None:
        self.canvas.itemconfigure(self._window, width=event.width)
        self._layout(event.width)

    def _layout(self, width: int) -> None:
        pad, gap, header = scaling.px(PAD), scaling.px(GAP), scaling.px(HEADER_HEIGHT)
        usable = max(1, width - 2 * pad - self._action_width - (gap if self._action_width else 0))
        total = sum(c.weight for c in self.columns)
        self._widths = [int(usable * c.weight / total) for c in self.columns]
        x = pad
        for label, column_width in zip(self._titles, self._widths):
            label.place(x=x, y=0, width=max(1, column_width - gap), height=header)
            x += column_width
        if self._action_width:
            self._action_title.place(x=width - pad - self._action_width, y=0, width=self._action_width, height=header)
        for view in self._views:
            view.set_widths(self._widths)
        self._update_scroll()

    def _update_scroll(self) -> None:
        height = self.rows_frame.winfo_reqheight()
        self.canvas.configure(scrollregion=(0, 0, 1, height))
        if height > self.canvas.winfo_height() > 1:
            self.scrollbar.grid(row=1, column=1, sticky="ns")
        else:
            self.scrollbar.grid_remove()
            self.canvas.yview_moveto(0)

    def _wheel(self, event: tk.Event) -> None:
        under = self.winfo_containing(event.x_root, event.y_root)
        if under is not None and str(under).startswith(str(self)) \
                and self.rows_frame.winfo_reqheight() > self.canvas.winfo_height():
            self.canvas.yview_scroll(-1 if event.delta > 0 else 1, "units")
