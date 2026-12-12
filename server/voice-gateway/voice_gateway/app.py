"""FastAPI app: bearer auth, device pairing, voice cloning from YouTube, and a proxy to VieNeu."""

from __future__ import annotations

import asyncio
import logging
from contextlib import asynccontextmanager
from typing import Optional

from fastapi import Depends, FastAPI, Query, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import FileResponse
from pydantic import BaseModel, Field

from .clone_service import clone_from_youtube
from .config import Settings, load_settings
from .device_activity import ActivityLog
from .device_auth import RateLimiter, make_device_guard
from .device_store import DeviceStore
from .errors import GatewayError, error_response, gateway_error_handler
from .hidden_voices import HiddenVoices
from .pairing import PairingBook, register_pairing_routes
from .speech_proxy import proxy_speech
from .vieneu_client import VieneuClient
from .voice_demos import DemoStore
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
    demos = DemoStore(settings.demos_dir)
    hidden = HiddenVoices(settings.hidden_voices_path)
    client = client or VieneuClient(settings.vieneu_url, settings.vieneu_api_key,
                                    settings.enroll_timeout, settings.speech_timeout)
    clone_lock = asyncio.Lock()
    if settings.token and not settings.devices_path.exists():
        # First run after the move to per-device tokens: keep the old shared token working.
        # Only while devices.json is missing, so deleting that device in the GUI sticks.
        DeviceStore(settings.devices_path).add("GATEWAY_TOKEN", [], token=settings.token)
        log.info("imported GATEWAY_TOKEN as device 'GATEWAY_TOKEN'; manage it in the GUI")
    devices = DeviceStore(settings.devices_path)
    if not devices.all():
        log.warning("no devices yet: every request is refused until one is added in the GUI")
    activity = ActivityLog(settings.data_dir)

    async def _reenroll_on_start() -> None:
        try:
            await client.ensure_registered(store)
            if settings.prepare_demos:
                await demos.prepare_all(client, store)
        except GatewayError as e:
            log.info("stored voices not re-enrolled at start (%s); will retry on demand", e.code)

    @asynccontextmanager
    async def lifespan(_app: FastAPI):
        task = asyncio.create_task(_reenroll_on_start())
        yield
        task.cancel()
        activity.flush()
        await client.aclose()

    app = FastAPI(title="TTS Browser voice gateway", lifespan=lifespan,
                  docs_url=None, redoc_url=None, openapi_url=None)
    app.add_exception_handler(GatewayError, gateway_error_handler)

    @app.exception_handler(RequestValidationError)
    async def _invalid(_req: Request, exc: RequestValidationError):
        fields = sorted({".".join(str(p) for p in err.get("loc", [])[1:]) for err in exc.errors()})
        return error_response(400, "invalid_request", f"Dữ liệu không hợp lệ: {', '.join(fields)}")

    register_pairing_routes(app, PairingBook(settings.pairing_path, settings.pair_requests_path, devices),
                            activity)
    auth = [Depends(make_device_guard(devices, activity, RateLimiter(settings.rate_limit_per_minute)))]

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
            result = await clone_from_youtube(settings, store, client, url=req.url, name=req.name,
                                              start_seconds=req.start_seconds, denoise=req.denoise)
        # Same name again replaces the sample, so the old demo no longer matches the voice.
        demos.discard(result["voice"])
        demos.schedule(client, store, result["voice"])
        return result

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
        hide = hidden.names()  # hidden in the manager window; reading with them still works
        data = [{**v, "cloned": v.get("name") in cloned} for v in await client.voices()
                if v.get("name") not in hide]
        return {"object": "list", "data": data}

    @app.get("/v1/voices/demo", dependencies=auth)
    async def demo(voice: str = Query(min_length=1, max_length=64)):
        names = {v.get("name") for v in await client.voices()} | {v.name for v in store.all()}
        if voice not in names:
            raise GatewayError(404, "voice_not_found", "Không có giọng này")
        return FileResponse(await demos.get(client, store, voice), media_type="audio/wav")

    @app.post("/v1/audio/speech", dependencies=auth)
    async def speech(request: Request):
        return await proxy_speech(client, store, await request.body())

    return app
