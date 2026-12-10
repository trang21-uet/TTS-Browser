"""Voice names hidden from the app's voice list (GET /v1/voices); reading with them still works.

The manager window writes hidden-voices.json; the gateway reads it on each request, so a change
shows in the app the next time it loads the list.
"""

from __future__ import annotations

import json
import os
from pathlib import Path


class HiddenVoices:
    def __init__(self, path: Path):
        self.path = path

    def names(self) -> set[str]:
        """The hidden names; a missing or unreadable file hides nothing."""
        try:
            data = json.loads(self.path.read_text(encoding="utf-8"))
        except (OSError, ValueError):
            return set()
        hidden = data.get("hidden") if isinstance(data, dict) else None
        return {n for n in hidden if isinstance(n, str)} if isinstance(hidden, list) else set()

    def set_hidden(self, name: str, hidden: bool) -> None:
        names = self.names()
        names.add(name) if hidden else names.discard(name)
        self._write(names)

    def rename(self, old: str, new: str) -> None:
        """Keep a renamed voice hidden if it was."""
        names = self.names()
        if old in names:
            self._write((names - {old}) | {new})

    def _write(self, names: set[str]) -> None:
        self.path.parent.mkdir(parents=True, exist_ok=True)
        tmp = self.path.with_suffix(".json.tmp")
        tmp.write_text(json.dumps({"hidden": sorted(names)}, ensure_ascii=False, indent=2), encoding="utf-8")
        os.replace(tmp, self.path)
