"""FastAPI app: bearer auth, voice cloning from YouTube, and a proxy to VieNeu."""

from __future__ import annotations

import asyncio
import hmac
import logging
from contextlib import asynccontextmanager
from typing import Optional

from fastapi import Depends, FastAPI, Header, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import FileResponse
from pydantic import BaseModel, Field

from .clone_service import clone_from_youtube
from .config import Settings, load_settings
from .errors import GatewayError, error_response, gateway_error_handler
from .speech_proxy import proxy_speech
from .vieneu_client import VieneuClient
from .voice_store import VoiceStore

log = logging.getLogger("voice_gateway")


class FromYoutubeRequest(BaseModel):
    url: str = Field(max_length=300)
    name: str = Field(max_length=64)
    start_seconds: Optional[float] = Field(default=None, ge=0, le=6 * 3600, allow_inf_nan=False)
    consent: bool = False
    # Off is better for a clean recording, on for a noisy one (see docs/voice-clone-server.md).
    denoise: bool = True


def create_app(settings: Settings | None = None, client: VieneuClient | None = None) -> FastAPI:
    settings = settings or load_settings()
    store = VoiceStore(settings.voices_dir)
    client = client or VieneuClient(settings.vieneu_url, settings.vieneu_api_key,
                                    settings.enroll_timeout, settings.speech_timeout)
    clone_lock = asyncio.Lock()

    async def _reenroll_on_start() -> None:
        try:
            await client.ensure_registered(store)
        except GatewayError as e:
            log.info("stored voices not re-enrolled at start (%s); will retry on demand", e.code)

    @asynccontextmanager
    async def lifespan(_app: FastAPI):
        task = asyncio.create_task(_reenroll_on_start())
        yield
        task.cancel()
        await client.aclose()

    def require_token(authorization: Optional[str] = Header(default=None)) -> None:
        expected = f"Bearer {settings.token}".encode()
        if not hmac.compare_digest((authorization or "").encode(), expected):
            raise GatewayError(401, "unauthorized", "Token không đúng",
                               {"WWW-Authenticate": "Bearer"})

    app = FastAPI(title="TTS Browser voice gateway", lifespan=lifespan,
                  docs_url=None, redoc_url=None, openapi_url=None)
    app.add_exception_handler(GatewayError, gateway_error_handler)

    @app.exception_handler(RequestValidationError)
    async def _invalid(_req: Request, exc: RequestValidationError):
        fields = sorted({".".join(str(p) for p in err.get("loc", [])[1:]) for err in exc.errors()})
        return error_response(400, "invalid_request", f"Dữ liệu không hợp lệ: {', '.join(fields)}")

    auth = [Depends(require_token)]

    @app.get("/health", dependencies=auth)
    async def health():
        vieneu = await client.health()
        return {"status": "ok", "vieneu": {"status": vieneu.get("status"),
                                           "backend": vieneu.get("backend")}}

    @app.post("/voices/from-youtube", dependencies=auth)
    async def from_youtube(req: FromYoutubeRequest):
        if req.consent is not True:
            raise GatewayError(400, "consent_required",
                               "Cần xác nhận bạn có quyền dùng giọng này")
        if clone_lock.locked():
            raise GatewayError(429, "clone_busy", "Đang clone một giọng khác, hãy đợi",
                               {"Retry-After": "10"})
        async with clone_lock:
            return await clone_from_youtube(settings, store, client, url=req.url, name=req.name,
                                            start_seconds=req.start_seconds, denoise=req.denoise)

    @app.get("/voices/{vid}/sample", dependencies=auth)
    async def sample(vid: str):
        path = store.clip_by_id(vid)
        if path is None:
            raise GatewayError(404, "voice_not_found", "Không có mẫu giọng này")
        return FileResponse(path, media_type="audio/wav")

    @app.get("/v1/voices", dependencies=auth)
    async def voices():
        await client.ensure_registered(store)
        cloned = {v.name for v in store.all()}
        data = [{**v, "cloned": v.get("name") in cloned} for v in await client.voices()]
        return {"object": "list", "data": data}

    @app.post("/v1/audio/speech", dependencies=auth)
    async def speech(request: Request):
        return await proxy_speech(client, store, await request.body())

    return app
