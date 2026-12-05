#!/usr/bin/env python3
"""Transfer validated Rime snapshots between a local sync folder and Drive."""

import argparse
from dataclasses import dataclass
from hashlib import sha256
import math
import os
from pathlib import Path
import re
import tempfile


FILES = {"rime_ice": "电脑-中文.rimesnap", "personal_english": "电脑-英文.rimesnap"}
SEED = "android-setup-empty"
LIMIT = 24 * 1024 * 1024
ENVELOPE_LIMIT = LIMIT + 100
IDENTITY = r"[A-Za-z0-9_-]{1,80}"
RECORD = re.compile(r"c=(-?[0-9]+) d=([0-9.+eE-]+) t=([0-9]+)")


@dataclass(frozen=True)
class Snapshot:
    data: bytes
    owner: str
    tick: int
    counts: dict[tuple[str, str], int]


def snapshot(path, db, *, native=False):
    with path.open("rb") as stream:
        data = stream.read(LIMIT + 1)
    if len(data) > LIMIT:
        raise ValueError(f"词频超过传输大小限制　{db}")
    return parse_snapshot(data, db, native=native)


def parse_snapshot(data, db, *, native=False):
    content = data.decode("utf-8-sig")
    if not content.startswith("# Rime user dictionary") or not content.endswith("\n"):
        raise ValueError(f"词频数据还未写完　{db}")
    meta = {}
    rows = []
    for line in content.splitlines():
        if line.startswith("#@/"):
            key, tab, value = line[3:].partition("\t")
            if not tab or key in meta:
                raise ValueError(f"词频头信息不完整　{db}")
            meta[key] = value
        elif line and not line.startswith("#"):
            rows.append(line.split("\t"))
    owner = meta.get("user_id", "")
    initial = native and "tick" not in meta
    tick_value = "0" if initial else meta.get("tick", "")
    if (meta.get("db_name") != db or meta.get("db_type") != "userdb"
            or not re.fullmatch(IDENTITY, owner) or not re.fullmatch(r"[0-9]{1,19}", tick_value)):
        raise ValueError(f"词频字典、设备或计数无效　{db}")
    tick = int(tick_value)
    if tick > 2**63 - 1 or (owner == SEED and (tick or rows)):
        raise ValueError(f"词频占位文件或计数无效　{db}")
    counts = {}
    for fields in rows:
        if len(fields) != 3 or not fields[0].strip() or not fields[1].strip():
            raise ValueError(f"词频记录不完整　{db}")
        key = (fields[0].rstrip(" "), fields[1])
        record = RECORD.fullmatch(fields[2])
        if not record or key in counts:
            raise ValueError(f"词频记录格式无效或重复　{db}")
        count, weight, updated = int(record[1]), float(record[2]), int(record[3])
        if not -2**31 < count < 2**31 or not math.isfinite(weight) or weight < 0 or updated > tick:
            raise ValueError(f"词频记录的次数、权重或版本无效　{db}")
        counts[key] = count
    if initial:
        header, newline, rest = data.partition(b"\n")
        data = header + newline + b"#@/tick\t0\n" + rest
    return Snapshot(data, owner, tick, counts)


def filename(db):
    return db + ".userdb.txt"


def checksum_header(data):
    return f"RIME-SNAPSHOT-SHA256 {sha256(data).hexdigest()}".encode("ascii")


def desktop_publications(exchange, local, desktop_id):
    pending = {}
    for db, recipient in FILES.items():
        source = snapshot(local / desktop_id / filename(db), db, native=True)
        if source.owner != desktop_id:
            raise ValueError(f"桌面快照与指定设备不一致　{db}")
        target = exchange / recipient
        payload = checksum_header(source.data) + b"\n" + source.data
        try:
            with target.open("rb") as stream:
                previous = stream.read(ENVELOPE_LIMIT)
        except FileNotFoundError:
            previous = None
        if previous == payload:
            continue
        if previous is not None:
            header, separator, data = previous.partition(b"\n")
            if not separator or len(data) > LIMIT or header != checksum_header(data):
                raise ValueError(f"交换目录中的电脑快照校验失败　{db}")
            published = parse_snapshot(data, db)
            if published.owner != desktop_id:
                raise ValueError(f"交换目录属于另一台电脑　{db}")
            if published.tick > source.tick:
                raise ValueError(f"电脑本地快照落后，请先重新生成　{db}")
        pending[target] = previous, payload
    return pending


