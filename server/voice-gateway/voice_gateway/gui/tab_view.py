"""Tabs with an underline instead of ttk.Notebook: the selected tab is bright with an accent underline."""

from __future__ import annotations

import tkinter as tk

from . import scaling, theme


class TabView(tk.Frame):
    """`tabs.add(panel, "Text")` where panel is a child of the TabView; `tabs.select(panel)` shows it."""

    def __init__(self, parent: tk.Misc):
        super().__init__(parent, bg=theme.BG)
        self._bar = tk.Frame(self, bg=theme.BG)
        self._bar.pack(fill="x")
        self._line = tk.Frame(self, height=scaling.px(1), bg=theme.BORDER)
        self._line.pack(fill="x")
        self.content = tk.Frame(self, bg=theme.BG)
        self.content.pack(fill="both", expand=True)
        self.content.grid_rowconfigure(0, weight=1)
        self.content.grid_columnconfigure(0, weight=1)
        self._tabs: dict[tk.Misc, tuple[tk.Label, tk.Frame]] = {}
        self._selected: tk.Misc | None = None
        scaling.register(self)

    def rescale(self) -> None:
        self._line.config(height=scaling.px(1))
        for label, underline in self._tabs.values():
            label.config(pady=scaling.px(9))
            underline.config(height=scaling.px(2))

    def add(self, panel: tk.Misc, text: str) -> None:
        cell = tk.Frame(self._bar, bg=theme.BG)
        scaling.pack(cell, side="left", padx=(0, 24))
        label = tk.Label(cell, text=text, bg=theme.BG, fg=theme.MUTED, font=theme.font(14, bold=True),
                         cursor="hand2", pady=scaling.px(9))
        label.pack()
        underline = tk.Frame(cell, height=scaling.px(2), bg=theme.BG)
        underline.pack(fill="x")
        label.bind("<Button-1>", lambda _e: self.select(panel))
        label.bind("<Enter>", lambda _e: panel is not self._selected and label.config(fg=theme.TEXT))
        label.bind("<Leave>", lambda _e: panel is not self._selected and label.config(fg=theme.MUTED))
        self._tabs[panel] = (label, underline)
        panel.grid(in_=self.content, row=0, column=0, sticky="nsew")
        if self._selected is None:
            self.select(panel)
        else:
            panel.grid_remove()

    def select(self, panel: tk.Misc) -> None:
        if self._selected is not None:
            label, underline = self._tabs[self._selected]
            label.config(fg=theme.MUTED)
            underline.config(bg=theme.BG)
            self._selected.grid_remove()
        self._selected = panel
        label, underline = self._tabs[panel]
        label.config(fg=theme.TEXT)
        underline.config(bg=theme.ACCENT)
        panel.grid()
