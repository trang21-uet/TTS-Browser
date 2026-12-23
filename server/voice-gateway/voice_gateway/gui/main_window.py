"""Main window: start/stop the gateway, cloudflared and VieNeu, VieNeu status, devices, voices, logs."""

from __future__ import annotations

import os
import queue
import sys
import tkinter as tk
from pathlib import Path
from tkinter import messagebox

from ..config import Settings
from ..device_store import DeviceStore
from ..voice_manager import VoiceManager
from . import scaling, theme
from .autostart import start_everything
from .devices_panel import DeniedPanel, DevicesPanel
from .gui_settings import GuiSettings
from .header_bar import HeaderBar
from .gateway_port import GatewayPortField, parse_port, retarget_tunnel
from .log_panel import LogPanel
from .process_runner import ManagedProcess, split_command
from .rounded_entry import RoundedEntry
from .service_card import ServiceCard
from .tab_view import TabView
from .vieneu_controls import VieneuControls
from .vieneu_health import VieneuHealth
from .voices_panel import VoicesPanel

PROJECT_DIR = Path(__file__).resolve().parents[2]


class MainWindow:
    def __init__(self, root: tk.Tk, settings: Settings, autostart: bool = False):
        self.root = root
        self.settings = settings
        self.gui_settings = GuiSettings(settings.data_dir / "gui-settings.json")
        self.store = DeviceStore(settings.devices_path)
        self.lines: "queue.Queue[str]" = queue.Queue()
        self.gateway = ManagedProcess("gateway", self.lines)
        self.tunnel = ManagedProcess("cloudflared", self.lines)
        self.health = VieneuHealth(settings, lambda: self.vieneu.proc.running)

        root.title("TTS Browser · Voice gateway")
        scaling.init(root)
        root.geometry(f"{scaling.px(1040)}x{scaling.px(720)}")
        root.minsize(scaling.px(900), scaling.px(640))
        theme.apply_theme(root)
        self.responsive = scaling.ResponsiveScale(root)
        root.protocol("WM_DELETE_WINDOW", self.on_close)
        page = tk.Frame(root, bg=theme.BG)
        scaling.pack(page, fill="both", expand=True, padx=32, pady=24)
        self.header = HeaderBar(page)
        scaling.pack(self.header, fill="x", pady=(0, 20))
        self._build_controls(page)
        self.tabs = tabs = TabView(page)
        tabs.pack(fill="both", expand=True)
        self.warning = tk.Label(page, bg=theme.BG, fg=theme.WARN, font=theme.font(13), anchor="w")
        self.devices = DevicesPanel(tabs, self.store, settings.data_dir,
                                    settings.pairing_path, settings.pair_requests_path)
        self.denied = DeniedPanel(tabs, settings.data_dir)
        self.voices = VoicesPanel(tabs, VoiceManager(settings))
        self.log = LogPanel(tabs)
        for panel, text in [(self.devices, "Thiết bị"), (self.voices, "Giọng"),
                            (self.denied, "Bị từ chối"), (self.log, "Log")]:
            tabs.add(panel, text)
        for key in ("<Control-f>", "<Control-F>"):
            root.bind_all(key, self._open_log_search)

        if autostart:
            start_everything(self)
        self.health.start_polling()
        self._tick()

    @property
    def address(self) -> str:
        return self.port_field.address

    def _build_controls(self, page: tk.Frame) -> None:
        row = tk.Frame(page, bg=theme.BG)
        scaling.pack(row, fill="x", pady=(0, 20))
        saved = self.gui_settings.load()
        self.gateway_card = card = ServiceCard(row, "Gateway", self.toggle_gateway)
        port = parse_port(str(saved.get("gateway_port", ""))) or parse_port(os.environ.get("PORT", "")) or 8100
        self.port_field = GatewayPortField(card.config_frame, os.environ.get("HOST", "127.0.0.1"), port,
                                           self._port_changed)
        self.port_field.frame.pack(fill="x")
        self.gateway_detail = card.mono_line()

        self.tunnel_card = card2 = ServiceCard(row, "cloudflared", self.toggle_tunnel)
        self.tunnel_cmd = tk.StringVar(value=saved.get(
            "cloudflared_command", f"cloudflared tunnel --protocol http2 --url {self.address}"))
        RoundedEntry(card2.detail, self.tunnel_cmd, width=10, background=theme.SURFACE, field=theme.BG,
                     mono=True).pack(fill="x")

        self.vieneu_card = card3 = ServiceCard(row, "VieNeu", self.toggle_vieneu)
        card3.mono_line(self.settings.vieneu_url)
        self.vieneu = VieneuControls(card3.config_frame, self.lines, saved, self.gui_settings.save,
                                     self.settings.vieneu_url)
        for column, widget in enumerate((card, card2, card3)):
            row.columnconfigure(column, weight=1, uniform="cards")
            scaling.grid(widget, row=0, column=column, sticky="nsew",
                         padx=(0 if column == 0 else 6, 0 if column == 2 else 6))

    def toggle_vieneu(self) -> None:
        self.vieneu.toggle()

    def toggle_gateway(self) -> None:
        if self.gateway.running:
            self.gateway.stop()
            return
        port = self.port_field.ready_port()
        if port is None:
            self.lines.put(f"[gateway] không bật: {self.port_field.result.cget('text')}")
            return
        env = dict(os.environ)
        env.update(PYTHONUNBUFFERED="1", PYTHONIOENCODING="utf-8", PORT=str(port),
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
        self.gui_settings.save({"cloudflared_command": command})
        self._start(self.tunnel, split_command(command), None)

    def _port_changed(self, port: int) -> None:
        """Remembers the port and moves the cloudflared --url to it."""
        self.tunnel_cmd.set(retarget_tunnel(self.tunnel_cmd.get(), port))
        self.gui_settings.save({"gateway_port": port, "cloudflared_command": self.tunnel_cmd.get().strip()})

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

    def vieneu_health(self, timeout: float = 1.0) -> int | None:
        return self.health.status_code(timeout)

    def _tick(self) -> None:
        self._show_process(self.gateway_card, self.gateway, "Đang chạy")
        self.gateway_detail.config(text=self.address.removeprefix("http://"))
        self.port_field.set_editable(not self.gateway.running)
        self._show_process(self.tunnel_card, self.tunnel, "Đang chạy")
        up = self.health.up
        self.vieneu_card.show(self.vieneu.proc.running, theme.ACCENT if up else
                              theme.WARN if self.vieneu.proc.running else theme.OFF_DOT,
                              self.health.status + self.vieneu.exit_note())
        self.header.show(sum([self.gateway.running, self.tunnel.running, up]))
        self._show_warning("" if self.store.all() else
                           "Chưa có thiết bị nào: gateway từ chối mọi request. Bấm \"Ghép nối thiết bị\".")
        for panel in (self.devices, self.voices, self.denied):
            panel.refresh()
        self._drain_log()
        self.root.after(1000, self._tick)

    @staticmethod
    def _show_process(card: ServiceCard, proc: ManagedProcess, running: str) -> None:
        code = proc.exit_code
        card.show(proc.running, theme.ACCENT if proc.running else theme.OFF_DOT,
                  running if proc.running else ("Đã tắt" if code is None else f"Đã dừng (mã {code}), xem tab Log"))

    def _show_warning(self, text: str) -> None:
        if text and not self.warning.winfo_ismapped():
            scaling.pack(self.warning, fill="x", pady=(0, 12), before=self.tabs)
        elif not text:
            self.warning.pack_forget()
        self.warning.config(text=text)

    def _open_log_search(self, _event: tk.Event) -> str:
        self.tabs.select(self.log)
        self.log.focus_search()
        return "break"

    def _drain_log(self) -> None:
        new = []
        while not self.lines.empty():
            new.append(self.lines.get_nowait())
        self.log.append(new)
