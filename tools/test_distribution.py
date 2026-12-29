#!/usr/bin/env python3
# SPDX-License-Identifier: MIT
"""Offline consistency checks for visitor guides and update tools in this checkout."""
import json
from pathlib import Path
import re
import tempfile
import unittest
import zipfile
from html.parser import HTMLParser

import build_download_helper
import get_suishen as fetch
import verify_inputs


ROOT = Path(__file__).resolve().parents[1]
GUIDE = ROOT / "downloads"
BASE = "https://github.com/" + fetch.REPO + "/"
APK = BASE + "releases/latest/download/"
MODELS = BASE + "releases/download/"
APPS = {"suishen-input-arm64.apk", "suishen-input-test-arm64.apk", "suishen-input-starter-arm64.apk"}
FILES = APPS | {"version.json", "test-version.json", "suishen-android-source.zip",
                "suishen-download.zip", "SHA256SUMS.txt"}
LABELS = ("daily", "test", "updates", "packs", "assistant", "build")


class Offline(HTMLParser):
    def __init__(self):
        super().__init__()
        self.links = []

    def handle_starttag(self, tag, attrs):
        info = dict(attrs)
        if tag in ("script", "iframe", "form", "object", "embed", "link") or "src" in info:
            raise ValueError("Helper must open offline")
        if any(k.startswith("on") for k in info):
            raise ValueError("Unexpected event handler")
        if tag == "a":
            self.links.append(info["href"])


