"""Cloned voices tab: list, add, edit, rename, listen, delete. Slow work runs off the Tk thread."""

from __future__ import annotations

import asyncio
import threading
import time
import tkinter as tk
from pathlib import Path
from tkinter import messagebox, simpledialog, ttk

from ..errors import GatewayError
from ..voice_manager import VoiceForm, VoiceManager, is_link, source_of
from ..voice_store import StoredVoice
from .devices_panel import _tree, local_time
from .voice_dialogs import VoiceDialog

try:
    import winsound
except ImportError:  # not Windows: no "listen" button
    winsound = None

REMOTE = "vieneu:"  # row id prefix of a voice only VieNeu has
NO_SAMPLE = ("Giọng này chỉ có trong bộ nhớ của VieNeu, máy này không có đoạn mẫu, nên sẽ mất khi VieNeu "
             "khởi động lại. Bấm \"Sửa\" để clone lại từ nguồn và lưu, hoặc \"Xóa\".")
NOT_FORGOTTEN = ("VieNeu đang chạy bản chưa có lệnh xóa giọng, nên tên cũ còn trong danh sách "
                 "giọng của app tới khi VieNeu khởi động lại.")


class VoicesPanel(ttk.Frame):
    def __init__(self, parent: tk.Misc, manager: VoiceManager):
        super().__init__(parent, padding=6)
        self.manager = manager
        self._rows: list | None = None
        self._done: tuple[str, object] | None = None  # (title, result or exception) from the worker
        self._remote: list[str] = []  # voices only VieNeu has, polled off the Tk thread
        self.tree = _tree(self, [("name", "Tên giọng", 150), ("source", "Nguồn", 240),
                                 ("sample", "Đoạn mẫu (giây)", 120), ("denoise", "Khử nhiễu", 80),
                                 ("created", "Tạo lúc", 110)])
        self.tree.pack(fill="both", expand=True)
        self.tree.bind("<Double-1>", lambda _e: self.edit())
        bar = ttk.Frame(self)
        bar.pack(fill="x", pady=(6, 0))
        actions = [("Thêm giọng", self.add), ("Sửa", self.edit), ("Đổi tên", self.rename), ("Xóa", self.delete)]
        if winsound is not None:
            actions.insert(3, ("Nghe mẫu", self.listen))
        self.buttons = [ttk.Button(bar, text=t, command=c) for t, c in actions]
        for b in self.buttons:
            b.pack(side="left", padx=(0, 6))
        self.status = ttk.Label(bar, foreground="#555")
        self.status.pack(side="left", padx=6)
        threading.Thread(target=self._poll_vieneu, daemon=True).start()

    # -- list ------------------------------------------------------------------------------

    def refresh(self) -> None:
        if self._done is not None:
            self._finish(*self._done)
        rows = [(v.name, (v.name, _source_label(v), f"{v.sample_start:g} – {v.sample_end:g}",
                          "Có" if v.denoise else "Không", local_time(v.created_at)))
                for v in sorted(self.manager.store.all(), key=lambda v: v.name.casefold())]
        rows += [(REMOTE + n, (n, "Chỉ có trên VieNeu, chưa lưu trên máy", "", "", "")) for n in self._remote]
        if rows == self._rows:
            return
        self._rows = rows
        selected = self.tree.selection()
        self.tree.delete(*self.tree.get_children())
        for iid, values in rows:
            self.tree.insert("", "end", iid=iid, values=values)
        keep = [i for i in selected if self.tree.exists(i)]
        if keep:
            self.tree.selection_set(keep)

    def _poll_vieneu(self) -> None:
        while True:
            try:
                self._remote = asyncio.run(self.manager.vieneu_only())
            except Exception:  # noqa: BLE001 - VieNeu off or erroring: list only what is stored
                self._remote = []
            time.sleep(5)

    def _selected(self, stored_only: bool = True) -> StoredVoice | str | None:
        """The selected stored voice; with stored_only=False, a VieNeu-only voice comes as its name."""
        sel = self.tree.selection()
        if sel and sel[0].startswith(REMOTE):
            if stored_only:
                messagebox.showinfo("Chưa có đoạn mẫu", NO_SAMPLE, parent=self)
                return None
            return sel[0].removeprefix(REMOTE)
        voice = sel and self.manager.store.get(sel[0])
        if not voice:
            messagebox.showinfo("Chưa chọn", "Hãy chọn một giọng trong danh sách", parent=self)
            return None
        return voice

    # -- actions ---------------------------------------------------------------------------

    def add(self) -> None:
        dlg = VoiceDialog(self, "Thêm giọng")
        if dlg.result:
            self._work(f"Đang clone \"{dlg.result.name}\"…", "Thêm giọng", self.manager.add(dlg.result))

    def edit(self) -> None:
        voice = self._selected(stored_only=False)
        if isinstance(voice, str):  # clone it again from a source, under the same name, and store it
            dlg = VoiceDialog(self, f"Lưu giọng \"{voice}\"", VoiceForm(voice, "", None, True))
            if dlg.result:
                self._work(f"Đang clone \"{voice}\"…", "Lưu giọng", self.manager.add(dlg.result))
            return
        if not voice:
            return
        form = VoiceForm(voice.name, source_of(voice), voice.sample_start, voice.denoise)
        dlg = VoiceDialog(self, f"Sửa giọng \"{voice.name}\"", form)
        if dlg.result and dlg.result != form:
            self._work(f"Đang cập nhật \"{voice.name}\"…", "Sửa giọng", self.manager.update(voice, dlg.result))

    def rename(self) -> None:
        voice = self._selected()
        if not voice:
            return
        name = simpledialog.askstring("Đổi tên", "Tên mới (app đang chọn tên cũ sẽ phải chọn lại):",
                                      initialvalue=voice.name, parent=self)
        if name and name.strip() != voice.name:
            self._work("Đang đổi tên…", "Đổi tên", self.manager.rename(voice, name))

    def delete(self) -> None:
        voice = self._selected(stored_only=False)
        name = voice if isinstance(voice, str) else voice and voice.name
        if name and messagebox.askyesno(
                "Xóa giọng", f"Xóa \"{name}\" và đoạn mẫu của nó? Không hoàn tác được.", parent=self):
            self._work("Đang xóa…", "Xóa giọng", self.manager.forget(name))

    def listen(self) -> None:
        voice = self._selected()
        if voice:
            winsound.PlaySound(str(self.manager.store.clip_path(voice.name)),
                               winsound.SND_FILENAME | winsound.SND_ASYNC)

    # -- background work -------------------------------------------------------------------

    def _work(self, status: str, title: str, coro) -> None:
        for b in self.buttons:
            b.state(["disabled"])
        self.status.config(text=status)

        def run() -> None:
            try:
                result: object = asyncio.run(coro)
            except Exception as e:  # noqa: BLE001 - shown in a dialog, the window must keep running
                result = e
            self._done = (title, result)  # picked up by refresh() on the Tk thread

        threading.Thread(target=run, daemon=True).start()

    def _finish(self, title: str, result: object) -> None:
        self._done = None
        for b in self.buttons:
            b.state(["!disabled"])
        self.status.config(text="")
        self._rows = None
        if isinstance(result, GatewayError):
            messagebox.showerror(title, result.message, parent=self)
        elif isinstance(result, Exception):
            messagebox.showerror(title, f"Lỗi không mong đợi: {result}", parent=self)
        elif result is False:
            messagebox.showwarning(title, NOT_FORGOTTEN, parent=self)


def _source_label(voice: StoredVoice) -> str:
    source = source_of(voice)
    return source if is_link(source) else f"File: {Path(source).name}"
