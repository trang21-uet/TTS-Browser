"""Log tab: process output with a search bar; follows new lines only while scrolled to the end."""

from __future__ import annotations

import tkinter as tk
from tkinter import scrolledtext, ttk

MAX_LOG_LINES = 1000


class LogPanel(ttk.Frame):
    def __init__(self, master: tk.Misc, max_lines: int = MAX_LOG_LINES):
        super().__init__(master)
        self.max_lines = max_lines
        bar = ttk.Frame(self)
        bar.pack(fill="x", pady=(4, 4))
        ttk.Label(bar, text="Tìm").pack(side="left")
        self.query = tk.StringVar()
        self.entry = ttk.Entry(bar, textvariable=self.query, width=40)
        self.entry.pack(side="left", padx=6)
        ttk.Button(bar, text="Trước", command=lambda: self.find(forward=False)).pack(side="left")
        ttk.Button(bar, text="Sau", command=lambda: self.find(forward=True)).pack(side="left", padx=(6, 0))
        self.count = ttk.Label(bar, foreground="#555")
        self.count.pack(side="left", padx=8)

        self.text = scrolledtext.ScrolledText(self, height=10, state="disabled", font=("Consolas", 9))
        self.text.pack(fill="both", expand=True)
        self.text.tag_configure("match", background="#fff2a8")
        self.text.tag_configure("current", background="#ffb347")
        self.text.tag_raise("current", "match")

        self.entry.bind("<Return>", lambda _e: self.find(forward=True))
        self.entry.bind("<Shift-Return>", lambda _e: self.find(forward=False))
        self.entry.bind("<Escape>", lambda _e: self.query.set(""))
        self.query.trace_add("write", lambda *_: self._on_query_changed())

    def focus_search(self) -> None:
        self.entry.focus_set()
        self.entry.select_range(0, "end")

    # -- new lines -------------------------------------------------------------------------

    def at_end(self) -> bool:
        return self.text.yview()[1] >= 0.999

    def append(self, lines: list[str]) -> None:
        if not lines:
            return
        follow = self.at_end()
        self.text.mark_set("view_top", "@0,0")  # keeps the view on the same lines when the top is trimmed
        self.text.config(state="normal")
        self.text.insert("end", "\n".join(lines) + "\n")
        # The text always ends with "\n", so the last line index is one past the real lines.
        extra = int(self.text.index("end-1c").split(".")[0]) - 1 - self.max_lines
        if extra > 0:
            self.text.delete("1.0", f"{extra + 1}.0")
        self.text.config(state="disabled")
        if follow:
            self.text.see("end")
        else:
            self.text.yview("view_top")
        self._highlight()

    # -- search ----------------------------------------------------------------------------

    def _on_query_changed(self) -> None:
        self.text.tag_remove("current", "1.0", "end")
        self._highlight()
        if self.query.get():
            self.find(forward=True, start="1.0")

    def _highlight(self) -> None:
        """Marks every match (case ignored) and shows "current/total" next to the box."""
        self.text.tag_remove("match", "1.0", "end")
        q = self.query.get()
        total = 0
        if q:
            length = tk.IntVar()
            pos = "1.0"
            while True:
                pos = self.text.search(q, pos, stopindex="end", nocase=True, count=length)
                if not pos or length.get() == 0:
                    break
                end = f"{pos}+{length.get()}c"
                self.text.tag_add("match", pos, end)
                pos = end
                total += 1
        self._show_count(total)

    def _show_count(self, total: int) -> None:
        if not self.query.get():
            self.count.config(text="")
            return
        if total == 0:
            self.count.config(text="không thấy")
            return
        current = self.text.tag_ranges("current")
        index = 0
        if current:
            starts = self.text.tag_ranges("match")[::2]
            index = next((i + 1 for i, s in enumerate(starts) if self.text.compare(s, "==", current[0])), 0)
        self.count.config(text=f"{index}/{total}" if index else f"{total} kết quả")

    def find(self, forward: bool, start: str | None = None) -> str:
        """Moves to the next (or previous) match, wrapping around; returns "break" for key bindings."""
        q = self.query.get()
        if not q:
            return "break"
        current = self.text.tag_ranges("current")
        if start is None:
            start = (current[1] if forward else current[0]) if current else ("1.0" if forward else "end")
        length = tk.IntVar()
        pos = self.text.search(q, start, nocase=True, count=length, forwards=forward, backwards=not forward)
        self.text.tag_remove("current", "1.0", "end")
        if pos and length.get():
            self.text.tag_add("current", pos, f"{pos}+{length.get()}c")
            self.text.see(pos)
        self._show_count(len(self.text.tag_ranges("match")) // 2)
        return "break"
