"""Gateway port field: choose the port, check whether it is free, keep cloudflared pointed at it."""

from __future__ import annotations

import re
import socket
import tkinter as tk
from collections.abc import Callable

import httpx

from . import scaling, theme
from .rounded_button import RoundedButton
from .rounded_entry import RoundedEntry

MIN_PORT, MAX_PORT = 1024, 65535
# The local address in "cloudflared tunnel [run] --url http://127.0.0.1:8100 ...".
_TUNNEL_URL = re.compile(r"(--url\s+https?://(?:127\.0\.0\.1|localhost)):\d+")


def parse_port(text: str) -> int | None:
    """The port typed in the field, or None when it is not a number in 1024-65535."""
    text = text.strip()
    if not text.isdigit():
        return None
    port = int(text)
    return port if MIN_PORT <= port <= MAX_PORT else None


def port_free(host: str, port: int) -> bool:
    """True when nothing listens on [port] and this machine may bind it."""
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as probe:
        probe.settimeout(0.5)
        if probe.connect_ex((host, port)) == 0:
            return False
    try:
        with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as probe:
            probe.bind((host, port))
        return True
    except OSError:
        return False


def port_report(host: str, port: int) -> str:
    """One line for the user: free, held by a voice gateway, or held by something else."""
    if port_free(host, port):
        return f"cổng {port} đang rảnh"
    try:
        r = httpx.get(f"http://{host}:{port}/health", timeout=1.0)
        if "code" in r.json() or r.status_code == 200:
            return f"cổng {port} đang có một voice gateway chạy"
    except (httpx.HTTPError, ValueError):
        pass
    return f"cổng {port} đang bị chương trình khác chiếm"


def retarget_tunnel(command: str, port: int) -> str:
    """The cloudflared command with its local --url moved to [port]; other commands unchanged."""
    return _TUNNEL_URL.sub(rf"\g<1>:{port}", command)


class GatewayPortField:
    """"Cổng [8100] [Kiểm tra cổng] result", placed in the gateway card."""

    def __init__(self, parent: tk.Misc, host: str, port: int, on_port: Callable[[int], None]):
        self.host = host
        self.port = port
        self.on_port = on_port
        self.frame = tk.Frame(parent, bg=theme.SURFACE)
        tk.Label(self.frame, text="Cổng", bg=theme.SURFACE, fg=theme.MUTED, font=theme.font(12)).grid(
            row=0, column=0, sticky="w")
        self.text = tk.StringVar(value=str(port))
        self.entry = RoundedEntry(self.frame, self.text, width=7, background=theme.SURFACE, field=theme.BG, mono=True)
        scaling.grid(self.entry, row=0, column=1, padx=8)
        RoundedButton(self.frame, "Kiểm tra cổng", self.check, "ghost", theme.SURFACE, padx=12).grid(row=0, column=2)
        self.result = tk.Label(self.frame, bg=theme.SURFACE, fg=theme.MUTED, font=theme.font(12), anchor="w",
                               justify="left")
        scaling.configure(self.result, wraplength=240)
        self.result.grid(row=1, column=0, columnspan=3, sticky="w")

    @property
    def address(self) -> str:
        return f"http://{self.host}:{self.port}"

    def apply(self) -> int | None:
        """Takes the typed port; shows an error and returns None when it is not valid."""
        port = parse_port(self.text.get())
        if port is None:
            self.result.config(text=f"cổng phải là số từ {MIN_PORT} đến {MAX_PORT}", foreground=theme.ERROR)
            return None
        if port != self.port:
            self.port = port
            self.on_port(port)
        return port

    def ready_port(self) -> int | None:
        """The typed port if it is valid and free; otherwise None, with the reason shown."""
        port = self.apply()
        if port is None:
            return None
        if port_free(self.host, port):
            self.result.config(text="")
            return port
        self.result.config(text=f"{port_report(self.host, port)}, hãy chọn cổng khác", foreground=theme.ERROR)
        return None

    def check(self) -> None:
        port = self.apply()
        if port is not None:
            report = port_report(self.host, port)
            self.result.config(text=report, foreground=theme.ACCENT if report.endswith("rảnh") else theme.ERROR)

    def set_editable(self, editable: bool) -> None:
        self.entry.set_state("normal" if editable else "disabled")
