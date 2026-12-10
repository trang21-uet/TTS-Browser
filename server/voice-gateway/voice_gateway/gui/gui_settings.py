"""What the manager window remembers in data/gui-settings.json: port, cloudflared command, VieNeu folders."""

from __future__ import annotations

import json
from pathlib import Path

from ..device_store import atomic_write_json


class GuiSettings:
    def __init__(self, path: Path):
        self.path = path

    def load(self) -> dict:
        try:
            data = json.loads(self.path.read_text(encoding="utf-8"))
            return data if isinstance(data, dict) else {}
        except (OSError, ValueError):
            return {}

    def save(self, updates: dict) -> None:
        """Merges [updates] into what is already remembered."""
        try:
            atomic_write_json(self.path, {**self.load(), **updates})
        except OSError:
            pass  # only the remembered values are lost
