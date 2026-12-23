"""Dark base for the window's own dialogs: same background, labels and buttons as the main window."""

from __future__ import annotations

import tkinter as tk
from tkinter import simpledialog

from . import scaling, theme
from .rounded_button import RoundedButton
from .rounded_entry import RoundedEntry


def label(parent: tk.Misc, text: str, muted: bool = False, **options) -> tk.Label:
    """A label in the dialog's colours (muted for hints)."""
    options.setdefault("font", theme.font(12 if muted else 13))
    return tk.Label(parent, text=text, bg=theme.BG, fg=theme.MUTED if muted else theme.TEXT, anchor="w",
                    justify="left", **options)


class ThemedDialog(simpledialog.Dialog):
    """simpledialog.Dialog with a dark background and rounded buttons (primary OK, outlined Cancel)."""

    def __init__(self, parent: tk.Misc, title: str):
        self.ok_text = "OK"
        super().__init__(parent, title)

    def buttonbox(self) -> None:
        box = tk.Frame(self, bg=theme.BG)
        RoundedButton(box, self.ok_text, self.ok, "primary", min_width=88).pack(side="left", padx=scaling.spacing(6))
        RoundedButton(box, "Hủy", self.cancel, min_width=88).pack(side="left", padx=scaling.spacing(6))
        self.bind("<Return>", self.ok)
        self.bind("<Escape>", self.cancel)
        box.pack(pady=scaling.spacing((4, 16)))


class _AskText(ThemedDialog):
    def __init__(self, parent: tk.Misc, title: str, prompt: str, initial: str):
        self._prompt, self._initial = prompt, initial
        self.result: str | None = None
        super().__init__(parent, title)

    def body(self, master: tk.Frame):
        master.config(bg=theme.BG, padx=scaling.spacing(16), pady=scaling.spacing(8))
        label(master, self._prompt).pack(anchor="w")
        self.var = tk.StringVar(value=self._initial)
        box = RoundedEntry(master, self.var, width=48)
        box.pack(fill="x", pady=scaling.spacing((6, 0)))
        box.field.select_range(0, "end")
        return box.field

    def apply(self) -> None:
        self.result = self.var.get()


def ask_text(parent: tk.Misc, title: str, prompt: str, initial: str = "") -> str | None:
    """Like simpledialog.askstring, in the dark theme."""
    return _AskText(parent, title, prompt, initial).result
