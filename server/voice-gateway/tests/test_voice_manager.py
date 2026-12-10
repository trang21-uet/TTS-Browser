"""Manager-window voice operations against the fake VieNeu (and real ffmpeg for a file clone)."""

import asyncio
import math
import shutil
import struct
import wave

import httpx
import pytest

from voice_gateway.errors import GatewayError
from voice_gateway.gui.voice_dialogs import format_start, parse_start
from voice_gateway.vieneu_client import VieneuClient
from voice_gateway.voice_manager import VoiceForm, VoiceManager, source_of, voice_kind
from voice_gateway.voice_store import StoredVoice

NAME = "Giọng thử"


def write_tone(path, seconds=12.0, rate=16000):
    """A loud tone: silencedetect sees it as continuous 'speech'."""
    with wave.open(str(path), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(rate)
        w.writeframes(b"".join(struct.pack("<h", int(12000 * math.sin(i / 8))) for i in range(int(seconds * rate))))
    return path


@pytest.fixture
def manager(fake, settings):
    return VoiceManager(settings, lambda: VieneuClient(
        "http://vieneu", "", 5.0, 5.0, transport=httpx.MockTransport(fake.handler)))


@pytest.fixture
def stored(manager, fake, tmp_path):
    voice = StoredVoice(name=NAME, consent=True, source_url="https://youtu.be/abc", sample_start=10.0,
                        sample_end=16.0, denoise=True, created_at="2026-12-11T00:00:00+00:00")
    manager.store.save(voice, write_tone(tmp_path / "clip.wav", 6.0))
    fake.voices.add(NAME)
    manager.demos.path(NAME).write_bytes(b"demo")
    return voice


def run(coro):
    return asyncio.run(coro)


def test_delete_removes_files_demo_and_vieneu_voice(manager, stored, fake):
    assert run(manager.delete(stored)) is True
    assert manager.store.all() == [] and not manager.store.clip_path(NAME).exists()
    assert not manager.demos.path(NAME).exists()
    assert NAME not in fake.voices


def test_delete_with_vieneu_stopped_still_deletes(manager, stored, fake):
    fake.online = False
    assert run(manager.delete(stored)) is True
    assert manager.store.all() == []


def test_delete_on_unpatched_vieneu_reports_it_keeps_the_name(manager, stored, fake):
    fake.can_delete = False
    assert run(manager.delete(stored)) is False
    assert manager.store.all() == []


def test_rename_reuses_the_clip_without_downloading(manager, stored, fake):
    clip = manager.store.clip_path(NAME).read_bytes()
    assert run(manager.rename(stored, "  Giọng mới ")) is True
    [voice] = manager.store.all()
    assert voice.name == "Giọng mới" and voice.source_url == stored.source_url
    assert manager.store.clip_path("Giọng mới").read_bytes() == clip
    assert fake.enrolled == ["Giọng mới"] and NAME not in fake.voices


def test_rename_while_vieneu_stopped_renames_on_disk(manager, stored, fake):
    fake.online = False
    assert run(manager.rename(stored, "Khác")) is True
    assert [v.name for v in manager.store.all()] == ["Khác"]


def test_rename_to_a_taken_or_bad_name_is_refused(manager, stored, tmp_path):
    other = StoredVoice(**{**stored.__dict__, "name": "Khác"})
    manager.store.save(other, write_tone(tmp_path / "b.wav", 4.0))
    for bad in ("Khác", "a/b", ""):
        with pytest.raises(GatewayError):
            run(manager.rename(stored, bad))
    assert {v.name for v in manager.store.all()} == {NAME, "Khác"}


def test_changing_denoise_only_enrolls_again(manager, stored, fake):
    form = VoiceForm(NAME, source_of(stored), stored.sample_start, False)
    run(manager.update(stored, form))
    assert manager.store.get(NAME).denoise is False
    assert fake.enrolled == [NAME] and not manager.demos.path(NAME).exists()


def test_add_refuses_a_name_already_stored(manager, stored):
    with pytest.raises(GatewayError) as e:
        run(manager.add(VoiceForm(NAME, "https://youtu.be/x", None, True)))
    assert e.value.code == "voice_name_taken"


@pytest.mark.skipif(shutil.which("ffmpeg") is None, reason="needs ffmpeg")
def test_add_from_a_local_file_cuts_and_enrolls(manager, fake, tmp_path):
    src = write_tone(tmp_path / "my voice.wav")
    run(manager.add(VoiceForm("Từ file", str(src), 2.0, True)))
    voice = manager.store.get("Từ file")
    assert voice is not None and source_of(voice) == str(src.resolve())
    assert voice.sample_start == 2.0 and 3.0 <= voice.sample_end - voice.sample_start <= 8.0
    assert fake.enrolled == ["Từ file"]


def test_add_from_a_missing_file(manager):
    with pytest.raises(GatewayError) as e:
        run(manager.add(VoiceForm("X", "C:/no/such.wav", None, True)))
    assert e.value.code == "file_not_found"


def test_start_field_parsing():
    assert parse_start("") is None
    assert parse_start("75") == 75.0 and parse_start("1:15") == 75.0 and parse_start("0:01:15,5") == 75.5
    for bad in ("abc", "-3", "1:x"):
        with pytest.raises(ValueError):
            parse_start(bad)
    for s in (0.0, 70.0, 75.5, 12345.67):
        assert parse_start(format_start(s)) == s


def test_vieneu_voices_lists_what_is_not_stored_clones_first(manager, stored, fake):
    fake.voices |= {"Từ phiên trước", "an old one", "Giong cua toi"}
    fake.kinds["Giong cua toi"] = "model"
    assert run(manager.vieneu_voices()) == [
        ("an old one", "added", ""), ("Từ phiên trước", "added", ""),
        ("Giong cua toi", "model", ""), ("Hai Dang", "preset", "")]  # the stored clone is not repeated
    assert run(manager.forget("Từ phiên trước")) is True
    assert "Từ phiên trước" not in fake.voices and manager.store.get(NAME) is not None


def test_voice_kind_guess_for_a_vieneu_without_the_field():
    assert voice_kind({"name": "Hải Đăng", "description": "Nam · Bắc", "gender": "male"}) == "preset"
    assert voice_kind({"name": "Giong cua toi", "description": "Nam - doc review", "gender": ""}) == "model"
    assert voice_kind({"name": "clone", "description": "", "gender": ""}) == "added"
    assert voice_kind({"name": "x", "description": "d", "gender": "male", "kind": "added"}) == "added"


def test_demo_is_the_cloned_voice_speaking_not_the_sample(manager, stored, fake):
    manager.demos.discard(NAME)
    path = run(manager.demo(NAME))
    assert path == manager.demos.path(NAME) and fake.spoken == [NAME]
    assert path.read_bytes() != manager.store.clip_path(NAME).read_bytes()
    assert run(manager.demo(NAME)) == path and fake.spoken == [NAME]  # made once
