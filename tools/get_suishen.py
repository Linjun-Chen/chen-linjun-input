#!/usr/bin/env python3
# SPDX-License-Identifier: MIT
"""Fetch the correct Suishen Android release from GitHub and verify it locally.

Python 3.9+ and the GitHub CLI. Uses gh's own credentials without reading tokens.
No installation, account changes, microphone, keyboard data or device access.
"""
import argparse
import hashlib
import json
from concurrent.futures import ThreadPoolExecutor, as_completed
import os
from pathlib import Path
import re
import shutil
import stat
import subprocess
import sys
import tempfile


REPO = "example.invalid/archived-input"
REPO_ID = 0
BLOCK = 4 * 1024 * 1024
PREFIX = "repos/" + REPO
CHANNELS = {
    "daily": ("local.rime.unified", "suishen-input-arm64.apk",
              "989121fa50b0ab0808c2138a9dfe37f71129aec67504846c3438d994222903c1"),
    "test": ("local.rime.unified.qa", "suishen-input-test-arm64.apk",
             "db28900f6efe492430c88540950125bd5a3b887133118ae6f1510b1b8ebb76da"),
}
PACKS = ("speech", "mixed-speech", "grammar", "english-next", "mandarin-review",
         "number-review", "translate", "precision-english")
PRESETS = {
    "keyboard": (),
    "speech": ("speech", "mixed-speech"),
    "recommended": ("speech", "mixed-speech", "grammar"),
    "all": PACKS,
}


class Invalid(Exception):
    """The release, saved files or account do not meet the contract."""


def require(ok, message):
    if not ok:
        raise Invalid(message)


def sha256(path):
    digest = hashlib.sha256()
    with path.open("rb") as data:
        for buffer in iter(lambda: data.read(1024 * 1024), b""):
            digest.update(buffer)
    return digest.hexdigest()


def plain(path):
    # Reject existing symlinks, junctions and file reparse points, including dangling ones.
    try:
        info = path.lstat()
    except FileNotFoundError:
        return
    require(not (stat.S_ISLNK(info.st_mode) or
                 getattr(info, "st_file_attributes", 0) & stat.FILE_ATTRIBUTE_REPARSE_POINT),
            "链接目录不受支持 / Choose a folder without links or junctions")


def safe_folder(folder):
    folder = Path(os.path.abspath(folder))
    for part in reversed((folder,) + tuple(folder.parents)):
        plain(part)
    folder.mkdir(exist_ok=True, parents=True)
    require(folder.is_dir(), "请选择文件夹 / Choose a folder")
    return folder


def verified(path, entry):
    plain(path)
    if not path.exists():
        return False
    require(path.is_file(), "目标路径已占用 / Destination is not a file")
    return path.stat().st_size == entry["size"] and sha256(path) == entry["sha256"]


def check_file(spec, name):
    require(isinstance(spec, dict) and spec.get("file") == name and
            type(spec.get("size")) is int and 0 < spec["size"] < 2**31 and
            isinstance(spec.get("sha256"), str) and re.fullmatch("[a-f0-9]{64}", spec["sha256"]),
            "清单文件无效 / Invalid file metadata")
    if "blocks" in spec:
        blocks = spec["blocks"]
        require(isinstance(blocks, list) and len(blocks) == (spec["size"] + BLOCK - 1) // BLOCK and
                all(isinstance(value, str) and re.fullmatch("[0-9a-f]{64}", value) for value in blocks),
                "分段校验清单无效 / Invalid block checksums")
    return spec


def check_packs(data):
    require(isinstance(data, dict) and type(data.get("schema")) is int and data["schema"] == 1 and
            re.fullmatch(r"packs-[0-9]{4}-[0-9]{2}-v[1-9][0-9]{0,3}", str(data.get("tag", ""))) and
            isinstance(data.get("assets"), dict) and set(data["assets"]) == set(PACKS),
            "增强包清单已变化，请更新下载工具 / Pack format changed. Update this tool.")
    for code in PACKS:
        check_file(data["assets"][code], "suishen-" + code + "-v1.zip")
    return data


