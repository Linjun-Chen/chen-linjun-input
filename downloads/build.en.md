# Rebuild the mobile app

[Home](../README.en.md) · [简体中文](build.md) · [Android build inputs](https://github.com/example.invalid/archived-input/releases/latest/download/suishen-android-source.zip) · [SHA-256](https://github.com/example.invalid/archived-input/releases/latest/download/SHA256SUMS.txt)

Use the **suishen-android-source.zip attachment** from the same release as your APK. GitHub’s automatic Source code archive contains the guide repository. The mobile archive has `SOURCE.json` and the `android` project. It includes prebuilt native libraries and AARs. These instructions build the application from those inputs. Rebuilding each upstream binary from scratch is outside this recipe.

## Before you build

- Check the archive against the release checksums. Extract it into an empty folder. Use a short path on Windows.
- Check out the matching guide tag, e.g. `mobile-v1.0.0-beta.535`. From this checkout, run `python tools/verify_inputs.py /path/to/extracted` to verify the listed files. No credentials, signing keys, learning data or optional packs are included.
- Use JDK 21, Android SDK Platform 37 and Build Tools 36.1.0. Set `JAVA_HOME` and `ANDROID_HOME`. The project uses the Gradle 9.8.1 wrapper. The first build may need the network for dependencies. Target Android 36, minimum 26, ARM64. Use a clean build environment without signing configuration.

## Build from the extracted android directory

The example uses PowerShell. On macOS and Linux use `export NAME=value` for the environment variables and `./gradlew` in place of `.\gradlew.bat`.

```powershell
$env:CI_NAME='Suishen Input'
$env:BUILD_VERSION_NAME='1.0.0-beta.535'
$env:BUILD_GIT_REPO='https://github.com/example.invalid/archived-input'
$env:BUILD_COMMIT_HASH='N/A'
$env:BUILD_TIMESTAMP='1798574519062'
.\gradlew.bat --max-workers=3 --no-build-cache -Pkotlin.incremental=false -PbuildABI=arm64-v8a -PisolatedPreview=true :app:testDebugUnitTest :app:assembleDebug
.\gradlew.bat --max-workers=3 --no-build-cache -Pkotlin.incremental=false -PbuildABI=arm64-v8a :app:assembleRelease
```

Use the buildTimestamp value from SOURCE.json for this version. This keeps the build date in the diagnostic page fixed. A different toolchain or signing identity can still produce different bytes.

The first command runs local tests and builds `local.rime.unified.qa`. Keep `isolatedPreview=true` for Test. The second produces an unsigned Daily APK. Look under `app/build/outputs/apk/`. A locally signed package cannot update the distributed APK unless the signing identity matches. Keep your installed app and data.

## Optional offline checks

1. Use the [computer assistant](assistant.en.md) to get all eight ZIPs. From the guide checkout run `python tools/verify_inputs.py EXTRACTED --packs ZIP_FOLDER --fixture NEW_PRIVATE_TSV`. Use a new absolute TSV path outside both project folders. The TSV includes local file paths. Keep it private.
2. Set `SUISHEN_RELEASE_FIXTURE` to that TSV and, optionally, `SUISHEN_STARTER_FIXTURE` to the downloaded starter APK. In the extracted Android project run `.\gradlew.bat --max-workers=3 --no-build-cache -Pkotlin.incremental=false -PbuildABI=arm64-v8a -PisolatedPreview=true :app:testDebugUnitTest --rerun`. This exercises the app’s actual extraction checks for the eight packs and the three embedded ZIPs if supplied. No microphone or phone required.
3. For an unsigned starter, from the guide checkout run `python tools/bundle_starter.py UNSIGNED_APK ZIP_FOLDER NEW_OUTPUT.apk --zipalign ZIPALIGN_PATH`. The tool checks each core pack, appends three uncompressed ZIPs and aligns the APK. [Align before signing](https://developer.android.com/tools/zipalign). Verify the signed package with `apksigner verify --verbose --print-certs APP.apk`. Compare its certificate and the file SHA-256 with the matching [catalog](catalog-v1.json) for distributed builds.

## Scope and notices

The app uses GPL-3.0-or-later components. See `android/LICENSE`, `android/app/licenses`, `android/app/src/main/assets/licenses` and the notices in each model ZIP. Respect model-specific terms before redistribution. Build timestamps, signing identities and local tools can change APK bytes. Test builds use separate storage. Offline file tests do not measure actual microphone capture or update prompts on a particular phone.
