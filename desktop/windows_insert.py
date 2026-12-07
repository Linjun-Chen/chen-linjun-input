# SPDX-License-Identifier: MIT
"""Listen for dictation shortcuts and insert a reviewed draft at a native Windows caret."""

import ctypes as c
from ctypes import wintypes as w
from dataclasses import dataclass
from queue import Queue, SimpleQueue
from string import ascii_uppercase
from threading import Thread


WIN = c.WinDLL("user32", use_last_error=True)
KERNEL = c.WinDLL("kernel32", use_last_error=True)
MOD_ALT_CONTROL_NOREPEAT = 0x4003
HOTKEY_ID = 1
RECORD_HOTKEY_ID = 2
SHORTCUT_KEYS = {letter: ord(letter) for letter in ascii_uppercase}
SHORTCUT_KEYS.update({f"F{number}": 0x6F + number for number in range(1, 12)})
WM_HOTKEY, WM_QUIT = 0x0312, 0x0012
WM_GETTEXTLENGTH, EM_GETSEL, EM_GETLIMITTEXT, EM_REPLACESEL = 0x000E, 0x00B0, 0x00D5, 0x00C2
ES_MULTILINE, ES_PASSWORD, ES_READONLY = 0x0004, 0x0020, 0x0800
ES_AUTOVSCROLL, ES_AUTOHSCROLL = 0x0040, 0x0080
EDIT_CLASSES = {"edit", "richedit20w", "richedit50w", "richeditd2dpt"}


def api(library, name, result, *arguments):
    function = getattr(library, name)
    function.restype = result
    function.argtypes = arguments
    return function


class GuiThreadInfo(c.Structure):
    _fields_ = [
        ("cbSize", w.DWORD), ("flags", w.DWORD),
        ("active", w.HWND), ("focus", w.HWND), ("capture", w.HWND),
        ("menu", w.HWND), ("move_size", w.HWND), ("caret", w.HWND), ("caret_rect", w.RECT),
    ]


foreground_window = api(WIN, "GetForegroundWindow", w.HWND)
window_identity = api(WIN, "GetWindowThreadProcessId", w.DWORD, w.HWND, c.POINTER(w.DWORD))
gui_thread = api(WIN, "GetGUIThreadInfo", w.BOOL, w.DWORD, c.POINTER(GuiThreadInfo))
ancestor = api(WIN, "GetAncestor", w.HWND, w.HWND, w.UINT)
window_class = api(WIN, "GetClassNameW", c.c_int, w.HWND, w.LPWSTR, c.c_int)
window_style = api(WIN, "GetWindowLongW", w.LONG, w.HWND, c.c_int)
is_unicode = api(WIN, "IsWindowUnicode", w.BOOL, w.HWND)
is_enabled = api(WIN, "IsWindowEnabled", w.BOOL, w.HWND)
send_with_timeout = api(WIN, "SendMessageTimeoutW", w.LPARAM, w.HWND, w.UINT, w.WPARAM,
                        w.LPARAM, w.UINT, w.UINT, c.POINTER(c.c_size_t))
current_thread = api(KERNEL, "GetCurrentThreadId", w.DWORD)
peek = api(WIN, "PeekMessageW", w.BOOL, c.POINTER(w.MSG), w.HWND, w.UINT, w.UINT, w.UINT)
get_message = api(WIN, "GetMessageW", c.c_int, c.POINTER(w.MSG), w.HWND, w.UINT, w.UINT)
register = api(WIN, "RegisterHotKey", w.BOOL, w.HWND, c.c_int, w.UINT, w.UINT)
unregister = api(WIN, "UnregisterHotKey", w.BOOL, w.HWND, c.c_int)
post_thread = api(WIN, "PostThreadMessageW", w.BOOL, w.DWORD, w.UINT, w.WPARAM, w.LPARAM)


@dataclass(frozen=True)
class EditTarget:
    window: int
    control: int
    process: int
    thread: int
    multiline: bool