def check_app(data, channel):
    require(isinstance(data, dict) and type(data.get("schema")) is int and data["schema"] == 1 and
            type(data.get("beta")) is int and 533 <= data["beta"] <= 999999 and
            data.get("tag") == "mobile-v1.0.0-beta." + str(data["beta"]) and
            isinstance(data.get("channels"), dict) and set(data["channels"]) == set(CHANNELS),
            "版本格式变化，请更新下载工具 / Release format changed. Update this tool.")
    for kind, (package, name, cert) in CHANNELS.items():
        info = check_file(data["channels"][kind], name)
        require(info.get("package") == package and info.get("signer") == cert and
                type(info.get("versionCode")) is int and info["versionCode"] == 10000 + data["beta"],
                "版本或签名信息不符 / Wrong channel, version or signer metadata")
    return data["channels"][channel]


def check_assets(release, tag, items):
    require(isinstance(release, dict) and release.get("tag_name") == tag
            and release.get("draft") is False and isinstance(release.get("assets"), list),
            "版本尚未就绪 / Release is not ready")
    require(release.get("prerelease") is tag.startswith("packs-"),
            "发布通道不符 / Wrong release track")
    actual = release["assets"]
    require(all(isinstance(a, dict) for a in actual), "附件格式错误 / Invalid assets")
    result = []
    for item in items:
        matches = [a for a in actual if a.get("name") == item["file"]]
        require(len(matches) == 1, "附件不存在或重名 / Missing or duplicate attachment")
        asset = matches[0]
        require(type(asset.get("id")) is int and asset["id"] > 0 and asset.get("state") == "uploaded"
                and asset.get("size") == item["size"] and asset.get("digest") == "sha256:" + item["sha256"],
                "GitHub 附件与清单不一致 / Attachment doesn't match catalog")
        result.append((item, asset["id"]))
    return result


class GitHub:
    def __init__(self):
        self.exe = shutil.which("gh")
        require(self.exe and Path(self.exe).resolve().parent != Path.cwd().resolve(),
                "请先安装 GitHub CLI / Install GitHub CLI at https://cli.github.com/")
        info = self.json("")
        require(info.get("id") == REPO_ID and info.get("full_name") == REPO and info.get("private") is True,
                "仓库状态已改变 / Unexpected repository or visibility")

    def invoke(self, route, accept, output, seconds, headers=()):
        # Never parse, display or store credentials or signed URLs.
        args = [self.exe, "api", "--hostname", "github.com", "-H", "Accept: " + accept, *headers, PREFIX + route]
        process = subprocess.run(args, stdout=output, stderr=subprocess.PIPE, timeout=seconds,
                                 stdin=subprocess.DEVNULL, check=False)
        require(process.returncode == 0,
                "请检查网络和私有仓库权限，必要时运行 gh auth login。"
                " / Check the network and access. Sign in using gh auth login if needed.")
        return process.stdout

    def json(self, route):
        accept = "application/vnd.github.raw+json" if route.startswith("/contents/") else "application/vnd.github+json"
        result = self.invoke(route, accept, subprocess.PIPE, 90)
        require(len(result) < 4 * 1024 * 1024, "清单太大 / Oversized index")
        return json.loads(result)

    def download(self, asset_id, out):
        self.invoke("/releases/assets/" + str(asset_id), "application/octet-stream", out, 2400)

    def part(self, asset_id, start, end, out):
        self.invoke("/releases/assets/" + str(asset_id), "application/octet-stream", out, 600,
                    ("-H", f"Range: bytes={start}-{end}"))


