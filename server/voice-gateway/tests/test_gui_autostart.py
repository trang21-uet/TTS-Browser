import queue

import pytest

from voice_gateway.gui import autostart


class _Var:
    def __init__(self, value: str):
        self.value = value

    def get(self) -> str:
        return self.value


class _Vieneu:
    def __init__(self):
        self.calls = []

    def autostart(self, already_running: bool) -> None:
        self.calls.append(already_running)


class _Window:
    """Only what start_everything touches."""

    def __init__(self, vieneu_status, tunnel_cmd="cloudflared tunnel run --url http://127.0.0.1:8100 t"):
        self.address = "http://127.0.0.1:8100"
        self.lines: "queue.Queue[str]" = queue.Queue()
        self.vieneu = _Vieneu()
        self.tunnel_cmd = _Var(tunnel_cmd)
        self.started = []
        self._vieneu_status = vieneu_status

    def vieneu_health(self):
        return self._vieneu_status

    def toggle_gateway(self):
        self.started.append("gateway")

    def toggle_tunnel(self):
        self.started.append("cloudflared")


def _log(window) -> str:
    return "\n".join(window.lines.queue)


def test_starts_all_three_when_nothing_runs(monkeypatch):
    monkeypatch.setattr(autostart, "answers", lambda url: False)
    window = _Window(vieneu_status=None)
    autostart.start_everything(window)
    assert window.vieneu.calls == [False]
    assert window.started == ["gateway", "cloudflared"]


def test_leaves_running_vieneu_and_gateway_alone(monkeypatch):
    seen = []
    monkeypatch.setattr(autostart, "answers", lambda url: seen.append(url) or True)
    window = _Window(vieneu_status=200)
    autostart.start_everything(window)
    assert window.vieneu.calls == [True]
    assert seen == ["http://127.0.0.1:8100/health"]
    assert window.started == ["cloudflared"]
    assert "không bật thêm" in _log(window)


@pytest.mark.parametrize("status", [None, 503])
def test_vieneu_not_healthy_counts_as_not_running(monkeypatch, status):
    monkeypatch.setattr(autostart, "answers", lambda url: False)
    window = _Window(vieneu_status=status)
    autostart.start_everything(window)
    assert window.vieneu.calls == [False]


def test_no_tunnel_command_skips_cloudflared(monkeypatch):
    monkeypatch.setattr(autostart, "answers", lambda url: False)
    window = _Window(vieneu_status=None, tunnel_cmd="   ")
    autostart.start_everything(window)
    assert window.started == ["gateway"]
    assert "chưa có lệnh" in _log(window)


def test_answers_is_false_when_nothing_listens():
    assert autostart.answers("http://127.0.0.1:9/health") is False
