"""Download only the audio, and only the needed time range, of a YouTube video with yt-dlp."""

from __future__ import annotations

import logging
import shutil
import subprocess
from pathlib import Path

from .errors import GatewayError

log = logging.getLogger("voice_gateway")

MAX_DOWNLOAD_BYTES = 100 * 1024 * 1024


def build_ytdlp_args(ytdlp_bin: str, ffmpeg_bin: str, url: str, out_dir: Path,
                     start: float, end: float) -> list[str]:
    """Argument list for yt-dlp; run without a shell, so the URL is never parsed by one."""
    # yt-dlp reads --ffmpeg-location as a path, so a bare "ffmpeg" must be resolved from PATH.
    ffmpeg_path = shutil.which(ffmpeg_bin) or ffmpeg_bin
    return [
        ytdlp_bin,
        "--ignore-config",            # a user config could add --exec or change the output
        "--no-playlist",
        "--use-extractors", "youtube",  # a YouTube redirect must not reach the generic extractor
        "--no-progress",
        "--quiet",
        "-f", "bestaudio/best",
        "--max-filesize", str(MAX_DOWNLOAD_BYTES),
        "--download-sections", f"*{start:.2f}-{end:.2f}",
        "--ffmpeg-location", ffmpeg_path,
        "-o", str(out_dir / "source.%(ext)s"),
        "--",                         # nothing after this is read as an option
        url,
    ]


def download_audio_section(ytdlp_bin: str, ffmpeg_bin: str, url: str, out_dir: Path,
                           start: float, end: float, timeout: float) -> Path:
    """Fetch [start, end] seconds of the video's audio into out_dir and return the file."""
    args = build_ytdlp_args(ytdlp_bin, ffmpeg_bin, url, out_dir, start, end)
    try:
        proc = subprocess.run(args, capture_output=True, timeout=timeout, check=False)
    except subprocess.TimeoutExpired:
        raise GatewayError(504, "download_timeout", "Tải audio từ YouTube quá lâu, hãy thử lại") from None
    except FileNotFoundError:
        log.error("yt-dlp not found: set YTDLP_BIN")
        raise GatewayError(500, "downloader_missing", "Máy chủ chưa cài yt-dlp") from None
    if proc.returncode != 0:
        # stderr can quote local paths; log only its last line, return a generic message.
        tail = proc.stderr.decode("utf-8", "replace").strip().splitlines()[-1:] or [""]
        log.warning("yt-dlp failed (exit %d): %s", proc.returncode, tail[0][:300])
        raise GatewayError(502, "download_failed",
                           "Không tải được audio. Kiểm tra link, video có công khai và còn tồn tại không")
    files = [p for p in out_dir.glob("source.*") if p.is_file() and not p.name.endswith(".part")]
    if not files:
        raise GatewayError(502, "download_failed", "yt-dlp không tạo ra file audio")
    src = files[0]
    if src.stat().st_size > MAX_DOWNLOAD_BYTES:
        raise GatewayError(413, "download_too_large", "Audio tải về quá lớn")
    return src
