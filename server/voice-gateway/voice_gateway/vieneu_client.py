"""Calls to the VieNeu OpenAI-compatible server, with its errors mapped to GatewayError."""

from __future__ import annotations

import logging
from pathlib import Path
from urllib.parse import quote

import httpx

from .errors import GatewayError
from .voice_store import VoiceStore

log = logging.getLogger("voice_gateway")

OFFLINE = GatewayError(503, "vieneu_offline", "Máy chủ VieNeu chưa chạy hoặc không phản hồi")


class VieneuClient:
    def __init__(self, base_url: str, api_key: str, enroll_timeout: float, speech_timeout: float,
                 transport: httpx.AsyncBaseTransport | None = None):
        headers = {"Authorization": f"Bearer {api_key}"} if api_key else {}
        # Read timeout bounds the wait between chunks, not the whole stream.
        self.http = httpx.AsyncClient(base_url=base_url, headers=headers, transport=transport,
                                      timeout=httpx.Timeout(speech_timeout, connect=5.0))
        self.enroll_timeout = enroll_timeout

    async def aclose(self) -> None:
        await self.http.aclose()

    async def health(self) -> dict:
        try:
            r = await self.http.get("/health", timeout=5.0)
        except httpx.HTTPError:
            raise OFFLINE from None
        if r.status_code != 200:
            raise GatewayError(503, "vieneu_unhealthy", "Máy chủ VieNeu đang lỗi, cần khởi động lại")
        return r.json()

    async def voices(self) -> list[dict]:
        try:
            r = await self.http.get("/v1/voices", timeout=10.0)
        except httpx.HTTPError:
            raise OFFLINE from None
        self._raise_for_status(r)
        return list(r.json().get("data", []))

    async def enroll(self, name: str, clip: Path, denoise: bool) -> None:
        data = {"name": name, "denoise": "true" if denoise else "false"}
        try:
            with clip.open("rb") as f:
                r = await self.http.post("/v1/voices", data=data, timeout=self.enroll_timeout,
                                         files={"file": ("sample.wav", f, "audio/wav")})
        except httpx.TimeoutException:
            raise GatewayError(504, "enroll_timeout", "VieNeu clone giọng quá lâu, hãy thử lại") from None
        except httpx.HTTPError:
            raise OFFLINE from None
        if r.status_code == 409:
            raise GatewayError(409, "voice_name_taken", "Tên này trùng một giọng có sẵn, hãy đặt tên khác")
        if r.status_code == 400:
            # VieNeu's message can quote exception text; keep it in the log only.
            log.warning("VieNeu rejected the sample: %s", r.text[:300])
            raise GatewayError(422, "enroll_failed", "VieNeu không clone được từ đoạn mẫu này, hãy thử mốc khác")
        self._raise_for_status(r)

    async def remove(self, name: str) -> bool:
        """Make VieNeu forget an enrolled voice; False when this VieNeu cannot (no DELETE route).

        Offline is fine for the caller: VieNeu keeps voices in memory only, so a stopped
        server has already forgotten it.
        """
        try:
            r = await self.http.delete(f"/v1/voices/{quote(name, safe='')}", timeout=10.0)
        except httpx.HTTPError:
            raise OFFLINE from None
        if r.status_code == 404 and "unknown voice" in r.text:
            return True  # already gone
        if r.status_code in (404, 405):
            log.warning("VieNeu has no DELETE /v1/voices; a removed voice stays until it restarts")
            return False
        if r.status_code == 409:
            raise GatewayError(409, "voice_builtin", "Đây là giọng có sẵn của VieNeu, không xóa được")
        self._raise_for_status(r)
        return True

    async def synthesize_pcm(self, text: str, voice: str, sample_rate: int) -> bytes:
        """Whole s16le mono audio for a short text (demo clips; the app's reading is proxied)."""
        body = {"input": text, "voice": voice, "response_format": "pcm", "sample_rate": sample_rate}
        try:
            r = await self.http.post("/v1/audio/speech", json=body)
        except httpx.TimeoutException:
            raise GatewayError(504, "vieneu_timeout", "VieNeu sinh giọng quá lâu") from None
        except httpx.HTTPError:
            raise OFFLINE from None
        if r.status_code == 400:
            raise GatewayError(404, "voice_not_found", "VieNeu không có giọng này")
        self._raise_for_status(r)
        if len(r.content) < 2:
            raise GatewayError(502, "vieneu_error", "VieNeu không trả về âm thanh")
        return r.content

    async def ensure_registered(self, store: VoiceStore) -> list[str]:
        """Enroll stored voices that VieNeu does not have (it forgets them on restart)."""
        listed = await self.voices()
        known = {v.get("id") for v in listed} | {v.get("name") for v in listed}
        added = []
        for v in store.all():
            if v.name in known:
                continue
            try:
                await self.enroll(v.name, store.clip_path(v.name), v.denoise)
                added.append(v.name)
            except GatewayError as e:
                if e is OFFLINE:
                    raise
                # One bad clip must not hide every other voice from the app.
                log.warning("could not re-enroll a stored voice: %s", e.code)
        if added:
            log.info("re-enrolled %d stored voice(s) on VieNeu", len(added))
        return added

    @staticmethod
    def _raise_for_status(r: httpx.Response) -> None:
        if r.status_code == 429:
            raise GatewayError(429, "vieneu_busy", "VieNeu đang bận, hãy thử lại",
                               {"Retry-After": r.headers.get("Retry-After", "1")})
        if r.status_code == 401:
            log.error("VieNeu refused the gateway's API key: check VIENEU_API_KEY")
            raise GatewayError(502, "vieneu_auth", "Gateway chưa được cấu hình đúng khóa VieNeu")
        if r.status_code >= 400:
            raise GatewayError(502, "vieneu_error", f"VieNeu trả lỗi {r.status_code}")