def fetch_parts(client, folder, spec, asset_id, out, emit, workers):
    """Resume authenticated large files without caching URLs or trusting unfinished blocks."""
    parts = safe_folder(folder / (".parts-" + spec["sha256"]))
    blocks = spec["blocks"]
    paths = [parts / f"{n:04}.part" for n in range(len(blocks))]

    def retrieve(n):
        start = n * BLOCK
        end = min(spec["size"], start + BLOCK) - 1
        path = paths[n]
        expected = {"size": end - start + 1, "sha256": blocks[n]}
        if verified(path, expected):
            return
        for index in range(3):
            with tempfile.NamedTemporaryFile(delete=False, dir=parts, prefix="receiving-") as file:
                incoming = Path(file.name)
            try:
                with incoming.open("wb") as file:
                    client.part(asset_id, start, end, file)
                require(verified(incoming, expected), "分段校验失败 / Chunk failed verification")
                plain(path)
                os.replace(incoming, path)
                return
            except (Invalid, subprocess.TimeoutExpired):
                if index == 2:
                    raise
            finally:
                incoming.unlink(missing_ok=True)

    with ThreadPoolExecutor(max_workers=workers) as pool:
        futures = [pool.submit(retrieve, n) for n in range(len(blocks))]
        try:
            for count, job in enumerate(as_completed(futures), start=1):
                job.result()
                if count % 8 == 0 or count == len(blocks):
                    emit(f"  {count}/{len(blocks)}")
        finally:
            for job in futures:
                job.cancel()
    for path in paths:
        plain(path)
        with path.open("rb") as part:
            shutil.copyfileobj(part, out, 1024 * 1024)
    return parts, paths


def get_file(client, folder, spec, asset_id, emit=print, workers=4):
    """Verify the new file before swapping it in. Never unzip or execute it."""
    folder = safe_folder(folder)
    name = spec["file"]
    require(re.fullmatch(r"suishen-[a-z0-9-]+\.(?:apk|zip)", name) and Path(name).name == name,
            "附件名无效 / Invalid attachment name")
    check_file(spec, name)
    path = folder / name
    if verified(path, spec):
        emit("✓ 已是最新版 / Up to date   " + name)
        return "current"
    require(type(workers) is int and 1 <= workers <= 6, "并发数无效 / Incorrect worker count")
    resume = "blocks" in spec and workers > 1
    require(shutil.disk_usage(folder).free >= spec["size"] * (2 if resume else 1) + 16 * 1024 * 1024,
            "空间不够 / Not enough disk space")
    tries = 1 if resume else 3
    for attempt in range(1, tries + 1):
        temp = None
        try:
            emit(f"↓ {spec['size'] / 1e6:.1f} MB   {name}" + (f"  ({attempt}/3)" if attempt > 1 else ""))
            with tempfile.NamedTemporaryFile(delete=False, dir=folder, prefix=".suishen-", suffix=".part") as out:
                temp = Path(out.name)
                if resume:
                    parts, blocks = fetch_parts(client, folder, spec, asset_id, out, emit, workers)
                else:
                    client.download(asset_id, out)
            require(verified(temp, spec), "文件校验失败 / Download failed verification")
            plain(path)
            if path.exists():
                require(path.is_file(), "请选择其他文件夹 / Choose another folder")
                if verified(path, spec):
                    return "current"
                # Only rename a conflicting file after a complete replacement has been verified.
                backup = path.with_name(name + ".previous-" + sha256(path)[:12])
                plain(backup)
                require(not backup.exists(), "同名备份已存在 / A backup already exists")
                path.rename(backup)
                try:
                    os.replace(temp, path)
                except OSError:
                    if not path.exists():
                        backup.rename(path)
                    raise
            else:
                os.replace(temp, path)
            require(verified(path, spec), "写入后校验失败 / Failed readback")
            if resume:
                for block in blocks:
                    block.unlink(missing_ok=True)
                try:
                    parts.rmdir()
                except OSError:
                    pass
            emit("✓ 校验通过 / Verified   " + name)
            return "downloaded"
        except (Invalid, subprocess.TimeoutExpired):
            if attempt == tries:
                raise
        finally:
            if temp is not None:
                temp.unlink(missing_ok=True)


