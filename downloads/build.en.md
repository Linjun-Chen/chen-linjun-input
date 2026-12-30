# Build and verify

[中文](build.md) · [Install the keyboard](daily.en.md) · [Licenses and sources](../NOTICE.md)

Run these commands from the project root. A short path is helpful. The release targets ARM64 phones running Android 8 or later. Start with the separate test package to protect daily input data.

## 1. Tools and source

- Git, Python 3.11, JDK 21, Android SDK Platform 37 and Build Tools 36.1.0. Set `JAVA_HOME` and `ANDROID_HOME`. The first build downloads Gradle and dependencies. Web checks also use Node.js 22 or later.
- Check out the tag for the [release](https://github.com/Linjun-Chen/chen-linjun-input/releases/latest). For release assets, compare each full digest against `SHA256SUMS.txt`. Use `Get-FileHash FILE -Algorithm SHA256` in PowerShell, `sha256sum FILE` on Linux or `shasum -a 256 FILE` on macOS.

```sh
git clone --branch mobile-v1.0.0-beta.537 --single-branch --depth 1 https://github.com/Linjun-Chen/chen-linjun-input.git
cd chen-linjun-input
python -B tools/verify_inputs.py .
python -B tools/test_get_input.py
python -B tools/build.py
```

If needed, replace `python` with `py -3.11` on Windows or `python3` elsewhere. The wrapper checks the listed inputs in [SOURCE.json](../SOURCE.json), runs unit tests and builds an isolated debug APK under `android/app/build/outputs/apk/`. It never installs or publishes.

To build the separate `chen-linjun-input-android-source.zip` release asset, verify and extract it. Keep the tools from the matching checkout. Run `python -B tools/build.py --source ../extracted` with `SOURCE.json` and `android/` directly inside that folder.

## 2. Build options

| Option | Purpose |
| --- | --- |
| `--target test` | Run the local unit tests only |
| `--offline` | Use an already populated Gradle dependency cache |
| `--workers 2` | Reduce concurrency on smaller computers |
| `--target preview` | Build an optimized test app with a local test signer |
| `--target daily` | Produce an unsigned daily APK |

Your signing key may differ from the downloaded build. Use a separate emulator or test device, and keep your original installation and data. No release keys are distributed.

The wrapper checks published snapshots. After modifying the code, run `sh ./gradlew -PisolatedPreview=true -PbuildABI=arm64-v8a :app:testDebugUnitTest :app:assembleDebug` inside `android/` instead. Use `.\gradlew.bat` in place of `sh ./gradlew` on Windows. Keep the published digests unchanged.

## 3. Exercise real pack imports

Save all eight [pack ZIPs](packs.en.md) with their original names under `../packs/` outside the repository. Put the matching starter APK one directory above the checkout. The generated TSV contains local paths. Keep it private and use a new name on every run.

```sh
python -B tools/verify_inputs.py . --packs ../packs --fixture ../packs.tsv
python -B tools/build.py --fixture ../packs.tsv --starter ../chen-linjun-input-starter-arm64.apk
```

For your own starter, use an unsigned daily APK, the three core ZIPs and the SDK’s `zipalign`. Substitute real tool and file paths.

```sh
python -B tools/bundle_starter.py ../unsigned.apk ../packs ../unsigned-starter.apk --zipalign /path/to/zipalign
```

Sign the output with your own Android key. Check the [individual licenses](../NOTICE.md) for voice, dictionaries and models. The [native source manifest](native-sources.json) maps the release attachment `chen-linjun-input-native-sources.tar.gz` to pinned upstream sources and submodules. The normal build uses verified prebuilt libraries.

## 4. Test the download site

```sh
node web/prepare.mjs --check
node web/test.mjs
```

These commands run locally. See [web](../web) for the site and [catalog-v1.json](catalog-v1.json) for file sizes and SHA-256 digests.
