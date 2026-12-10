"""One short demo clip per voice, made once with VieNeu and kept on disk for the app's "listen" button.

Clips are made ahead of time (every voice at start, a new clone right after cloning) so the
app usually gets a file at once; a voice without a clip yet gets one on its first request.
"""

from __future__ import annotations

import asyncio
import logging
import os
import wave
from pathlib import Path

from .errors import GatewayError
from .vieneu_client import OFFLINE, VieneuClient
from .voice_store import VoiceStore, voice_id

log = logging.getLogger("voice_gateway")

DEMO_TEXT = "Xin chào, đây là giọng đọc thử của VieNeu. Chúc bạn có những giờ nghe truyện thật thư thái."
SAMPLE_RATE = 24_000


class DemoStore:
    def __init__(self, root: Path, text: str = DEMO_TEXT):
        self.root = root
        self.text = text
        root.mkdir(parents=True, exist_ok=True)
        # One synthesis at a time: demos must not crowd out the reader's own sentences.
        self._lock = asyncio.Lock()
        self._tasks: set[asyncio.Task] = set()

    def path(self, name: str) -> Path:
        # The text is part of the key, so changing DEMO_TEXT makes every clip again.
        return self.root / f"{voice_id(name + chr(10) + self.text)}.wav"

    def discard(self, name: str) -> None:
        """Forget a voice's clip, e.g. after a clone of the same name replaced its sample."""
        self.path(name).unlink(missing_ok=True)

    async def get(self, client: VieneuClient, store: VoiceStore, name: str) -> Path:
        """The voice's demo clip, made now if missing."""
        path = self.path(name)
        if path.is_file():
            return path
        async with self._lock:
            if path.is_file():
                return path
            if store.get(name) is not None:
                # A stored clone that VieNeu forgot on restart must be enrolled before it speaks.
                await client.ensure_registered(store)
            pcm = await client.synthesize_pcm(self.text, name, SAMPLE_RATE)
            await asyncio.to_thread(_write_wav, path, pcm)
        return path

    async def prepare_all(self, client: VieneuClient, store: VoiceStore) -> int:
        """Make the missing clips of every voice VieNeu lists; returns how many were made."""
        made = 0
        for v in await client.voices():
            name = v.get("name") or v.get("id")
            if not isinstance(name, str) or self.path(name).is_file():
                continue
            try:
                await self.get(client, store, name)
                made += 1
            except GatewayError as e:
                if e is OFFLINE:
                    raise
                log.warning("could not make a voice demo: %s", e.code)
        if made:
            log.info("made %d voice demo(s)", made)
        return made

    def schedule(self, client: VieneuClient, store: VoiceStore, name: str) -> None:
        """Make one clip in the background (after a clone); failures are only logged."""
        async def run() -> None:
            try:
                await self.get(client, store, name)
            except GatewayError as e:
                log.info("voice demo not made yet (%s); will retry on request", e.code)

        task = asyncio.create_task(run())
        self._tasks.add(task)
        task.add_done_callback(self._tasks.discard)


def _write_wav(path: Path, pcm: bytes) -> None:
    """Mono 16-bit WAV with real lengths (VieNeu's own WAV stream has none), replaced atomically."""
    tmp = path.with_suffix(".wav.tmp")
    with wave.open(str(tmp), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SAMPLE_RATE)
        w.writeframes(pcm[: len(pcm) - len(pcm) % 2])
    os.replace(tmp, path)
