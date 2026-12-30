# SPDX-License-Identifier: MIT
"""Run with python tools/test_get_input.py. Offline, no devices, no audio."""
import hashlib
from io import BytesIO
import json
import os
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import get_input as app


def digest(x):
    return hashlib.sha256(x).hexdigest()


URL = "https://github.com/" + app.PROJECT + "/releases/download/v1/mock.apk"
DATA = b"first...second..third...tail"
ITEM = {"file": "mock.apk", "size": len(DATA), "sha256": digest(DATA),
        "blocks": [digest(DATA[i:i+8]) for i in range(0, len(DATA), 8)]}


class Source(BytesIO):
    def __init__(self, data=DATA, at=0, status=200):
        super().__init__(data)
        self.status = status
        self.headers = {"Content-Length": str(len(DATA) - at)}
        if status == 206:
            self.headers["Content-Range"] = f"bytes {at}-{len(DATA)-1}/{len(DATA)}"

    def geturl(self):
        return URL

    def read(self, n):
        return super().read(min(3, n))


class Download(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.dir = Path(self.temp.name)
        self.target = self.dir / ITEM["file"]
        self.part = self.dir / (ITEM["file"] + "." + ITEM["sha256"][:16] + ".part")
        self.at = []
        self.progress = []
        for m in (patch.object(app, "BLOCK", 8), patch.object(app.time, "sleep"), patch.object(app, "fetch", self.fetch)):
            m.start()
            self.addCleanup(m.stop)

    def fetch(self, url, start):
        self.assertEqual(url, URL)
        self.at.append(start)
        return Source(DATA[start:], start, 206) if start else Source()

    def get(self):
        return app.download(URL, ITEM, self.dir, lambda n, total: self.progress.append(n))

    def test_full_and_reuse(self):
        self.assertEqual(self.get(), self.target)
        self.assertEqual(self.target.read_bytes(), DATA)
        self.assertFalse(self.part.exists())
        self.get()
        self.assertEqual(self.at, [0])
        self.assertEqual(self.progress, [0, 8, 16, 24, len(DATA)])

    def test_manual_pause_reuse(self):
        def pause(n, total):
            if n == 16:
                raise KeyboardInterrupt()
        with self.assertRaises(KeyboardInterrupt):
            app.download(URL, ITEM, self.dir, pause)
        self.assertFalse(self.target.exists())
        self.assertEqual(self.part.read_bytes(), DATA[:16])
        self.get()
        self.assertEqual(self.at, [0, 16])
        self.assertEqual(self.target.read_bytes(), DATA)

    def test_recover_stream(self):
        with patch.object(app, "fetch", side_effect=[Source(DATA[:15]), Source(DATA[8:], 8, 206)]) as http:
            self.get()
            self.assertEqual([call.args[1] for call in http.call_args_list], [0, 8])
        self.assertEqual(self.target.read_bytes(), DATA)

    def test_recover_torn_block(self):
        self.part.write_bytes(DATA[:13])
        self.get()
        self.assertEqual(self.at, [8])
        self.assertEqual(self.target.read_bytes(), DATA)

    def test_bad_torn_bytes_preserved(self):
        self.part.write_bytes(DATA[:8] + b"other")
        with self.assertRaises(app.Stop):
            self.get()
        self.assertEqual(self.part.read_bytes(), DATA[:8] + b"other")

    def test_repeated_prefix(self):
        self.part.write_bytes(DATA[:16])
        with patch.object(app, "fetch", return_value=Source()):
            self.get()
        self.assertEqual(self.target.read_bytes(), DATA)

    def test_offline_complete_part(self):
        self.part.write_bytes(DATA)
        self.get()
        self.assertEqual(self.at, [])
        self.assertEqual(self.target.read_bytes(), DATA)

    def test_corrupt_download(self):
        with patch.object(app, "fetch", return_value=Source(DATA[:16] + b"X" + DATA[17:])):
            with self.assertRaises(app.Stop):
                self.get()
        self.assertEqual(self.part.read_bytes(), DATA[:16])
        self.assertFalse(self.target.exists())

    def test_preserve_existing_target(self):
        self.target.write_bytes(b"A" * len(DATA))
        with self.assertRaises(app.Stop):
            self.get()
        self.assertFalse(self.part.exists())
        self.assertEqual(self.at, [])
        self.assertEqual(self.target.read_bytes(), b"A" * len(DATA))

    def test_preserve_destination_created_while_downloading(self):
        def late(n, total):
            if n == total:
                self.target.write_bytes(b"another program")
        with self.assertRaises(FileExistsError):
            app.download(URL, ITEM, self.dir, late)
        self.assertEqual(self.target.read_bytes(), b"another program")
        self.assertEqual(self.part.read_bytes(), DATA)

    def test_preserve_bad_partial(self):
        self.part.write_bytes(b"not my data")
        with self.assertRaises(app.Stop):
            self.get()
        self.assertEqual(self.at, [])
        self.assertEqual(self.part.read_bytes(), b"not my data")

    def test_stop_on_invalid_range_headers(self):
        self.part.write_bytes(DATA[:16])
        for name, value in (("Content-Range", "bytes 0-27/28"), ("Content-Length", "9"),
                            ("Content-Encoding", "gzip"), ("Content-Range", "bytes 16-27/500")):
            bad = Source(DATA[16:], 16, 206)
            bad.headers[name] = value
            with patch.object(app, "fetch", return_value=bad), self.assertRaises(app.Stop):
                self.get()
            self.assertEqual(self.part.read_bytes(), DATA[:16])

    def test_bounded_retry(self):
        with patch.object(app, "fetch", side_effect=TimeoutError()) as fetch:
            with self.assertRaises(TimeoutError):
                self.get()
            self.assertEqual(fetch.call_count, 5)
        self.assertFalse(self.target.exists())

    def test_final_digest_required(self):
        with self.assertRaises(app.Stop):
            app.download(URL, dict(ITEM, sha256="0"*64), self.dir, lambda *args: None)
        self.assertFalse(self.target.exists())

    def test_hard_link_refused(self):
        self.target.with_suffix(".other").write_bytes(DATA[:8])
        os.link(self.target.with_suffix(".other"), self.part)
        with self.assertRaises(app.Stop):
            self.get()
        self.assertEqual(self.at, [])
        self.assertEqual(self.part.read_bytes(), DATA[:8])

    def test_busy_download_preserves_partial(self):
        self.part.write_bytes(DATA[:8])
        with self.part.open("r+b") as other:
            app.lock_partial(other)
            with self.assertRaises((app.Stop, OSError)):
                self.get()
        self.assertEqual(self.at, [])
        self.assertEqual(self.part.read_bytes(), DATA[:8])

    def test_shifted_partial_after_final_check(self):
        verify = app.verify
        def swap(path, item):
            verify(path, item)
            path.rename(self.dir / "backup")
            path.write_bytes(b"replace")
        with patch.object(app, "verify", side_effect=swap), self.assertRaises(app.Stop):
            self.get()
        self.assertFalse(self.target.exists())
        self.assertEqual((self.dir / "backup").read_bytes(), DATA)

    def test_urls(self):
        for host in app.HOSTS:
            app.check_url("https://" + host + "/file")
        for bad in ("http://github.com", "https://github.com.invalid", "https://github.com:80/",
                    "https://github.com" + "@invalid.test/", "file:///file", "https://github.com/#fragment"):
            with self.assertRaises(app.Stop):
                app.check_url(bad)


class Catalog(unittest.TestCase):
    def test_portable_copy_ignores_other_folder(self):
        folder = Path(__file__).resolve().parents[1] / "downloads"
        good = (folder / "catalog-v1.json").read_bytes()
        with tempfile.TemporaryDirectory() as root:
            other = Path(root) / "downloads"
            other.mkdir()
            (other / "catalog-v1.json").write_text("{}", encoding="utf8")
            with patch.object(app, "__file__", str(other / "get_input.py")), patch.object(app.time, "sleep"):
                class Reply(BytesIO):
                    status = 200
                    def geturl(self):
                        return "https://raw.githubusercontent.com/sample"
                with patch.object(app, "fetch", side_effect=[Reply(b"partial"), Reply(good)]) as f:
                    url, item = app.metadata("daily")
                self.assertIn(app.TAG, url)
                self.assertEqual(item["file"], "chen-linjun-input-arm64.apk")
                self.assertEqual(f.call_count, 2)
                with patch.object(app, "fetch", side_effect=[Reply(b"wrong") for _ in range(4)]):
                    with self.assertRaises(app.Stop):
                        app.metadata("daily")

    def test_unknown_locale(self):
        with patch.object(app.locale, "getlocale", side_effect=ValueError):
            self.assertFalse(app.chinese_locale())

    def test_every_choice_matches_pinned_index(self):
        folder = Path(__file__).resolve().parents[1] / "downloads"
        for file, expected in app.PINS.items():
            self.assertEqual(digest((folder / file).read_bytes()), expected)
        with patch.object(app, "fetch", side_effect=AssertionError("No network")):
            names = set()
            for key in (*app.APKS, *app.PACKS):
                url, item = app.metadata(key)
                self.assertTrue(url.startswith("https://github.com/" + app.PROJECT + "/releases/download/"))
                self.assertTrue(url.endswith("/" + item["file"]))
                names.add(item["file"])
            self.assertEqual(len(names), 11)

    def test_reject_unexpected_index(self):
        with patch.object(app, "PINS", {"catalog-v1.json": digest(json.dumps({}).encode())}):
            with self.assertRaises(app.Stop):
                app.metadata("daily")


if __name__ == "__main__":
    unittest.main()

