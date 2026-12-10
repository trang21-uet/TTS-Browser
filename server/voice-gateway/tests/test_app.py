import pytest

from voice_gateway.voice_store import StoredVoice, VoiceStore, voice_id

from .conftest import AUTH

YT = "https://www.youtube.com/watch?v=abc"


@pytest.mark.parametrize("headers", [{}, {"Authorization": "Bearer wrong"}, {"Authorization": "test-token-0123456789"}])
def test_every_route_needs_the_token(client, headers):
    for method, path in [("get", "/health"), ("get", "/v1/voices"), ("post", "/v1/audio/speech"),
                         ("post", "/voices/from-youtube"), ("get", f"/voices/{'0' * 16}/sample")]:
        r = getattr(client, method)(path, headers=headers)
        assert r.status_code == 401, path
        assert r.json()["code"] == "unauthorized"


def test_health_reports_vieneu(client, fake):
    assert client.get("/health", headers=AUTH).json()["vieneu"]["status"] == "ok"
    fake.online = False
    r = client.get("/health", headers=AUTH)
    assert r.status_code == 503 and r.json()["code"] == "vieneu_offline"


def test_clone_requires_consent(client):
    for body in [{"url": YT, "name": "a"}, {"url": YT, "name": "a", "consent": False}]:
        r = client.post("/voices/from-youtube", headers=AUTH, json=body)
        assert r.status_code == 400 and r.json()["code"] == "consent_required"


def test_clone_rejects_bad_url_before_downloading(client):
    r = client.post("/voices/from-youtube", headers=AUTH,
                    json={"url": "https://youtube.com.evil.com/x", "name": "a", "consent": True})
    assert r.status_code == 400 and r.json()["code"] == "invalid_url"


def test_validation_errors_do_not_echo_input(client):
    r = client.post("/voices/from-youtube", headers=AUTH, json={"url": YT, "name": "a", "start_seconds": -1})
    assert r.status_code == 400 and r.json()["code"] == "invalid_request"
    assert "start_seconds" in r.json()["message"]


def _store_voice(settings, tmp_path, name="Giọng tôi"):
    clip = tmp_path / "clip.wav"
    clip.write_bytes(b"RIFF")
    VoiceStore(settings.voices_dir).save(
        StoredVoice(name=name, consent=True, source_url=YT, sample_start=1.0, sample_end=9.0,
                    denoise=False, created_at="2026-12-10T00:00:00+00:00"), clip)


def test_voices_reenrolls_stored_clones(client, fake, settings, tmp_path):
    _store_voice(settings, tmp_path)
    data = client.get("/v1/voices", headers=AUTH).json()["data"]
    assert {"id": "Giọng tôi", "name": "Giọng tôi", "builtin": False, "kind": "added", "cloned": True} in data
    assert fake.enrolled.count("Giọng tôi") == 1
    client.get("/v1/voices", headers=AUTH)
    assert fake.enrolled.count("Giọng tôi") == 1          # not enrolled twice


def test_speech_streams_and_reenrolls_forgotten_voice(client, fake, settings, tmp_path):
    _store_voice(settings, tmp_path)
    fake.voices.discard("Giọng tôi")                       # VieNeu restarted
    r = client.post("/v1/audio/speech", headers=AUTH, json={"input": "Xin chào", "voice": "Giọng tôi"})
    assert r.status_code == 200 and r.headers["content-type"] == "audio/wav"
    assert r.content == b"RIFF....WAVEdata"


def test_speech_unknown_voice_is_clear_error(client):
    r = client.post("/v1/audio/speech", headers=AUTH, json={"input": "x", "voice": "nope"})
    assert r.status_code == 400 and r.json() == {"code": "invalid_speech_request", "message": "unknown voice 'nope'"}


def test_speech_offline(client, fake):
    fake.online = False
    r = client.post("/v1/audio/speech", headers=AUTH, json={"input": "x"})
    assert r.status_code == 503 and r.json()["code"] == "vieneu_offline"


def test_sample_served_by_id_only(client, settings, tmp_path):
    _store_voice(settings, tmp_path)
    assert client.get(f"/voices/{voice_id('Giọng tôi')}/sample", headers=AUTH).content == b"RIFF"
    for vid in ["..%2F..%2Fx", "0" * 16, "ZZZZZZZZZZZZZZZZ"]:
        assert client.get(f"/voices/{vid}/sample", headers=AUTH).status_code == 404


def test_store_refuses_without_consent(tmp_path):
    with pytest.raises(ValueError):
        VoiceStore(tmp_path).save(StoredVoice("a", False, YT, 0, 8, True, "t"), tmp_path / "x.wav")


def test_one_bad_stored_clip_does_not_break_voice_list(client, fake, settings, tmp_path):
    _store_voice(settings, tmp_path, name="Hong")
    _store_voice(settings, tmp_path, name="Tot")
    fake.reject_enroll.add("Hong")
    r = client.get("/v1/voices", headers=AUTH)
    assert r.status_code == 200
    names = [v["name"] for v in r.json()["data"]]
    assert "Tot" in names and "Hong" not in names
    assert "Tot" in fake.enrolled and "Hong" not in fake.enrolled
