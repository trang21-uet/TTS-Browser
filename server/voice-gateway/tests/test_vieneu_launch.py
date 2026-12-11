from pathlib import Path

import pytest

from voice_gateway.gui.vieneu_controls import is_poll_line, vieneu_launch


def _install(tmp_path: Path) -> Path:
    """A fake VieNeu checkout: the server module and a venv Python."""
    (tmp_path / "apps").mkdir(parents=True)
    (tmp_path / "apps" / "openai_speech.py").write_text("")
    scripts = tmp_path / ".venv" / "Scripts"
    scripts.mkdir(parents=True)
    (scripts / "python.exe").write_text("")
    bin_dir = tmp_path / ".venv" / "bin"
    bin_dir.mkdir()
    (bin_dir / "python").write_text("")
    return tmp_path


def test_runs_vieneu_venv_python_on_loopback(tmp_path):
    root = _install(tmp_path)
    base = {"HOST": "0.0.0.0", "PORT": "8100", "VIENEU_BACKBONE": "old", "KEEP": "1"}
    args, env, cwd = vieneu_launch(str(root), "", "http://127.0.0.1:8001", base)
    assert args[1:] == ["-m", "apps.openai_speech"]
    assert Path(args[0]).parent.parent.name == ".venv"
    assert cwd == root
    assert env["HOST"] == "127.0.0.1" and env["PORT"] == "8001"
    assert "VIENEU_BACKBONE" not in env  # blank field means the base model
    assert env["KEEP"] == "1"
    assert base["HOST"] == "0.0.0.0"  # caller's environment is not changed


def test_backbone_folder_is_passed(tmp_path):
    root = _install(tmp_path / "vieneu")
    model = tmp_path / "merged"
    model.mkdir()
    _, env, _ = vieneu_launch(f"  {root}  ", str(model), "http://127.0.0.1:8000", {})
    assert env["VIENEU_BACKBONE"] == str(model)


def test_default_port_when_url_has_none(tmp_path):
    _, env, _ = vieneu_launch(str(_install(tmp_path)), "", "http://localhost", {})
    assert env["PORT"] == "8000"


@pytest.mark.parametrize("folder", ["", "   "])
def test_blank_folder_is_refused(folder):
    with pytest.raises(ValueError):
        vieneu_launch(folder, "", "http://127.0.0.1:8000", {})


def test_folder_without_server_is_refused(tmp_path):
    with pytest.raises(ValueError, match="openai_speech"):
        vieneu_launch(str(tmp_path), "", "http://127.0.0.1:8000", {})


def test_missing_venv_is_refused(tmp_path):
    (tmp_path / "apps").mkdir()
    (tmp_path / "apps" / "openai_speech.py").write_text("")
    with pytest.raises(ValueError, match="uv sync"):
        vieneu_launch(str(tmp_path), "", "http://127.0.0.1:8000", {})


def test_missing_backbone_is_refused(tmp_path):
    with pytest.raises(ValueError, match="fine-tune"):
        vieneu_launch(str(_install(tmp_path)), str(tmp_path / "nope"), "http://127.0.0.1:8000", {})


def test_poll_lines_are_quiet_but_errors_and_other_paths_are_not():
    assert is_poll_line('INFO:     127.0.0.1:58156 - "GET /health HTTP/1.1" 200 OK')
    assert is_poll_line('INFO:     127.0.0.1:58156 - "GET /v1/voices HTTP/1.1" 200 OK')
    assert not is_poll_line('INFO:     127.0.0.1:1 - "GET /health HTTP/1.1" 503 Service Unavailable')
    assert not is_poll_line('INFO:     127.0.0.1:1 - "GET /v1/voices/demo?voice=a HTTP/1.1" 200 OK')
    assert not is_poll_line('INFO:     127.0.0.1:1 - "POST /v1/voices HTTP/1.1" 200 OK')
    assert not is_poll_line('INFO:     127.0.0.1:1 - "POST /v1/audio/speech HTTP/1.1" 200 OK')
