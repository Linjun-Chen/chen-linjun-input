#!/usr/bin/env python3
# SPDX-License-Identifier: MIT
"""Offline tests. Uses synthetic files and a local transport, no credentials or real installs."""
import contextlib
import copy
import hashlib
import io
import json
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest import mock

import get_suishen as fetch


def digest(data):
    return hashlib.sha256(data).hexdigest()


def item(name, data):
    return {"file": name, "size": len(data), "sha256": digest(data),
            "blocks": [digest(data[i:i + fetch.BLOCK]) for i in range(0, len(data), fetch.BLOCK)]}


class Fixture:
    SHA = "a2" * 20

    def __init__(self):
        self.blocks = []
        self.blobs = {}
        self.routes = []
        self.app = {"schema": 1, "beta": 534, "tag": "mobile-v1.0.0-beta.534", "channels": {}}
        self.packs = {"schema": 1, "tag": "packs-2026-12-v1", "assets": {}}
        self.releases = {}
        self.error = None
        for key, (package, filename, signer) in fetch.CHANNELS.items():
            self.app["channels"][key] = dict(self.add(self.app, filename), package=package,
                                              signer=signer, versionCode=10534)
        for key in fetch.PACKS:
            self.packs["assets"][key] = self.add(self.packs, f"suishen-{key}-v1.zip")

    def add(self, catalog, filename):
        tag = catalog["tag"]
        release = self.releases.setdefault(tag, {"tag_name": tag, "draft": False,
            "prerelease": tag.startswith("packs-"), "assets": []})
        data = b"demo " + filename.encode("ascii")
        ident = 1 + len(self.blobs)
        self.blobs[ident] = data
        release["assets"].append(dict(id=ident, name=filename, size=len(data), state="uploaded",
                                       digest="sha256:" + digest(data)))
        return item(filename, data)

    def json(self, route):
        self.routes.append(route)
        if route == "/git/ref/heads/main":
            return {"object": {"sha": self.SHA}}
        if route == "/contents/downloads/catalog-v1.json?ref=" + self.SHA:
            return self.app
        if route == "/contents/downloads/packs-v1.json?ref=" + self.SHA:
            return self.packs
        if route.startswith("/releases/tags/"):
            return self.releases[route.split("/")[-1]]
        raise AssertionError(route)

    def part(self, ident, start, end, out):
        self.blocks.append((ident, start, end))
        if start == self.error:
            raise subprocess.TimeoutExpired(["fake"], 1)
        out.write(self.blobs[ident][start:end + 1])

    def download(self, ident, out):
        self.blocks.append((ident, -1, -1))
        out.write(self.blobs[ident])


class DownloadTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.base = Path(tmp.name).resolve()
        block = mock.patch.object(fetch, "BLOCK", 9)
        block.start()
        self.addCleanup(block.stop)
        self.client = Fixture()
        self.app = self.client.app
        self.packs = self.client.packs
        self.item = self.app["channels"]["daily"]

    def get(self, workers=3):
        return fetch.get_file(self.client, self.base, self.item, 1, lambda _: None, workers=workers)

    def plan(self, channel="daily", packs=()):
        return fetch.plan(self.client, channel, packs, self.base)

    def test_one_commit_correct_channels_deduplicated_packs(self):
        for name in fetch.CHANNELS:
            self.client.routes.clear()
            plan = self.plan(name, list(fetch.PACKS) * 2)
            self.assertEqual(len(plan), 9)
            self.assertEqual(plan[0][0], self.base / name / "beta.534")
            self.assertEqual(plan[0][1]["package"], fetch.CHANNELS[name][0])
            self.assertEqual(plan[0][1]["file"], fetch.CHANNELS[name][1])
            self.assertEqual(self.client.routes.count("/git/ref/heads/main"), 1)
            for folder, _, ident in plan[1:]:
                self.assertEqual(folder, self.base / "packs" / self.packs["tag"])
                self.assertGreater(ident, 2)

    def test_do_not_use_application_url_or_branch_from_catalog(self):
        self.app["tag"] = "/other-project"
        with self.assertRaises(fetch.Invalid):
            self.plan()
        self.assertEqual(len(self.client.routes), 2)

    def test_bad_catalog_fields(self):
        for key, value in (("file", "../x.apk"), ("sha256", "xyz"), ("sha256", int("1" * 64)),
                           ("package", "local.rime.unified.qa"), ("signer", "0" * 64),
                           ("versionCode", 10530), ("size", 2**31), ("size", True),
                           ("blocks", []), ("blocks", [None])):
            bad = copy.deepcopy(self.app)
            bad["channels"]["daily"][key] = value
            with self.subTest(key=key, value=value), self.assertRaises(fetch.Invalid):
                fetch.check_app(bad, "daily")

    def test_reject_same_size_wrong_channel(self):
        self.app["channels"]["daily"], self.app["channels"]["test"] = (
            self.app["channels"]["test"], self.app["channels"]["daily"])
        with self.assertRaises(fetch.Invalid):
            self.plan()

    def test_refuse_rollback_within_channel(self):
        (self.base / "test/beta.536").mkdir(parents=True)
        self.assertEqual(len(self.plan()), 1)
        with self.assertRaises(fetch.Invalid):
            self.plan("test")

    def test_unknown_channel_or_pack_is_not_a_route(self):
        for channel, keys in [("nightly", []), ("daily", ["../../"]), ("test", ["beta.534"])]:
            with self.assertRaises(fetch.Invalid):
                self.plan(channel, keys)
        self.assertEqual(self.client.routes, [])

    def test_reject_drafts_prereleases_wrong_digest_duplicates(self):
        original = self.client.releases[self.app["tag"]]
        for changes in ({"draft": True}, {"prerelease": True}, {"tag_name": "x"},
                        {"assets": []}, {"assets": original["assets"] * 2},
                        {"assets": [dict(original["assets"][0], digest="sha256:" + "0" * 64)]}):
            with self.assertRaises(fetch.Invalid):
                fetch.check_assets(dict(original, **changes), self.app["tag"], [self.item])

    def test_credential_and_visibility_guard(self):
        for bad in ({"id": 1}, {"full_name": "example/fake"}, {"private": False}):
            record = dict(id=fetch.REPO_ID, full_name=fetch.REPO, private=True)
            record.update(bad)
            with mock.patch.object(fetch.shutil, "which", return_value=str(self.base / "gh")), \
                    mock.patch.object(fetch.GitHub, "json", return_value=record), self.assertRaises(fetch.Invalid):
                fetch.GitHub()

    def test_transport_error_and_signed_urls_do_not_leak(self):
        process = subprocess.CompletedProcess(["fake"], 1, stderr=b"https://example.invalid/?secret")
        cli = object.__new__(fetch.GitHub)
        cli.exe = "gh"
        with mock.patch.object(subprocess, "run", return_value=process) as run, self.assertRaises(fetch.Invalid) as err:
            cli.part(42, 0, 8, io.BytesIO())
        self.assertNotIn("secret", str(err.exception))
        self.assertIn("Range: bytes=0-8", run.call_args.args[0])
        self.assertIn("repos/" + fetch.REPO + "/releases/assets/42", run.call_args.args[0])

    def test_readback_and_repeat_without_network(self):
        self.assertEqual(self.get(), "downloaded")
        self.assertEqual((self.base / self.item["file"]).read_bytes(), self.client.blobs[1])
        self.client.blocks.clear()
        self.assertEqual(self.get(), "current")
        self.assertEqual(self.client.blocks, [])
        self.assertEqual(len(list(self.base.iterdir())), 1)

    def test_timeout_keeps_confirmed_blocks_and_resumes(self):
        self.client.error = fetch.BLOCK
        with self.assertRaises(subprocess.TimeoutExpired):
            self.get()
        self.assertFalse((self.base / self.item["file"]).exists())
        cached = list(self.base.glob(".parts-*/*.part"))
        self.assertTrue(cached)
        self.assertFalse(list(self.base.glob(".suishen-*")))
        self.client.blocks.clear()
        self.client.error = None
        self.assertEqual(self.get(), "downloaded")
        self.assertEqual(len(cached) + len(self.client.blocks), len(self.item["blocks"]))

    def test_poisoned_cache_is_replaced(self):
        path = self.base / (".parts-" + self.item["sha256"]) / "0000.part"
        path.parent.mkdir()
        path.write_bytes(b"!" * 9)
        self.assertEqual(self.get(), "downloaded")
        self.assertIn((1, 0, 8), self.client.blocks)
        self.assertFalse(path.parent.exists())

    def test_same_length_corruption_never_replaces_a_saved_copy(self):
        path = self.base / self.item["file"]
        path.write_bytes(b"old")
        self.client.blobs[1] = b"X" * self.item["size"]
        for jobs in (1, 3):
            with self.assertRaises(fetch.Invalid):
                self.get(jobs)
            self.assertEqual(path.read_bytes(), b"old")
            self.assertFalse(list(self.base.glob("*.previous-*")))

    def test_failed_rename_restores_original(self):
        path = self.base / self.item["file"]
        path.write_bytes(b"old")
        with mock.patch.object(fetch.os, "replace", side_effect=OSError), self.assertRaises(OSError):
            self.get(1)
        self.assertEqual(path.read_bytes(), b"old")
        self.assertEqual(len(list(self.base.iterdir())), 1)

    def test_preserve_saved_copy_after_success(self):
        path = self.base / self.item["file"]
        path.write_bytes(b"old")
        self.assertEqual(self.get(1), "downloaded")
        backup, = self.base.glob("*.previous-*")
        self.assertEqual(backup.read_bytes(), b"old")
        self.assertEqual(self.client.blocks, [(1, -1, -1)])

    def test_reject_download_through_preexisting_link(self):
        path = self.base / self.item["file"]
        try:
            path.symlink_to(self.base / "elsewhere")
        except (NotImplementedError, OSError):
            fake = mock.Mock(st_mode=0, st_file_attributes=0x400)
            with mock.patch.object(Path, "lstat", return_value=fake), self.assertRaises(fetch.Invalid):
                fetch.plain(path)
            return
        with self.assertRaises(fetch.Invalid):
            self.get()

    def test_insufficient_space_before_transfer(self):
        with mock.patch.object(fetch.shutil, "disk_usage", return_value=mock.Mock(free=12)), self.assertRaises(fetch.Invalid):
            self.get()
        self.assertFalse(self.client.blocks)

    def starter(self):
        target = self.client.add(self.app, "suishen-input-starter-arm64.apk")
        self.app["starter"] = dict(target, package=self.item["package"], versionCode=self.item["versionCode"],
                                   signer=self.item["signer"], included=list(fetch.PRESETS["recommended"]))

    def test_single_apk_for_first_install_and_small_updates_afterwards(self):
        self.starter()
        setup, = fetch.plan(self.client, "daily", [], self.base, True)
        update, = self.plan()
        self.assertEqual(setup[0], update[0])
        self.assertNotEqual(setup[1]["file"], update[1]["file"])
        self.assertLess(update[1]["size"], setup[1]["size"])

    def test_no_starter_for_test_channel_or_old_version(self):
        with self.assertRaises(fetch.Invalid):
            fetch.plan(self.client, "daily", [], self.base, True)
        self.starter()
        for app, packs in [("test", []), ("daily", ["grammar"])]:
            with self.assertRaises(fetch.Invalid):
                fetch.plan(self.client, app, packs, self.base, True)
        for k, v in [("package", "local.rime.unified.qa"), ("signer", "f" * 64), ("versionCode", 1),
                     ("included", ["grammar"]), ("file", "../bad.apk")]:
            with mock.patch.dict(self.app["starter"], {k: v}), self.assertRaises(fetch.Invalid):
                fetch.plan(self.client, "daily", [], self.base, True)

    def test_default_shortcut_fetches_daily_and_no_packs(self):
        with mock.patch.object(fetch, "GitHub", return_value=self.client), \
                contextlib.redirect_stdout(io.StringIO()), mock.patch("builtins.input", side_effect=[""]):
            self.assertEqual(fetch.main(["--menu", "--output", str(self.base)]), 0)
        self.assertEqual([p.name for p in self.base.rglob("*.apk")], ["suishen-input-arm64.apk"])
        self.assertFalse((self.base / "packs").exists())

    def test_packs_skip_the_application_entirely(self):
        with mock.patch.object(fetch, "GitHub", return_value=self.client), \
                contextlib.redirect_stdout(io.StringIO()), mock.patch("builtins.input", side_effect=["3","5","2，4 2,8"]):
            self.assertEqual(fetch.main(["--menu", "--output", str(self.base)]), 0)
            self.assertEqual(fetch.main(["--packs-only", "--pack", "mixed-speech", "--check",
                                        "--output", str(self.base)]), 0)
        self.assertFalse(any("catalog-v1" in route or "mobile-" in route for route in self.client.routes))
        self.assertEqual(set(p.name for p in self.base.rglob("*.zip")),
                         {"suishen-mixed-speech-v1.zip", "suishen-english-next-v1.zip",
                          "suishen-precision-english-v1.zip"})
        self.assertEqual(list(self.base.rglob("*.apk")), [])

    def test_no_implicit_apk_when_pack_selection_is_empty(self):
        for answers in [["3","1"], ["3","5",""], ["3","5","0"], ["3","5","12"], ["0"]]:
            with mock.patch.object(fetch, "GitHub") as cli, contextlib.redirect_stdout(io.StringIO()), \
                   mock.patch("builtins.input", side_effect=answers), self.assertRaises(fetch.Invalid):
                fetch.main(["--menu", "--output", str(self.base)])
            cli.assert_not_called()

    def test_empty_packs_only_is_rejected_without_network(self):
        with self.assertRaises(fetch.Invalid):
            fetch.plan(self.client, "daily", [], self.base, False, True)
        self.assertFalse(self.client.routes)

    def test_starter_menu_gets_just_one_file(self):
        self.starter()
        args = ["--output", str(self.base)]
        with mock.patch.object(fetch, "GitHub", return_value=self.client), \
                contextlib.redirect_stdout(io.StringIO()), mock.patch("builtins.input", side_effect=["2"]):
            self.assertEqual(fetch.main(args + ["--menu"]), 0)
            self.assertEqual(fetch.main(args + ["--starter", "--check"]), 0)
        self.assertEqual([p.name for p in self.base.rglob("*.apk")], ["suishen-input-starter-arm64.apk"])
        self.assertEqual(list(self.base.rglob("*.zip")), [])

    def test_cli_menu_and_noop_check(self):
        base = ["--output", str(self.base)]
        with mock.patch.object(fetch, "GitHub", return_value=self.client), \
                contextlib.redirect_stdout(io.StringIO()), mock.patch("builtins.input", side_effect=["4","4"]):
            cmd = base + ["--channel", "test", "--bundle", "all", "--check"]
            self.assertEqual(fetch.main(cmd), 2)
            self.assertEqual(fetch.main(base + ["--menu"]), 0)
            self.assertEqual(fetch.main(cmd), 0)
        self.assertTrue((self.base / "test/beta.534/suishen-input-test-arm64.apk").is_file())
        self.assertFalse((self.base / "daily").exists())
        self.assertEqual(len(list(self.base.rglob("*.zip"))), len(fetch.PACKS))


if __name__ == "__main__":
    unittest.main()
