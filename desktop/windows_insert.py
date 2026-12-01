# SPDX-License-Identifier: MIT
"""Insert a reviewed draft at a native Windows editor's focused caret."""

import ctypes as c
from ctypes import wintypes as w
from dataclasses import dataclass
from queue import Queue, SimpleQueue
from threading import Thread


WIN = c.WinDLL("user32", use_last_error=True)
KERNEL = c.WinDLL("kernel32", use_last_error=True)
MOD_ALT_CONTROL_NOREPEAT = 0x4003
HOTKEY_ID = 1
WM_HOTKEY, WM_QUIT = 0x0312, 0x0012
EM_REPLACESEL = 0x00C2
ES_MULTILINE, ES_PASSWORD, ES_READONLY = 0x0004, 0x0020, 0x0800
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


def insert_draft(target, text):
    if target is None or not text or "\x00" in text:
        return False
    if ("\n" in text or "\r" in text) and not target.multiline:
        return False
    if focused_edit() != target:
        return False
    text = text.replace("\r\n", "\n").replace("\r", "\n").replace("\n", "\r\n")
    # Address the exact, verified control. EM_REPLACESEL preserves its own undo.
    payload = c.create_unicode_buffer(text, len(text.encode("utf-16-le")) // 2 + 1)
    result = c.c_size_t()
    return bool(send_with_timeout(target.control, EM_REPLACESEL, 1, c.addressof(payload),
                                  0x0022, 300, c.byref(result)))


class InsertShortcut:
    def __init__(self):
        self.events = SimpleQueue()
        ready = Queue(maxsize=1)
        self.thread = Thread(target=self.listen, args=(ready,), daemon=True)
        self.thread.start()
        self.identifier, error = ready.get()
        if error is not None:
            raise error

    def listen(self, ready):
        message = w.MSG()
        peek(c.byref(message), None, 0, 0, 0)
        if not register(None, HOTKEY_ID, MOD_ALT_CONTROL_NOREPEAT, ord("D")):
            ready.put((None, c.WinError(c.get_last_error())))
            return
        ready.put((current_thread(), None))
        try:
            while get_message(c.byref(message), None, 0, 0) > 0:
                if message.message == WM_HOTKEY and message.wParam == HOTKEY_ID:
                    self.events.put(focused_edit())
        finally:
            unregister(None, HOTKEY_ID)

    def close(self):
        post_thread(self.identifier, WM_QUIT, 0, 0)
        self.thread.join(timeout=1)
