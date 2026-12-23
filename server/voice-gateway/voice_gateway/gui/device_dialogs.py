"""Dialogs for editing a device and for approving a pairing request."""

from __future__ import annotations

import re
import tkinter as tk
from typing import Callable
from tkinter import messagebox

from ..device_store import MAX_NAME_LENGTH, parse_networks
from . import scaling, theme
from .dialog_base import ThemedDialog, label
from .rounded_button import RoundedButton
from .rounded_entry import RoundedEntry
from .rounded_frame import RoundedFrame


def split_ips(text: str) -> list[str]:
    return [p for p in re.split(r"[\s,;]+", text) if p]


class DeviceDialog(ThemedDialog):
    """Asks for a device name and its allowed IPs; result is (name, ips) or None."""

    def __init__(self, parent: tk.Misc, title: str, name: str = "", ips: list[str] | None = None):
        self._initial_name = name  # not _name: tkinter keeps the widget's own name there
        self._ips = ips or []
        self.result: tuple[str, list[str]] | None = None
        super().__init__(parent, title)

    def body(self, master: tk.Frame):
        master.config(bg=theme.BG, padx=scaling.spacing(16), pady=scaling.spacing(8))
        label(master, "Tên thiết bị").grid(row=0, column=0, sticky="w")
        self.name_var = tk.StringVar(value=self._initial_name)
        name_entry = RoundedEntry(master, self.name_var, width=42)
        name_entry.grid(row=1, column=0, sticky="we", pady=scaling.spacing((4, 10)))
        label(master, "IP được phép (mỗi dòng một IP hoặc dải CIDR; để trống = mọi IP)").grid(
            row=2, column=0, sticky="w")
        box = RoundedFrame(master, fill=theme.SURFACE, outline=theme.BORDER_STRONG, radius=theme.RADIUS_CONTROL)
        box.grid(row=3, column=0, sticky="we", pady=scaling.spacing((4, 0)))
        self.ips_text = tk.Text(box.body, width=42, height=5, bd=0, highlightthickness=0)
        self.ips_text.insert("1.0", "\n".join(self._ips))
        self.ips_text.pack(fill="both", expand=True)
        label(master, "IP điện thoại đổi khi chuyển wifi/4G. Hãy để trống nếu không chắc, "
                      "rồi xem IP thật ở cột \"IP gần nhất\".", muted=True, wraplength=scaling.px(320)).grid(
            row=4, column=0, sticky="w", pady=scaling.spacing((4, 0)))
        return name_entry.field

    def validate(self) -> bool:
        name = self.name_var.get().strip()
        if not name or len(name) > MAX_NAME_LENGTH:
            messagebox.showerror("Tên không hợp lệ", f"Tên thiết bị cần 1-{MAX_NAME_LENGTH} ký tự", parent=self)
            return False
        ips = split_ips(self.ips_text.get("1.0", "end"))
        try:
            parse_networks(ips)
        except ValueError as e:
            messagebox.showerror("IP không hợp lệ", str(e), parent=self)
            return False
        self.result = (name, ips)
        return True


class PairApprovalDialog(tk.Toplevel):
    """Asks whether to let a device in. Not modal, so the window keeps ticking while it is open
    (and can close it when the request expires). `on_answer(True/False)` runs once."""

    def __init__(self, parent: tk.Misc, request: dict, on_answer: Callable[[bool], None]):
        super().__init__(parent)
        self.request = request
        self._on_answer = on_answer
        self.title("Yêu cầu ghép nối")
        self.resizable(False, False)
        self.transient(parent.winfo_toplevel())
        self.config(bg=theme.BG)
        box = tk.Frame(self, bg=theme.BG, padx=scaling.spacing(20), pady=scaling.spacing(18))
        box.pack(fill="both", expand=True)
        label(box, "Một thiết bị muốn dùng gateway này").pack(anchor="w")
        info = tk.Frame(box, bg=theme.BG)
        info.pack(anchor="w", pady=scaling.spacing((8, 8)))
        for row, (name, value) in enumerate([("Thiết bị", request.get("name", "")), ("IP", request.get("ip", ""))]):
            label(info, name, muted=True).grid(row=row, column=0, sticky="w", padx=scaling.spacing((0, 12)))
            label(info, value).grid(row=row, column=1, sticky="w")
        code = request.get("code", "")
        tk.Label(box, text=f"{code[:3]} {code[3:]}", bg=theme.BG, fg=theme.ACCENT,
                 font=theme.font(38, bold=True, mono=True)).pack(pady=scaling.spacing((4, 4)))
        tk.Label(box, text="Chỉ đồng ý khi mã này giống mã trên điện thoại.", bg=theme.BG, fg=theme.WARN,
                 font=theme.font(13), wraplength=scaling.px(320), justify="left").pack(anchor="w")
        bar = tk.Frame(box, bg=theme.BG)
        bar.pack(pady=scaling.spacing((14, 0)))
        RoundedButton(bar, "Đồng ý", lambda: self._answer(True), "primary", min_width=96).pack(side="left", padx=scaling.spacing(4))
        RoundedButton(bar, "Từ chối", lambda: self._answer(False), min_width=96).pack(side="left", padx=scaling.spacing(4))
        self.protocol("WM_DELETE_WINDOW", lambda: self._answer(False))
        self.bind("<Escape>", lambda _e: self._answer(False))
        self.lift()
        self.attributes("-topmost", True)
        self.after(800, lambda: self.winfo_exists() and self.attributes("-topmost", False))
        self.focus_force()

    def _answer(self, ok: bool) -> None:
        self.destroy()
        self._on_answer(ok)
