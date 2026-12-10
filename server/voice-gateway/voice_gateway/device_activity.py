"""What the gateway saw: when and from where each device last called, and refused requests.

The gateway writes these two files, the GUI only reads them, so the two processes never
write the same file.
"""

from __future__ import annotations

import json
import logging
import time
from datetime import datetime, timezone
from pathlib import Path

from .device_store import atomic_write_json

log = logging.getLogger("voice_gateway")

FLUSH_INTERVAL = 5.0
MAX_DENIED_BYTES = 512 * 1024


def _now() -> str:
    return datetime.now(timezone.utc).isoformat(timespec="seconds")


class ActivityLog:
    def __init__(self, data_dir: Path):
        self.seen_path = data_dir / "device-activity.json"
        self.denied_path = data_dir / "denied.log"
        self._seen: dict[str, dict] = read_seen(self.seen_path)
        self._dirty = False
        self._last_flush = 0.0

    def record_seen(self, device_id: str, ip: str) -> None:
        entry = self._seen.get(device_id, {})
        ip_changed = entry.get("last_ip") != ip
        self._seen[device_id] = {"last_seen": _now(), "last_ip": ip,
                                 "requests": int(entry.get("requests", 0)) + 1}
        self._dirty = True
        # A new IP is written at once (the GUI shows it); otherwise at most every few seconds.
        if ip_changed or time.monotonic() - self._last_flush >= FLUSH_INTERVAL:
            self.flush()

    def flush(self) -> None:
        if not self._dirty:
            return
        try:
            atomic_write_json(self.seen_path, self._seen)
            self._dirty = False
            self._last_flush = time.monotonic()
        except OSError as e:
            log.warning("could not write device activity: %s", e)

    def record_denied(self, ip: str, reason: str, path: str, device: str | None = None) -> None:
        entry = {"time": _now(), "ip": ip, "reason": reason, "path": path[:200], "device": device}
        log.info("denied %s from %s on %s (%s)", reason, ip, path[:200], device or "-")
        try:
            if self.denied_path.exists() and self.denied_path.stat().st_size > MAX_DENIED_BYTES:
                self.denied_path.replace(self.denied_path.with_suffix(".log.1"))
            with self.denied_path.open("a", encoding="utf-8") as f:
                f.write(json.dumps(entry, ensure_ascii=False) + "\n")
        except OSError as e:
            log.warning("could not write denied log: %s", e)


def read_seen(path: Path) -> dict[str, dict]:
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
        return data if isinstance(data, dict) else {}
    except (OSError, ValueError):
        return {}


def read_denied(path: Path, limit: int = 200) -> list[dict]:
    """The newest `limit` refused requests, newest first."""
    try:
        lines = path.read_text(encoding="utf-8").splitlines()[-limit:]
    except OSError:
        return []
    entries = []
    for line in reversed(lines):
        try:
            entries.append(json.loads(line))
        except ValueError:
            continue
    return entries
