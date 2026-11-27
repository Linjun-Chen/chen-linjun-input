#!/usr/bin/env python3
"""Exchange Android learning with Weasel using the existing Rime sync directory."""

import argparse
from contextlib import contextmanager
import ctypes
from ctypes import wintypes
from datetime import datetime, timezone
from hashlib import sha256
import json
import os
from pathlib import Path
import re
import subprocess
from tempfile import TemporaryDirectory
import time
import winreg

from exchange import FILES, IDENTITY, SEED, filename, publish, receive, replace_local, snapshot
from usb_transfer import choose_device, exchange_directory, read_phone_pair, send, system


NATIVE_REFRESH_SECONDS = 3600
IDLE_MS = 30_000


def profile():
    base_key = r"Software\Rime\Weasel"
    profile_path = ""
    try:
        with winreg.OpenKey(winreg.HKEY_CURRENT_USER, base_key) as key:
            profile_path = winreg.QueryValueEx(key, "RimeUserDir")[0]
    except FileNotFoundError:
        pass
    user_dir = Path(profile_path) if profile_path else Path(os.environ["APPDATA"]) / "Rime"
    config = (user_dir / "installation.yaml").read_text(encoding="utf-8-sig")
    device = re.search(r"""(?m)^installation_id:[ \t]*["']?(%s)["']?[ \t]*$""" % IDENTITY, config)
    target = re.search(r"""(?m)^sync_dir:[ \t]*(?:"([^"]+)"|'([^']+)'|([^\r\n#]+))[ \t]*$""", config)
    if not device or device[1] == SEED:
        raise ValueError("小狼毫的 installation.yaml 缺少有效的设备身份。")
    relative = next((value.strip() for value in target.groups() if value is not None), "") if target else ""
    sync_dir = user_dir / (relative or "sync")
    return user_dir, sync_dir, device[1]


@contextmanager
def rime_lock(sid):
    kernel = ctypes.WinDLL("kernel32", use_last_error=True)
    kernel.CreateMutexW.argtypes = (ctypes.c_void_p, wintypes.BOOL, wintypes.LPCWSTR)
    kernel.CreateMutexW.restype = wintypes.HANDLE
    kernel.WaitForSingleObject.argtypes = (wintypes.HANDLE, wintypes.DWORD)
    kernel.WaitForSingleObject.restype = wintypes.DWORD
    kernel.ReleaseMutex.argtypes = kernel.CloseHandle.argtypes = (wintypes.HANDLE,)
    handle = kernel.CreateMutexW(None, False, "Local\\RimeGoogleDriveSync-" + sid)
    if not handle:
        raise ctypes.WinError(ctypes.get_last_error())
    acquired = False
    try:
        result = kernel.WaitForSingleObject(handle, 0)
        if result == 0xFFFFFFFF:
            raise ctypes.WinError(ctypes.get_last_error())
        acquired = result in (0, 0x80)  # WAIT_OBJECT_0 or WAIT_ABANDONED
        yield acquired
    finally:
        if acquired:
            kernel.ReleaseMutex(handle)
        kernel.CloseHandle(handle)


def desktop_idle():
    class LastInput(ctypes.Structure):
        _fields_ = [("size", wintypes.UINT), ("time", wintypes.DWORD)]

    last = LastInput(ctypes.sizeof(LastInput), 0)
    if not ctypes.windll.user32.GetLastInputInfo(ctypes.byref(last)):
        return False
    return (ctypes.windll.kernel32.GetTickCount() - last.time) % 2**32 >= IDLE_MS


def db_stamp(user_dir):
    # Only file modification metadata is read from the live dictionaries.
    result = {}
    for db in FILES:
        directory = user_dir / (db + ".userdb")
        for path in sorted(directory.glob("*")):
            if path.is_file() and path.name != "LOCK":
                info = path.stat()
                result[f"{db}/{path.name}"] = [info.st_mtime_ns, info.st_size]
    return result


def desktop_exports(directory, owner, *, since=None):
    exports = {}
    for db in FILES:
        path = directory / filename(db)
        if not path.is_file() or since is not None and path.stat().st_mtime_ns < since:
            if since is None:
                return {}
            raise OSError(f"小狼毫未生成本轮快照　{db}。请先用相应方案选一次词。")
        item = snapshot(path, db, native=True)
        if item.owner != owner:
            raise ValueError(f"电脑快照的设备身份不一致　{db}")
        exports[db] = item
    return exports


def native_sync(deployer):
    started = time.time_ns()
    child = subprocess.Popen([str(deployer), "/sync"], cwd=deployer.parent,
                             stdin=subprocess.DEVNULL, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
                             creationflags=subprocess.CREATE_NO_WINDOW)
    try:
        code = child.wait(timeout=120)
    except subprocess.TimeoutExpired as error:
        raise OSError("小狼毫同步仍在运行，稍后重试。") from error
    if code:
        raise OSError(f"小狼毫同步未完成，退出代码 {code}。")
    return started


def deployer_running(deployer):
    tasklist = Path(os.environ["SystemRoot"]) / "System32" / "tasklist.exe"
    try:
        output = subprocess.check_output([str(tasklist), "/FI", f"IMAGENAME eq {deployer.name}", "/FO", "CSV", "/NH"],
                                         stdin=subprocess.DEVNULL, creationflags=subprocess.CREATE_NO_WINDOW, timeout=10)
    except (subprocess.CalledProcessError, subprocess.TimeoutExpired) as error:
        raise OSError("无法确认小狼毫是否正在部署，稍后重试。") from error
    image = b'"' + os.fsencode(deployer.name).lower() + b'",'
    return any(row.lower().startswith(image) for row in output.splitlines())


