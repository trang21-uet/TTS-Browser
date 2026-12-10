"""Stream POST /v1/audio/speech from VieNeu, re-enrolling a stored voice VieNeu has forgotten."""

from __future__ import annotations

import json

import httpx
from fastapi.responses import StreamingResponse
from starlette.background import BackgroundTask

from .errors import GatewayError
from .vieneu_client import OFFLINE, VieneuClient
from .voice_store import VoiceStore

MAX_BODY_BYTES = 256 * 1024
_PASSED_HEADERS = ("x-vieneu-ignored",)


def requested_voice(body: bytes) -> str | None:
    try:
        voice = json.loads(body).get("voice")
    except (ValueError, AttributeError):
        return None
    return voice if isinstance(voice, str) else None


async def _send(client: VieneuClient, body: bytes) -> httpx.Response:
    req = client.http.build_request("POST", "/v1/audio/speech", content=body,
                                    headers={"Content-Type": "application/json"})
    try:
        return await client.http.send(req, stream=True)
    except httpx.TimeoutException:
        raise GatewayError(504, "vieneu_timeout", "VieNeu sinh giọng quá lâu") from None
    except httpx.HTTPError:
        raise OFFLINE from None


def _vieneu_message(raw: bytes) -> str:
    """VieNeu's own errors are {"error": {"message"}}; FastAPI's body errors are {"detail"}."""
    try:
        body = json.loads(raw)
        msg = body["error"]["message"] if "error" in body else body["detail"]
    except (ValueError, KeyError, TypeError):
        return "Yêu cầu không hợp lệ"
    return msg[:300] if isinstance(msg, str) else "Yêu cầu không hợp lệ"


async def proxy_speech(client: VieneuClient, store: VoiceStore, body: bytes) -> StreamingResponse:
    if len(body) > MAX_BODY_BYTES:
        raise GatewayError(413, "body_too_large", "Văn bản gửi lên quá dài")
    resp = await _send(client, body)
    voice = requested_voice(body)
    if resp.status_code == 400 and voice and store.get(voice):
        # VieNeu restarted and lost the clone: enroll it again from the stored clip, retry once.
        await resp.aclose()
        await client.ensure_registered(store)
        resp = await _send(client, body)
    if resp.status_code >= 400:
        raw = await resp.aread()
        await resp.aclose()
        if resp.status_code == 429:
            raise GatewayError(429, "vieneu_busy", "VieNeu đang bận, hãy thử lại",
                               {"Retry-After": resp.headers.get("Retry-After", "1")})
        if resp.status_code in (400, 413, 422):
            # VieNeu's speech errors are fixed validation strings, safe to pass on.
            raise GatewayError(400, "invalid_speech_request", _vieneu_message(raw))
        if resp.status_code == 503:
            raise GatewayError(503, "vieneu_unhealthy", "Máy chủ VieNeu đang lỗi, cần khởi động lại")
        raise GatewayError(502, "vieneu_error", f"VieNeu trả lỗi {resp.status_code}")
    headers = {k: resp.headers[k] for k in _PASSED_HEADERS if k in resp.headers}
    return StreamingResponse(resp.aiter_raw(), status_code=resp.status_code, headers=headers,
                             media_type=resp.headers.get("content-type", "application/octet-stream"),
                             background=BackgroundTask(resp.aclose))
