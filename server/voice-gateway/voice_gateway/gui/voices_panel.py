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
from tkinter import messagebox

from ..errors import GatewayError
from ..voice_manager import KIND_ADDED, KIND_MODEL, KIND_PRESET, VoiceForm, VoiceManager, source_of
from ..voice_store import StoredVoice
from . import scaling, theme
from .data_table import Column, DataTable
from .dialog_base import ask_text
from .rounded_button import RoundedButton
from .table_row import Action, Cell, Row
from .voice_dialogs import VoiceDialog
from .voices_panel_texts import KIND_LABELS, NO_SAMPLE, NOT_FORGOTTEN, READ_ONLY, play, status_label, winsound

ALL_KINDS = (KIND_ADDED, KIND_MODEL, KIND_PRESET)
IDLE_TEXT = "Danh sách VieNeu đọc lại mỗi 5 giây"
REMOTE = "vieneu:"  # row id prefix of a voice VieNeu has and this machine does not store


class VoicesPanel(tk.Frame):
    def __init__(self, parent: tk.Misc, manager: VoiceManager):
        super().__init__(parent, bg=theme.BG)
        scaling.configure(self, pady=20)
        self.manager = manager
        self._busy = False
        self._done: tuple[str, object] | None = None  # (title, result or exception) from the worker
        self._remote: dict[str, tuple[str, str]] = {}  # name -> (kind, description), polled off the Tk thread
        bar = tk.Frame(self, bg=theme.BG)
        scaling.pack(bar, fill="x", pady=(0, 16))
        self.status = tk.Label(bar, text=IDLE_TEXT, bg=theme.BG, fg=theme.MUTED, font=theme.font(13))
        self.status.pack(side="left")
        self.add_button = RoundedButton(bar, "Thêm giọng", self.add, "primary")
        self.add_button.pack(side="right")
        self.table = DataTable(self, [Column("Giọng", 1.6), Column("Loại", 1.0), Column("Trạng thái", 1.0)],
                               action_slots=6, on_double=self.edit)
        self.table.pack(fill="both", expand=True)
        threading.Thread(target=self._poll_vieneu, daemon=True).start()

    # -- list ------------------------------------------------------------------------------

    def refresh(self) -> None:
        if self._done is not None:
            self._finish(*self._done)
        hidden = self.manager.hidden.names()
        rows = [self._row(v.name, v.name, "Clone", KIND_ADDED, v.name in hidden, stored=True)
                for v in sorted(self.manager.store.all(), key=lambda v: v.name.casefold())]
        rows += [self._row(REMOTE + name, name, KIND_LABELS[kind], kind, name in hidden, stored=False)
                 for name, (kind, _desc) in self._remote.items()]
        self.table.set_rows(rows)

    def _row(self, iid: str, name: str, kind_label: str, kind: str, hidden: bool, stored: bool) -> Row:
        """Fine-tune and default voices can only be listened to and hidden; clones can be changed too."""
        clone = kind == KIND_ADDED
        can = not self._busy
        listen = can and winsound is not None
        actions = (Action("play", theme.ACCENT, "Nghe thử", self.listen, listen),
                   Action("waveform", theme.WARN, "Nghe mẫu gốc", self.listen_sample, listen and clone),
                   Action("edit", theme.BLUE, "Sửa", self.edit, can and clone),
                   Action("rename", theme.CYAN, "Đổi tên", self.rename, can and clone),
                   Action("eye" if hidden else "eye_off", theme.VIOLET, "Hiện" if hidden else "Ẩn",
                          self.toggle_hidden, can),
                   Action("trash", theme.ERROR, "Xóa", self.delete, can and clone))
        return Row(iid, (Cell(name, "name_dim" if hidden else "name"), Cell(kind_label),
                         Cell(status_label(hidden), "pill_muted" if hidden else "pill_ok")), actions)

    def _poll_vieneu(self) -> None:
        while True:
            try:
                found = asyncio.run(self.manager.vieneu_voices())
                self._remote = {name: (kind, desc) for name, kind, desc in found}
            except Exception:  # noqa: BLE001 - VieNeu off or erroring: list only what is stored
                self._remote = {}
            time.sleep(5)

    def _pick(self, iid: str, *kinds: str) -> tuple[str, StoredVoice | None] | None:
        """(name, stored voice) of the row [iid]; a voice VieNeu has but this machine does not
        store comes with None, and only when its kind is in kinds (else the reason is shown)."""
        if iid.startswith(REMOTE):
            name = iid.removeprefix(REMOTE)
            kind = self._remote.get(name, (KIND_ADDED, ""))[0]
            if kind in kinds:
                return name, None
            message = NO_SAMPLE if kind == KIND_ADDED else READ_ONLY.format(KIND_LABELS[kind].lower())
            messagebox.showinfo(name, message, parent=self)
            return None
        voice = self.manager.store.get(iid)
        if not voice:
            return None
        return voice.name, voice

    # -- actions ---------------------------------------------------------------------------

    def add(self) -> None:
        if self._busy:
            return
        dlg = VoiceDialog(self, "Thêm giọng")
        if dlg.result:
            self._work(f"Đang clone \"{dlg.result.name}\"…", "Thêm giọng", self.manager.add(dlg.result))

    def edit(self, iid: str) -> None:
        if self._busy:
            return
        picked = self._pick(iid, KIND_ADDED)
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

    def rename(self, iid: str) -> None:
        picked = self._pick(iid)
        if not picked:
            return
        name, voice = picked
        new = ask_text(self, "Đổi tên", "Tên mới (app đang chọn tên cũ sẽ phải chọn lại):", name)
        if new and new.strip() != name:
            self._work("Đang đổi tên…", "Đổi tên", self.manager.rename(voice, new))

    def delete(self, iid: str) -> None:
        picked = self._pick(iid, KIND_ADDED)
        if picked and messagebox.askyesno(
                "Xóa giọng", f"Xóa \"{picked[0]}\" và đoạn mẫu của nó? Không hoàn tác được.", parent=self):
            self._work("Đang xóa…", "Xóa giọng", self.manager.forget(picked[0]))

    def listen(self, iid: str) -> None:
        """The voice reading a sentence (made by VieNeu once; the same clip the app plays)."""
        picked = self._pick(iid, *ALL_KINDS)
        if picked:
            self._work(f"Đang tạo câu đọc thử bằng \"{picked[0]}\"…", "Nghe thử", self.manager.demo(picked[0]))

    def toggle_hidden(self, iid: str) -> None:
        """Hide the voice from the app's list, or show it again; takes effect on the app's next load."""
        picked = self._pick(iid, *ALL_KINDS)
        if picked:
            name = picked[0]
            try:
                self.manager.hidden.set_hidden(name, name not in self.manager.hidden.names())
            except OSError as e:
                messagebox.showerror("Không lưu được", str(e), parent=self)
            self.refresh()

    def listen_sample(self, iid: str) -> None:
        """The reference clip cut from the source, as it was given to VieNeu."""
        picked = self._pick(iid)
        if picked:
            play(self.manager.store.clip_path(picked[0]))

    # -- background work -------------------------------------------------------------------

    def _work(self, status: str, title: str, coro) -> None:
        self._busy = True
        self.add_button.state(["disabled"])
        self.status.config(text=status)
        self.refresh()

        def run() -> None:
            try:
                result: object = asyncio.run(coro)
            except Exception as e:  # noqa: BLE001 - shown in a dialog, the window must keep running
                result = e
            self._done = (title, result)

        threading.Thread(target=run, daemon=True).start()

    def _finish(self, title: str, result: object) -> None:
        self._done = None
        self._busy = False
        self.add_button.state(["!disabled"])
        self.status.config(text=IDLE_TEXT)
        if isinstance(result, GatewayError):
            messagebox.showerror(title, result.message, parent=self)
        elif isinstance(result, Exception):
            messagebox.showerror(title, f"Lỗi không mong đợi: {result}", parent=self)
        elif result is False:
            messagebox.showwarning(title, NOT_FORGOTTEN, parent=self)
        elif isinstance(result, Path):
            play(result)
