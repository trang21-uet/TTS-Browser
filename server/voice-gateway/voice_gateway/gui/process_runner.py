"""Start and stop a child process (the gateway, cloudflared) and collect its output lines."""

from __future__ import annotations

import os
import queue
import shlex
import subprocess
import threading
from collections.abc import Callable
from pathlib import Path

_NO_WINDOW = getattr(subprocess, "CREATE_NO_WINDOW", 0)


def split_command(command: str) -> list[str]:
    """Split a command line typed by the user; Windows paths keep their backslashes."""
    if os.name != "nt":
        return shlex.split(command)
    return [part.strip('"') for part in shlex.split(command, posix=False)]


class ManagedProcess:
    def __init__(self, label: str, lines: "queue.Queue[str]", quiet: Callable[[str], bool] | None = None):
        self.label = label
        self.lines = lines
        self.quiet = quiet  # output lines it returns True for are left out of the log
        self._proc: subprocess.Popen | None = None
        self._stopped_by_user = False

    @property
    def running(self) -> bool:
        return self._proc is not None and self._proc.poll() is None

    @property
    def exit_code(self) -> int | None:
        """Exit code of a process that stopped on its own; None if running or stopped here."""
        if self._proc is None or self._stopped_by_user:
            return None
        return self._proc.poll()

    def start(self, args: list[str], env: dict[str, str] | None = None, cwd: Path | None = None) -> None:
        if self.running:
            return
        self._stopped_by_user = False
        # No shell: the arguments go to the program as they are.
        self._proc = subprocess.Popen(
            args, env=env, cwd=cwd, stdin=subprocess.DEVNULL, stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT, creationflags=_NO_WINDOW,
        )
        self.lines.put(f"[{self.label}] đã chạy (pid {self._proc.pid})")
        threading.Thread(target=self._pump, args=(self._proc,), daemon=True).start()

    def _pump(self, proc: subprocess.Popen) -> None:
        assert proc.stdout is not None
        for raw in proc.stdout:
            line = raw.decode("utf-8", "replace").rstrip()
            if self.quiet is None or not self.quiet(line):
                self.lines.put(f"[{self.label}] {line}")
        self.lines.put(f"[{self.label}] đã dừng (mã {proc.wait()})")

    def stop(self) -> None:
        proc = self._proc
        if proc is None or proc.poll() is not None:
            return
        self._stopped_by_user = True
        proc.terminate()
        try:
            proc.wait(timeout=5)
        except subprocess.TimeoutExpired:
            proc.kill()
