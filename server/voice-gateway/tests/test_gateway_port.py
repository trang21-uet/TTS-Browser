import socket

import httpx
import pytest

from voice_gateway.gui import gateway_port
from voice_gateway.gui.gateway_port import parse_port, port_free, port_report, retarget_tunnel


@pytest.mark.parametrize("text, port", [("8100", 8100), (" 8101 ", 8101), ("1024", 1024), ("65535", 65535)])
def test_parse_port_accepts(text, port):
    assert parse_port(text) == port


@pytest.mark.parametrize("text", ["", "abc", "80", "1023", "65536", "-8100", "81.0", "8 100"])
def test_parse_port_refuses(text):
    assert parse_port(text) is None


def test_retarget_moves_local_url_only():
    named = "cloudflared tunnel run --url http://127.0.0.1:8100 tts-gateway"
    assert retarget_tunnel(named, 8101) == "cloudflared tunnel run --url http://127.0.0.1:8101 tts-gateway"
    http2 = "cloudflared tunnel run --protocol http2 --url http://127.0.0.1:8100 tts-gateway"
    assert retarget_tunnel(http2, 8101) == "cloudflared tunnel run --protocol http2 --url http://127.0.0.1:8101 tts-gateway"
    quick = "cloudflared tunnel --url http://localhost:8100"
    assert retarget_tunnel(quick, 9000) == "cloudflared tunnel --url http://localhost:9000"
    other = "cloudflared tunnel --url http://192.168.1.5:8100"
    assert retarget_tunnel(other, 9000) == other
    assert retarget_tunnel("cloudflared tunnel run tts-gateway", 9000) == "cloudflared tunnel run tts-gateway"


@pytest.fixture
def listener():
    """A real socket listening on a free loopback port."""
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as s:
        s.bind(("127.0.0.1", 0))
        s.listen()
        yield s.getsockname()[1]


def test_port_free_sees_listener(listener):
    assert port_free("127.0.0.1", listener) is False


def test_port_free_after_listener_closes():
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as s:
        s.bind(("127.0.0.1", 0))
        port = s.getsockname()[1]
    assert port_free("127.0.0.1", port) is True


def test_report_free_port():
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as s:
        s.bind(("127.0.0.1", 0))
        port = s.getsockname()[1]
    assert port_report("127.0.0.1", port).endswith("đang rảnh")


def test_report_gateway_vs_other_program(listener, monkeypatch):
    gateway_reply = httpx.Response(401, json={"code": "unauthorized", "message": "x"})
    monkeypatch.setattr(gateway_port.httpx, "get", lambda *a, **k: gateway_reply)
    assert "voice gateway" in port_report("127.0.0.1", listener)

    def no_http(*a, **k):
        raise httpx.ReadTimeout("silent")

    monkeypatch.setattr(gateway_port.httpx, "get", no_http)
    assert "chương trình khác" in port_report("127.0.0.1", listener)
    html = httpx.Response(200, text="<html>")
    monkeypatch.setattr(gateway_port.httpx, "get", lambda *a, **k: html)
    assert "chương trình khác" in port_report("127.0.0.1", listener)
