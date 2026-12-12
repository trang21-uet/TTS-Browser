"""Dialogs for editing a device and for approving a pairing request."""

from __future__ import annotations

import re
import tkinter as tk
from typing import Callable
from tkinter import messagebox, simpledialog, ttk

from ..device_store import MAX_NAME_LENGTH, parse_networks


def split_ips(text: str) -> list[str]:
    return [p for p in re.split(r"[\s,;]+", text) if p]


class DeviceDialog(simpledialog.Dialog):
    """Asks for a device name and its allowed IPs; result is (name, ips) or None."""

    def __init__(self, parent: tk.Misc, title: str, name: str = "", ips: list[str] | None = None):
        self._name = name
        self._ips = ips or []
        self.result: tuple[str, list[str]] | None = None
        super().__init__(parent, title)

    def body(self, master: tk.Frame):
        ttk.Label(master, text="Tên thiết bị").grid(row=0, column=0, sticky="w")
        self.name_var = tk.StringVar(value=self._name)
        name_entry = ttk.Entry(master, textvariable=self.name_var, width=42)
        name_entry.grid(row=1, column=0, sticky="we", pady=(0, 8))
        ttk.Label(master, text="IP được phép (mỗi dòng một IP hoặc dải CIDR; để trống = mọi IP)").grid(
            row=2, column=0, sticky="w")
        self.ips_text = tk.Text(master, width=42, height=5)
        self.ips_text.insert("1.0", "\n".join(self._ips))
        self.ips_text.grid(row=3, column=0, sticky="we")
        ttk.Label(master, foreground="gray", wraplength=320, justify="left",
                  text="IP điện thoại đổi khi chuyển wifi/4G. Hãy để trống nếu không chắc, "
                       "rồi xem IP thật ở cột \"IP gần nhất\".").grid(row=4, column=0, sticky="w", pady=(4, 0))
        return name_entry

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
        box = ttk.Frame(self, padding=16)
        box.pack(fill="both", expand=True)
        ttk.Label(box, text="Một thiết bị muốn dùng gateway này").pack(anchor="w")
        info = ttk.Frame(box)
        info.pack(anchor="w", pady=(8, 8))
        for row, (label, value) in enumerate([("Thiết bị", request.get("name", "")), ("IP", request.get("ip", ""))]):
            ttk.Label(info, text=label, foreground="gray").grid(row=row, column=0, sticky="w", padx=(0, 12))
            ttk.Label(info, text=value).grid(row=row, column=1, sticky="w")
        code = request.get("code", "")
        ttk.Label(box, text=f"{code[:3]} {code[3:]}", font=("Segoe UI", 28, "bold")).pack(pady=(4, 4))
        ttk.Label(box, foreground="#b00", wraplength=320, justify="left",
                  text="Chỉ đồng ý khi mã này giống mã trên điện thoại.").pack(anchor="w")
        bar = ttk.Frame(box)
        bar.pack(pady=(12, 0))
        ttk.Button(bar, text="Đồng ý", command=lambda: self._answer(True)).pack(side="left", padx=4)
        ttk.Button(bar, text="Từ chối", command=lambda: self._answer(False)).pack(side="left", padx=4)
        self.protocol("WM_DELETE_WINDOW", lambda: self._answer(False))
        self.bind("<Escape>", lambda _e: self._answer(False))
        self.lift()
        self.attributes("-topmost", True)
        self.after(800, lambda: self.winfo_exists() and self.attributes("-topmost", False))
        self.focus_force()

    def _answer(self, ok: bool) -> None:
        self.destroy()
        self._on_answer(ok)
