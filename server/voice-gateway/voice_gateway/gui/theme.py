"""Dark theme of the manager window: colours, fonts and the ttk styles, set up once by apply_theme()."""

from __future__ import annotations

import tkinter as tk
import tkinter.font as tkfont
from tkinter import ttk

from . import scaling

# Surfaces and lines
BG = "#1B1D22"
SURFACE = "#22252B"
BORDER = "#2C3038"
BORDER_STRONG = "#373C45"
HOVER_BUTTON = "#2A2E35"
HOVER_ROW = "#272A31"
LOG_BG = "#17191D"

# Text
TEXT = "#D9DCE1"
TEXT_SOFT = "#B0B6BF"
MUTED = "#9AA1AC"
MONO_TEXT = "#C3C8D0"
DIM = "#8A919C"          # name of a hidden voice

# Accents
ACCENT = "#8FC9B3"
ACCENT_TEXT = "#13211B"  # text on an accent button
ACCENT_HOVER = "#A0D6C2"
OFF_DOT = "#5A606A"
WARN = "#D9B26F"
ERROR = "#E39595"
BLUE = "#8FB4DE"
CYAN = "#7FC8D6"
VIOLET = "#B5A3E0"

# Pills: (background, text)
PILL_OK = ("#26362F", ACCENT)
PILL_OFF = ("#3A2A2C", "#E3A5A5")
PILL_MUTED = ("#2C3038", TEXT_SOFT)

# Search highlights in the log
MATCH_BG = "#4A3F22"

# Corner radii and the height of buttons and inputs, in pixels
RADIUS_CARD = 12
RADIUS_CONTROL = 8
CONTROL_HEIGHT = 32

FONT = "Segoe UI"
FONT_SEMIBOLD = "Segoe UI Semibold"
MONO = "Consolas"


def font(size: int = 13, bold: bool = False, mono: bool = False) -> tkfont.Font:
    """Shared font of [size] design pixels (semibold when bold); it follows the window's scale by itself."""
    if mono:  # Consolas is smaller than other fonts at the same pixel size
        return scaling.named_font(MONO, size + 1)
    return scaling.named_font(FONT_SEMIBOLD if bold else FONT, size)


def blend(foreground: str, background: str, amount: float) -> str:
    """[foreground] drawn at [amount] opacity over [background], as a colour."""
    f = [int(foreground[i:i + 2], 16) for i in (1, 3, 5)]
    b = [int(background[i:i + 2], 16) for i in (1, 3, 5)]
    return "#" + "".join(f"{round(x * amount + y * (1 - amount)):02x}" for x, y in zip(f, b))


class _StyleScaler:
    """Re-applies the sizes that live in Tk's named fonts and ttk styles when the window factor changes."""

    def __init__(self, root: tk.Tk):
        self.root = root
        self.style = ttk.Style(root)
        self.rescale()

    def rescale(self) -> None:
        for name, family, size in ("TkDefaultFont", FONT, 13), ("TkTextFont", FONT, 13), ("TkFixedFont", MONO, 14):
            tkfont.nametofont(name, root=self.root).configure(family=family, size=-scaling.px(size))
        self.style.configure("TCheckbutton", indicatormargin=(0, 0, scaling.px(6), 0))
        self.style.configure("Vertical.TScrollbar", width=scaling.px(10))


_scaler: _StyleScaler | None = None


def apply_theme(root: tk.Tk) -> None:
    global _scaler
    root.configure(bg=BG)
    for pattern, value in {
        "*Frame.background": BG, "*Toplevel.background": BG, "*Label.background": BG,
        "*Label.foreground": TEXT, "*Text.background": SURFACE, "*Text.foreground": TEXT,
        "*Text.insertBackground": TEXT, "*Text.relief": "flat", "*Text.highlightThickness": 1,
        "*Text.highlightBackground": BORDER_STRONG, "*Text.highlightColor": ACCENT,
        "*Text.selectBackground": BORDER_STRONG, "*Text.selectForeground": TEXT,
        "*Text.font": f"{{{FONT}}} -{scaling.px(13)}", "*Text.padX": scaling.px(8), "*Text.padY": scaling.px(6),
    }.items():
        root.option_add(pattern, value)
    style = ttk.Style(root)
    style.theme_use("clam")
    style.configure(".", background=BG, foreground=TEXT, font=font(), bordercolor=BORDER_STRONG,
                    lightcolor=BORDER_STRONG, darkcolor=BORDER_STRONG, troughcolor=SURFACE,
                    focuscolor=BG, selectbackground=BORDER_STRONG, selectforeground=TEXT)
    style.configure("TLabel", background=BG, foreground=TEXT)
    style.configure("TCheckbutton", background=BG, foreground=TEXT, indicatorbackground=SURFACE,
                    indicatorforeground=ACCENT, focuscolor=BG)
    style.map("TCheckbutton", background=[("active", BG)], indicatorbackground=[("selected", SURFACE)])
    style.layout("Vertical.TScrollbar", [("Vertical.Scrollbar.trough", {
        "sticky": "ns", "children": [("Vertical.Scrollbar.thumb", {"expand": "1", "sticky": "nswe"})]})])
    style.configure("Vertical.TScrollbar", background=BORDER_STRONG, troughcolor=BG, bordercolor=BG,
                    lightcolor=BORDER_STRONG, darkcolor=BORDER_STRONG, gripcount=0)
    style.map("Vertical.TScrollbar", background=[("active", OFF_DOT), ("pressed", OFF_DOT)])
    _scaler = _StyleScaler(root)
    scaling.register(_scaler)