def verify_import(incoming, prior, current):
    verified = 0
    for db, phone in (incoming or {}).items():
        old = prior[db].counts if db in prior else {}
        result = current[db].counts
        for key, count in phone.counts.items():
            if abs(count) <= abs(old.get(key, 0)):
                continue
            actual = result.get(key, 0)
            if actual != count and abs(actual) <= abs(count):
                raise OSError(f"小狼毫快照未确认手机较强词频　{db}。")
            verified += 1
    return verified


def synchronize(args, state):
    try:
        serial = choose_device(str(args.adb), args.serial)
    except ValueError:
        return "等待已配对手机连接并授权 USB 调试。"
    if not args.now and not desktop_idle():
        return "电脑正在使用，空闲后再交换。"

    def adb(*command):
        return system(str(args.adb), "-s", serial, *command)

    phone_dir = exchange_directory(adb, args.folder)
    user_dir, sync_dir, owner = profile()
    if not sync_dir.is_dir():
        if sync_dir != user_dir / "sync":
            raise OSError("小狼毫的同步目录未就绪。若在 Google Drive 上，请确认 Drive 已挂载。")
        sync_dir.mkdir(exist_ok=True)
    local = sync_dir / owner
    same_pair = state.get("desktopId") == owner and state.get("serial") == serial and state.get("folder") == args.folder
    if state.get("serial") and not same_pair:
        raise ValueError("配对配置已变更，请用单独的同步状态目录。")

    with TemporaryDirectory(prefix=".usb-", dir=args.state_dir) as tmp:
        staging = Path(tmp)
        incoming = read_phone_pair(adb, staging, phone_dir, allow_empty=True)
        owners = {item.owner for item in (incoming or {}).values()} - {SEED}
        phone_owner = next(iter(owners), None)
        if phone_owner == owner or state.get("phoneId") and phone_owner not in (None, state["phoneId"]):
            raise ValueError("这两份词频与本次配对的手机不一致，请检查手机交换文件夹。")
        digests = {db: sha256(item.data).hexdigest() for db, item in (incoming or {}).items()}
        prior = desktop_exports(local, owner)
        stamp = db_stamp(user_dir)
        phone_changed = phone_owner is not None and state.get("phoneHashes") != digests
        # A periodic refresh covers a write immediately after the native service resumes.
        refresh = time.time() - state.get("nativeChecked", 0) >= NATIVE_REFRESH_SECONDS
        needs_merge = args.now or phone_changed or stamp != state.get("desktopFiles") or not prior or refresh
        if needs_merge:
            if not args.now and not desktop_idle():
                return "电脑正在使用，空闲后再交换。"
            if deployer_running(args.deployer):
                return "小狼毫正在部署或同步，稍后再交换。"
            if phone_changed:
                receive(staging, sync_dir, owner)
            started = native_sync(args.deployer)
            stamp = db_stamp(user_dir)
            current = desktop_exports(local, owner, since=started)
            verified = verify_import(incoming, prior, current) if phone_changed else 0
            state.update(desktopFiles=stamp, nativeChecked=time.time(), phoneHashes=digests,
                         phoneId=phone_owner or state.get("phoneId"), receivedRecords=verified)

        outbox = staging / "out"
        outbox.mkdir()
        publish(outbox, sync_dir, owner)
        sent = send(adb, outbox, phone_dir)
        state.update(desktopId=owner, serial=serial, folder=args.folder, sentFiles=sent)
        if not phone_owner:
            return "两份电脑词频已就绪。请在手机「词频」选择 USB 交换文件夹。"
        if needs_merge or sent:
            state["lastExchangeUtc"] = datetime.now(timezone.utc).isoformat()
            return "已交换并核对中英文词频。"
        return "两边已检查，词频无新变化。"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--adb", type=Path, required=True)
    parser.add_argument("--serial", required=True)
    parser.add_argument("--folder", default="SuishenInputExchange")
    parser.add_argument("--deployer", type=Path, required=True)
    parser.add_argument("--state-dir", type=Path, required=True)
    parser.add_argument("--sid", required=True)
    parser.add_argument("--now", action="store_true", help="立即同步，可能打断正在进行的输入")
    args = parser.parse_args()
    if not re.fullmatch(IDENTITY, args.serial) or not re.fullmatch(r"S-1-(?:\d+-)+\d+", args.sid):
        parser.error("请指定已授权的 USB 序列号和 Windows 用户 SID。")
    args.state_dir.mkdir(parents=True, exist_ok=True)
    path = args.state_dir / "status.json"
    with rime_lock(args.sid) as available:
        if not available:
            print("另一项小狼毫同步正在运行，稍后重试。")
            return 0
        state = json.loads(path.read_text(encoding="utf-8")) if path.is_file() else {}
        updated = dict(state)
        code = 0
        try:
            message = synchronize(args, updated)
            state = updated
        except subprocess.CalledProcessError as error:
            action = error.cmd[3] if len(error.cmd) > 3 else "连接"
            step = {"pull": "读取手机快照", "push": "写入手机快照", "shell": "检查手机交换目录"}.get(action, "连接手机")
            message, code = f"{step}失败（ADB {error.returncode}），稍后重试。", 1
        except subprocess.TimeoutExpired:
            message, code = "USB 操作超时，将在下次检查时重试。", 1
        except (OSError, ValueError) as error:
            message, code = str(error), 1
        state.update(status=message, checkedAtUtc=datetime.now(timezone.utc).isoformat(), error=bool(code))
        replace_local(path, json.dumps(state, ensure_ascii=False, indent=2).encode("utf-8"))
        print(message)
        return code


if __name__ == "__main__":
    raise SystemExit(main())
