"""Card of one service (gateway, cloudflared, VieNeu): status dot, name, Bật/Tắt button, then the caller's rows."""

from __future__ import annotations

import tkinter as tk
from collections.abc import Callable
from . import scaling, theme
from .rounded_button import RoundedButton
from .rounded_frame import RoundedFrame
from .status_widgets import Dot


class ServiceCard(RoundedFrame):
    """`detail` holds the mono line (address, command, URL), `status` the status text, `config` the extra fields."""

    def __init__(self, parent: tk.Misc, name: str, on_toggle: Callable[[], None]):
        super().__init__(parent)
        body = self.body
        header = tk.Frame(body, bg=theme.SURFACE)
        scaling.pack(header, fill="x", padx=12, pady=(12, 0))
        self.dot = Dot(header)
        scaling.pack(self.dot, side="left", padx=(0, 10))
        tk.Label(header, text=name, bg=theme.SURFACE, fg=theme.TEXT, font=theme.font(14, bold=True)).pack(side="left")
        self.button = RoundedButton(header, "Bật", on_toggle, "primary", theme.SURFACE, min_width=64)
        self.button.pack(side="right")
        self.detail = tk.Frame(body, bg=theme.SURFACE)
        scaling.pack(self.detail, fill="x", padx=12, pady=(12, 0))
        self.status = tk.Label(body, bg=theme.SURFACE, fg=theme.MUTED, font=theme.font(12), anchor="w",
                               justify="left")
        scaling.pack(self.status, fill="x", padx=12, pady=(4, 0))
        self.config_frame = tk.Frame(body, bg=theme.SURFACE)
        scaling.pack(self.config_frame, fill="x", padx=12, pady=(10, 12))
        body.bind("<Configure>", lambda e: self.status.config(wraplength=max(50, e.width - 2 * scaling.px(12))), add="+")

    def show(self, running: bool, dot_color: str, status: str) -> None:
        self.button.set("Tắt" if running else "Bật", "ghost" if running else "primary")
        self.dot.set(dot_color)
        self.status.config(text=status)

    def mono_line(self, text: str = "") -> tk.Label:
        label = tk.Label(self.detail, text=text, bg=theme.SURFACE, fg=theme.MONO_TEXT, font=theme.font(12, mono=True),
                         anchor="w")
        label.pack(fill="x")
        return label
