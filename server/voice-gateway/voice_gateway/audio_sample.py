"""Pick a 3-8 s speech sample with ffmpeg: convert to mono WAV, find silences, cut."""

from __future__ import annotations

import re
import subprocess
import wave
from pathlib import Path

from .errors import GatewayError

MIN_SAMPLE_SECONDS = 3.0
# VieNeu v3 Turbo silently drops reference audio after 8 s (_MAX_REF_SECONDS).
MAX_SAMPLE_SECONDS = 8.0
SAMPLE_RATE = 48000
SILENCE_DB = -35
SILENCE_MIN_SECONDS = 0.5
# Natural speech pauses well within this many seconds; sound with no pause at all is
# almost always music under the voice, where "longest speech run" means nothing.
MAX_UNBROKEN_SECONDS = 20.0
FFMPEG_TIMEOUT = 60

_SILENCE_START = re.compile(r"silence_start:\s*(-?[\d.]+)")
_SILENCE_END = re.compile(r"silence_end:\s*(-?[\d.]+)")


def _run_ffmpeg(ffmpeg_bin: str, args: list[str]) -> str:
    try:
        proc = subprocess.run([ffmpeg_bin, "-hide_banner", "-nostdin", *args],
                              capture_output=True, timeout=FFMPEG_TIMEOUT, check=False)
    except subprocess.TimeoutExpired:
        raise GatewayError(504, "ffmpeg_timeout", "Xử lý audio quá lâu") from None
    except FileNotFoundError:
        raise GatewayError(500, "ffmpeg_missing", "Máy chủ chưa cài ffmpeg") from None
    if proc.returncode != 0:
        raise GatewayError(422, "audio_unreadable", "Không đọc được audio đã tải")
    return proc.stderr.decode("utf-8", "replace")


def to_mono_wav(ffmpeg_bin: str, src: Path, dst: Path,
                start: float | None = None, duration: float | None = None) -> Path:
    """Write src (optionally [start, start + duration]) as 16-bit mono 48 kHz WAV."""
    args = ["-y", "-i", str(src)]
    if start is not None:
        args += ["-ss", f"{start:.3f}"]
    if duration is not None:
        args += ["-t", f"{duration:.3f}"]
    args += ["-vn", "-ac", "1", "-ar", str(SAMPLE_RATE), "-sample_fmt", "s16", str(dst)]
    _run_ffmpeg(ffmpeg_bin, args)
    return dst


def wav_duration(path: Path) -> float:
    with wave.open(str(path), "rb") as w:
        return w.getnframes() / float(w.getframerate())


def parse_silences(ffmpeg_log: str, duration: float) -> list[tuple[float, float]]:
    """(start, end) silences from silencedetect output; an open silence runs to the end."""
    silences: list[tuple[float, float]] = []
    start: float | None = None
    for line in ffmpeg_log.splitlines():
        m = _SILENCE_START.search(line)
        if m:
            start = max(0.0, float(m.group(1)))
            continue
        m = _SILENCE_END.search(line)
        if m and start is not None:
            silences.append((start, min(duration, float(m.group(1)))))
            start = None
    if start is not None:
        silences.append((start, duration))
    return silences


def speech_intervals(silences: list[tuple[float, float]], duration: float) -> list[tuple[float, float]]:
    """The complement of the silences inside [0, duration]."""
    out: list[tuple[float, float]] = []
    cursor = 0.0
    for s, e in sorted(silences):
        if s > cursor:
            out.append((cursor, s))
        cursor = max(cursor, e)
    if cursor < duration:
        out.append((cursor, duration))
    return [(s, e) for s, e in out if e - s > 0.05]


def pick_segment(intervals: list[tuple[float, float]]) -> tuple[float, float]:
    """The longest continuous speech run, capped at MAX_SAMPLE_SECONDS; rejects short ones."""
    if not intervals:
        raise GatewayError(422, "sample_silent", "Đoạn audio gần như im lặng, hãy chọn mốc khác")
    s, e = max(intervals, key=lambda iv: iv[1] - iv[0])
    if e - s > MAX_UNBROKEN_SECONDS:
        raise GatewayError(422, "sample_no_pauses",
                           "Audio không có chỗ ngắt (có thể có nhạc nền), hãy nhập mốc bắt đầu")
    if e - s < MIN_SAMPLE_SECONDS:
        raise GatewayError(422, "sample_too_short",
                           "Không có đoạn nói liên tục từ 3 giây, hãy nhập mốc bắt đầu")
    return s, min(e, s + MAX_SAMPLE_SECONDS)


def detect_speech(ffmpeg_bin: str, wav: Path) -> list[tuple[float, float]]:
    duration = wav_duration(wav)
    log = _run_ffmpeg(ffmpeg_bin, ["-i", str(wav), "-af",
                                   f"silencedetect=noise={SILENCE_DB}dB:d={SILENCE_MIN_SECONDS}",
                                   "-f", "null", "-"])
    return speech_intervals(parse_silences(log, duration), duration)


def extract_sample(ffmpeg_bin: str, src: Path, work_dir: Path, from_start: bool) -> tuple[Path, float, float]:
    """Cut the sample from src. from_start: keep the first 8 s if it holds >= 3 s of speech;
    otherwise search the whole file for the longest speech run. Returns (wav, start, end)."""
    full = to_mono_wav(ffmpeg_bin, src, work_dir / "full.wav")
    intervals = detect_speech(ffmpeg_bin, full)
    if from_start:
        end = min(wav_duration(full), MAX_SAMPLE_SECONDS)
        spoken = sum(min(e, end) - s for s, e in intervals if s < end)
        if spoken < MIN_SAMPLE_SECONDS:
            raise GatewayError(422, "sample_silent", "Đoạn từ mốc này có quá ít tiếng nói, hãy thử mốc khác")
        start = 0.0
    else:
        start, end = pick_segment(intervals)
    sample = to_mono_wav(ffmpeg_bin, full, work_dir / "sample.wav", start=start, duration=end - start)
    return sample, start, end
