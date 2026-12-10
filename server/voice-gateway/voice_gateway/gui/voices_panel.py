"""Voices tab: stored clones (add, edit, rename, delete) plus every other VieNeu voice (listen only);
any voice can be hidden from the app's list.

Slow work (cloning, VieNeu calls) runs off the Tk thread; refresh() picks up its result.
"""

from __future__ import annotations

import asyncio
import threading
import time
import tkinter as tk
from pathlib import Path
from tkinter import messagebox, simpledialog, ttk

from ..errors import GatewayError
from ..voice_manager import KIND_ADDED, KIND_MODEL, KIND_PRESET, VoiceForm, VoiceManager, source_of
from ..voice_store import StoredVoice
from .devices_panel import _tree, local_time
from .voice_dialogs import VoiceDialog
from .voices_panel_texts import (KIND_LABELS, NO_SAMPLE, NOT_FORGOTTEN, NOT_SAVED, READ_ONLY, play,
                                 source_label, status_label, winsound)

ALL_KINDS = (KIND_ADDED, KIND_MODEL, KIND_PRESET)
REMOTE = "vieneu:"  # row id prefix of a voice VieNeu has and this machine does not store


class VoicesPanel(ttk.Frame):
    def __init__(self, parent: tk.Misc, manager: VoiceManager):
        super().__init__(parent, padding=6)
        self.manager = manager
        self._rows: list | None = None
        self._done: tuple[str, object] | None = None  # (title, result or exception) from the worker
        self._remote: dict[str, tuple[str, str]] = {}  # name -> (kind, description), polled off the Tk thread
        self.tree = _tree(self, [("name", "Tên giọng", 150), ("status", "Trạng thái", 70), ("kind", "Loại", 100),
                                 ("source", "Nguồn / mô tả", 220), ("sample", "Đoạn mẫu (giây)", 100),
                                 ("denoise", "Khử nhiễu", 70), ("created", "Tạo lúc", 110)])
        self.tree.tag_configure("hidden", foreground="#888")
        self.tree.pack(fill="both", expand=True)
        self.tree.bind("<Double-1>", lambda _e: self.edit())
        bar = ttk.Frame(self)
        bar.pack(fill="x", pady=(6, 0))
        actions = [("Thêm giọng", self.add), ("Sửa", self.edit), ("Đổi tên", self.rename),
                   ("Ẩn / Hiện", self.toggle_hidden), ("Xóa", self.delete)]
        if winsound is not None:
            actions[4:4] = [("Nghe thử", self.listen), ("Nghe mẫu gốc", self.listen_sample)]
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
        hidden = self.manager.hidden.names()
        rows = [(v.name, (v.name, status_label(v.name in hidden), "Clone", source_label(v),
                          f"{v.sample_start:g} – {v.sample_end:g}", "Có" if v.denoise else "Không",
                          local_time(v.created_at)))
                for v in sorted(self.manager.store.all(), key=lambda v: v.name.casefold())]
        rows += [(REMOTE + name, (name, status_label(name in hidden), KIND_LABELS[kind],
                                  NOT_SAVED if kind == KIND_ADDED else desc, "", "", ""))
                 for name, (kind, desc) in self._remote.items()]
        if rows == self._rows:
            return
        self._rows = rows
        selected = self.tree.selection()
        self.tree.delete(*self.tree.get_children())
        for iid, values in rows:
            self.tree.insert("", "end", iid=iid, values=values, tags=("hidden",) if values[1] == status_label(True) else ())
        keep = [i for i in selected if self.tree.exists(i)]
        if keep:
            self.tree.selection_set(keep)

    def _poll_vieneu(self) -> None:
        while True:
            try:
                found = asyncio.run(self.manager.vieneu_voices())
                self._remote = {name: (kind, desc) for name, kind, desc in found}
            except Exception:  # noqa: BLE001 - VieNeu off or erroring: list only what is stored
                self._remote = {}
            time.sleep(5)

    def _pick(self, *kinds: str) -> tuple[str, StoredVoice | None] | None:
        """(name, stored voice) of the selected row; a voice VieNeu has but this machine does not
        store comes with None, and only when its kind is in kinds (else the reason is shown)."""
        sel = self.tree.selection()
        if sel and sel[0].startswith(REMOTE):
            name = sel[0].removeprefix(REMOTE)
            kind = self._remote.get(name, (KIND_ADDED, ""))[0]
            if kind in kinds:
                return name, None
            message = NO_SAMPLE if kind == KIND_ADDED else READ_ONLY.format(KIND_LABELS[kind].lower())
            messagebox.showinfo(name, message, parent=self)
            return None
        voice = sel and self.manager.store.get(sel[0])
        if not voice:
            messagebox.showinfo("Chưa chọn", "Hãy chọn một giọng trong danh sách", parent=self)
            return None
        return voice.name, voice

    # -- actions ---------------------------------------------------------------------------

    def add(self) -> None:
        dlg = VoiceDialog(self, "Thêm giọng")
        if dlg.result:
            self._work(f"Đang clone \"{dlg.result.name}\"…", "Thêm giọng", self.manager.add(dlg.result))

    def edit(self) -> None:
        picked = self._pick(KIND_ADDED)
        if not picked:
            return
        name, voice = picked
        if voice is None:  # clone it again from a source, under the same name, and store it
            dlg = VoiceDialog(self, f"Lưu giọng \"{name}\"", VoiceForm(name, "", None, True))
            if dlg.result:
                self._work(f"Đang clone \"{name}\"…", "Lưu giọng", self.manager.add(dlg.result))
            return
        form = VoiceForm(name, source_of(voice), voice.sample_start, voice.denoise)
        dlg = VoiceDialog(self, f"Sửa giọng \"{name}\"", form)
        if dlg.result and dlg.result != form:
            self._work(f"Đang cập nhật \"{name}\"…", "Sửa giọng", self.manager.update(voice, dlg.result))

    def rename(self) -> None:
        picked = self._pick()
        if not picked:
            return
        name, voice = picked
        new = simpledialog.askstring("Đổi tên", "Tên mới (app đang chọn tên cũ sẽ phải chọn lại):",
                                     initialvalue=name, parent=self)
        if new and new.strip() != name:
            self._work("Đang đổi tên…", "Đổi tên", self.manager.rename(voice, new))

    def delete(self) -> None:
        picked = self._pick(KIND_ADDED)
        if picked and messagebox.askyesno(
                "Xóa giọng", f"Xóa \"{picked[0]}\" và đoạn mẫu của nó? Không hoàn tác được.", parent=self):
            self._work("Đang xóa…", "Xóa giọng", self.manager.forget(picked[0]))

    def listen(self) -> None:
        """The voice reading a sentence (made by VieNeu once; the same clip the app plays)."""
        picked = self._pick(*ALL_KINDS)
        if picked:
            self._work(f"Đang tạo câu đọc thử bằng \"{picked[0]}\"…", "Nghe thử", self.manager.demo(picked[0]))

    def toggle_hidden(self) -> None:
        """Hide the voice from the app's list, or show it again; takes effect on the app's next load."""
        picked = self._pick(*ALL_KINDS)
        if picked:
            name = picked[0]
            try:
                self.manager.hidden.set_hidden(name, name not in self.manager.hidden.names())
            except OSError as e:
                messagebox.showerror("Không lưu được", str(e), parent=self)
            self._rows = None

    def listen_sample(self) -> None:
        """The reference clip cut from the source, as it was given to VieNeu."""
        picked = self._pick()
        if picked:
            play(self.manager.store.clip_path(picked[0]))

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
            self._done = (title, result)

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
        elif isinstance(result, Path):
            play(result)
