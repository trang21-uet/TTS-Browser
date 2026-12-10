"""A YouTube link or a local audio file -> 3-8 s sample -> voice enrolled on VieNeu and stored on disk."""

from __future__ import annotations

import asyncio
import tempfile
from datetime import datetime, timezone
from pathlib import Path
from typing import Awaitable, Callable

from .audio_sample import MAX_SAMPLE_SECONDS, extract_sample, to_mono_wav
from .config import Settings
from .errors import GatewayError
from .validation import validate_voice_name, validate_youtube_url
from .vieneu_client import VieneuClient
from .voice_store import StoredVoice, VoiceStore, voice_id
from .youtube_fetch import download_audio_section

# Seconds fetched after a given start: a little more than the sample, as cuts are not frame-exact.
_SECTION_MARGIN = 2.0

Fetch = Callable[[Path, float, float], Awaitable[Path]]


async def clone_from_youtube(settings: Settings, store: VoiceStore, client: VieneuClient, *,
                             url: str, name: str, start_seconds: float | None,
                             denoise: bool) -> dict:
    url = validate_youtube_url(url)

    async def fetch(work: Path, start: float, end: float) -> Path:
        return await asyncio.to_thread(download_audio_section, settings.ytdlp_bin, settings.ffmpeg_bin,
                                       url, work, start, end, settings.download_timeout)

    return await _clone(settings, store, client, fetch, url, name, start_seconds, denoise)


async def clone_from_file(settings: Settings, store: VoiceStore, client: VieneuClient, *,
                          path: Path, name: str, start_seconds: float | None, denoise: bool) -> dict:
    """For the manager window only: the HTTP API must never let a client name a local file."""
    if not path.is_file():
        raise GatewayError(400, "file_not_found", "Không tìm thấy file audio")

    async def fetch(work: Path, start: float, end: float) -> Path:
        return await asyncio.to_thread(to_mono_wav, settings.ffmpeg_bin, path, work / "section.wav",
                                       start, end - start)

    return await _clone(settings, store, client, fetch, path.resolve().as_uri(), name, start_seconds, denoise)


async def _clone(settings: Settings, store: VoiceStore, client: VieneuClient, fetch: Fetch,
                 source: str, name: str, start_seconds: float | None, denoise: bool) -> dict:
    name = validate_voice_name(name)
    if start_seconds is None:
        section_start, section_end = 0.0, settings.search_window
    else:
        section_start = start_seconds
        section_end = start_seconds + MAX_SAMPLE_SECONDS + _SECTION_MARGIN

    tmp_root = settings.data_dir / "tmp"
    tmp_root.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="clone-", dir=tmp_root) as tmp:
        work = Path(tmp)
        src = await fetch(work, section_start, section_end)
        sample, start, end = await asyncio.to_thread(
            extract_sample, settings.ffmpeg_bin, src, work, start_seconds is not None)
        await client.enroll(name, sample, denoise)
        voice = StoredVoice(
            name=name, consent=True, source_url=source,
            sample_start=round(section_start + start, 2), sample_end=round(section_start + end, 2),
            denoise=denoise, created_at=datetime.now(timezone.utc).isoformat(timespec="seconds"),
        )
        store.save(voice, sample)

    return {
        "voice": name,
        "sample_url": f"/voices/{voice_id(name)}/sample",
        "sample_start": voice.sample_start,
        "sample_end": voice.sample_end,
    }
