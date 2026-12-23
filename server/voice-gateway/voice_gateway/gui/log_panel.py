"""Log tab: process output with a search bar; follows new lines only while scrolled to the end."""

from __future__ import annotations

import re
import tkinter as tk
from tkinter import ttk

from . import scaling, theme
from .rounded_button import RoundedButton
from .rounded_entry import RoundedEntry
from .rounded_frame import RoundedFrame

MAX_LOG_LINES = 1000
SOURCE_COLORS = {"gateway": theme.ACCENT, "cloudflared": theme.WARN, "vieneu": theme.BLUE}
_SOURCE = re.compile(r"^\[(\w+)\]")


class LogPanel(tk.Frame):
    def __init__(self, master: tk.Misc, max_lines: int = MAX_LOG_LINES):
        super().__init__(master, bg=theme.BG)
        scaling.configure(self, pady=20)
        self.max_lines = max_lines
        bar = tk.Frame(self, bg=theme.BG)
        scaling.pack(bar, fill="x", pady=(0, 16))
        scaling.pack(tk.Label(bar, text="Tìm", bg=theme.BG, fg=theme.MUTED, font=theme.font(13)),
                     side="left", padx=(0, 8))
        self.query = tk.StringVar()
        box = RoundedEntry(bar, self.query, width=40)
        scaling.pack(box, side="left", padx=(0, 8))
        self.entry = box.field
        RoundedButton(bar, "Trước", lambda: self.find(forward=False)).pack(side="left")
        scaling.pack(RoundedButton(bar, "Sau", lambda: self.find(forward=True)), side="left", padx=(8, 0))
        self.count = tk.Label(bar, bg=theme.BG, fg=theme.MUTED, font=theme.font(12))
        scaling.pack(self.count, side="left", padx=12)

        frame = RoundedFrame(self, fill=theme.LOG_BG)
        frame.pack(fill="both", expand=True)
        body = frame.body
        body.columnconfigure(0, weight=1)
        body.rowconfigure(0, weight=1)
        self.text = tk.Text(body, state="disabled", font=theme.font(12, mono=True), bg=theme.LOG_BG, fg=theme.MONO_TEXT,
                            highlightthickness=0, bd=0, wrap="none")
        scaling.configure(self.text, padx=14, pady=10, spacing1=2, spacing3=2)
        self.text.grid(row=0, column=0, sticky="nsew")
        scroll = ttk.Scrollbar(body, orient="vertical", command=self.text.yview)
        scroll.grid(row=0, column=1, sticky="ns")
        self.text.configure(yscrollcommand=scroll.set)
        for source, color in SOURCE_COLORS.items():
            self.text.tag_configure(f"src_{source}", foreground=color)
        self.text.tag_configure("match", background=theme.MATCH_BG)
        self.text.tag_configure("current", background=theme.WARN, foreground=theme.ACCENT_TEXT)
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
        for line in lines:
            self._insert_line(line)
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

    def _insert_line(self, line: str) -> None:
        """The line, with its [source] prefix in the source's colour."""
        found = _SOURCE.match(line)
        if found and found.group(1) in SOURCE_COLORS:
            self.text.insert("end", found.group(0), f"src_{found.group(1)}")
            line = line[found.end():]
        self.text.insert("end", line + "\n")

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
