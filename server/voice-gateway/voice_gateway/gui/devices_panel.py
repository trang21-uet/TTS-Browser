"""Device list with add / edit / lock / new token / delete, plus the refused-requests list."""

from __future__ import annotations

import tkinter as tk
from datetime import datetime
from pathlib import Path
from tkinter import messagebox, ttk

from ..device_activity import read_denied, read_seen
from ..device_store import DeviceStore
from .device_dialogs import DeviceDialog, TokenDialog

REASONS = {"unauthorized": "Sai token", "device_disabled": "Thiết bị bị khóa",
           "ip_not_allowed": "IP chưa cho phép", "rate_limited": "Gọi quá nhiều"}


def local_time(iso: str | None) -> str:
    if not iso:
        return ""
    try:
        return datetime.fromisoformat(iso).astimezone().strftime("%d/%m %H:%M:%S")
    except ValueError:
        return iso


def _tree(parent: tk.Misc, columns: list[tuple[str, str, int]]) -> ttk.Treeview:
    tree = ttk.Treeview(parent, columns=[c[0] for c in columns], show="headings", height=8)
    for key, title, width in columns:
        tree.heading(key, text=title)
        tree.column(key, width=width, anchor="w")
    return tree


class DevicesPanel(ttk.Frame):
    def __init__(self, parent: tk.Misc, store: DeviceStore, data_dir: Path):
        super().__init__(parent, padding=6)
        self.store = store
        self.seen_path = data_dir / "device-activity.json"
        self._rows: list | None = None
        self.tree = _tree(self, [("name", "Thiết bị", 150), ("status", "Trạng thái", 80),
                                 ("ips", "IP được phép", 160), ("last_ip", "IP gần nhất", 130),
                                 ("last_seen", "Gọi gần nhất", 110), ("requests", "Số lần gọi", 80)])
        self.tree.pack(fill="both", expand=True)
        self.tree.bind("<Double-1>", lambda _e: self.edit())
        bar = ttk.Frame(self)
        bar.pack(fill="x", pady=(6, 0))
        for text, cmd in [("Thêm thiết bị", self.add), ("Sửa", self.edit), ("Khóa / Mở khóa", self.toggle),
                          ("Đổi token", self.regenerate), ("Xóa", self.delete)]:
            ttk.Button(bar, text=text, command=cmd).pack(side="left", padx=(0, 6))

    def refresh(self) -> None:
        seen = read_seen(self.seen_path)
        rows = []
        for d in self.store.all():
            s = seen.get(d.id, {})
            rows.append((d.id, (d.name, "Cho phép" if d.enabled else "Đã khóa",
                                ", ".join(d.allowed_ips) or "Mọi IP", s.get("last_ip", ""),
                                local_time(s.get("last_seen")), s.get("requests", ""))))
        if rows == self._rows:
            return  # unchanged: leave the list (and the user's scroll position) alone
        self._rows = rows
        selected = self.tree.selection()
        self.tree.delete(*self.tree.get_children())
        for iid, values in rows:
            self.tree.insert("", "end", iid=iid, values=values)
        keep = [i for i in selected if self.tree.exists(i)]
        if keep:
            self.tree.selection_set(keep)

    def _selected(self) -> str | None:
        sel = self.tree.selection()
        if not sel:
            messagebox.showinfo("Chưa chọn", "Hãy chọn một thiết bị trong danh sách", parent=self)
            return None
        return sel[0]

    def _run(self, action) -> None:
        try:
            action()
        except (OSError, ValueError, KeyError) as e:
            messagebox.showerror("Không lưu được", str(e), parent=self)
        self.refresh()

    def add(self) -> None:
        dlg = DeviceDialog(self, "Thêm thiết bị")
        if dlg.result:
            def do():
                device, token = self.store.add(*dlg.result)
                TokenDialog(self, device.name, token)
            self._run(do)

    def edit(self) -> None:
        did = self._selected()
        device = did and self.store.get(did)
        if not device:
            return
        dlg = DeviceDialog(self, "Sửa thiết bị", device.name, device.allowed_ips)
        if dlg.result:
            name, ips = dlg.result
            self._run(lambda: self.store.update(did, name=name, allowed_ips=ips))

    def toggle(self) -> None:
        did = self._selected()
        device = did and self.store.get(did)
        if device:
            self._run(lambda: self.store.update(did, enabled=not device.enabled))

    def regenerate(self) -> None:
        did = self._selected()
        device = did and self.store.get(did)
        if device and messagebox.askyesno(
                "Đổi token", f"Token cũ của \"{device.name}\" sẽ ngừng hoạt động ngay. Tiếp tục?", parent=self):
            self._run(lambda: TokenDialog(self, device.name, self.store.regenerate_token(did)))

    def delete(self) -> None:
        did = self._selected()
        device = did and self.store.get(did)
        if device and messagebox.askyesno(
                "Xóa thiết bị", f"Xóa \"{device.name}\"? Thiết bị này sẽ không gọi được nữa.", parent=self):
            self._run(lambda: self.store.delete(did))


class DeniedPanel(ttk.Frame):
    def __init__(self, parent: tk.Misc, data_dir: Path):
        super().__init__(parent, padding=6)
        self.path = data_dir / "denied.log"
        self.tree = _tree(self, [("time", "Lúc", 110), ("ip", "IP", 130), ("reason", "Lý do", 120),
                                 ("device", "Thiết bị", 130), ("path", "Đường dẫn", 200)])
        self.tree.pack(fill="both", expand=True)
        self._stamp: tuple[int, int] | None = None

    def refresh(self) -> None:
        try:
            st = self.path.stat()
            stamp = (st.st_mtime_ns, st.st_size)
        except OSError:
            stamp = None
        if stamp == self._stamp:
            return
        self._stamp = stamp
        self.tree.delete(*self.tree.get_children())
        for e in read_denied(self.path):
            self.tree.insert("", "end", values=(local_time(e.get("time")), e.get("ip", ""),
                                                REASONS.get(e.get("reason"), e.get("reason", "")),
                                                e.get("device") or "", e.get("path", "")))
