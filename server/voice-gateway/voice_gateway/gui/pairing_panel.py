"""Top of the Devices tab: open pairing for two minutes and approve the requests that come in.

Writes pairing.json (open window, refused ids) and devices.json (approved devices);
only reads pair-requests.json, which the gateway writes.
"""

from __future__ import annotations

import tkinter as tk
from pathlib import Path
from tkinter import messagebox
from typing import Callable

from ..device_store import DeviceStore
from ..pairing_files import (close_pairing, deny, new_requests, open_pairing, pairing_open_until,
                             read_pairing, read_requests, unique_name, utc_now)
from . import scaling, theme
from .device_dialogs import PairApprovalDialog
from .rounded_button import RoundedButton
from .rounded_frame import RoundedFrame

IDLE_TEXT = "Bấm Ghép nối thiết bị, rồi trên điện thoại bấm Kết nối với máy tính."


class PairingPanel(RoundedFrame):
    def __init__(self, parent: tk.Misc, store: DeviceStore, pairing_path: Path, requests_path: Path,
                 on_change: Callable[[], None]):
        super().__init__(parent)
        self.store = store
        self.pairing_path = pairing_path
        self.requests_path = requests_path
        self.on_change = on_change
        self._shown: set[str] = set()        # ids already asked about in this window
        self._queue: list[dict] = []
        self._dialog: PairApprovalDialog | None = None
        self.button = RoundedButton(self.body, "Ghép nối thiết bị", self.toggle, "primary", theme.SURFACE, min_width=150)
        scaling.pack(self.button, side="left", padx=(12, 16), pady=10)
        self.label = tk.Label(self.body, bg=theme.SURFACE, fg=theme.TEXT_SOFT, font=theme.font(13))
        self.label.pack(side="left")

    def toggle(self) -> None:
        try:
            if pairing_open_until(self.pairing_path):
                close_pairing(self.pairing_path)
            else:
                open_pairing(self.pairing_path)
        except OSError as e:
            messagebox.showerror("Không lưu được", str(e), parent=self)
        self.refresh()

    def refresh(self) -> None:
        now = utc_now()
        until = pairing_open_until(self.pairing_path, now)
        if until:
            left = max(0, int((until - now).total_seconds()))
            self.button.set("Dừng")
            self.label.config(text=f"Đang chờ thiết bị… {left // 60}:{left % 60:02d}")
        else:
            self.button.set("Ghép nối thiết bị")
            self.label.config(text=IDLE_TEXT)
        self._watch_requests()

    def _watch_requests(self) -> None:
        waiting = [r for r in read_requests(self.requests_path)
                   if self.store.by_hash(r["token_sha256"]) is None]
        ids = {r["id"] for r in waiting}
        if self._dialog is not None and self._dialog.request["id"] not in ids:
            self._dialog.destroy()                       # the gateway dropped it: expired
            self._dialog = None
            messagebox.showinfo("Ghép nối", "Yêu cầu đã hết hạn.", parent=self)
        fresh = new_requests(waiting, self._shown, read_pairing(self.pairing_path)["denied"])
        self._shown.update(r["id"] for r in fresh)
        self._queue = [r for r in self._queue + fresh if r["id"] in ids]
        if self._dialog is None and self._queue:
            self._ask(self._queue.pop(0))

    def _ask(self, request: dict) -> None:
        root = self.winfo_toplevel()
        root.deiconify()
        root.lift()
        root.bell()
        self._dialog = PairApprovalDialog(self, request, lambda ok: self._answer(request, ok))

    def _answer(self, request: dict, ok: bool) -> None:
        self._dialog = None
        try:
            if ok:
                name = unique_name(request["name"], {d.name for d in self.store.all()})
                self.store.add_with_hash(name, request["token_sha256"])
            else:
                deny(self.pairing_path, request["id"])
        except (OSError, ValueError) as e:
            messagebox.showerror("Không lưu được", str(e), parent=self)
        self.on_change()
