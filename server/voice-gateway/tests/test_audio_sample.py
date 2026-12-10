import shutil
import subprocess

import pytest

from voice_gateway import audio_sample as a
from voice_gateway.errors import GatewayError
from voice_gateway.youtube_fetch import build_ytdlp_args

LOG = """
[silencedetect @ 0x1] silence_start: 0
[silencedetect @ 0x1] silence_end: 1.2 | silence_duration: 1.2
[silencedetect @ 0x1] silence_start: 4.5
[silencedetect @ 0x1] silence_end: 5.0 | silence_duration: 0.5
[silencedetect @ 0x1] silence_start: 18.25
"""


def test_parse_silences_closes_open_silence_at_end():
    assert a.parse_silences(LOG, 20.0) == [(0.0, 1.2), (4.5, 5.0), (18.25, 20.0)]


def test_speech_intervals_are_the_gaps():
    assert a.speech_intervals([(0.0, 1.2), (4.5, 5.0), (18.25, 20.0)], 20.0) == [(1.2, 4.5), (5.0, 18.25)]


def test_speech_intervals_without_silence_is_whole_file():
    assert a.speech_intervals([], 7.0) == [(0.0, 7.0)]


def test_pick_segment_takes_longest_and_caps_at_8s():
    assert a.pick_segment([(1.2, 4.5), (5.0, 18.25)]) == (5.0, 13.0)


def test_pick_segment_keeps_short_run_whole():
    assert a.pick_segment([(1.0, 2.0), (3.0, 7.5)]) == (3.0, 7.5)


def test_pick_segment_rejects_audio_without_pauses():
    with pytest.raises(GatewayError) as e:
        a.pick_segment([(0.0, 45.0)])
    assert e.value.code == "sample_no_pauses"


def test_pick_segment_rejects_short_and_silent():
    with pytest.raises(GatewayError) as e:
        a.pick_segment([(0.0, 2.9), (4.0, 5.0)])
    assert e.value.code == "sample_too_short"
    with pytest.raises(GatewayError) as e:
        a.pick_segment([])
    assert e.value.code == "sample_silent"


def test_ytdlp_args_put_url_after_double_dash_and_limit_section(tmp_path):
    args = build_ytdlp_args("yt-dlp", "ffmpeg", "https://youtu.be/x", tmp_path, 12.0, 22.0)
    assert args[-2:] == ["--", "https://youtu.be/x"]
    assert "--ignore-config" in args and "--no-playlist" in args
    assert args[args.index("--download-sections") + 1] == "*12.00-22.00"
    assert args[args.index("--use-extractors") + 1] == "youtube"


@pytest.mark.skipif(shutil.which("ffmpeg") is None, reason="ffmpeg not installed")
def test_ytdlp_gets_ffmpeg_as_a_full_path(tmp_path):
    args = build_ytdlp_args("yt-dlp", "ffmpeg", "https://youtu.be/x", tmp_path, 0.0, 8.0)
    assert args[args.index("--ffmpeg-location") + 1] == shutil.which("ffmpeg")


needs_ffmpeg = pytest.mark.skipif(shutil.which("ffmpeg") is None, reason="ffmpeg not installed")


def _make_audio(path, pattern):
    """pattern: list of ("tone"|"silence", seconds), rendered with ffmpeg's lavfi sources."""
    inputs, labels = [], []
    for i, (kind, secs) in enumerate(pattern):
        src = f"sine=frequency=220:duration={secs}" if kind == "tone" else f"anullsrc=r=44100:cl=mono:d={secs}"
        inputs += ["-f", "lavfi", "-i", src]
        labels.append(f"[{i}:a]")
    graph = "".join(labels) + f"concat=n={len(pattern)}:v=0:a=1[out]"
    subprocess.run(["ffmpeg", "-hide_banner", "-loglevel", "error", "-y", *inputs,
                    "-filter_complex", graph, "-map", "[out]", "-ar", "44100", str(path)], check=True)


@needs_ffmpeg
def test_extract_sample_finds_longest_speech_run(tmp_path):
    src = tmp_path / "src.wav"
    _make_audio(src, [("silence", 1), ("tone", 2), ("silence", 1), ("tone", 10), ("silence", 1)])
    sample, start, end = a.extract_sample("ffmpeg", src, tmp_path, from_start=False)
    assert 3.9 < start < 4.2 and end - start == pytest.approx(8.0, abs=0.01)
    assert a.wav_duration(sample) == pytest.approx(8.0, abs=0.05)


@needs_ffmpeg
def test_extract_sample_rejects_silence(tmp_path):
    src = tmp_path / "src.wav"
    _make_audio(src, [("silence", 6)])
    with pytest.raises(GatewayError) as e:
        a.extract_sample("ffmpeg", src, tmp_path, from_start=False)
    assert e.value.code == "sample_silent"
    with pytest.raises(GatewayError):
        a.extract_sample("ffmpeg", src, tmp_path, from_start=True)


@needs_ffmpeg
def test_extract_sample_from_start_keeps_first_8s(tmp_path):
    src = tmp_path / "src.wav"
    _make_audio(src, [("tone", 6), ("silence", 1), ("tone", 3)])
    sample, start, end = a.extract_sample("ffmpeg", src, tmp_path, from_start=True)
    assert (start, end) == (0.0, 8.0)
    assert a.wav_duration(sample) == pytest.approx(8.0, abs=0.05)
