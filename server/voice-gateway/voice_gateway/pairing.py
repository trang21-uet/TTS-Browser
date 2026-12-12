"""Device pairing: the app asks, the person at the PC approves in the GUI, the app gets a token.

POST /pair works only while the GUI has pairing open. The new token lives only in this
process's memory until the holder of the 128-bit pair_id collects it. The GUI approves by
adding a device with the request's token hash; it denies by listing the id in pairing.json.
"""

from __future__ import annotations

import asyncio
import re
import secrets
import time
from dataclasses import dataclass
from datetime import datetime, timedelta
from typing import Callable

from fastapi import FastAPI, Path as PathParam, Query, Request
from pydantic import BaseModel, Field

from .device_activity import ActivityLog
from .device_auth import RateLimiter, client_ip
from .device_store import MAX_NAME_LENGTH, DeviceStore, hash_token, new_token
from .errors import GatewayError
from .pairing_files import PAIR_WINDOW_SECONDS, iso, pairing_open_until, read_pairing, utc_now, write_requests

MAX_PENDING = 3
PAIR_PER_IP_PER_MINUTE = 5
MAX_WAIT_SECONDS = 25
POLL_STEP = 0.5
DEFAULT_NAME = "Thiết bị mới"
_CONTROL = re.compile(r"[\x00-\x1f\x7f-\x9f]")


@dataclass
class PairRequest:
    id: str
    name: str
    ip: str
    code: str
    token: str
    token_sha256: str
    created: datetime
    expires: datetime

    def public(self) -> dict:
        """What goes into pair-requests.json: everything but the plain token."""
        return {"id": self.id, "name": self.name, "ip": self.ip, "code": self.code,
                "token_sha256": self.token_sha256, "created": iso(self.created), "expires": iso(self.expires)}


def clean_name(name: str) -> str:
    cleaned = " ".join(_CONTROL.sub(" ", name or "").split())[:MAX_NAME_LENGTH].strip()
    return cleaned or DEFAULT_NAME


class PairingBook:
    def __init__(self, pairing_path, requests_path, devices: DeviceStore,
                 now: Callable[[], datetime] = utc_now):
        self.pairing_path = pairing_path
        self.requests_path = requests_path
        self.devices = devices
        self.now = now
        self._pending: dict[str, PairRequest] = {}
        self._denied: dict[str, datetime] = {}   # id → when the answer is forgotten
        self._limiter = RateLimiter(PAIR_PER_IP_PER_MINUTE)
        self._publish()   # a restart forgets every request: clear what the GUI shows

    def create(self, name: str, ip: str) -> PairRequest:
        now = self.now()
        self._settle(now)
        wait = self._limiter.retry_after(ip, time.monotonic())
        if wait:
            raise GatewayError(429, "rate_limited", "Gọi quá nhiều, hãy đợi một chút", {"Retry-After": str(wait)})
        if pairing_open_until(self.pairing_path, now) is None:
            raise GatewayError(403, "pairing_closed", "Máy tính chưa mở ghép nối")
        if len(self._pending) >= MAX_PENDING:
            raise GatewayError(429, "pairing_busy", "Đang có quá nhiều yêu cầu ghép nối, hãy thử lại sau",
                               {"Retry-After": "30"})
        token = new_token()
        req = PairRequest(id=secrets.token_urlsafe(16), name=clean_name(name), ip=ip,
                          code=f"{secrets.randbelow(1_000_000):06d}", token=token,
                          token_sha256=hash_token(token), created=now,
                          expires=now + timedelta(seconds=PAIR_WINDOW_SECONDS))
        self._pending[req.id] = req
        self._publish()
        return req

    def status(self, pair_id: str) -> dict | None:
        """pending / approved (with the token, once) / denied, or None when unknown or expired."""
        self._settle(self.now())
        if pair_id in self._denied:
            return {"status": "denied"}
        req = self._pending.get(pair_id)
        if req is None:
            return None
        if self.devices.by_hash(req.token_sha256) is not None:
            del self._pending[pair_id]
            self._publish()
            return {"status": "approved", "token": req.token}
        return {"status": "pending"}

    def _settle(self, now: datetime) -> None:
        """Drops expired requests and moves the ones the GUI refused out of the pending list."""
        denied_ids = set(read_pairing(self.pairing_path)["denied"])
        self._denied = {k: v for k, v in self._denied.items() if v > now}
        changed = False
        for req in list(self._pending.values()):
            if req.expires <= now or req.id in denied_ids:
                del self._pending[req.id]
                changed = True
                if req.id in denied_ids and req.expires > now:
                    self._denied[req.id] = req.expires
        if changed:
            self._publish()

    def _publish(self) -> None:
        write_requests(self.requests_path, [r.public() for r in self._pending.values()])


class PairBody(BaseModel):
    name: str = Field(default="", max_length=MAX_NAME_LENGTH)


def register_pairing_routes(app: FastAPI, book: PairingBook, activity: ActivityLog) -> None:
    """The only routes that need no token; nothing else may be added here."""

    @app.post("/pair")
    async def pair(body: PairBody, request: Request):
        ip = client_ip(request.client.host if request.client else None, request.headers)
        try:
            req = book.create(body.name, ip)
        except GatewayError as e:
            activity.record_denied(ip, e.code, request.url.path)
            raise
        return {"pair_id": req.id, "code": req.code,
                "expires_in": int((req.expires - book.now()).total_seconds())}

    @app.get("/pair/{pair_id}")
    async def pair_status(request: Request,
                          pair_id: str = PathParam(min_length=1, max_length=64),
                          wait: float = Query(default=0, ge=0, le=MAX_WAIT_SECONDS)):
        loop = asyncio.get_running_loop()
        deadline = loop.time() + wait
        while True:
            result = book.status(pair_id)
            if result is None:
                raise GatewayError(404, "pair_not_found", "Yêu cầu ghép nối không còn hoặc đã hết hạn")
            if result["status"] != "pending" or loop.time() >= deadline or await request.is_disconnected():
                return result
            await asyncio.sleep(POLL_STEP)
