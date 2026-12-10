"""Manager-window operations on cloned voices: add, change the sample, rename, delete.

The disk store is the source of truth (the gateway re-enrolls it on VieNeu); VieNeu is told
right away when it runs, and a stopped VieNeu has nothing to update since it keeps voices in memory.
"""

from __future__ import annotations

from dataclasses import dataclass, replace
from pathlib import Path
from urllib.parse import urlsplit
from urllib.request import url2pathname

from .clone_service import clone_from_file, clone_from_youtube
from .config import Settings
from .errors import GatewayError
from .validation import validate_voice_name
from .vieneu_client import OFFLINE, VieneuClient
from .voice_demos import DemoStore
from .voice_store import StoredVoice, VoiceStore


@dataclass(frozen=True)
class VoiceForm:
    """What the add/edit dialog returns."""
    name: str
    source: str               # a YouTube link or a local audio file path
    start_seconds: float | None
    denoise: bool


def source_of(voice: StoredVoice) -> str:
    """The voice's source as typed in the dialog: the link, or the local path of a file:// URI."""
    if voice.source_url.startswith("file:"):
        return url2pathname(urlsplit(voice.source_url).path)
    return voice.source_url


def is_link(source: str) -> bool:
    return source.strip().lower().startswith(("http://", "https://"))


class VoiceManager:
    def __init__(self, settings: Settings, client_factory=None):
        self.settings = settings
        self.store = VoiceStore(settings.voices_dir)
        self.demos = DemoStore(settings.demos_dir)
        self._client_factory = client_factory or (lambda: VieneuClient(
            settings.vieneu_url, settings.vieneu_api_key, settings.enroll_timeout, settings.speech_timeout))

    async def add(self, form: VoiceForm) -> None:
        name = self._free_name(form.name)
        await self._run(lambda c: self._clone(c, replace(form, name=name)))

    async def update(self, old: StoredVoice, form: VoiceForm) -> bool:
        """Apply the dialog to an existing voice; False when VieNeu could not forget an old name."""
        name = validate_voice_name(form.name)
        if name != old.name:
            self._free_name(name)
        same_sample = (form.source.strip() == source_of(old) and form.start_seconds == old.sample_start)
        if same_sample and name == old.name and form.denoise == old.denoise:
            return True

        async def apply(client: VieneuClient) -> bool:
            if same_sample:
                await self._reuse_clip(client, old, name, form.denoise)
            else:
                await self._clone(client, replace(form, name=name))
            self.demos.discard(name)
            return True if name == old.name else await self._forget(client, old.name)

        return await self._run(apply)

    async def rename(self, old: StoredVoice, new_name: str) -> bool:
        form = VoiceForm(new_name, source_of(old), old.sample_start, old.denoise)
        return await self.update(old, form)

    async def delete(self, voice: StoredVoice) -> bool:
        """False when VieNeu is running but could not forget it (until VieNeu restarts)."""
        return await self.forget(voice.name)

    async def forget(self, name: str) -> bool:
        """Delete by name: also works for a voice VieNeu has but this machine never stored."""
        return await self._run(lambda c: self._forget(c, name))

    async def vieneu_only(self) -> list[str]:
        """Voices enrolled on VieNeu (not built in) with no stored sample: gone when VieNeu restarts."""
        stored = {v.name for v in self.store.all()}
        voices = await self._run(lambda c: c.voices())
        return sorted((v["name"] for v in voices if isinstance(v.get("name"), str)
                       and v["name"] not in stored and not _is_builtin(v)), key=str.casefold)

    # -- helpers ----------------------------------------------------------------------------------

    def _free_name(self, name: str) -> str:
        name = validate_voice_name(name)
        if self.store.get(name) is not None:
            raise GatewayError(409, "voice_name_taken", f"Đã có giọng tên \"{name}\"")
        return name

    async def _run(self, action):
        client = self._client_factory()
        try:
            return await action(client)
        finally:
            await client.aclose()

    async def _clone(self, client: VieneuClient, form: VoiceForm) -> None:
        source = form.source.strip()
        kw = dict(name=form.name, start_seconds=form.start_seconds, denoise=form.denoise)
        if is_link(source):
            await clone_from_youtube(self.settings, self.store, client, url=source, **kw)
        else:
            await clone_from_file(self.settings, self.store, client, path=Path(source), **kw)

    async def _reuse_clip(self, client: VieneuClient, old: StoredVoice, name: str, denoise: bool) -> None:
        """Same sample under a new name or denoise setting: no download, just enroll it again."""
        clip = self.store.clip_path(old.name)
        try:
            await client.enroll(name, clip, denoise)
        except GatewayError as e:
            if e is not OFFLINE:
                raise  # offline: the gateway enrolls it when VieNeu is back
        self.store.save(replace(old, name=name, denoise=denoise), clip)

    async def _forget(self, client: VieneuClient, name: str) -> bool:
        self.store.delete(name)  # first, so the gateway does not enroll it again
        self.demos.discard(name)
        try:
            return await client.remove(name)
        except GatewayError as e:
            if e is OFFLINE:
                return True
            raise


def _is_builtin(voice: dict) -> bool:
    if "builtin" in voice:
        return bool(voice["builtin"])
    # A VieNeu without the flag: built-in voices come with a description, enrolled ones do not.
    return bool(voice.get("description") or voice.get("gender"))
