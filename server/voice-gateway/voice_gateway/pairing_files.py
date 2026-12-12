"""The two files of device pairing, shared by the gateway and the GUI.

pairing.json is written only by the GUI: {"open_until": ISO time, "denied": [pair ids]}.
pair-requests.json is written only by the gateway: the requests waiting for approval, with
the token's hash but never the plain token. One writer per file, as with devices.json.
"""

from __future__ import annotations

import json
from datetime import datetime, timedelta, timezone
from pathlib import Path

from .device_store import MAX_NAME_LENGTH, atomic_write_json

PAIR_WINDOW_SECONDS = 120
MAX_DENIED_IDS = 50


def utc_now() -> datetime:
    return datetime.now(timezone.utc)


def iso(moment: datetime) -> str:
    return moment.astimezone(timezone.utc).isoformat(timespec="seconds")


def parse_iso(text: object) -> datetime | None:
    if not isinstance(text, str):
        return None
    try:
        moment = datetime.fromisoformat(text)
    except ValueError:
        return None
    return moment if moment.tzinfo else moment.replace(tzinfo=timezone.utc)


def _read_json(path: Path) -> object:
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except (OSError, ValueError):
        return None


# -- pairing.json (GUI writes) -----------------------------------------------------------

def read_pairing(path: Path) -> dict:
    """{"open_until": datetime | None, "denied": [ids]}; a missing or broken file is closed."""
    raw = _read_json(path)
    raw = raw if isinstance(raw, dict) else {}
    denied = raw.get("denied")
    return {"open_until": parse_iso(raw.get("open_until")),
            "denied": [d for d in denied if isinstance(d, str)] if isinstance(denied, list) else []}


def pairing_open_until(path: Path, now: datetime | None = None) -> datetime | None:
    """When the open window ends, or None when pairing is closed."""
    until = read_pairing(path)["open_until"]
    return until if until and until > (now or utc_now()) else None


def _write_pairing(path: Path, open_until: datetime, denied: list[str]) -> None:
    atomic_write_json(path, {"open_until": iso(open_until), "denied": denied[-MAX_DENIED_IDS:]})


def open_pairing(path: Path, seconds: int = PAIR_WINDOW_SECONDS, now: datetime | None = None) -> datetime:
    until = (now or utc_now()) + timedelta(seconds=seconds)
    _write_pairing(path, until, read_pairing(path)["denied"])
    return until


def close_pairing(path: Path, now: datetime | None = None) -> None:
    _write_pairing(path, now or utc_now(), read_pairing(path)["denied"])


def deny(path: Path, pair_id: str) -> None:
    state = read_pairing(path)
    if pair_id not in state["denied"]:
        until = state["open_until"] or utc_now()
        _write_pairing(path, until, state["denied"] + [pair_id])


# -- pair-requests.json (gateway writes) -------------------------------------------------

def write_requests(path: Path, requests: list[dict]) -> None:
    atomic_write_json(path, {"requests": requests})


def read_requests(path: Path, now: datetime | None = None) -> list[dict]:
    """Requests still waiting, oldest first; expired or malformed entries are left out."""
    raw = _read_json(path)
    items = raw.get("requests") if isinstance(raw, dict) else None
    now = now or utc_now()
    keep = []
    for r in items if isinstance(items, list) else []:
        expires = parse_iso(r.get("expires")) if isinstance(r, dict) else None
        if expires and expires > now and all(isinstance(r.get(k), str) for k in ("id", "name", "code", "token_sha256")):
            keep.append(r)
    return keep


def new_requests(requests: list[dict], shown: set[str], denied: list[str]) -> list[dict]:
    """Requests the GUI has not asked about yet."""
    return [r for r in requests if r["id"] not in shown and r["id"] not in denied]


def unique_name(name: str, taken: set[str]) -> str:
    """`name`, or `name (2)`, `name (3)`… when a device already has it; stays within the limit."""
    if name not in taken:
        return name
    n = 2
    while True:
        suffix = f" ({n})"
        candidate = name[:MAX_NAME_LENGTH - len(suffix)].rstrip() + suffix
        if candidate not in taken:
            return candidate
        n += 1
