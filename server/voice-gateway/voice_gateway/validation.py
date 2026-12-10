"""Input checks at the boundary: the YouTube URL (SSRF) and the voice name."""

from __future__ import annotations

import re
from urllib.parse import urlsplit

from .errors import GatewayError

ALLOWED_HOSTS = frozenset({"youtube.com", "www.youtube.com", "m.youtube.com", "youtu.be"})
MAX_URL_LENGTH = 300

# Letters (any script, so Vietnamese works), digits, spaces, '-' and '_'; 1-40 chars,
# starting with a letter or digit. A subset of what VieNeu accepts.
_VOICE_NAME = re.compile(r"[^\W_][\w \-]{0,39}")


def validate_youtube_url(url: str) -> str:
    """Return the URL unchanged if it is an https link to YouTube, else raise."""
    bad = GatewayError(400, "invalid_url", "Chỉ nhận link https tới youtube.com hoặc youtu.be")
    if not isinstance(url, str) or not url or len(url) > MAX_URL_LENGTH:
        raise bad
    # Whitespace, control characters and backslashes make parsers disagree about the host.
    if any(c.isspace() or ord(c) < 32 or c == "\\" for c in url):
        raise bad
    try:
        parts = urlsplit(url)
        port = parts.port
    except ValueError:
        raise bad from None
    if parts.scheme != "https" or "@" in parts.netloc or port not in (None, 443):
        raise bad
    host = (parts.hostname or "").lower()
    if host not in ALLOWED_HOSTS:
        raise bad
    if host == "youtu.be" and len(parts.path) <= 1:
        raise bad
    return url


def validate_voice_name(name: str) -> str:
    """Return the trimmed name if it is 1-40 letters/digits/spaces/'-'/'_', else raise."""
    cleaned = name.strip() if isinstance(name, str) else ""
    if not _VOICE_NAME.fullmatch(cleaned):
        raise GatewayError(
            400, "invalid_name", "Tên giọng chỉ gồm chữ, số, khoảng trắng, '-' hoặc '_', tối đa 40 ký tự"
        )
    return cleaned
