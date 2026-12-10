import pytest

from voice_gateway.errors import GatewayError
from voice_gateway.validation import validate_voice_name, validate_youtube_url

GOOD_URLS = [
    "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
    "https://youtube.com/watch?v=abc&t=30s",
    "https://m.youtube.com/watch?v=abc",
    "https://youtu.be/abc123",
    "https://WWW.YOUTUBE.COM/watch?v=abc",
    "https://www.youtube.com:443/watch?v=abc",
]

BAD_URLS = [
    "http://www.youtube.com/watch?v=abc",           # not https
    "https://youtube.com.evil.com/watch?v=abc",     # suffix trick
    "https://evil.com/youtube.com",
    "https://www.youtube.com@evil.com/watch",       # userinfo
    "https://user:pw@www.youtube.com/watch?v=abc",
    "https://evil.com#@youtube.com",
    "https://www.youtube.com:8080/watch?v=abc",     # odd port
    "https://www.youtube.com\\@evil.com/",          # backslash
    "https://www.youtube.com/watch?v=a b",          # whitespace
    "https://www.youtube.com/\nwatch",
    "file:///etc/passwd",
    "https://127.0.0.1/watch",
    "https://music.youtube.com/watch?v=abc",
    "https://youtu.be/",
    "youtube.com/watch?v=abc",
    "",
    "https://www.youtube.com/" + "a" * 400,
]


@pytest.mark.parametrize("url", GOOD_URLS)
def test_accepts_youtube_https(url):
    assert validate_youtube_url(url) == url


@pytest.mark.parametrize("url", BAD_URLS)
def test_rejects_other_urls(url):
    with pytest.raises(GatewayError) as e:
        validate_youtube_url(url)
    assert e.value.code == "invalid_url"


@pytest.mark.parametrize("name", ["Giọng của tôi", "voice_1", "Ba-Ngoai 2", "a", "x" * 40])
def test_accepts_names(name):
    assert validate_voice_name(f"  {name} ") == name


@pytest.mark.parametrize("name", ["", "   ", "x" * 41, "a/b", "../etc", "a.b", "_lead", "-lead", "a\nb", "<b>"])
def test_rejects_names(name):
    with pytest.raises(GatewayError) as e:
        validate_voice_name(name)
    assert e.value.code == "invalid_name"
