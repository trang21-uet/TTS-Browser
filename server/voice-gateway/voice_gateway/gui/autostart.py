"""--autostart (the double-click launcher): start VieNeu, the gateway and cloudflared on open."""

from __future__ import annotations

from typing import TYPE_CHECKING

import httpx

if TYPE_CHECKING:
    from .main_window import MainWindow


def answers(url: str) -> bool:
    """True when anything replies at [url], whatever the status (401 from a gateway counts)."""
    try:
        httpx.get(url, timeout=1.0)
        return True
    except httpx.HTTPError:
        return False


def start_everything(window: "MainWindow") -> None:
    """Skips what another process already serves, so a second window never fights for a port."""
    window.vieneu.autostart(window.vieneu_health() == 200)
    if answers(f"{window.address}/health"):
        window.lines.put(f"[gateway] đã có gateway khác ở {window.address}, không bật thêm")
    else:
        window.toggle_gateway()
    # The tunnel only forwards to the address, so it runs even when another gateway serves it.
    if window.tunnel_cmd.get().strip():
        window.toggle_tunnel()
    else:
        window.lines.put("[cloudflared] chưa có lệnh, không tự bật")
