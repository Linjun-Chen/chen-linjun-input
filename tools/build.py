#!/usr/bin/env python3
# SPDX-License-Identifier: MIT
"""Build a verified Android source snapshot with predictable, public-facing metadata.

The default target runs app unit tests and builds an isolated debug APK. This
script never installs an app, opens a phone connection or publishes artifacts.
"""
import argparse
import os
from pathlib import Path
import subprocess
import sys

from verify_inputs import digest, expect, index, verify


def main():
    project = Path(__file__).resolve().parents[1]
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path, default=project, help="Root of checkout or extracted source ZIP")
    parser.add_argument("--target", choices=["debug", "test", "daily", "preview"], default="debug",
                        help="debug includes tests, test runs tests only, daily emits an unsigned APK, preview builds an optimized test APK")
    parser.add_argument("--offline", action="store_true", help="Use a populated Gradle dependency cache")
    parser.add_argument("--fixture", type=Path, help="Optional pack TSV made by verify_inputs.py")
    parser.add_argument("--starter", type=Path, help="Optional original full installer for the real import tests")
    parser.add_argument("--workers", type=int, default=3)
    args = parser.parse_args()
    expect(1 <= args.workers <= 64, "Use between 1 and 64 workers")
    base = args.source.resolve(strict=True)
    catalog = index(project / "downloads/catalog-v1.json")
    source = verify(base, catalog)
    android = base / "android"
    version = source["versionName"]
    print("Verified", len(source["files"]), "Android inputs for", version, flush=True)
    # Avoid using the builder's configured Git identity or origin as app metadata.
    env = dict(os.environ, CI_NAME="Chen Linjun Input", BUILD_VERSION_NAME=version,
               BUILD_GIT_REPO="https://github.com/Linjun-Chen/chen-linjun-input",
               BUILD_COMMIT_HASH="N/A", BUILD_ABI="arm64-v8a")
    for name in ("SUISHEN_RELEASE_FIXTURE", "SUISHEN_STARTER_FIXTURE"):
        env.pop(name, None)
    # An explicit, absent file suppresses implicit lookup of release signing properties.
    disabled = android / ".no-release-signing"
    expect(not disabled.exists() and not disabled.is_symlink(), "Expected the signing placeholder to be absent")
    env["KEYSTORE_PROPERTIES"] = str(disabled)
    if args.fixture:
        expect(args.target in ("debug", "test"), "Import fixtures apply to test runs only")
        fixture = args.fixture.resolve(strict=True)
        expect(fixture.is_file() and not fixture.is_relative_to(base) and not fixture.is_relative_to(project),
               "Keep the generated TSV outside your checkout")
        env["SUISHEN_RELEASE_FIXTURE"] = str(fixture)
    if args.starter:
        expect(args.fixture and digest(args.starter) == catalog["starter"]["sha256"],
               "Use --fixture and the matching starter APK")
        env["SUISHEN_STARTER_FIXTURE"] = str(args.starter.resolve(strict=True))
    tasks = {
        "test": ["-PisolatedPreview=true", ":app:testDebugUnitTest", "--rerun"],
        "debug": ["-PisolatedPreview=true", ":app:testDebugUnitTest", "--rerun", ":app:assembleDebug"],
        "daily": ["-PpublicTestChannel=false", ":app:assembleRelease"],
        "preview": ["-PpublicTestChannel=true", ":app:assembleRelease"],
    }
    command = ["gradlew.bat"] if os.name == "nt" else ["sh", "./gradlew"]
    if os.name == "nt":
        command[0] = str(android / "gradlew.bat")
    command.extend(["--console=plain", f"--max-workers={args.workers}", "-PbuildABI=arm64-v8a"])
    if args.offline:
        command.append("--offline")
    subprocess.run(command + tasks[args.target], cwd=android, env=env, check=True)


if __name__ == "__main__":
    try:
        main()
    except (KeyError, ValueError, OSError, subprocess.CalledProcessError) as error:
        sys.exit("Build stopped: " + str(error))

