#!/usr/bin/env python3
"""Stage a local Rime installer or transfer learning snapshots over USB."""

import argparse
from hashlib import file_digest, sha256
from pathlib import Path
import re
import shlex
import shutil
import subprocess
from tempfile import TemporaryDirectory
from uuid import uuid4

from exchange import FILES, LIMIT, SEED, filename, parse_snapshot, snapshot


SETUP = "/sdcard/Download/RimeSetup"
EXCHANGE = "/sdcard/Download/RimeExchange"
UNIFIED_EXCHANGE = "/sdcard/Download/SuishenInputExchange"
ASSISTANT = "同文安装助手.apk"
INSTALL_FILES = (
    ASSISTANT,
    "01-Trime-arm64.apk",
    "02-Sayboard-arm64.apk",
    "04A-词库底包.zip",
    "05-vosk-model-small-cn-0.22.zip",
)
HEADER = b"RIME-SNAPSHOT-SHA256 "
VOICE_MANIFEST = "SHA256-voice.txt"


def system(adb, *args):
    return subprocess.run([adb, *args], check=True, stdin=subprocess.DEVNULL,
                          capture_output=True, text=True,
                          creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0),
                          encoding="utf-8", errors="replace", timeout=60).stdout.strip()


def choose_device(adb, specified):
    rows = (line.split() for line in system(adb, "devices").splitlines()[1:] if line.strip())
    states = {row[0]: row[1] for row in rows if len(row) > 1}
    if specified:
        if states.get(specified) != "device":
            raise ValueError("指定手机未连接或还未通过 USB 调试授权")
        return specified
    available = [serial for serial, state in states.items() if state == "device"]
    if len(available) != 1:
        raise ValueError("请连接并授权一台手机；多台设备时用 --serial 指定")
    return available[0]


def remote(adb, *args):
    return adb("shell", shlex.join(args))


def local_hash(path):
    with path.open("rb") as stream:
        return file_digest(stream, "sha256").hexdigest()


def remote_hash(adb, path):
    result = remote(adb, "sha256sum", path).split()
    if not result or not re.fullmatch(r"[0-9a-f]{64}", result[0]):
        raise OSError("手机没有返回文件的 SHA-256")
    return result[0]


def copy_to_phone(adb, source, directory, expected):
    target = f"{directory}/{source.name}"
    staged = f"{directory}/.rime-transfer-{uuid4().hex}.part"
    try:
        adb("push", str(source), staged)
        if remote_hash(adb, staged) != expected:
            raise OSError(f"USB 传输校验不一致　{source.name}")
        remote(adb, "mv", "-f", staged, target)
        if remote_hash(adb, target) != expected:
            raise OSError(f"手机词频写入后的回读不一致　{source.name}")
    finally:
        try:
            remote(adb, "rm", "-f", staged)
        except (OSError, subprocess.SubprocessError):
            pass  # If USB disconnects, the incomplete hidden file is never imported.


def manifest(path):
    files = {}
    for line in path.read_text(encoding="utf-8-sig").splitlines():
        if line.strip():
            entry = re.fullmatch(r"([\da-fA-F]{64})\s+\*?(.+)", line)
            if not entry or entry[2] in files:
                raise ValueError("文件校验清单无效或包含重复项目")
            files[entry[2]] = entry[1].lower()
    return files


def stage(adb, directory, *, show_instructions=True):
    api = int(remote(adb, "getprop", "ro.build.version.sdk"))
    abis = remote(adb, "getprop", "ro.product.cpu.abilist").split(",")
    if api < 26 or "arm64-v8a" not in abis:
        raise ValueError("这套安装包需要 Android 8 或更新版本，并支持 ARM64")
    core_manifest = directory / "SHA256.txt"
    known = manifest(core_manifest)
    files = {directory / name: known.get(name) for name in INSTALL_FILES}
    voice_manifest = directory / VOICE_MANIFEST
    if not voice_manifest.is_file():
        voice_manifest = directory.parent / VOICE_MANIFEST
    voice_path = None
    if voice_manifest.is_file():
        voice = manifest(voice_manifest)
        if len(voice) != 1:
            raise ValueError("语音校验清单应包含一个安装包")
        name, expected = next(iter(voice.items()))
        if not re.fullmatch(r"RimeVoice-\d+(?:\.\d+)*-arm64\.apk", name, flags=re.ASCII):
            raise ValueError("语音校验清单的安装包名称无效")
        voice_path = voice_manifest.parent / name
        files[voice_path] = expected
    for path, expected in files.items():
        if local_hash(path) != expected:
            raise ValueError(f"电脑上的安装文件校验失败　{path.name}")
    files[core_manifest] = local_hash(core_manifest)
    if voice_path is not None:
        files[voice_manifest] = local_hash(voice_manifest)
    remote(adb, "mkdir", "-p", SETUP, EXCHANGE)
    for path, expected in files.items():
        try:
            existing = remote_hash(adb, f"{SETUP}/{path.name}")
        except subprocess.CalledProcessError:
            existing = None
        if existing != expected:
            copy_to_phone(adb, path, SETUP, expected)
            print(f"已校验并传到手机　{path.name}")
        else:
            print(f"手机文件已校验　{path.name}")
    if show_instructions:
        print("在手机的文件管理打开「下载/RimeSetup」，点「同文安装助手.apk」。")
        if voice_path is not None:
            print(f"语音也已传好，点同一目录中的 {voice_path.name}。")

