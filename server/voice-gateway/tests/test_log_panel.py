import tkinter as tk

import pytest

from voice_gateway.gui.log_panel import LogPanel


@pytest.fixture
def panel():
    try:
        root = tk.Tk()
    except tk.TclError:
        pytest.skip("no display for Tk")
    root.geometry("600x300")
    p = LogPanel(root, max_lines=50)
    p.pack(fill="both", expand=True)
    root.update()
    yield p
    root.destroy()


def _lines(start: int, n: int) -> list[str]:
    return [f"[gateway] line {i}" for i in range(start, start + n)]


def test_follows_new_lines_while_at_the_end(panel):
    panel.append(_lines(0, 40))
    panel.update()
    assert panel.at_end()
    panel.append(_lines(40, 5))
    panel.update()
    assert panel.at_end()


def test_stays_put_when_scrolled_up_even_when_the_top_is_trimmed(panel):
    panel.append(_lines(0, 40))
    panel.text.yview("20.0")
    panel.update()
    top = panel.text.get("@0,0", "@0,0 lineend")
    panel.append(_lines(40, 20))  # 60 lines > 50: the first 10 are trimmed
    panel.update()
    assert not panel.at_end()
    assert panel.text.get("@0,0", "@0,0 lineend") == top


def test_search_marks_matches_ignoring_case_and_cycles(panel):
    panel.append(["[vieneu] ERROR one", "[gateway] ok", "[vieneu] error two"])
    panel.query.set("error")
    panel.update()
    assert len(panel.text.tag_ranges("match")) == 4
    assert panel.text.index(panel.text.tag_ranges("current")[0]) == "1.9"
    assert panel.count.cget("text") == "1/2"
    panel.find(forward=True)
    assert panel.text.index(panel.text.tag_ranges("current")[0]) == "3.9"
    panel.find(forward=True)  # wraps to the first
    assert panel.count.cget("text") == "1/2"
    panel.find(forward=False)  # wraps back to the last
    assert panel.count.cget("text") == "2/2"


def test_new_lines_are_marked_and_no_match_is_said(panel):
    panel.query.set("speech")
    assert panel.count.cget("text") == "không thấy"
    panel.append(['"POST /v1/audio/speech HTTP/1.1" 200 OK'])
    assert len(panel.text.tag_ranges("match")) == 2
    panel.query.set("")
    assert panel.text.tag_ranges("match") == () and panel.count.cget("text") == ""


def test_keeps_exactly_max_lines(panel):
    panel.append(_lines(0, 60))
    assert panel.text.get("1.0", "1.0 lineend") == "[gateway] line 10"
    assert panel.text.get("end-2l", "end-2l lineend") == "[gateway] line 59"