def publish_payloads(pending):
    for target, (previous, payload) in pending.items():
        # Existing cloud document IDs retain Android's persistable URI grants.
        with target.open("x+b" if previous is None else "r+b") as stream:
            if previous is not None and stream.read(ENVELOPE_LIMIT) != previous:
                raise OSError(f"电脑快照在同步期间更新，请重试　{target.name}")
            stream.seek(0)
            stream.write(payload)
            stream.truncate()
            stream.flush()
        with target.open("rb") as check:
            if check.read(ENVELOPE_LIMIT) != payload:
                raise OSError("桌面词频写入后的回读不一致")
    return len(pending)


def publish(exchange, local, desktop_id):
    return publish_payloads(desktop_publications(exchange, local, desktop_id))


def initialize(exchange, local, desktop_id):
    exchange.mkdir(parents=True, exist_ok=True)
    changed = publish(exchange, local, desktop_id)
    for db in FILES:
        dest = exchange / filename(db)
        text = (f"# Rime user dictionary\n#@/db_name\t{db}\n#@/db_type\tuserdb\n"
                f"#@/tick\t0\n#@/user_id\t{SEED}\n")
        try:
            with dest.open("xb") as stream:
                stream.write(text.encode("utf-8"))
        except FileExistsError:
            snapshot(dest, db)
    return changed


def replace_local(dest, data):
    dest.parent.mkdir(parents=True, exist_ok=True)
    fd, staged = tempfile.mkstemp(prefix=".rime-next-", dir=dest.parent)
    try:
        with os.fdopen(fd, "wb") as stream:
            stream.write(data)
            stream.flush()
            os.fsync(stream.fileno())
        os.replace(staged, dest)
    finally:
        Path(staged).unlink(missing_ok=True)


def receive(exchange, local, desktop_id):
    exports = {db: snapshot(exchange / filename(db), db) for db in FILES}
    owners = {snap.owner for snap in exports.values()} - {SEED}
    if desktop_id in owners or len(owners) > 1:
        raise ValueError("交换目录选错，或两个手机快照的设备身份不同")
    updates = {}
    for db, incoming in exports.items():
        if incoming.owner == SEED:
            continue
        target = local / incoming.owner / filename(db)
        if target.exists():
            previous = snapshot(target, db)
            if previous.owner != incoming.owner or previous.tick > incoming.tick:
                raise ValueError(f"手机快照身份不一致或版本落后　{db}")
            if previous.data == incoming.data:
                continue
        updates[target] = incoming.data
    for dest, data in updates.items():
        replace_local(dest, data)
    return len(updates)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("operation", choices=("init", "receive", "publish", "sync"))
    parser.add_argument("--exchange", type=Path, required=True, help="Drive 的安卓手机词频目录")
    parser.add_argument("--local-sync", type=Path, required=True, help="桌面 Rime 的 sync_dir")
    parser.add_argument("--desktop-id", required=True)
    args = parser.parse_args()
    if not re.fullmatch(IDENTITY, args.desktop_id) or args.desktop_id == SEED:
        parser.error("请指定桌面 Rime 的 installation_id")
    try:
        if not args.local_sync.is_dir():
            raise ValueError("桌面 Rime 的同步目录不存在")
        if args.exchange.resolve() == args.local_sync.resolve():
            raise ValueError("词频交换目录和 Rime 本机同步目录需要分别指定")
        if args.operation == "sync":
            payloads = desktop_publications(args.exchange, args.local_sync, args.desktop_id)
            received = receive(args.exchange, args.local_sync, args.desktop_id)
            sent = publish_payloads(payloads)
            print(f"已核对，收到手机快照 {received} 份，写入电脑快照 {sent} 份")
            return
        operation = {"init": initialize, "receive": receive, "publish": publish}[args.operation]
        count = operation(args.exchange, args.local_sync, args.desktop_id)
        print(f"已核对，写入更新 {count} 份")
    except (OSError, ValueError) as error:
        parser.exit(1, f"同步失败　{error}\n")


if __name__ == "__main__":
    main()
