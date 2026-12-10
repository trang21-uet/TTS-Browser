"""Per-device access check: token → device enabled → IP allowed → request rate."""

from __future__ import annotations

import time
from collections import deque
from typing import Awaitable, Callable

from fastapi import Request

from .device_activity import ActivityLog
from .device_store import Device, DeviceStore, ip_allowed
from .errors import GatewayError

_LOOPBACK = {"127.0.0.1", "::1"}


def client_ip(peer: str | None, headers) -> str:
    """The caller's real IP. cloudflared and `tailscale serve` connect from loopback and pass
    the caller in a header; that header is trusted only from loopback, where no one else
    can connect, never from a direct caller who could set it to anything."""
    peer = peer or ""
    if peer in _LOOPBACK:
        forwarded = headers.get("cf-connecting-ip") or headers.get("x-forwarded-for", "").split(",")[0]
        if forwarded.strip():
            return forwarded.strip()
    return peer


class RateLimiter:
    """At most `limit` requests per device in any 60-second window (sliding log)."""

    def __init__(self, limit: int, window: float = 60.0):
        self.limit = limit
        self.window = window
        self._hits: dict[str, deque[float]] = {}

    def retry_after(self, key: str, now: float | None = None) -> int:
        """0 and counts the request if it is allowed, else seconds to wait (not counted)."""
        if self.limit <= 0:
            return 0
        now = time.monotonic() if now is None else now
        hits = self._hits.setdefault(key, deque())
        while hits and now - hits[0] >= self.window:
            hits.popleft()
        if len(hits) >= self.limit:
            return max(1, int(self.window - (now - hits[0])) + 1)
        hits.append(now)
        return 0


def _bearer(authorization: str | None) -> str | None:
    if not authorization or not authorization.startswith("Bearer "):
        return None
    token = authorization[len("Bearer "):].strip()
    return token or None


def make_device_guard(store: DeviceStore, activity: ActivityLog,
                      limiter: RateLimiter) -> Callable[[Request], Awaitable[Device]]:
    # async so it runs on the event loop: the limiter and the activity log need no lock.
    async def guard(request: Request) -> Device:
        ip = client_ip(request.client.host if request.client else None, request.headers)
        path = request.url.path
        token = _bearer(request.headers.get("authorization"))
        device = store.by_token(token) if token else None
        if device is None:
            activity.record_denied(ip, "unauthorized", path)
            raise GatewayError(401, "unauthorized", "Token không đúng", {"WWW-Authenticate": "Bearer"})
        if not device.enabled:
            activity.record_denied(ip, "device_disabled", path, device.name)
            raise GatewayError(403, "device_disabled", "Thiết bị này đã bị khóa trên máy chủ")
        if not ip_allowed(ip, device.allowed_ips):
            activity.record_denied(ip, "ip_not_allowed", path, device.name)
            raise GatewayError(403, "ip_not_allowed", f"IP {ip} chưa được cho phép cho thiết bị này")
        wait = limiter.retry_after(device.id)
        if wait:
            activity.record_denied(ip, "rate_limited", path, device.name)
            raise GatewayError(429, "rate_limited", "Gọi quá nhiều, hãy đợi một chút",
                               {"Retry-After": str(wait)})
        activity.record_seen(device.id, ip)
        return device

    return guard
