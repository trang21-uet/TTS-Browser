"""Voices hidden in the manager window drop out of the app's list but can still be read with."""

import asyncio

from voice_gateway.hidden_voices import HiddenVoices

from .conftest import AUTH
from .test_voice_manager import NAME, manager, stored  # noqa: F401 - fixtures


def test_hide_and_show_again(tmp_path):
    hidden = HiddenVoices(tmp_path / "hidden-voices.json")
    assert hidden.names() == set()
    hidden.set_hidden("Hải Đăng", True)
    hidden.set_hidden("Giong cua toi", True)
    hidden.set_hidden("Hải Đăng", False)
    assert HiddenVoices(tmp_path / "hidden-voices.json").names() == {"Giong cua toi"}


def test_unreadable_file_hides_nothing(tmp_path):
    path = tmp_path / "hidden-voices.json"
    for junk in ("not json", '["a"]', '{"hidden": "a"}', '{"hidden": [1, "b"]}'):
        path.write_text(junk, encoding="utf-8")
        assert HiddenVoices(path).names() <= {"b"}


def test_hidden_voice_is_left_out_of_the_app_list_but_still_speaks(client, fake, settings):
    fake.voices.add("Giong cua toi")
    HiddenVoices(settings.hidden_voices_path).set_hidden("Hai Dang", True)
    names = [v["name"] for v in client.get("/v1/voices", headers=AUTH).json()["data"]]
    assert names == ["Giong cua toi"]
    r = client.post("/v1/audio/speech", headers=AUTH, json={"input": "xin chào", "voice": "Hai Dang"})
    assert r.status_code == 200


def test_rename_keeps_it_hidden_and_delete_forgets_it(manager, stored):  # noqa: F811
    manager.hidden.set_hidden(NAME, True)
    asyncio.run(manager.rename(stored, "Tên mới"))
    assert manager.hidden.names() == {"Tên mới"}
    asyncio.run(manager.delete(manager.store.get("Tên mới")))
    assert manager.hidden.names() == set()
