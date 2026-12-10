"""Run with: uv run python -m voice_gateway.gui"""

from __future__ import annotations

import tkinter as tk
from tkinter import messagebox

from ..config import load_settings
from .main_window import MainWindow


def main() -> None:
    root = tk.Tk()
    try:
        settings = load_settings()
    except RuntimeError as e:
        root.withdraw()
        messagebox.showerror("Cấu hình sai", str(e))
        return
    settings.data_dir.mkdir(parents=True, exist_ok=True)
    MainWindow(root, settings)
    root.mainloop()


if __name__ == "__main__":
    main()
