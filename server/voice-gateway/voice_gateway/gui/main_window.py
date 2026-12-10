"""Main window: start/stop the gateway, cloudflared and VieNeu, VieNeu status, devices, logs."""

from __future__ import annotations

import json
import os
import queue
import sys
import threading
import time
import tkinter as tk
from pathlib import Path
from tkinter import messagebox, scrolledtext, ttk

import httpx

from ..config import Settings
from ..device_store import DeviceStore, atomic_write_json
from .autostart import start_everything
from .devices_panel import DeniedPanel, DevicesPanel
from .process_runner import ManagedProcess, split_command
from .vieneu_controls import VieneuControls

PROJECT_DIR = Path(__file__).resolve().parents[2]
MAX_LOG_LINES = 1000


class MainWindow:
    def __init__(self, root: tk.Tk, settings: Settings, autostart: bool = False):
        self.root = root
        self.settings = settings
        self.gui_settings_path = settings.data_dir / "gui-settings.json"
        self.store = DeviceStore(settings.devices_path)
        self.lines: "queue.Queue[str]" = queue.Queue()
        self.gateway = ManagedProcess("gateway", self.lines)
        self.tunnel = ManagedProcess("cloudflared", self.lines)
        self.vieneu_status = "đang kiểm tra…"
        self.address = f"http://{os.environ.get('HOST', '127.0.0.1')}:{os.environ.get('PORT', '8100')}"

        root.title("TTS Browser · Voice gateway")
        root.geometry("860x560")
        root.protocol("WM_DELETE_WINDOW", self.on_close)
        self._build_controls()
        tabs = ttk.Notebook(root)
        tabs.pack(fill="both", expand=True, padx=8, pady=(0, 8))
        self.devices = DevicesPanel(tabs, self.store, settings.data_dir)
        self.denied = DeniedPanel(tabs, settings.data_dir)
        self.log = scrolledtext.ScrolledText(tabs, height=10, state="disabled", font=("Consolas", 9))
        tabs.add(self.devices, text="Thiết bị")
        tabs.add(self.denied, text="Bị từ chối")
        tabs.add(self.log, text="Log")

        if autostart:
            start_everything(self)
        threading.Thread(target=self._poll_vieneu, daemon=True).start()
        self._tick()

    # -- layout ----------------------------------------------------------------------------

    def _build_controls(self) -> None:
        box = ttk.Frame(self.root, padding=8)
        box.pack(fill="x")
        box.columnconfigure(2, weight=1)

        ttk.Label(box, text="Gateway").grid(row=0, column=0, sticky="w")
        self.gateway_btn = ttk.Button(box, width=8, command=self.toggle_gateway)
        self.gateway_btn.grid(row=0, column=1, padx=6, pady=2)
        self.gateway_label = ttk.Label(box)
        self.gateway_label.grid(row=0, column=2, sticky="w")

        ttk.Label(box, text="cloudflared").grid(row=1, column=0, sticky="w")
        self.tunnel_btn = ttk.Button(box, width=8, command=self.toggle_tunnel)
        self.tunnel_btn.grid(row=1, column=1, padx=6, pady=2)
        self.tunnel_cmd = tk.StringVar(value=self._load_gui_settings().get(
            "cloudflared_command", f"cloudflared tunnel --url {self.address}"))
        ttk.Entry(box, textvariable=self.tunnel_cmd).grid(row=1, column=2, sticky="we")

        ttk.Label(box, text="VieNeu").grid(row=2, column=0, sticky="w")
        self.vieneu = VieneuControls(box, 2, self.lines, self._load_gui_settings(), self._save_gui_settings,
                                     self.settings.vieneu_url)
        self.vieneu_label = ttk.Label(box)
        self.vieneu_label.grid(row=2, column=2, sticky="w")
        self.warning = ttk.Label(box, foreground="#b00")
        self.warning.grid(row=5, column=0, columnspan=3, sticky="w")

    # -- actions ---------------------------------------------------------------------------

    def toggle_gateway(self) -> None:
        if self.gateway.running:
            self.gateway.stop()
            return
        env = dict(os.environ)
        env.update(PYTHONUNBUFFERED="1", PYTHONIOENCODING="utf-8",
                   GATEWAY_DATA_DIR=str(self.settings.data_dir))
        self._start(self.gateway, [sys.executable, "-m", "voice_gateway"], env)

    def toggle_tunnel(self) -> None:
        if self.tunnel.running:
            self.tunnel.stop()
            return
        command = self.tunnel_cmd.get().strip()
        if not command:
            messagebox.showinfo("cloudflared", "Hãy nhập lệnh chạy cloudflared", parent=self.root)
            return
        self._save_gui_settings({"cloudflared_command": command})
        self._start(self.tunnel, split_command(command), None)

    def _start(self, proc: ManagedProcess, args: list[str], env: dict | None) -> None:
        try:
            proc.start(args, env=env, cwd=PROJECT_DIR)
        except OSError as e:
            messagebox.showerror("Không chạy được", f"{args[0]}: {e}", parent=self.root)

    def on_close(self) -> None:
        if (self.gateway.running or self.tunnel.running or self.vieneu.proc.running) and not messagebox.askyesno(
                "Thoát", "Thoát sẽ dừng gateway, cloudflared và VieNeu (nếu bật từ cửa sổ này). Tiếp tục?",
                parent=self.root):
            return
        self.tunnel.stop()
        self.gateway.stop()
        self.vieneu.proc.stop()
        self.root.destroy()

    # -- polling ---------------------------------------------------------------------------

    def vieneu_health(self, timeout: float = 1.0) -> int | None:
        """Status code of VieNeu's /health, or None when nothing answers."""
        try:
            return self._get_vieneu_health(timeout).status_code
        except httpx.HTTPError:
            return None

    def _get_vieneu_health(self, timeout: float) -> httpx.Response:
        key = self.settings.vieneu_api_key
        headers = {"Authorization": f"Bearer {key}"} if key else {}
        return httpx.get(f"{self.settings.vieneu_url}/health", headers=headers, timeout=timeout)

    def _poll_vieneu(self) -> None:
        while True:
            try:
                r = self._get_vieneu_health(3.0)
                body = r.json() if r.status_code == 200 else {}
                self.vieneu_status = (f"đang chạy ({body.get('backend', '?')}) · {self.settings.vieneu_url}"
                                      if r.status_code == 200 else f"lỗi {r.status_code}")
            except (httpx.HTTPError, ValueError):
                starting = " (đang khởi động…)" if self.vieneu.proc.running else ""
                self.vieneu_status = f"không phản hồi{starting} · {self.settings.vieneu_url}"
            time.sleep(5)

    def _tick(self) -> None:
        self._show_state(self.gateway, self.gateway_btn, self.gateway_label, f"đang chạy · {self.address}")
        self._show_state(self.tunnel, self.tunnel_btn, None, "")
        self.vieneu.refresh()
        self.vieneu_label.config(text=self.vieneu_status + self.vieneu.exit_note())
        self.warning.config(text="" if self.store.all() else
                            "Chưa có thiết bị nào: gateway từ chối mọi request. Bấm \"Thêm thiết bị\".")
        self.devices.refresh()
        self.denied.refresh()
        self._drain_log()
        self.root.after(1000, self._tick)

    @staticmethod
    def _show_state(proc: ManagedProcess, button: ttk.Button, label: ttk.Label | None, running: str) -> None:
        button.config(text="Tắt" if proc.running else "Bật")
        if label is not None:
            code = proc.exit_code
            label.config(text=running if proc.running else
                         ("đã tắt" if code is None else f"đã dừng (mã {code}), xem tab Log"))

    def _drain_log(self) -> None:
        new = []
        while not self.lines.empty():
            new.append(self.lines.get_nowait())
        if not new:
            return
        self.log.config(state="normal")
        self.log.insert("end", "\n".join(new) + "\n")
        extra = int(self.log.index("end-1c").split(".")[0]) - MAX_LOG_LINES
        if extra > 0:
            self.log.delete("1.0", f"{extra + 1}.0")
        self.log.see("end")
        self.log.config(state="disabled")

    # -- settings --------------------------------------------------------------------------

    def _load_gui_settings(self) -> dict:
        try:
            data = json.loads(self.gui_settings_path.read_text(encoding="utf-8"))
            return data if isinstance(data, dict) else {}
        except (OSError, ValueError):
            return {}

    def _save_gui_settings(self, updates: dict) -> None:
        """Merges [updates] into the remembered settings (cloudflared command, VieNeu folders)."""
        try:
            atomic_write_json(self.gui_settings_path, {**self._load_gui_settings(), **updates})
        except OSError:
            pass  # only the remembered values are lost
