"""Pixel scale of the window: the screen's DPI times a factor that grows with the window.

Every size in the GUI is written in design pixels (the window is designed at 1040x720 on a 96 dpi screen) and
goes through px(). The window factor goes from 1.0 up to MAX_WINDOW_FACTOR as the window outgrows the design
size; when it changes, fonts, paddings and widgets that registered with register() are resized in place.
"""

from __future__ import annotations

import ctypes
import sys
import tkinter as tk
import tkinter.font as tkfont
import weakref

DESIGN_WIDTH, DESIGN_HEIGHT = 1040, 720
MAX_WINDOW_FACTOR = 1.6
STEP = 0.05            # the window factor moves in steps, so dragging an edge does not re-layout on every pixel
DEBOUNCE_MS = 120

_dpi = 1.0
_window = 1.0
_objects: "weakref.WeakSet" = weakref.WeakSet()           # things with a rescale() method
_spacing: "weakref.WeakKeyDictionary" = weakref.WeakKeyDictionary()  # widget -> (manager, design-pixel options)
_options: "weakref.WeakKeyDictionary" = weakref.WeakKeyDictionary()  # widget -> design-pixel widget options
_SIZE_KEYS = ("padx", "pady", "ipadx", "ipady", "spacing1", "spacing2", "spacing3", "wraplength")


def enable_dpi_awareness() -> None:
    """Asks Windows not to stretch the window (blurry); call before the first tk.Tk(). Harmless elsewhere."""
    if sys.platform != "win32":
        return
    try:
        ctypes.windll.shcore.SetProcessDpiAwareness(2)
    except (AttributeError, OSError):
        try:
            ctypes.windll.user32.SetProcessDPIAware()
        except (AttributeError, OSError):
            pass


def init(root: tk.Tk) -> None:
    """Reads the screen's DPI and makes Tk's point sizes follow it."""
    global _dpi
    _dpi = max(1.0, root.winfo_fpixels("1i") / 96)
    root.tk.call("tk", "scaling", _dpi * 96 / 72)


def factor() -> float:
    return _dpi * _window


def dpi() -> float:
    return _dpi


def px(design_pixels: float) -> int:
    """A design size in real pixels (at least 1 for anything above zero)."""
    return max(1, round(design_pixels * factor())) if design_pixels else 0


def spacing(value: int | tuple[int, ...]) -> int | tuple[int, ...]:
    return tuple(px(v) for v in value) if isinstance(value, tuple) else px(value)


def register(obj: object) -> None:
    """obj.rescale() is called whenever the window factor changes (objects are held weakly)."""
    _objects.add(obj)


def _scaled(options: dict) -> dict:
    return {k: spacing(v) if k in _SIZE_KEYS else v for k, v in options.items()}


def pack(widget: tk.Misc, **options) -> tk.Misc:
    """widget.pack(**options) with padx/pady (and wraplength...) in design pixels, kept in step with the window factor."""
    widget.pack(**_scaled(options))
    _spacing[widget] = ("pack", options)
    return widget


def configure(widget: tk.Misc, **options) -> tk.Misc:
    """widget.configure(**options) with padx/pady in design pixels, kept in step with the window factor."""
    widget.configure(**_scaled(options))
    _options[widget] = {**_options.get(widget, {}), **options}
    return widget


def grid(widget: tk.Misc, **options) -> tk.Misc:
    widget.grid(**_scaled(options))
    _spacing[widget] = ("grid", options)
    return widget


def named_font(family: str, size: int, root: tk.Misc | None = None) -> tkfont.Font:
    """A shared font of [size] design pixels; it resizes itself with the window factor."""
    root = root or tk._default_root
    cache = root.__dict__.setdefault("_scaled_fonts", {})
    if (family, size) not in cache:
        cache[(family, size)] = tkfont.Font(root=root, family=family, size=-px(size))
    return cache[(family, size)]


def _apply_window_factor(root: tk.Misc, value: float) -> None:
    global _window
    _window = value
    for family_size, font in root.__dict__.get("_scaled_fonts", {}).items():
        font.configure(size=-px(family_size[1]))
    for widget, (manager, options) in list(_spacing.items()):
        try:
            if widget.winfo_manager() == manager:
                getattr(widget, f"{manager}_configure")(**_scaled(options))
        except tk.TclError:
            pass  # destroyed
    for widget, options in list(_options.items()):
        try:
            widget.configure(**_scaled(options))
        except tk.TclError:
            pass
    for obj in list(_objects):
        try:
            obj.rescale()
        except tk.TclError:
            pass


class ResponsiveScale:
    """Follows the root window's size: factor = min(width/design width, height/design height), clamped."""

    def __init__(self, root: tk.Tk):
        self.root = root
        self._job: str | None = None
        root.bind("<Configure>", self._changed, add="+")

    def _changed(self, event: tk.Event) -> None:
        if event.widget is not self.root:
            return
        if self._job is not None:
            self.root.after_cancel(self._job)
        self._job = self.root.after(DEBOUNCE_MS, self.update)

    def update(self) -> None:
        self._job = None
        width, height = self.root.winfo_width(), self.root.winfo_height()
        target = min(width / (DESIGN_WIDTH * _dpi), height / (DESIGN_HEIGHT * _dpi))
        value = min(MAX_WINDOW_FACTOR, max(1.0, round(target / STEP) * STEP))
        if abs(value - _window) > 1e-6:
            _apply_window_factor(self.root, value)
