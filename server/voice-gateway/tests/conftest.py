"""A fake VieNeu (httpx.MockTransport) so app tests never need the real server."""

import json
from pathlib import Path
from urllib.parse import unquote

import httpx
import pytest
from fastapi.testclient import TestClient

from voice_gateway.app import create_app
from voice_gateway.config import Settings
from voice_gateway.vieneu_client import VieneuClient

TOKEN = "test-token-0123456789"
AUTH = {"Authorization": f"Bearer {TOKEN}"}


class FakeVieneu:
    def __init__(self):
        self.voices = {"Hai Dang"}
        self.enrolled: list[str] = []
        self.online = True
        self.reject_enroll: set[str] = set()
        self.spoken: list[str] = []
        self.builtin = {"Hai Dang"}
        self.kinds = {"Hai Dang": "preset"}  # VieNeu's "kind" of each voice; anything else is "added"
        self.can_delete = True  # False: a VieNeu without the DELETE /v1/voices/{name} patch

    def handler(self, request: httpx.Request) -> httpx.Response:
        if not self.online:
            raise httpx.ConnectError("offline", request=request)
        path = request.url.path
        if path == "/health":
            return httpx.Response(200, json={"status": "ok", "backend": "pytorch"})
        if path == "/v1/voices" and request.method == "GET":
            return httpx.Response(200, json={"data": [{"id": v, "name": v, "builtin": v in self.builtin,
                                                    "kind": self.kinds.get(v, "added")}
                                                   for v in sorted(self.voices)]})
        if path == "/v1/voices" and request.method == "POST":
            body = request.read().decode("utf-8", "replace")
            name = body.split('name="name"\r\n\r\n', 1)[1].split("\r\n", 1)[0]
            if name in self.reject_enroll:
                return httpx.Response(400, json={"error": {"message": "could not enroll voice: C:\\x"}})
            self.voices.add(name)
            self.enrolled.append(name)
            return httpx.Response(200, json={"id": name, "name": name})
        if path.startswith("/v1/voices/") and request.method == "DELETE":
            name = unquote(path.removeprefix("/v1/voices/"))
            if not self.can_delete:
                return httpx.Response(404, json={"detail": "Not Found"})
            if name in self.builtin:
                return httpx.Response(409, json={"error": {"message": "built-in"}})
            if name not in self.voices:
                return httpx.Response(404, json={"error": {"message": f"unknown voice '{name}'"}})
            self.voices.discard(name)
            return httpx.Response(200, json={"id": name, "deleted": True})
        if path == "/v1/audio/speech":
            voice = json.loads(request.read()).get("voice")
            self.spoken.append(voice)
            if voice not in self.voices:
                return httpx.Response(400, json={"error": {"message": f"unknown voice '{voice}'"}})
            return httpx.Response(200, stream=httpx.ByteStream(b"RIFF....WAVEdata"), headers={"content-type": "audio/wav"})
        return httpx.Response(404)


def make_settings(tmp_path: Path) -> Settings:
    return Settings(token=TOKEN, vieneu_url="http://vieneu", vieneu_api_key="", data_dir=tmp_path,
                    ytdlp_bin="yt-dlp", ffmpeg_bin="ffmpeg", search_window=90.0,
                    download_timeout=5.0, enroll_timeout=5.0, speech_timeout=5.0,
                    prepare_demos=False)


@pytest.fixture
def fake():
    return FakeVieneu()


@pytest.fixture
def settings(tmp_path):
    return make_settings(tmp_path)


@pytest.fixture
def client(fake, settings):
    vieneu = VieneuClient("http://vieneu", "", 5.0, 5.0, transport=httpx.MockTransport(fake.handler))
    with TestClient(create_app(settings, vieneu)) as c:
        yield c
