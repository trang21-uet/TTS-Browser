"""Top row of the window: the title on the left, a one-line summary of the three services on the right."""

from __future__ import annotations

import tkinter as tk

from . import scaling, theme
from .status_widgets import Dot


class HeaderBar(tk.Frame):
    def __init__(self, parent: tk.Misc):
        super().__init__(parent, bg=theme.BG)
        tk.Label(self, text="Voice gateway", bg=theme.BG, fg=theme.TEXT, font=theme.font(18, bold=True)).pack(side="left")
        scaling.pack(tk.Label(self, text="TTS Browser", bg=theme.BG, fg=theme.MUTED, font=theme.font(13)),
                     side="left", padx=(12, 0), pady=(4, 0))
        self._text = tk.Label(self, bg=theme.BG, fg=theme.MUTED, font=theme.font(13))
        self._text.pack(side="right")
        self._dot = Dot(self, background=theme.BG)
        scaling.pack(self._dot, side="right", padx=(0, 8))

    def show(self, running: int, total: int = 3) -> None:
        self._dot.set(theme.ACCENT if running == total else theme.OFF_DOT if running == 0 else theme.WARN)
        self._text.config(text="Mọi dịch vụ đang chạy" if running == total else
                          "Đã tắt hết" if running == 0 else f"{running}/{total} dịch vụ đang chạy")
