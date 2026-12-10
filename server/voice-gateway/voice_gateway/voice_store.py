"""Cloned voices kept on disk: the reference clip plus metadata (including the consent flag).

VieNeu keeps enrolled voices in memory only, so the gateway is the source of truth and
re-enrolls these clips whenever VieNeu restarts.
"""

from __future__ import annotations

import hashlib
import json
import os
import shutil
from dataclasses import asdict, dataclass
from pathlib import Path


@dataclass(frozen=True)
class StoredVoice:
    name: str
    consent: bool
    source_url: str
    sample_start: float   # seconds into the video
    sample_end: float
    denoise: bool
    created_at: str


def voice_id(name: str) -> str:
    """A file-safe id for a voice name (names may contain spaces and Vietnamese letters)."""
    return hashlib.sha256(name.encode("utf-8")).hexdigest()[:16]


class VoiceStore:
    def __init__(self, root: Path):
        self.root = root
        root.mkdir(parents=True, exist_ok=True)

    def clip_path(self, name: str) -> Path:
        return self.root / f"{voice_id(name)}.wav"

    def _meta_path(self, name: str) -> Path:
        return self.root / f"{voice_id(name)}.json"

    def save(self, voice: StoredVoice, clip: Path) -> None:
        """Copy the clip in and write metadata; each file is replaced atomically."""
        if not voice.consent:
            raise ValueError("a voice is stored only with consent")
        tmp_clip = self.clip_path(voice.name).with_suffix(".wav.tmp")
        shutil.copyfile(clip, tmp_clip)
        os.replace(tmp_clip, self.clip_path(voice.name))
        tmp_meta = self._meta_path(voice.name).with_suffix(".json.tmp")
        tmp_meta.write_text(json.dumps(asdict(voice), ensure_ascii=False, indent=2), encoding="utf-8")
        os.replace(tmp_meta, self._meta_path(voice.name))

    def delete(self, name: str) -> None:
        """Remove the voice's metadata first, so a half-done delete never lists it."""
        self._meta_path(name).unlink(missing_ok=True)
        self.clip_path(name).unlink(missing_ok=True)

    def clip_by_id(self, vid: str) -> Path | None:
        """The stored clip for an id from voice_id(), or None; vid is checked before use."""
        if len(vid) != 16 or any(c not in "0123456789abcdef" for c in vid):
            return None
        path = self.root / f"{vid}.wav"
        return path if path.is_file() else None

    def get(self, name: str) -> StoredVoice | None:
        path = self._meta_path(name)
        if not path.is_file() or not self.clip_path(name).is_file():
            return None
        return self._read(path)

    def all(self) -> list[StoredVoice]:
        voices = []
        for path in sorted(self.root.glob("*.json")):
            v = self._read(path)
            if v is not None and self.clip_path(v.name).is_file():
                voices.append(v)
        return voices

    @staticmethod
    def _read(path: Path) -> StoredVoice | None:
        try:
            return StoredVoice(**json.loads(path.read_text(encoding="utf-8")))
        except (OSError, ValueError, TypeError):
            return None
