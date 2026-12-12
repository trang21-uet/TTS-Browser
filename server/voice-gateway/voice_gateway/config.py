"""Gateway settings, read once from environment variables."""

from __future__ import annotations

import os
from dataclasses import dataclass
from pathlib import Path


def _env_float(name: str, default: float) -> float:
    raw = os.environ.get(name)
    if raw is None or raw.strip() == "":
        return default
    try:
        return float(raw)
    except ValueError as e:
        raise RuntimeError(f"{name} must be a number") from e


@dataclass(frozen=True)
class Settings:
    token: str
    vieneu_url: str
    vieneu_api_key: str
    data_dir: Path
    ytdlp_bin: str
    ffmpeg_bin: str
    # Seconds of audio fetched when the caller gives no start: the sample is picked inside it.
    search_window: float
    download_timeout: float
    enroll_timeout: float
    speech_timeout: float
    # Requests per device per minute; 0 turns the limit off.
    rate_limit_per_minute: int = 600
    # Make every voice's demo clip at start (off saves GPU time; clips are then made on request).
    prepare_demos: bool = True

    @property
    def voices_dir(self) -> Path:
        return self.data_dir / "voices"

    @property
    def demos_dir(self) -> Path:
        return self.data_dir / "demos"

    @property
    def hidden_voices_path(self) -> Path:
        return self.data_dir / "hidden-voices.json"

    @property
    def devices_path(self) -> Path:
        return self.data_dir / "devices.json"

    @property
    def pairing_path(self) -> Path:
        # Written by the GUI: whether pairing is open, and the requests it refused.
        return self.data_dir / "pairing.json"

    @property
    def pair_requests_path(self) -> Path:
        # Written by the gateway: requests waiting for approval (no plain tokens).
        return self.data_dir / "pair-requests.json"


def load_settings() -> Settings:
    # Optional since devices are managed in the GUI: a set token becomes the first device.
    token = os.environ.get("GATEWAY_TOKEN", "")
    if token and len(token) < 16:
        raise RuntimeError("GATEWAY_TOKEN must be at least 16 characters")
    default_data = Path(__file__).resolve().parent.parent / "data"
    return Settings(
        token=token,
        vieneu_url=os.environ.get("VIENEU_URL", "http://127.0.0.1:8000").rstrip("/"),
        vieneu_api_key=os.environ.get("VIENEU_API_KEY", ""),
        data_dir=Path(os.environ.get("GATEWAY_DATA_DIR", str(default_data))),
        ytdlp_bin=os.environ.get("YTDLP_BIN", "yt-dlp"),
        ffmpeg_bin=os.environ.get("FFMPEG_BIN", "ffmpeg"),
        search_window=_env_float("SAMPLE_SEARCH_WINDOW", 45.0),
        download_timeout=_env_float("DOWNLOAD_TIMEOUT", 120.0),
        enroll_timeout=_env_float("ENROLL_TIMEOUT", 90.0),
        speech_timeout=_env_float("SPEECH_TIMEOUT", 60.0),
        rate_limit_per_minute=int(_env_float("RATE_LIMIT_PER_MINUTE", 600)),
        prepare_demos=os.environ.get("PREPARE_VOICE_DEMOS", "1").strip() != "0",
    )
