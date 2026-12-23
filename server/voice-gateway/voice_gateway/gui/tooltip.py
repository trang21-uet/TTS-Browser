"""A small hover label for icon-only buttons."""

from __future__ import annotations

import tkinter as tk
from collections.abc import Callable

from . import scaling, theme


class Tooltip:
    def __init__(self, widget: tk.Misc, text: Callable[[], str], delay_ms: int = 450):
        self.widget, self.text, self.delay = widget, text, delay_ms
        self._tip: tk.Toplevel | None = None
        self._job: str | None = None
        widget.bind("<Enter>", self._schedule, add="+")
        widget.bind("<Leave>", self.hide, add="+")
        widget.bind("<ButtonPress>", self.hide, add="+")

    def _schedule(self, _event: tk.Event) -> None:
        self.hide()
        self._job = self.widget.after(self.delay, self._show)

    def _show(self) -> None:
        self._job = None
        text = self.text()
        if not text or not self.widget.winfo_exists():
            return
        self._tip = tip = tk.Toplevel(self.widget)
        tip.wm_overrideredirect(True)
        tip.attributes("-topmost", True)
        tk.Label(tip, text=text, bg=theme.HOVER_BUTTON, fg=theme.TEXT, font=theme.font(12), padx=scaling.px(8),
                 pady=scaling.px(3), highlightthickness=1, highlightbackground=theme.BORDER_STRONG).pack()
        x = self.widget.winfo_rootx() + self.widget.winfo_width() // 2 - tip.winfo_reqwidth() // 2
        tip.wm_geometry(f"+{x}+{self.widget.winfo_rooty() + self.widget.winfo_height() + 4}")

    def hide(self, _event: tk.Event | None = None) -> None:
        if self._job is not None:
            self.widget.after_cancel(self._job)
            self._job = None
        if self._tip is not None:
            self._tip.destroy()
            self._tip = None