class Distribution(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.packs = fetch.check_packs(verify_inputs.index(GUIDE / "packs-v1.json"))
        cls.packurl = MODELS + cls.packs["tag"] + "/"
        cls.packed = {v["file"] for v in cls.packs["assets"].values()}

    def relative(self, doc, value):
        resolved = (doc.parent / value).resolve(strict=True)
        self.assertTrue(resolved.is_relative_to(ROOT))
        self.assertTrue(resolved.is_file() or resolved.name == "desktop")
        if resolved.is_file():
            self.assertIn(resolved.name, [p.name for p in resolved.parent.iterdir()])

    def test_channels_and_menu_labels_in_both_languages(self):
        # These labels match the strings in the released UnifiedSettingsActivity.
        for suffix, advanced, daily, test, checks, connect, setup in (
            ("", "高级", "下载最新日用版", "下载最新独立测试版", "自动检查新版本", "添加到 Obtainium", "一键准备听写和长句"),
            (".en", "Advanced", "Download daily update", "Download test update",
             "Automatic update checks", "Add to Obtainium", "Set up speech and sentences"),
        ):
            start = (ROOT / ("README" + suffix + ".md")).read_text("utf-8")
            def guide(page):
                return (GUIDE / (page + suffix + ".md")).read_text("utf-8")
            for page in (start, guide("daily")):
                self.assertIn(advanced + " → " + daily, page)
                self.assertIn(setup, page)
            self.assertIn(advanced + " → " + test, guide("test"))
            self.assertIn(advanced + " → " + checks, start)
            self.assertIn(" → ".join((advanced, checks, connect)), guide("updates"))

    def test_bilingual_files_cover_all_signed_artifacts(self):
        for suffix in ("", ".en"):
            docs = [ROOT / ("README" + suffix + ".md")]
            docs.extend(GUIDE / (slug + suffix + ".md") for slug in LABELS)
            apps, packs = set(), set()
            for doc in docs:
                links = re.findall(r"\]\(([^)]+)\)", doc.read_text("utf-8"))
                self.assertTrue(links)
                for link in links:
                    if link.startswith(APK):
                        apps.add(link[len(APK):])
                    elif link.startswith(self.packurl):
                        packs.add(link[len(self.packurl):])
                    elif not link.startswith("https://"):
                        self.relative(doc, link)
            self.assertEqual(apps, FILES)
            self.assertEqual(packs, self.packed | {"SHA256SUMS.txt"})

    def test_html_downloads_cover_both_channels_and_all_packs_without_background_requests(self):
        for name in ("Start.html", "Start.en.html"):
            doc = GUIDE / name
            parsed = Offline()
            parsed.feed(doc.read_text("utf-8"))
            parsed.close()
            self.assertEqual(len(set(parsed.links)), len(parsed.links))
            self.assertEqual({s[len(APK):] for s in parsed.links if s.startswith(APK)}, APPS | {"SHA256SUMS.txt"})
            self.assertEqual({s[len(self.packurl):] for s in parsed.links if s.startswith(self.packurl)}, self.packed)
            for link in parsed.links:
                if link.startswith(BASE + "blob/main/"):
                    self.relative(ROOT / "README.md", link.split("blob/main/")[1])
                elif not link.startswith(BASE):
                    self.relative(doc, link)

    def test_update_profile_matches_just_its_channel(self):
        for channel, (package, artifact, _) in fetch.CHANNELS.items():
            data, = verify_inputs.index(GUIDE / ("obtainium-" + channel + ".json"))
            self.assertEqual(data["id"], package)
            self.assertEqual(data["url"], BASE.rstrip("/"))
            self.assertIs(data["allowIdChange"], False)
            settings = json.loads(data["additionalSettings"])
            for setting in ("trackOnly", "includePrereleases", "includeDrafts", "invertAPKFilter"):
                self.assertIs(settings[setting], False)
            selected = {item for item in FILES | self.packed | {"not-" + artifact, artifact + ".bak"}
                        if re.search(settings["apkFilterRegEx"], item)}
            self.assertEqual(selected, {artifact})
            self.assertFalse(any(re.search(r"token|password|auth", k, re.I) for k in settings))
            for v in ("535", "999", "1000"):
                expected = "1.0.0-beta." + v
                self.assertEqual(re.search(settings["versionExtractionRegEx"], "mobile-v" + expected)[0], expected)

    def test_helper_rebuild_has_only_documented_files_and_executable_launchers(self):
        with tempfile.TemporaryDirectory() as tmp:
            a = Path(tmp) / "a.zip"
            b = Path(tmp) / "b.zip"
            self.assertEqual(build_download_helper.package(a), build_download_helper.package(b))
            with zipfile.ZipFile(a) as z:
                self.assertEqual(set(z.namelist()), {"README.txt", "Start.html", "Start.en.html",
                    "Suishen.cmd", "Suishen.command", "get_suishen.py", "LUCIDE.txt", "LICENSE.MIT"})
                self.assertEqual(z.getinfo("Suishen.command").external_attr >> 16, 0o100755)
                self.assertNotIn(b"\r", z.read("Suishen.command"))
                self.assertNotIn(b"\n", z.read("Suishen.cmd").replace(b"\r\n", b""))
            with self.assertRaises(FileExistsError):
                build_download_helper.package(a)

    def test_reject_paths_outside_download(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp).resolve()
            (root / "demo").write_text("demo", "utf8")
            self.assertEqual(verify_inputs.member(root, "demo"), root / "demo")
            for bad in ("../demo", "nested/../demo", "./demo", "/demo", "C:/demo", r"..\demo"):
                with self.assertRaises(ValueError):
                    verify_inputs.member(root, bad)

    def test_active_index_is_pinned_daily_test_and_starter(self):
        catalog = verify_inputs.index(GUIDE / "catalog-v1.json")
        for channel in fetch.CHANNELS:
            selected = fetch.check_app(catalog, channel)
            self.assertTrue(selected["blocks"])
        big = fetch.check_file(catalog["starter"], "suishen-input-starter-arm64.apk")
        self.assertEqual(big["included"], list(fetch.PRESETS["recommended"]))
        base = catalog["channels"]["daily"]
        for field in ("package", "versionCode", "signer"):
            self.assertEqual(big[field], base[field])
        self.assertGreater(big["size"], base["size"])


if __name__ == "__main__":
    unittest.main()
