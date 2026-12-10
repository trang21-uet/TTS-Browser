"""End to end with real yt-dlp, ffmpeg and VieNeu. Opt-in: needs a running VieNeu server and

    E2E_YOUTUBE_URL    a video of your own voice (or one you have permission to use)
    E2E_START_SECONDS  optional start of the sample
    VIENEU_URL / VIENEU_API_KEY as for the gateway

Run: uv run pytest -m e2e -s
"""

import os

import httpx
import pytest
from fastapi.testclient import TestClient

from voice_gateway.app import create_app

from .conftest import AUTH, make_settings

URL = os.environ.get("E2E_YOUTUBE_URL")
pytestmark = [pytest.mark.e2e, pytest.mark.skipif(not URL, reason="E2E_YOUTUBE_URL not set")]


def test_youtube_to_speech(tmp_path):
    settings = make_settings(tmp_path)
    settings = settings.__class__(**{**settings.__dict__,
                                     "vieneu_url": os.environ.get("VIENEU_URL", "http://127.0.0.1:8000"),
                                     "vieneu_api_key": os.environ.get("VIENEU_API_KEY", ""),
                                     "download_timeout": 180.0, "enroll_timeout": 120.0,
                                     "speech_timeout": 120.0})
    start = os.environ.get("E2E_START_SECONDS")
    with TestClient(create_app(settings)) as c:
        body = {"url": URL, "name": "E2E giọng thử", "consent": True}
        if start:
            body["start_seconds"] = float(start)
        r = c.post("/voices/from-youtube", headers=AUTH, json=body)
        assert r.status_code == 200, r.text
        print("clone:", ascii(r.json()))

        sample = c.get(r.json()["sample_url"], headers=AUTH)
        assert sample.status_code == 200 and sample.content[:4] == b"RIFF"

        names = [v["name"] for v in c.get("/v1/voices", headers=AUTH).json()["data"]]
        assert "E2E giọng thử" in names

        speech = c.post("/v1/audio/speech", headers=AUTH, json={
            "input": "Chương 12: Lão Trương mua 3,5 kg gạo hết 45.000 đồng.",
            "voice": "E2E giọng thử", "sample_rate": 24000})
        assert speech.status_code == 200, speech.text
        assert speech.content[:4] == b"RIFF" and len(speech.content) > 24000 * 2  # > 1 s of audio
        out = tmp_path.parent / "e2e-speech.wav"
        out.write_bytes(speech.content)
        print("speech:", out, len(speech.content), "bytes")
    with httpx.Client() as h:  # the clone reached VieNeu itself, not only the gateway's store
        headers = {"Authorization": f"Bearer {settings.vieneu_api_key}"} if settings.vieneu_api_key else {}
        listed = h.get(f"{settings.vieneu_url}/v1/voices", headers=headers).json()["data"]
        assert "E2E giọng thử" in [v["name"] for v in listed]
