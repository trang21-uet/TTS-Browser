import dataclasses
import json
import time
from datetime import timedelta

import httpx
import pytest
from fastapi.testclient import TestClient

from voice_gateway import pairing as pairing_mod
from voice_gateway.app import create_app
from voice_gateway.device_activity import read_denied
from voice_gateway.device_store import DeviceStore
from voice_gateway.pairing import PairingBook, clean_name
from voice_gateway.pairing_files import (close_pairing, deny, new_requests, open_pairing, read_pairing,
                                         read_requests, unique_name, utc_now)
from voice_gateway.vieneu_client import VieneuClient


@pytest.fixture
def settings(settings):
    return dataclasses.replace(settings, token="")


@pytest.fixture
def store(settings):
    return DeviceStore(settings.devices_path)


def _client(fake, settings, peer=("127.0.0.1", 50000)):
    vieneu = VieneuClient("http://vieneu", "", 5.0, 5.0, transport=httpx.MockTransport(fake.handler))
    return TestClient(create_app(settings, vieneu), client=peer)


def _ip(n):
    return {"CF-Connecting-IP": f"203.0.113.{n}"}


def test_closed_window_refuses_and_logs(fake, settings):
    with _client(fake, settings) as c:
        r = c.post("/pair", json={"name": "Phone"})
        assert r.status_code == 403 and r.json()["code"] == "pairing_closed"
        open_pairing(settings.pairing_path)
        close_pairing(settings.pairing_path)
        assert c.post("/pair", json={"name": "Phone"}).status_code == 403
    assert read_denied(settings.data_dir / "denied.log")[0]["reason"] == "pairing_closed"


def test_approve_gives_the_token_once(fake, settings, store):
    open_pairing(settings.pairing_path)
    with _client(fake, settings) as c:
        r = c.post("/pair", json={"name": "Xiaomi 13"}, headers=_ip(1))
        assert r.status_code == 200
        body = r.json()
        assert len(body["code"]) == 6 and body["code"].isdigit() and 100 <= body["expires_in"] <= 120
        assert c.get(f"/pair/{body['pair_id']}").json() == {"status": "pending"}

        waiting = read_requests(settings.pair_requests_path)
        assert [w["name"] for w in waiting] == ["Xiaomi 13"] and waiting[0]["ip"] == "203.0.113.1"
        assert waiting[0]["code"] == body["code"]
        store.add_with_hash(waiting[0]["name"], waiting[0]["token_sha256"])

        r = c.get(f"/pair/{body['pair_id']}", params={"wait": 1})
        assert r.json()["status"] == "approved"
        token = r.json()["token"]
        assert token.startswith("tgw_") and token not in settings.pair_requests_path.read_text(encoding="utf-8")
        assert c.get(f"/pair/{body['pair_id']}").status_code == 404
        assert c.get("/health", headers={"Authorization": f"Bearer {token}"}).status_code == 200
    assert read_requests(settings.pair_requests_path) == []


def test_requests_file_never_holds_the_token(fake, settings, monkeypatch):
    tokens = []
    real = pairing_mod.new_token
    monkeypatch.setattr(pairing_mod, "new_token", lambda: tokens.append(real()) or tokens[-1])
    open_pairing(settings.pairing_path)
    with _client(fake, settings) as c:
        c.post("/pair", json={"name": "Phone"})
    assert tokens and tokens[0] not in settings.pair_requests_path.read_text(encoding="utf-8")


def test_denied_request(fake, settings):
    open_pairing(settings.pairing_path)
    with _client(fake, settings) as c:
        pid = c.post("/pair", json={"name": "Phone"}).json()["pair_id"]
        deny(settings.pairing_path, pid)
        assert c.get(f"/pair/{pid}", params={"wait": 1}).json() == {"status": "denied"}
        assert c.get(f"/pair/{pid}").json() == {"status": "denied"}
    assert read_requests(settings.pair_requests_path) == []


