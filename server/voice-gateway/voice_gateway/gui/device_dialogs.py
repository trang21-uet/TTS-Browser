"""Dialogs for adding/editing a device and for showing a new token once."""

from __future__ import annotations

import re
import tkinter as tk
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


class TokenDialog(simpledialog.Dialog):
    """Shows a token once, with a button to copy it."""

    def __init__(self, parent: tk.Misc, device_name: str, token: str):
        self._device_name = device_name
        self._token = token
        super().__init__(parent, "Token mới")

    def body(self, master: tk.Frame):
        ttk.Label(master, text=f"Token của \"{self._device_name}\"").grid(row=0, column=0, sticky="w")
        var = tk.StringVar(value=self._token)
        entry = ttk.Entry(master, textvariable=var, width=56, state="readonly")
        entry.grid(row=1, column=0, sticky="we", pady=4)
        ttk.Label(master, foreground="#b00", wraplength=420, justify="left",
                  text="Token chỉ hiện một lần và không được lưu trên máy này. Dán vào app: "
                       "Cài đặt → VieNeu → Token. Mất token thì bấm \"Đổi token\".").grid(row=2, column=0, sticky="w")
        return entry

    def buttonbox(self):
        box = ttk.Frame(self)
        ttk.Button(box, text="Sao chép", command=self._copy).pack(side="left", padx=4, pady=6)
        ttk.Button(box, text="Đóng", command=self.ok, default="active").pack(side="left", padx=4, pady=6)
        self.bind("<Escape>", self.cancel)
        box.pack()

    def _copy(self) -> None:
        self.clipboard_clear()
        self.clipboard_append(self._token)
        self.update()  # keep the clipboard content after the dialog closes
