# Download from a computer

[Home](../README.en.md) · [简体中文](assistant.md) · **[Get the download assistant ZIP](https://github.com/example.invalid/archived-input/releases/latest/download/suishen-download.zip)**

For a single install on your phone, grab the [starter APK](https://github.com/example.invalid/archived-input/releases/latest/download/suishen-input-starter-arm64.apk) or [Daily update](https://github.com/example.invalid/archived-input/releases/latest/download/suishen-input-arm64.apk). Use this assistant for several files or if your connection often drops.

**No Python?** Extract the assistant ZIP and open `Start.en.html` in your browser. It has direct links for the latest APKs and all packs. Only the command-line assistant checks and resumes your downloads.

## First use

1. Install [Python 3.9 or later](https://www.python.org/downloads/) and [GitHub CLI](https://cli.github.com/). In a terminal, run `gh auth login --hostname github.com --web` and sign in through the browser with access to this private repository. Skip this if you already use GitHub CLI with the correct account. Let GitHub CLI handle your credentials. Keep passwords and tokens out of the script.
2. Extract the **assistant ZIP** and keep the files together. On Windows double-click `Suishen.cmd`. On macOS and Linux run `sh Suishen.command` from a terminal in the extracted folder.
3. Choose a number and press Enter. The assistant prints the destination folders when done. The default is `Downloads/Suishen` under your home folder.

| Choice | Use case | Result |
| --- | --- | --- |
| **1** or Enter | Already installed | Small Daily APK |
| **2** | New phone | One APK with speech and sentence ranking |
| **3** | Additional features | A preset or your own selection of ZIPs. Separate numbers with spaces or commas |
| **4** | Separate test device | Test APK with optional ZIPs |
| **5** | Store app and packs separately | Daily APK with optional ZIPs |

Copy the files to the phone. Open the APK and confirm installation or update. With the starter APK, tap **Set up speech and sentences**. Keep separate [pack ZIPs](packs.en.md) intact and select them together under **On-device features → Import ZIPs**. The assistant has no phone, installer or keyboard data access.

## Next time

Run the same assistant again. It reads the current version and file list, checks GitHub asset sizes and SHA-256 values and skips verified files. After an interruption, choose the same folder and option to reuse verified chunks. Allow free space of about twice the largest single file during download. The assistant stops if a newer version exists in the same channel folder.

## Optional commands

In the extracted folder, use the following commands. On Windows replace `python3` with `py -3`.

```sh
python3 -I -B -X utf8 get_suishen.py --check
python3 -I -B -X utf8 get_suishen.py --starter
python3 -I -B -X utf8 get_suishen.py --channel test --bundle recommended
python3 -I -B -X utf8 get_suishen.py --packs-only --pack grammar --pack english-next
python3 -I -B -X utf8 get_suishen.py --packs-only --bundle all
```

`--check` only checks local files against the release. Exit code 0 means all files match, 2 means a download is available and 1 indicates an error. Use `--output` to change folders. Use `--jobs 1` for a single whole-file download if your connection blocks ranged requests. For access errors, check that you can [open the repository](https://github.com/example.invalid/archived-input/) with the same account. Keep any `.previous-` backup until you have verified the replacement.

[Review the script](../tools/get_suishen.py) · [Release checksums](https://github.com/example.invalid/archived-input/releases/latest/download/SHA256SUMS.txt) · [Automatic checks on Android](updates.en.md)
