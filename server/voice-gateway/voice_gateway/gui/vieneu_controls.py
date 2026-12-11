"""VieNeu rows of the main window: where VieNeu is installed, which model, start/stop."""

from __future__ import annotations

import os
import queue
import re
import tkinter as tk
from collections.abc import Callable, Mapping
from pathlib import Path
from tkinter import messagebox, ttk
from urllib.parse import urlsplit

from .process_runner import ManagedProcess

# Access-log lines of the window's own 5-second polls (status and voice list) that succeeded.
_POLL_LINE = re.compile(r'"GET /(health|v1/voices) HTTP/[\d.]+" 200\b')


def is_poll_line(line: str) -> bool:
    """True for a successful /health or /v1/voices access-log line, kept out of the Log tab."""
    return _POLL_LINE.search(line) is not None


def vieneu_launch(vieneu_dir: str, backbone: str, vieneu_url: str,
                  base_env: Mapping[str, str]) -> tuple[list[str], dict[str, str], Path]:
    """Command, environment and working folder that start VieNeu's OpenAI-style server.

    Runs VieNeu's own venv Python directly (not through uv), so stopping it stops the server.
    Raises ValueError with a message for the user when a folder is wrong.
    """
    root = Path(vieneu_dir.strip()) if vieneu_dir.strip() else None
    if root is None or not (root / "apps" / "openai_speech.py").is_file():
        raise ValueError("Thư mục VieNeu phải chứa apps\\openai_speech.py")
    python = root / ".venv" / ("Scripts/python.exe" if os.name == "nt" else "bin/python")
    if not python.is_file():
        raise ValueError("Chưa có môi trường Python của VieNeu: chạy \"uv sync --extra cuda\" trong thư mục đó")

    env = dict(base_env)
    env.pop("VIENEU_BACKBONE", None)
    if backbone.strip():
        model = Path(backbone.strip())
        if not model.is_dir():
            raise ValueError("Không thấy thư mục model fine-tune")
        env["VIENEU_BACKBONE"] = str(model)
    # HOST/PORT in the environment belong to the gateway; VieNeu always stays on loopback.
    env.update(HOST="127.0.0.1", PORT=str(urlsplit(vieneu_url).port or 8000),
               PYTHONUNBUFFERED="1", PYTHONIOENCODING="utf-8")
    return [str(python), "-m", "apps.openai_speech"], env, root


class VieneuControls:
    """Start/stop button plus the two folder fields; remembered in gui-settings.json."""

    def __init__(self, box: ttk.Frame, row: int, lines: "queue.Queue[str]", saved: dict,
                 save: Callable[[dict], None], vieneu_url: str):
        self.box = box
        self.lines = lines
        self.save = save
        self.vieneu_url = vieneu_url
        self.proc = ManagedProcess("vieneu", lines, quiet=is_poll_line)
        self.folder = tk.StringVar(value=saved.get("vieneu_dir", ""))
        self.backbone = tk.StringVar(value=saved.get("vieneu_backbone", ""))

        self.button = ttk.Button(box, width=8, command=self.toggle)
        self.button.grid(row=row, column=1, padx=6, pady=2)
        for offset, (label, var) in enumerate(
                (("Thư mục VieNeu", self.folder), ("Model fine-tune", self.backbone)), start=1):
            ttk.Label(box, text=label).grid(row=row + offset, column=0, sticky="w")
            ttk.Entry(box, textvariable=var).grid(row=row + offset, column=1, columnspan=2, sticky="we", pady=2)

    def toggle(self) -> None:
        if self.proc.running:
            self.proc.stop()
        else:
            self.start(show_errors=True)

    def autostart(self, already_running: bool) -> None:
        """--autostart: start VieNeu unless something already serves it."""
        if already_running:
            self.lines.put("[vieneu] đã có VieNeu đang chạy, không bật thêm")
        elif not self.folder.get().strip():
            self.lines.put("[vieneu] chưa nhập thư mục VieNeu, không tự bật")
        else:
            self.start(show_errors=False)

    def start(self, show_errors: bool) -> None:
        try:
            args, env, cwd = vieneu_launch(self.folder.get(), self.backbone.get(), self.vieneu_url, os.environ)
            self.save({"vieneu_dir": self.folder.get().strip(), "vieneu_backbone": self.backbone.get().strip()})
            self.proc.start(args, env=env, cwd=cwd)
        except (ValueError, OSError) as e:
            self.lines.put(f"[vieneu] không bật được: {e}")
            if show_errors:
                messagebox.showerror("VieNeu", str(e), parent=self.box)

    def refresh(self) -> None:
        self.button.config(text="Tắt" if self.proc.running else "Bật")

    def exit_note(self) -> str:
        code = self.proc.exit_code
        return "" if code is None else f" · tiến trình đã dừng (mã {code}), xem tab Log"