def plan(client, channel, packs, folder, starter=False, packs_only=False):
    require(not starter or (channel == "daily" and not packs),
            "新机包只适用于日用版，已带三项增强 / The daily starter already includes the recommended packs")
    require(channel in CHANNELS and set(packs).issubset(PACKS), "选项无效 / Unknown download")
    require(not packs_only or (packs and not starter), "请选择增强包 / Choose at least one pack")
    folder = safe_folder(folder)
    # Resolve the mutable branch just once. App and packs are read from the same commit.
    ref = client.json("/git/ref/heads/main")["object"]["sha"]
    require(re.fullmatch("[0-9a-f]{40}", ref), "版本号无效 / Invalid revision")
    tasks = []
    if not packs_only:
        app = client.json("/contents/downloads/catalog-v1.json?ref=" + ref)
        selected = check_app(app, channel)
        if starter:
            selected = check_file(app.get("starter"), "suishen-input-starter-arm64.apk")
            base = app["channels"]["daily"]
            require(all(selected.get(k) == base[k] for k in ("signer", "package", "versionCode"))
                    and selected.get("included") == list(PRESETS["recommended"])
                    and selected["size"] > base["size"] and selected["sha256"] != base["sha256"],
                    "新机包清单无效 / Incorrect starter metadata")
        destination = safe_folder(folder / channel)
        for previous in destination.iterdir():
            match = re.fullmatch(r"beta\.([0-9]{1,6})", previous.name)
            if match:
                plain(previous)
                require(int(match[1]) <= app["beta"], "本地已有更新版本 / Refusing to downgrade")
        assets = check_assets(client.json("/releases/tags/" + app["tag"]), app["tag"], [selected])
        tasks = [(destination / ("beta." + str(app["beta"])), *a) for a in assets]
    if packs:
        catalog = check_packs(client.json("/contents/downloads/packs-v1.json?ref=" + ref))
        tag = catalog["tag"]
        release = client.json("/releases/tags/" + tag)
        items = [catalog["assets"][p] for p in dict.fromkeys(packs)]
        tasks.extend((folder / "packs" / tag, *a) for a in check_assets(release, tag, items))
    return tasks


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jobs", type=int, choices=range(1, 7), default=4,
                        help="Concurrent transfers. Use 1 for a single connection without resume.")
    parser.add_argument("--channel", choices=CHANNELS, default="daily")
    parser.add_argument("--bundle", choices=PRESETS, default="keyboard")
    parser.add_argument("--pack", action="append", choices=PACKS, default=[])
    parser.add_argument("--output", type=Path, default=Path.home() / "Downloads" / "Suishen")
    parser.add_argument("--check", action="store_true", help="Check catalog and local files only")
    parser.add_argument("--menu", action="store_true")
    parser.add_argument("--packs-only", action="store_true", help="Only fetch the requested ZIPs")
    parser.add_argument("--starter", action="store_true", help="One daily APK with speech, mixed speech and grammar")
    args = parser.parse_args(argv)
    if args.menu and (args.packs_only or args.starter or args.channel != "daily" or args.bundle != "keyboard" or args.pack):
        parser.error("--menu cannot be combined with channel or pack choices")
    if args.menu:
        print("随身输入  ·  Suishen Input\n"
              "1  更新日用版，保留增强包  /  Update Daily\n"
              "2  新手机，一个 APK 带听写和长句  /  Set up a new phone\n"
              "3  只下载增强包  /  Packs only\n"
              "4  测试机，独立安装  /  Test phone\n"
              "5  日用版和单独的增强包  /  Daily with separate packs")
        choice = input("选择 / Choose [1]  ").strip() or "1"
        require(choice in ("1", "2", "3", "4", "5"), "请选择 1 到 5 / Choose 1 to 5")
        args.starter, args.packs_only = choice == "2", choice == "3"
        args.channel = "test" if choice == "4" else "daily"
        if choice in ("3", "4", "5"):
            if not args.packs_only:
                print("1  只更新键盘  /  Keyboard only")
            print("2  中文和混合听写  /  Speech and mixed speech\n"
                  "3  再加长句排序  /  Add sentence ranking\n"
                  "4  全部 8 项增强（约 1.72 GB）  /  All 8 packs (1.72 GB)\n"
                  "5  自选  /  Select packs")
            default = "3" if args.packs_only or choice == "5" else "1"
            option = input("选择 / Choose [" + default + "]  ").strip() or default
            if option == "5":
                titles = ("普通话 / Speech", "中英混说 / Mixed", "长句 / Sentences",
                          "英文联想 / English suggestions", "中文复核 / Mandarin review",
                          "数字复核 / Number review", "翻译 / Translation", "英文听写 / English dictation")
                for index, title in enumerate(titles, start=1):
                    print(f"{index}  {title}")
                numbers = input("输入编号，用空格隔开 / Enter numbers separated by spaces  ").replace(",", " ").replace("，", " ").split()
                require(numbers and all(n in tuple("12345678") for n in numbers), "请选择 1 到 8 / Choose 1 to 8")
                args.pack = [PACKS[int(n)-1] for n in numbers]
            else:
                require(option in (("2", "3", "4") if args.packs_only else ("1", "2", "3", "4")),
                        "请选择列表中的数字 / Pick a number from the list")
                args.bundle = tuple(PRESETS)[int(option) - 1]
    if args.packs_only and (args.starter or (args.bundle == "keyboard" and not args.pack)):
        parser.error("Choose --bundle or --pack when using --packs-only.")
    if args.starter and (args.channel != "daily" or args.bundle != "keyboard" or args.pack):
        parser.error("--starter is for a first daily install. Use it alone.")
    client = GitHub()
    operations = plan(client, args.channel, list(PRESETS[args.bundle]) + args.pack, args.output, args.starter, args.packs_only)
    missing = 0
    for index, (folder, entry, ident) in enumerate(operations, start=1):
        print(f"[{index}/{len(operations)}] ", end="", flush=True)
        if args.check:
            current = verified(safe_folder(folder) / entry["file"], entry)
            missing += int(not current)
            print("✓" if current else "待下载 / Available", entry["file"])
        else:
            get_file(client, folder, entry, ident, workers=args.jobs)
    print("\n" + str(operations[0][0]))
    if operations[-1][0] != operations[0][0]:
        print(str(operations[-1][0]))
    if not args.check and not args.packs_only:
        print("在手机上打开 APK，按系统提示安装。保留原应用。"
              " / Open the APK on Android and confirm installation. Keep your existing app.")
        if args.starter:
            print("首次打开，点「一键准备听写和长句」。以后只更新键盘。"
                  " / On first launch, choose Set up speech and sentences. Use keyboard-only for updates.")
    if not args.check and (args.pack or args.bundle != "keyboard"):
        print("保留 ZIP。在手机里点「本机增强 → 导入 ZIP」，一次选好。"
              " / Keep the ZIPs. Select them together under On-device features → Import ZIPs.")
    return 2 if missing else 0


if __name__ == "__main__":
    try:
        if hasattr(sys.stdout, "reconfigure") and not sys.stdout.isatty():
            sys.stdout.reconfigure(encoding="utf-8", errors="replace")
        sys.exit(main())
    except (Invalid, OSError, subprocess.TimeoutExpired, ValueError, KeyError, TypeError, AttributeError) as error:
        message = str(error) if isinstance(error, Invalid) else "下载中断，请重试 / Download interrupted. Please try again."
        print(message, file=sys.stderr)
        sys.exit(1)
    except (KeyboardInterrupt, EOFError):
        print("已取消 / Cancelled", file=sys.stderr)
        sys.exit(130)
