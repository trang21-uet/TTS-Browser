"""Dialog for adding or editing a cloned voice: name, source (YouTube link or audio file), sample start."""

from __future__ import annotations

import tkinter as tk
from tkinter import filedialog, messagebox, ttk

from ..errors import GatewayError
from ..validation import validate_voice_name
from ..voice_manager import VoiceForm
from . import scaling, theme
from .dialog_base import ThemedDialog, label
from .rounded_button import RoundedButton
from .rounded_entry import RoundedEntry

AUDIO_TYPES = [("Audio", "*.wav *.mp3 *.m4a *.flac *.ogg *.opus *.webm *.mp4"), ("Mọi file", "*.*")]


def parse_start(text: str) -> float | None:
    """'' -> None (search for speech); '75', '75.5', '1:15' or '0:01:15' -> seconds; else ValueError."""
    text = text.strip().replace(",", ".")
    if not text:
        return None
    seconds = 0.0
    for part in text.split(":"):
        seconds = seconds * 60 + float(part)
    if not 0 <= seconds <= 6 * 3600:
        raise ValueError(text)
    return round(seconds, 2)


def format_start(seconds: float | None) -> str:
    if seconds is None:
        return ""
    return f"{seconds:.2f}".rstrip("0").rstrip(".")  # round-trips through parse_start


class VoiceDialog(ThemedDialog):
    """Asks for a voice; result is a VoiceForm or None. Adding also asks for consent."""

    def __init__(self, parent: tk.Misc, title: str, form: VoiceForm | None = None):
        self._form = form or VoiceForm("", "", None, True)
        self._adding = not self._form.source  # a form without a source is a new clone: ask for consent
        self.result: VoiceForm | None = None
        super().__init__(parent, title)

    def body(self, master: tk.Frame):
        f = self._form
        master.config(bg=theme.BG, padx=scaling.spacing(16), pady=scaling.spacing(8))
        label(master, "Tên giọng").grid(row=0, column=0, columnspan=2, sticky="w")
        self.name_var = tk.StringVar(value=f.name)
        name_entry = RoundedEntry(master, self.name_var, width=56)
        name_entry.grid(row=1, column=0, columnspan=2, sticky="we", pady=scaling.spacing((4, 10)))

        label(master, "Nguồn: link YouTube hoặc file audio trên máy").grid(
            row=2, column=0, columnspan=2, sticky="w")
        self.source_var = tk.StringVar(value=f.source)
        RoundedEntry(master, self.source_var, width=48).grid(row=3, column=0, sticky="we", pady=scaling.spacing((4, 0)))
        RoundedButton(master, "Chọn file…", self._browse).grid(row=3, column=1, padx=scaling.spacing((8, 0)), pady=scaling.spacing((4, 0)))

        label(master, "Mốc bắt đầu (giây hoặc phút:giây; để trống = tự tìm đoạn nói)").grid(
            row=4, column=0, columnspan=2, sticky="w", pady=scaling.spacing((8, 0)))
        self.start_var = tk.StringVar(value=format_start(f.start_seconds))
        RoundedEntry(master, self.start_var, width=14).grid(row=5, column=0, sticky="w", pady=scaling.spacing((4, 0)))

        self.denoise_var = tk.BooleanVar(value=f.denoise)
        ttk.Checkbutton(master, text="Khử nhiễu (bỏ nếu bản ghi đã sạch)", variable=self.denoise_var).grid(
            row=6, column=0, columnspan=2, sticky="w", pady=scaling.spacing((8, 0)))
        self.consent_var = tk.BooleanVar(value=not self._adding)
        if self._adding:
            ttk.Checkbutton(master, variable=self.consent_var,
                            text="Đây là giọng của tôi, hoặc tôi được phép dùng giọng này").grid(
                row=7, column=0, columnspan=2, sticky="w")
        label(master, "Mẫu dài 3–8 giây, một người nói. Đổi nguồn hoặc mốc sẽ cắt và clone lại; "
                      "VieNeu phải đang chạy.", muted=True, wraplength=scaling.px(420)).grid(row=8, column=0, columnspan=2, sticky="w", pady=scaling.spacing((6, 0)))
        return name_entry.field

    def _browse(self) -> None:
        path = filedialog.askopenfilename(parent=self, title="Chọn file audio", filetypes=AUDIO_TYPES)
        if path:
            self.source_var.set(path)

    def validate(self) -> bool:
        try:
            name = validate_voice_name(self.name_var.get())
        except GatewayError as e:
            messagebox.showerror("Tên không hợp lệ", e.message, parent=self)
            return False
        source = self.source_var.get().strip()
        if not source:
            messagebox.showerror("Thiếu nguồn", "Hãy dán link YouTube hoặc chọn file audio", parent=self)
            return False
        try:
            start = parse_start(self.start_var.get())
        except ValueError:
            messagebox.showerror("Mốc không hợp lệ", "Nhập số giây (75) hoặc phút:giây (1:15)", parent=self)
            return False
        if not self.consent_var.get():
            messagebox.showerror("Cần xác nhận", "Chỉ clone giọng của bạn hoặc giọng bạn được phép dùng",
                                 parent=self)
            return False
        self.result = VoiceForm(name, source, start, self.denoise_var.get())
        return True