def focused_edit():
    window = foreground_window()
    if not window:
        return None
    owner = w.DWORD()
    thread = window_identity(window, c.byref(owner))
    info = GuiThreadInfo(cbSize=c.sizeof(GuiThreadInfo))
    if not thread or not gui_thread(thread, c.byref(info)):
        return None
    control = info.focus
    # Skip menu loops, move/resize, and editors belonging to a different root.
    if info.flags & 0x1E or info.active != window or not control or ancestor(control, 2) != window:
        return None
    name = c.create_unicode_buffer(128)
    if not window_class(control, name, len(name)) or name.value.lower() not in EDIT_CLASSES:
        return None
    if not is_unicode(control) or not is_enabled(control):
        return None
    style = window_style(control, -16)
    if style & (ES_PASSWORD | ES_READONLY):
        return None
    process = w.DWORD()
    if window_identity(control, c.byref(process)) != thread or process.value != owner.value:
        return None
    return EditTarget(window, control, owner.value, thread, bool(style & ES_MULTILINE))


def read_edit_value(control, message):
    result = c.c_size_t()
    if send_with_timeout(control, message, 0, 0, 0x0022, 300, c.byref(result)):
        return result.value
    return None


def insert_draft(target, text):
    if target is None or not text or "\x00" in text:
        return False
    if ("\n" in text or "\r" in text) and not target.multiline:
        return False
    if focused_edit() != target:
        return False
    text = text.replace("\r\n", "\n").replace("\r", "\n").replace("\n", "\r\n")
    length = len(text.encode("utf-16-le")) // 2
    # These Edit styles clip text to the visible area unless the control can scroll.
    scroll = ES_AUTOVSCROLL if target.multiline else ES_AUTOHSCROLL
    if not window_style(target.control, -16) & scroll:
        return False
    selection = read_edit_value(target.control, EM_GETSEL)
    size = read_edit_value(target.control, WM_GETTEXTLENGTH)
    limit = read_edit_value(target.control, EM_GETLIMITTEXT)
    # EM_GETSEL's pointer-free response cannot carry offsets beyond 16 bits.
    if selection is None or selection >= 0xFFFFFFFF or size is None or limit is None:
        return False
    start, end = selection & 0xFFFF, selection >> 16
    if not 0 <= start <= end <= size or size - (end - start) + length > limit:
        return False
    if focused_edit() != target:
        return False
    # Address the exact, verified control. EM_REPLACESEL preserves its own undo.
    payload = c.create_unicode_buffer(text, length + 1)
    result = c.c_size_t()
    return bool(send_with_timeout(target.control, EM_REPLACESEL, 1, c.addressof(payload),
                                  0x0022, 300, c.byref(result)))


class DictationShortcuts:
    def __init__(self, *, insert, record, insert_key="D", record_key="R"):
        self.events = SimpleQueue()
        self.record_events = SimpleQueue()
        requested = {}
        if insert:
            requested[HOTKEY_ID] = SHORTCUT_KEYS[insert_key]
        if record:
            requested[RECORD_HOTKEY_ID] = SHORTCUT_KEYS[record_key]
        if insert and record and insert_key == record_key:
            raise ValueError("Recording and insertion need different keys.")
        ready = Queue(maxsize=1)
        self.thread = Thread(target=self.listen, args=(requested, ready), daemon=True)
        self.thread.start()
        self.identifier, active = ready.get()
        self.insert_available = HOTKEY_ID in active
        self.record_available = RECORD_HOTKEY_ID in active

    def listen(self, requested, ready):
        message = w.MSG()
        peek(c.byref(message), None, 0, 0, 0)
        active = frozenset(hotkey for hotkey, key in requested.items()
                           if register(None, hotkey, MOD_ALT_CONTROL_NOREPEAT, key))
        ready.put((current_thread() if active else None, active))
        try:
            while active and get_message(c.byref(message), None, 0, 0) > 0:
                if message.message == WM_HOTKEY and message.wParam in active:
                    queue = self.events if message.wParam == HOTKEY_ID else self.record_events
                    queue.put(focused_edit())
        finally:
            for hotkey in active:
                unregister(None, hotkey)

    def close(self):
        if self.identifier is not None and self.thread.is_alive():
            post_thread(self.identifier, WM_QUIT, 0, 0)
        self.thread.join(timeout=1)