def setup(adb, directory):
    stage(adb, directory, show_instructions=False)
    adb("install", "-r", str(directory / ASSISTANT))
    launched = remote(adb, "am", "start", "-W", "-n", "local.rime.drivebridge/.Main")
    if "Status: ok" not in launched.splitlines():
        raise OSError("安装助手已安装，请从手机应用列表打开「同文快速安装与同步」")
    print("已打开安装助手。解锁手机后按首页提示操作。")


def desktop_snapshot(path, db):
    with path.open("rb") as stream:
        packed = stream.read(LIMIT + len(HEADER) + 66)
    header, _, data = packed.partition(b"\n")
    if (len(data) > LIMIT or not header.startswith(HEADER)
            or header[len(HEADER):].lower() != sha256(data).hexdigest().encode("ascii")):
        raise ValueError(f"电脑快照校验失败　{path.name}")
    return parse_snapshot(data, db)


def exchange_directory(adb, folder):
    if folder is not None:
        if not folder.strip() or folder in (".", "..") or any(c in '/\\' or ord(c) < 32 for c in folder):
            raise ValueError("请指定手机「下载」下的一个文件夹名")
        return f"/sdcard/Download/{folder}"
    return remote(adb, "sh", "-c",
                  f'if [ -d "{UNIFIED_EXCHANGE}" ] || [ ! -d "{EXCHANGE}" ]; then '
                  f'echo "{UNIFIED_EXCHANGE}"; else echo "{EXCHANGE}"; fi')


def send(adb, directory, phone_directory=EXCHANGE):
    sources = {db: directory / name for db, name in FILES.items()}
    owners = {desktop_snapshot(path, db).owner for db, path in sources.items()}
    if len(owners) != 1 or SEED in owners:
        raise ValueError("请使用同一台电脑生成的两份词频")
    remote(adb, "mkdir", "-p", phone_directory)
    changed = 0
    for path in sources.values():
        expected = local_hash(path)
        try:
            existing = remote_hash(adb, f"{phone_directory}/{path.name}")
        except subprocess.CalledProcessError:
            existing = None
        if existing != expected:
            copy_to_phone(adb, path, phone_directory, expected)
            changed += 1
    print(f"两份电脑词频已写入手机「下载/{phone_directory.rsplit('/', 1)[1]}」。")
    return changed


def read_phone_pair(adb, staging, phone_directory, *, allow_empty=False):
    sources = {db: f"{phone_directory}/{filename(db)}" for db in FILES}
    if allow_empty and remote(adb, "sh", "-c", "[ -e \"$1\" ] || [ -e \"$2\" ] || echo empty",
                              "sh", *sources.values()) == "empty":
        return None
    digests = {}
    exports = {}
    for db, source in sources.items():
        dest = staging / filename(db)
        adb("pull", source, str(dest))
        exports[db] = snapshot(dest, db)
        digests[db] = local_hash(dest)
    if len({item.owner for item in exports.values()} - {SEED}) > 1:
        raise ValueError("两份手机词频来自不同设备")
    if any(remote_hash(adb, source) != digests[db] for db, source in sources.items()):
        raise OSError("手机正在更新词频，将等待下次同步。")
    return exports


def receive(adb, directory, phone_directory=EXCHANGE):
    if directory.exists():
        raise ValueError("请为接收手机词频指定一个新目录")
    directory.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(prefix=".rime-usb-", dir=directory.parent) as tmp:
        staged = Path(tmp)
        read_phone_pair(adb, staged, phone_directory)
        directory.mkdir()
        for path in staged.iterdir():
            shutil.move(str(path), directory / path.name)
    print(f"已回读校验两份手机词频　{directory}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("operation", choices=("setup", "stage", "send", "receive"))
    parser.add_argument("directory", type=Path, help="安装资源目录、电脑快照目录或新建接收目录")
    parser.add_argument("--adb", default="adb", help="可指定 Android Platform-Tools 的 adb 路径")
    parser.add_argument("--serial", help="adb devices 中这台手机的序列号")
    parser.add_argument("--folder", help="手机「下载」下的交换文件夹名，仅用于 send 或 receive")
    args = parser.parse_args()
    try:
        serial = choose_device(args.adb, args.serial)

        def adb(*command):
            return system(args.adb, "-s", serial, *command)

        operation = {"setup": setup, "stage": stage, "send": send, "receive": receive}[args.operation]
        if args.operation in ("send", "receive"):
            operation(adb, args.directory.resolve(), exchange_directory(adb, args.folder))
        else:
            if args.folder is not None:
                raise ValueError("--folder 只适用于词频的 send 或 receive")
            operation(adb, args.directory.resolve())
    except subprocess.TimeoutExpired:
        parser.exit(1, "USB 操作超时，请检查 USB 数据连接。\n")
    except subprocess.CalledProcessError as error:
        parser.exit(1, f"USB 操作失败　{(error.stderr or error.stdout or '').strip()}\n")
    except (ValueError, OSError) as error:
        parser.exit(1, f"USB 操作失败　{error}\n")


if __name__ == "__main__":
    main()
