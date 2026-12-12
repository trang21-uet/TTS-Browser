"""Devices allowed to call the gateway: one token each, stored only as a SHA-256 hash.

The GUI writes devices.json; the gateway only reads it and reloads it when the file changes,
so a device added, locked or deleted in the GUI takes effect on the next request.
"""

from __future__ import annotations

import hashlib
import ipaddress
import json
import logging
import os
import secrets
import time
from dataclasses import asdict, dataclass, field, replace
from datetime import datetime, timezone
from pathlib import Path

log = logging.getLogger("voice_gateway")

TOKEN_PREFIX = "tgw_"
MAX_NAME_LENGTH = 40


def new_token() -> str:
    return TOKEN_PREFIX + secrets.token_urlsafe(32)


def hash_token(token: str) -> str:
    # Tokens are 256-bit random strings, so a plain hash is enough: no salt or slow KDF needed.
    return hashlib.sha256(token.encode("utf-8")).hexdigest()


def parse_networks(entries: list[str]) -> list[ipaddress.IPv4Network | ipaddress.IPv6Network]:
    """IPs or CIDR ranges ("1.2.3.4", "10.0.0.0/8"); raises ValueError on a bad entry."""
    return [ipaddress.ip_network(e.strip(), strict=False) for e in entries if e.strip()]


def ip_allowed(ip: str, allowed: list[str]) -> bool:
    """An empty list allows every IP; otherwise the IP must fall in one of the entries."""
    if not allowed:
        return True
    try:
        addr = ipaddress.ip_address(ip)
        return any(addr in net for net in parse_networks(allowed))
    except ValueError:
        return False


@dataclass(frozen=True)
class Device:
    id: str
    name: str
    token_sha256: str
    enabled: bool = True
    allowed_ips: list[str] = field(default_factory=list)
    created_at: str = ""


def atomic_write_json(path: Path, data: object) -> None:
    """Write via a temp file and rename; retry briefly because Windows refuses to replace
    a file another process (the gateway) is reading at that moment."""
    path.parent.mkdir(parents=True, exist_ok=True)
    tmp = path.with_suffix(path.suffix + ".tmp")
    tmp.write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")
    for attempt in range(10):
        try:
            os.replace(tmp, path)
            return
        except PermissionError:
            if attempt == 9:
                raise
            time.sleep(0.05)


class DeviceStore:
    def __init__(self, path: Path):
        self.path = path
        self._devices: list[Device] = []
        self._by_hash: dict[str, Device] = {}
        self._stamp: tuple[int, int] | None = None
        self.reload_if_changed()

    # -- reading ---------------------------------------------------------------------------

    def reload_if_changed(self) -> None:
        try:
            st = self.path.stat()
        except FileNotFoundError:
            self._set([])
            self._stamp = None
            return
        stamp = (st.st_mtime_ns, st.st_size)
        if stamp == self._stamp:
            return
        try:
            raw = json.loads(self.path.read_text(encoding="utf-8"))
            devices = [Device(**d) for d in raw.get("devices", [])]
        except (OSError, ValueError, TypeError) as e:
            # Keep the last good list: a half-written or hand-broken file must not open the door.
            log.error("devices.json unreadable, keeping previous devices: %s", e)
            return
        self._set(devices)
        self._stamp = stamp

    def _set(self, devices: list[Device]) -> None:
        self._devices = devices
        self._by_hash = {d.token_sha256: d for d in devices}

    def all(self) -> list[Device]:
        self.reload_if_changed()
        return list(self._devices)

    def by_token(self, token: str) -> Device | None:
        self.reload_if_changed()
        return self._by_hash.get(hash_token(token))

    def by_hash(self, token_sha256: str) -> Device | None:
        self.reload_if_changed()
        return self._by_hash.get(token_sha256)

    def get(self, device_id: str) -> Device | None:
        return next((d for d in self.all() if d.id == device_id), None)

    # -- writing (GUI side) ----------------------------------------------------------------

    def _save(self, devices: list[Device]) -> None:
        atomic_write_json(self.path, {"devices": [asdict(d) for d in devices]})
        self._stamp = None
        self.reload_if_changed()

    def add(self, name: str, allowed_ips: list[str], token: str | None = None) -> tuple[Device, str]:
        """Create a device; returns it with its plain token, which is never stored."""
        token = token or new_token()
        return self.add_with_hash(name, hash_token(token), allowed_ips), token

    def add_with_hash(self, name: str, token_sha256: str, allowed_ips: list[str] | None = None) -> Device:
        """Create a device from a token hash only: approving a pairing request, whose plain
        token stays in the gateway's memory."""
        name = _check_name(name)
        allowed_ips = allowed_ips or []
        parse_networks(allowed_ips)
        device = Device(id=secrets.token_hex(4), name=name, token_sha256=token_sha256,
                        allowed_ips=[e.strip() for e in allowed_ips if e.strip()],
                        created_at=datetime.now(timezone.utc).isoformat(timespec="seconds"))
        self._save(self.all() + [device])
        return device

    def update(self, device_id: str, *, name: str | None = None, enabled: bool | None = None,
               allowed_ips: list[str] | None = None) -> Device:
        current = self._require(device_id)
        changes: dict = {}
        if name is not None:
            changes["name"] = _check_name(name)
        if enabled is not None:
            changes["enabled"] = enabled
        if allowed_ips is not None:
            parse_networks(allowed_ips)
            changes["allowed_ips"] = [e.strip() for e in allowed_ips if e.strip()]
        updated = replace(current, **changes)
        self._save([updated if d.id == device_id else d for d in self.all()])
        return updated

    def delete(self, device_id: str) -> None:
        self._require(device_id)
        self._save([d for d in self.all() if d.id != device_id])

    def _require(self, device_id: str) -> Device:
        device = self.get(device_id)
        if device is None:
            raise KeyError(device_id)
        return device


def _check_name(name: str) -> str:
    cleaned = (name or "").strip()
    if not cleaned or len(cleaned) > MAX_NAME_LENGTH:
        raise ValueError(f"Tên thiết bị cần 1-{MAX_NAME_LENGTH} ký tự")
    return cleaned