def test_at_most_three_waiting(fake, settings):
    open_pairing(settings.pairing_path)
    with _client(fake, settings) as c:
        codes = [c.post("/pair", json={"name": f"P{i}"}, headers=_ip(i)).status_code for i in range(4)]
        assert codes == [200, 200, 200, 429]
        assert c.post("/pair", json={"name": "P9"}, headers=_ip(9)).json()["code"] == "pairing_busy"


def test_rate_limit_per_ip(fake, settings):
    open_pairing(settings.pairing_path)
    with _client(fake, settings) as c:
        for pid in [c.post("/pair", json={}, headers=_ip(1)).json()["pair_id"] for _ in range(3)]:
            deny(settings.pairing_path, pid)             # free the slots: only the per-IP limit is left
        codes = [c.post("/pair", json={}, headers=_ip(1)).status_code for _ in range(3)]
        assert codes == [200, 200, 429]
        r = c.post("/pair", json={}, headers=_ip(1))
        assert r.json()["code"] == "rate_limited" and int(r.headers["Retry-After"]) >= 1


def test_expired_and_unknown_requests(store, settings):
    clock = {"now": utc_now()}
    open_pairing(settings.pairing_path, seconds=600, now=clock["now"])
    book = PairingBook(settings.pairing_path, settings.pair_requests_path, store, now=lambda: clock["now"])
    req = book.create("Phone", "1.2.3.4")
    assert book.status(req.id) == {"status": "pending"}
    clock["now"] += timedelta(seconds=121)
    assert book.status(req.id) is None and book.status("nope") is None
    assert read_requests(settings.pair_requests_path) == []


def test_restart_forgets_waiting_requests(fake, settings):
    open_pairing(settings.pairing_path)
    with _client(fake, settings) as c:
        pid = c.post("/pair", json={}).json()["pair_id"]
    with _client(fake, settings) as c:
        assert c.get(f"/pair/{pid}").status_code == 404
    assert read_requests(settings.pair_requests_path) == []


def test_bad_input(fake, settings):
    open_pairing(settings.pairing_path)
    with _client(fake, settings) as c:
        assert c.post("/pair", json={"name": "x" * 41}).status_code == 400
        assert c.get("/pair/abc", params={"wait": 26}).status_code == 400


def test_clean_name():
    assert clean_name("  Xiaomi\n\t13\x00 ") == "Xiaomi 13"
    assert clean_name("\x07") == "Thiết bị mới"


def test_pairing_file_helpers(settings):
    path = settings.pairing_path
    assert read_pairing(path) == {"open_until": None, "denied": []}
    until = open_pairing(path, seconds=120)
    assert read_pairing(path)["open_until"] == until.replace(microsecond=0)
    deny(path, "a")
    deny(path, "a")
    close_pairing(path)
    state = json.loads(path.read_text(encoding="utf-8"))
    assert state["denied"] == ["a"] and read_pairing(path)["open_until"] <= utc_now()
    path.write_text("{broken", encoding="utf-8")
    assert read_pairing(path)["open_until"] is None


def test_new_requests_and_unique_name():
    reqs = [{"id": "a"}, {"id": "b"}, {"id": "c"}]
    assert new_requests(reqs, shown={"a"}, denied=["c"]) == [{"id": "b"}]
    assert unique_name("Phone", {"Tablet"}) == "Phone"
    assert unique_name("Phone", {"Phone", "Phone (2)"}) == "Phone (3)"
    long = "x" * 40
    assert unique_name(long, {long}) == "x" * 36 + " (2)"


def test_long_poll_waits_while_pending(fake, settings):
    open_pairing(settings.pairing_path)
    with _client(fake, settings) as c:
        pid = c.post("/pair", json={}).json()["pair_id"]
        start = time.monotonic()
        assert c.get(f"/pair/{pid}", params={"wait": 1.2}).json() == {"status": "pending"}
        assert time.monotonic() - start >= 1.0
