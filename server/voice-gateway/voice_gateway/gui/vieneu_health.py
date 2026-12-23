"""VieNeu's /health: one quick check (for autostart) and a poll every 5 seconds for the VieNeu card."""

from __future__ import annotations

import threading
import time
from collections.abc import Callable

import httpx

from ..config import Settings


class VieneuHealth:
    def __init__(self, settings: Settings, process_running: Callable[[], bool]):
        self.settings = settings
        self.process_running = process_running
        self.up = False
        self.status = "Đang kiểm tra…"

    def _get(self, timeout: float) -> httpx.Response:
        key = self.settings.vieneu_api_key
        headers = {"Authorization": f"Bearer {key}"} if key else {}
        return httpx.get(f"{self.settings.vieneu_url}/health", headers=headers, timeout=timeout)

    def status_code(self, timeout: float = 1.0) -> int | None:
        """Status code of VieNeu's /health, or None when nothing answers."""
        try:
            return self._get(timeout).status_code
        except httpx.HTTPError:
            return None

    def start_polling(self) -> None:
        threading.Thread(target=self._poll, daemon=True).start()

    def _poll(self) -> None:
        while True:
            try:
                r = self._get(3.0)
                body = r.json() if r.status_code == 200 else {}
                self.up = r.status_code == 200
                self.status = (f"Đang chạy ({body.get('backend', '?')}) · health 200"
                               if self.up else f"Lỗi {r.status_code}")
            except (httpx.HTTPError, ValueError):
                self.up = False
                self.status = "Không phản hồi" + (" (đang khởi động…)" if self.process_running() else "")
            time.sleep(5)
