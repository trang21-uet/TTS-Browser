"""Device list with pairing / edit / lock / delete, plus the refused-requests list."""

from __future__ import annotations

import tkinter as tk
from datetime import datetime
from pathlib import Path
from tkinter import messagebox

from ..device_activity import read_denied, read_seen
from ..device_store import DeviceStore
from . import scaling, theme
from .data_table import Column, DataTable
from .device_dialogs import DeviceDialog
from .pairing_panel import PairingPanel
from .table_row import Action, Cell, Row

REASONS = {"unauthorized": "Sai token", "device_disabled": "Thiết bị bị khóa",
           "ip_not_allowed": "IP chưa cho phép", "rate_limited": "Gọi quá nhiều",
           "pairing_closed": "Ghép nối chưa mở", "pairing_busy": "Quá nhiều yêu cầu ghép nối"}


def local_time(iso: str | None) -> str:
    if not iso:
        return ""
    try:
        return datetime.fromisoformat(iso).astimezone().strftime("%d/%m %H:%M:%S")
    except ValueError:
        return iso


class DevicesPanel(tk.Frame):
    def __init__(self, parent: tk.Misc, store: DeviceStore, data_dir: Path,
                 pairing_path: Path, requests_path: Path):
        super().__init__(parent, bg=theme.BG)
        scaling.configure(self, pady=20)
        self.store = store
        self.pairing = PairingPanel(self, store, pairing_path, requests_path, on_change=self.refresh)
        scaling.pack(self.pairing, fill="x", pady=(0, 16))
        self.seen_path = data_dir / "device-activity.json"
        self.table = DataTable(self, [Column("Thiết bị", 1.5), Column("Trạng thái", 0.8), Column("IP được phép", 1.4),
                                      Column("IP gần nhất", 1.1), Column("Gọi gần nhất", 1.1), Column("Số lần gọi", 0.6)],
                               action_slots=3, on_double=self.edit)
        self.table.pack(fill="both", expand=True)

    def refresh(self) -> None:
        self.pairing.refresh()
        self._refresh_list()

    def _refresh_list(self) -> None:
        seen = read_seen(self.seen_path)
        rows = []
        for d in self.store.all():
            s = seen.get(d.id, {})
            lock = ("lock_open", theme.ACCENT, "Mở khóa") if not d.enabled else ("lock", theme.WARN, "Khóa")
            rows.append(Row(d.id, (
                Cell(d.name, "name"), Cell("Cho phép", "pill_ok") if d.enabled else Cell("Đã khóa", "pill_off"),
                Cell(", ".join(d.allowed_ips) or "Mọi IP"), Cell(s.get("last_ip", ""), "mono"),
                Cell(local_time(s.get("last_seen"))), Cell(str(s.get("requests", "")))),
                (Action("edit", theme.BLUE, "Sửa", self.edit), Action(*lock[:2], lock[2], self.toggle),
                 Action("trash", theme.ERROR, "Xóa", self.delete))))
        self.table.set_rows(rows)

    def _run(self, action) -> None:
        try:
            action()
        except (OSError, ValueError, KeyError) as e:
            messagebox.showerror("Không lưu được", str(e), parent=self)
        self._refresh_list()

    def edit(self, did: str) -> None:
        device = self.store.get(did)
        if not device:
            return
        dlg = DeviceDialog(self, "Sửa thiết bị", device.name, device.allowed_ips)
        if dlg.result:
            name, ips = dlg.result
            self._run(lambda: self.store.update(did, name=name, allowed_ips=ips))

    def toggle(self, did: str) -> None:
        device = self.store.get(did)
        if device:
            self._run(lambda: self.store.update(did, enabled=not device.enabled))

    def delete(self, did: str) -> None:
        device = self.store.get(did)
        if device and messagebox.askyesno(
                "Xóa thiết bị", f"Xóa \"{device.name}\"? Thiết bị này sẽ không gọi được nữa.", parent=self):
            self._run(lambda: self.store.delete(did))


class DeniedPanel(tk.Frame):
    def __init__(self, parent: tk.Misc, data_dir: Path):
        super().__init__(parent, bg=theme.BG)
        scaling.configure(self, pady=20)
        self.path = data_dir / "denied.log"
        self.table = DataTable(self, [Column("Lúc", 1.0), Column("IP", 1.1), Column("Lý do", 1.2),
                                      Column("Thiết bị", 1.1), Column("Đường dẫn", 1.8)])
        self.table.pack(fill="both", expand=True)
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
        self.table.set_rows([
            Row(str(i), (Cell(local_time(e.get("time"))), Cell(e.get("ip", ""), "mono"),
                         Cell(REASONS.get(e.get("reason"), e.get("reason", "")), "danger"),
                         Cell(e.get("device") or ""), Cell(e.get("path", ""), "mono")))
            for i, e in enumerate(read_denied(self.path))])
