import asyncio
import wave

import httpx

from voice_gateway.vieneu_client import VieneuClient
from voice_gateway.voice_demos import SAMPLE_RATE, DemoStore
from voice_gateway.voice_store import VoiceStore

from .conftest import AUTH


def test_demo_needs_the_token(client):
    assert client.get("/v1/voices/demo", params={"voice": "Hai Dang"}).status_code == 401


def test_demo_is_made_once_then_served_from_disk(client, fake, settings):
    r = client.get("/v1/voices/demo", headers=AUTH, params={"voice": "Hai Dang"})
    assert r.status_code == 200 and r.headers["content-type"] == "audio/wav"
    with wave.open(str(next(settings.demos_dir.glob("*.wav")))) as w:
        assert (w.getnchannels(), w.getsampwidth(), w.getframerate()) == (1, 2, SAMPLE_RATE)
        assert w.getnframes() > 0
    again = client.get("/v1/voices/demo", headers=AUTH, params={"voice": "Hai Dang"})
    assert again.content == r.content
    assert fake.spoken == ["Hai Dang"]


def test_demo_of_unknown_voice_is_404_without_synthesis(client, fake):
    r = client.get("/v1/voices/demo", headers=AUTH, params={"voice": "nope"})
    assert r.status_code == 404 and r.json()["code"] == "voice_not_found"
    assert fake.spoken == []


def test_demo_offline(client, fake):
    fake.online = False
    r = client.get("/v1/voices/demo", headers=AUTH, params={"voice": "Hai Dang"})
    assert r.status_code == 503 and r.json()["code"] == "vieneu_offline"


def test_prepare_all_makes_each_missing_demo(fake, tmp_path):
    fake.voices = {"A", "B"}

    async def run():
        vieneu = VieneuClient("http://vieneu", "", 5.0, 5.0, transport=httpx.MockTransport(fake.handler))
        demos = DemoStore(tmp_path / "demos")
        store = VoiceStore(tmp_path / "voices")
        first = await demos.prepare_all(vieneu, store)
        second = await demos.prepare_all(vieneu, store)
        await vieneu.aclose()
        return first, second, demos

    first, second, demos = asyncio.run(run())
    assert (first, second) == (2, 0)
    assert demos.path("A").is_file() and demos.path("B").is_file()
    demos.discard("A")
    assert not demos.path("A").is_file()


def test_changing_the_text_changes_the_file(tmp_path):
    assert DemoStore(tmp_path, "một").path("A") != DemoStore(tmp_path, "hai").path("A")
