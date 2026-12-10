import dataclasses
import json

import httpx
import pytest
from fastapi.testclient import TestClient

from voice_gateway.app import create_app
from voice_gateway.device_activity import read_denied, read_seen
from voice_gateway.device_auth import RateLimiter, client_ip
from voice_gateway.device_store import DeviceStore, hash_token, ip_allowed
from voice_gateway.gui.process_runner import split_command
from voice_gateway.vieneu_client import VieneuClient

from .conftest import TOKEN, make_settings


def _client(fake, settings, peer=("127.0.0.1", 50000)):
    vieneu = VieneuClient("http://vieneu", "", 5.0, 5.0, transport=httpx.MockTransport(fake.handler))
    return TestClient(create_app(settings, vieneu), client=peer)


@pytest.fixture
def store(settings):
    return DeviceStore(settings.devices_path)


def _auth(token):
    return {"Authorization": f"Bearer {token}"}


def test_only_the_token_hash_is_stored(store, settings):
    device, token = store.add("Điện thoại", [])
    text = settings.devices_path.read_text(encoding="utf-8")
    assert token not in text and hash_token(token) in text
    assert store.by_token(token) == device and store.by_token(token + "x") is None


def test_legacy_token_imported_only_while_devices_file_missing(fake, tmp_path):
    settings = make_settings(tmp_path)
    with _client(fake, settings) as c:
        assert c.get("/health", headers=_auth(TOKEN)).status_code == 200
    store = DeviceStore(settings.devices_path)
    store.delete(store.all()[0].id)
    with _client(fake, settings) as c:                      # deleted in the GUI: stays deleted
        assert c.get("/health", headers=_auth(TOKEN)).status_code == 401


def test_no_devices_refuses_everything(fake, tmp_path):
    settings = dataclasses.replace(make_settings(tmp_path), token="")
    with _client(fake, settings) as c:
        assert c.get("/health", headers=_auth(TOKEN)).status_code == 401


def test_gui_changes_apply_without_restart(fake, settings, store):
    settings = dataclasses.replace(settings, token="")
    with _client(fake, settings) as c:
        device, token = store.add("Phone", [])
        assert c.get("/health", headers=_auth(token)).status_code == 200
        store.update(device.id, enabled=False)
        r = c.get("/health", headers=_auth(token))
        assert r.status_code == 403 and r.json()["code"] == "device_disabled"
        store.update(device.id, enabled=True)
        new = store.regenerate_token(device.id)
        assert c.get("/health", headers=_auth(token)).status_code == 401
        assert c.get("/health", headers=_auth(new)).status_code == 200


def test_ip_allowlist_uses_tunnel_header_from_loopback(fake, settings, store):
    settings = dataclasses.replace(settings, token="")
    _, token = store.add("Phone", ["203.0.113.0/24"])
    with _client(fake, settings) as c:
        ok = c.get("/health", headers={**_auth(token), "CF-Connecting-IP": "203.0.113.7"})
        assert ok.status_code == 200
        r = c.get("/health", headers={**_auth(token), "CF-Connecting-IP": "198.51.100.1"})
        assert r.status_code == 403 and r.json()["code"] == "ip_not_allowed"
    seen = read_seen(settings.data_dir / "device-activity.json")
    assert next(iter(seen.values()))["last_ip"] == "203.0.113.7"
    denied = read_denied(settings.data_dir / "denied.log")
    assert denied[0]["reason"] == "ip_not_allowed" and denied[0]["ip"] == "198.51.100.1"


def test_spoofed_header_from_direct_caller_is_ignored(fake, settings, store):
    settings = dataclasses.replace(settings, token="")
    _, token = store.add("Phone", ["203.0.113.7"])
    with _client(fake, settings, peer=("192.0.2.50", 40000)) as c:
        r = c.get("/health", headers={**_auth(token), "CF-Connecting-IP": "203.0.113.7"})
        assert r.status_code == 403


def test_rate_limit_per_device(fake, settings, store):
    settings = dataclasses.replace(settings, token="", rate_limit_per_minute=2)
    _, a = store.add("A", [])
    _, b = store.add("B", [])
    with _client(fake, settings) as c:
        assert [c.get("/health", headers=_auth(a)).status_code for _ in range(3)] == [200, 200, 429]
        r = c.get("/health", headers=_auth(a))
        assert r.json()["code"] == "rate_limited" and int(r.headers["Retry-After"]) >= 1
        assert c.get("/health", headers=_auth(b)).status_code == 200   # other devices unaffected


def test_wrong_token_is_logged(fake, settings):
    with _client(fake, settings) as c:
        c.get("/v1/voices", headers=_auth("nope"))
    entry = read_denied(settings.data_dir / "denied.log")[0]
    assert entry["reason"] == "unauthorized" and entry["path"] == "/v1/voices"


def test_broken_devices_file_keeps_previous_list(store, settings):
    _, token = store.add("Phone", [])
    settings.devices_path.write_text("{not json", encoding="utf-8")
    assert store.by_token(token) is not None


def test_bad_device_input_rejected(store):
    with pytest.raises(ValueError):
        store.add("  ", [])
    with pytest.raises(ValueError):
        store.add("Phone", ["not-an-ip"])
    assert store.all() == []


def test_rate_limiter_window():
    rl = RateLimiter(2, window=60)
    assert [rl.retry_after("d", now=t) for t in (0, 1, 2)] == [0, 0, 59]
    assert rl.retry_after("d", now=60.5) == 0               # first hit left the window


def test_client_ip_and_allowlist():
    assert client_ip("127.0.0.1", {"cf-connecting-ip": "1.2.3.4"}) == "1.2.3.4"
    assert client_ip("::1", {"x-forwarded-for": "5.6.7.8, 10.0.0.1"}) == "5.6.7.8"
    assert client_ip("9.9.9.9", {"cf-connecting-ip": "1.2.3.4"}) == "9.9.9.9"
    assert ip_allowed("10.1.2.3", []) and ip_allowed("10.1.2.3", ["10.0.0.0/8"])
    assert not ip_allowed("11.0.0.1", ["10.0.0.0/8"]) and not ip_allowed("testclient", ["10.0.0.0/8"])


def test_split_command_keeps_windows_paths(monkeypatch):
    monkeypatch.setattr("voice_gateway.gui.process_runner.os.name", "nt")
    assert split_command(r'"C:\Program Files\cf\cloudflared.exe" tunnel run my-pc') == [
        r"C:\Program Files\cf\cloudflared.exe", "tunnel", "run", "my-pc"]


def test_devices_file_is_plain_json(store, settings):
    store.add("Phone", ["1.2.3.4"])
    data = json.loads(settings.devices_path.read_text(encoding="utf-8"))
    assert data["devices"][0]["allowed_ips"] == ["1.2.3.4"]
