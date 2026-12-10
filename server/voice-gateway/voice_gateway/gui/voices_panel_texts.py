"""Labels, messages and small helpers of the voices tab."""

from __future__ import annotations

from pathlib import Path

from ..voice_manager import KIND_ADDED, KIND_MODEL, KIND_PRESET, is_link, source_of
from ..voice_store import StoredVoice

try:
    import winsound
except ImportError:  # not Windows: the tab has no listen buttons
    winsound = None

KIND_LABELS = {KIND_ADDED: "Clone (chưa lưu)", KIND_MODEL: "Fine-tune", KIND_PRESET: "Mặc định"}
NOT_SAVED = "Chỉ có trên VieNeu, mất khi VieNeu khởi động lại"
NO_SAMPLE = ("Giọng clone này chỉ có trong bộ nhớ của VieNeu, máy này không có đoạn mẫu, nên sẽ mất khi "
             "VieNeu khởi động lại. Bấm \"Sửa\" để clone lại từ nguồn và lưu, hoặc \"Xóa\".")
READ_ONLY = "Đây là giọng {} của VieNeu: chỉ nghe thử hoặc ẩn/hiện được, không sửa hay xóa ở đây."
NOT_FORGOTTEN = ("VieNeu đang chạy bản chưa có lệnh xóa giọng, nên tên cũ còn trong danh sách "
                 "giọng của app tới khi VieNeu khởi động lại.")


def status_label(hidden: bool) -> str:
    return "Ẩn" if hidden else "Hiện"


def source_label(voice: StoredVoice) -> str:
    source = source_of(voice)
    return source if is_link(source) else f"File: {Path(source).name}"


def play(path: Path) -> None:
    winsound.PlaySound(str(path), winsound.SND_FILENAME | winsound.SND_ASYNC)
