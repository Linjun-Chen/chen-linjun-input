#!/usr/bin/env python3
# SPDX-License-Identifier: MIT
"""Build the browser and command-line helper from this checkout. Network-free."""
import argparse
import hashlib
from pathlib import Path
import zipfile


ROOT = Path(__file__).resolve().parents[1]
NAMES = ("tools/get_suishen.py", "tools/Suishen.cmd", "tools/Suishen.command",
         "downloads/Start.html", "downloads/Start.en.html", "downloads/LUCIDE.txt", "LICENSE.MIT")
START = """随身输入 · Suishen Input

直接下载    双击 Start.html，用有访问权限的 GitHub 账号登录。
                只需一个 APK。新手机可以选带听写的大包，日常更新用小包。
自动下载    需要 Python 3.9+ 和 GitHub CLI。首次先运行 gh auth login --web
                Windows 双击 Suishen.cmd，macOS 或 Linux 在此目录运行 sh Suishen.command
                1 更新日用版  2 新机带听写  3 只下载增强包  4 测试机  5 日用版加自选包
                键盘不会自动安装，下载好要在手机上确认。独立的增强包 ZIP 无需解压。

Direct           Open Start.en.html. Sign in to GitHub with repository access.
                 Pick one APK. Starter includes speech. Use the small APK for later updates.
Automatic        Install Python 3.9+ and GitHub CLI. Run gh auth login --web once.
                 On Windows double-click Suishen.cmd. On macOS or Linux run sh Suishen.command.
                 1 Daily update   2 New phone   3 Packs only   4 Test   5 Daily + packs
                 Confirm installation on Android. Import separate pack ZIPs intact.

https://github.com/example.invalid/archived-input
"""


def package(dest):
    items = {"README.txt": START.encode("utf-8-sig")}
    for name in NAMES:
        src = ROOT / name
        if src.is_symlink() or not src.is_file():
            raise ValueError("Missing source file " + name)
        data = src.read_bytes().replace(b"\r\n", b"\n")
        if name.endswith(".cmd"):
            data = data.replace(b"\n", b"\r\n")
        items[src.name] = data
    with zipfile.ZipFile(dest, "x") as z:
        for name, data in items.items():
            entry = zipfile.ZipInfo(name, (2026, 12, 29, 0, 0, 0))
            entry.create_system = 3
            entry.external_attr = (0o100755 if name.endswith((".command", ".py")) else 0o100644) << 16
            z.writestr(entry, data, compress_type=zipfile.ZIP_DEFLATED)
    with zipfile.ZipFile(dest) as z:
        if list(items) != z.namelist() or any(z.read(key) != data for key, data in items.items()):
            raise ValueError("Helper archive failed readback")
    return hashlib.sha256(dest.read_bytes()).hexdigest()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("destination", type=Path, help="A new path for suishen-download.zip")
    print(package(parser.parse_args().destination))
