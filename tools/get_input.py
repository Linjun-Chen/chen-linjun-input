#!/usr/bin/env python3
# SPDX-License-Identifier: MIT
"""Optional computer download for Chen Linjun Input. Python 3.9+, standard library only.

Example: python get_input.py starter
Repeat the same command in the same directory after a disconnect. No installer is run.
"""
import argparse
import hashlib
import http.client
import json
import locale
import os
from pathlib import Path
import re
import stat
import sys
import time
from urllib.parse import urlsplit
from urllib.request import build_opener, HTTPRedirectHandler, Request

PROJECT = "Linjun-Chen/chen-linjun-input"
TAG = "mobile-v1.0.0-beta.537"
PINS = {
    "catalog-v1.json": "de539280ab2b7b86ac1f1899071f938800d889cae36f26146637c8ac75387c70",
    "packs-v1.json": "0ad8803eb354353dc07fb7b2eca6c64733d374edde281fd3dd500812aebdcb98",
}
APKS = {"starter": "-starter", "daily": "", "test": "-test"}
PACKS = ("grammar", "speech", "mixed-speech", "precision-english",
         "english-next", "mandarin-review", "number-review", "translate")
HOSTS = {"github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com",
         "raw.githubusercontent.com"}
BLOCK = 4 * 1024 * 1024
NETWORK = (OSError, http.client.HTTPException)
def chinese_locale():
    try:
        return (locale.getlocale()[0] or "").lower().startswith(("zh", "chinese"))
    except (ValueError, locale.Error):
        return False


ZH = chinese_locale()


def tr(zh, en):
    return zh if ZH else en


class Stop(Exception):
    pass


def check(ok, zh, en):
    if not ok:
        raise Stop(tr(zh, en))


def check_url(url):
    u = urlsplit(url)
    check(u.scheme == "https" and u.netloc in HOSTS and not u.fragment,
          "下载地址不符合预期。", "Unexpected download host.")


class ReleasesOnly(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        check_url(newurl)
        return super().redirect_request(req, fp, code, msg, headers, newurl)


def fetch(url, start=0):
    check_url(url)
    headers = {"Accept-Encoding": "identity", "User-Agent": "Chen-Linjun-Input-Downloader/1"}
    if start:
        headers["Range"] = "bytes=%d-" % start
    return build_opener(ReleasesOnly()).open(Request(url, headers=headers), timeout=45)


def metadata(name):
    file = "catalog-v1.json" if name in APKS else "packs-v1.json"
    tool = Path(__file__).resolve().parent
    # A standalone copy in Downloads should not read another project's catalog.
    local = tool.parent / "downloads" / file
    if (tool.name == "tools" and not local.parent.is_symlink()
            and local.is_file() and not local.is_symlink()):
        with local.open("rb") as src:
            data = src.read(256 * 1024)
    else:
        url = f"https://raw.githubusercontent.com/{PROJECT}/{TAG}/downloads/{file}"
        for attempt in range(4):
            try:
                with fetch(url) as src:
                    check_url(src.geturl())
                    check(src.status == 200, "无法读取下载清单。", "Cannot read the download catalog.")
                    data = src.read(256 * 1024)
                if hashlib.sha256(data).hexdigest() == PINS[file]:
                    break
            except NETWORK:
                if attempt == 3:
                    raise
            if attempt < 3:
                time.sleep(2 ** attempt)
    check(hashlib.sha256(data).hexdigest() == PINS[file],
          "下载清单与工具版本不符。请重新下载同一版的工具。", "Catalog mismatch. Get a matching copy of this tool.")
    index = json.loads(data)
    if name in APKS:
        item = index["starter"] if name == "starter" else index["channels"][name]
        expected = "chen-linjun-input" + APKS[name] + "-arm64.apk"
        tag = TAG
    else:
        check(name in PACKS, "找不到这个增强包。", "Unknown pack.")
        item = index["assets"][name]
        expected = "suishen-" + name + "-v1.zip"
        tag = "packs-2026-12-v1"
    check(index["schema"] == 1 and index["tag"] == tag and item["file"] == expected
          and 0 < item["size"] < 2 ** 31 and len(item["blocks"]) == (item["size"] + BLOCK - 1) // BLOCK
          and all(re.fullmatch("[a-f0-9]{64}", h) for h in [item["sha256"], *item["blocks"]]),
          "下载清单不完整。", "Incomplete download catalog.")
    return f"https://github.com/{PROJECT}/releases/download/{tag}/{expected}", item


def plain(path, writable=False):
    info = path.lstat()
    check(stat.S_ISREG(info.st_mode) and not (getattr(info, "st_file_attributes", 0)
          & stat.FILE_ATTRIBUTE_REPARSE_POINT) and (not writable or info.st_nlink == 1),
          "请换到没有同名链接的文件夹。", "Choose a folder without conflicting file links.")
    return info


def verify(path, item):
    check(plain(path).st_size == item["size"], "文件大小不符，请换个空文件夹。", "Unexpected size. Choose an empty folder.")
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(BLOCK), b""):
            digest.update(block)
    check(digest.hexdigest() == item["sha256"],
          "文件校验失败。请换个空文件夹重试。", "File did not verify. Retry in an empty folder.")


def lock_partial(stream):
    stream.seek(0)
    try:
        if os.name == "nt":
            import msvcrt
            msvcrt.locking(stream.fileno(), msvcrt.LK_NBLCK, 1)
        else:
            import fcntl
            fcntl.flock(stream, fcntl.LOCK_EX | fcntl.LOCK_NB)
    except OSError:
        raise Stop(tr("文件正在使用，请关闭其他下载后重试。", "File busy. Close the other download and retry.")) from None


def prefix(stream, item):
    stream.seek(0)
    size = os.fstat(stream.fileno()).st_size
    check(size <= item["size"], "临时文件过大，已保留原件。", "Oversized partial file left intact.")
    for i, expected in enumerate(item["blocks"]):
        start = i * BLOCK
        if start == size:
            return i
        n = min(BLOCK, item["size"] - start)
        data = stream.read(n)
        if len(data) < n:
            # A partial write is reused only after its bytes match the verified block.
            stream.seek(start)
            return i
        check(hashlib.sha256(data).hexdigest() == expected,
              "临时文件校验失败，已保留原件。请换个空文件夹。", "Partial file failed verification. Use an empty folder.")
    return len(item["blocks"])


def read_block(src, n):
    data = bytearray()
    while len(data) < n:
        part = src.read(n - len(data))
        if not part:
            raise ConnectionError("Interrupted download")
        data.extend(part)
    return data


def receive(url, item, out, i, progress):
    total, blocks = item["size"], item["blocks"]
    attempts = 0
    while i < len(blocks):
        start = i * BLOCK
        try:
            with fetch(url, start) as src:
                check_url(src.geturl())
                code = src.status
                response_range = src.headers.get("Content-Range")
                complete = code == 200 and response_range is None
                valid_part = code == 206 and response_range == f"bytes {start}-{total-1}/{total}"
                length = src.headers.get("Content-Length")
                check((valid_part or complete) and src.headers.get("Content-Encoding", "identity") == "identity"
                      and (length is None or length == str(total if complete else total - start)),
                      "服务器返回的范围不对，已停止下载。", "Unexpected range. Download stopped.")
                # Some connections strip Range. Check the repeated prefix without appending it.
                for j in range(0 if complete else i, len(blocks)):
                    data = read_block(src, min(BLOCK, total - j * BLOCK))
                    check(hashlib.sha256(data).hexdigest() == blocks[j],
                          "收到的内容校验失败。可重新运行继续。", "Block check failed. Run the same command again.")
                    if j < i:
                        continue
                    try:
                        torn = out.read(len(data))
                        check(data.startswith(torn), "临时文件内容不匹配，已保留。", "Unexpected partial bytes left intact.")
                        if out.write(memoryview(data)[len(torn):]) != len(data) - len(torn):
                            raise OSError("Short write")
                        out.flush()
                        progress(out.tell(), total)
                    except OSError:
                        raise Stop(tr("写入失败，请检查存储空间。", "Could not save the block. Check disk space.")) from None
                    i += 1
                    attempts = 0
                return
        except NETWORK:
            attempts += 1
            if attempts >= 5:
                raise
            time.sleep(2 ** (attempts - 1))


def download(url, item, folder, progress):
    folder = Path(folder).resolve()
    folder.mkdir(parents=True, exist_ok=True)
    target = folder / item["file"]
    part = folder / (target.name + "." + item["sha256"][:16] + ".part")
    if os.path.lexists(target):
        verify(target, item)
        return target
    if os.path.lexists(part):
        plain(part, True)
        mode = "r+b"
    else:
        mode = "x+b"
    with part.open(mode) as stream:
        lock_partial(stream)
        info = plain(part, True)
        check(os.path.samestat(info, os.fstat(stream.fileno())), "临时文件已更换。", "Partial file changed.")
        first = prefix(stream, item)
        progress(stream.tell(), item["size"])
        receive(url, item, stream, first, progress)
        stream.flush()
        os.fsync(stream.fileno())
    verify(part, item)
    check(os.path.samestat(info, plain(part, True)), "临时文件已更换。", "Partial file changed.")
    if os.name == "nt":
        os.rename(part, target)  # Windows refuses to overwrite an existing destination.
    else:
        os.link(part, target)  # Atomic no-overwrite publication on a local filesystem.
        part.unlink()
    check(os.path.samestat(info, plain(target)), "保存的文件已更换。", "Saved file changed.")
    return target


def main():
    global ZH
    parser = argparse.ArgumentParser(description="陈林君输入法 · Chen Linjun Input · " + TAG)
    parser.add_argument("name", choices=[*APKS, *PACKS], help="首次安装用 starter，升级用 daily · starter for new installs, daily for updates")
    parser.add_argument("-o", "--output", default=".", help="保存目录 · destination folder")
    parser.add_argument("--lang", choices=("zh", "en"))
    args = parser.parse_args()
    if args.lang:
        ZH = args.lang == "zh"
    url, item = metadata(args.name)
    print(item["file"], flush=True)

    def progress(n, total):
        print("\r%d / %d MB  %d%%" % (n // 1000000, total // 1000000, n * 100 // total),
              end="", flush=True)

    path = download(url, item, args.output, progress)
    print("\n" + tr("下载并校验完成", "Verified"), path.name)
    print("SHA-256", item["sha256"])


if __name__ == "__main__":
    try:
        main()
    except Stop as reason:
        sys.exit("\n" + str(reason))
    except KeyboardInterrupt:
        sys.exit(tr("\n已暂停，可在原目录运行同一命令继续。", "\nPaused. Repeat the command in the same folder to resume."))
    except NETWORK as error:
        sys.exit("\n" + tr("请检查网络、磁盘空间和文件权限，再运行同一命令。", "Check network, storage and permissions, then run the same command again.") + " (" + type(error).__name__ + ")")
