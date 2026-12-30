# Resume an interrupted download

[中文](resume.md) · [Download on Android](https://chenlinjun.com/input/?lang=en) · [Offline packs](packs.en.md)

Try Resume in your browser first. If large files keep restarting, you can download on a computer and copy the file over USB. **This tool only downloads and verifies files. It never connects to your phone or runs an installer.**

## Get the right file

1. Save [the download tool](https://github.com/Linjun-Chen/chen-linjun-input/releases/latest/download/get_input.py) in an empty folder. It needs Python 3.9 or newer and uses only the standard library. You can [review the script](../tools/get_input.py).
2. Open a terminal in this folder. For a first install, run the command below. On macOS or Linux, use `python3` if needed.

   ```sh
   python get_input.py starter --lang en
   ```

3. Wait for **Verified**, then copy the APK to your phone and open it. If you already have the daily edition, use `daily` and install the update over the existing app to keep your data.

| What you want | Value in place of `starter` |
| --- | --- |
| Full first install with three offline packs | `starter` |
| Smaller daily update or just typing | `daily` |
| Test edition with separate learning and sync disabled | `test` |
| An individual pack | Try `speech`, `grammar` or `mixed-speech`. Run `python get_input.py --help` for all options. Import the intact ZIP under **Keyboard → On-device features → Offline packs → Import ZIPs**. |

## Pick up where you stopped

- Retries are automatic. Press `Ctrl+C` to pause. Run **the same command with the same script in the same folder** to check the saved blocks and resume. Keep the `.part` file.
- Only this tool's partial files are supported. If the server ignores the range request, earlier bytes may need to be downloaded again.
- If a file with the same name fails verification, it stays untouched. Use an empty folder. Never rename or install a `.part` file.
- The script uses public GitHub downloads and checks the SHA-256 of each block and the complete file. Each script is pinned to its release. When upgrading, use a fresh copy of the script in an empty folder.

[Updates](updates.en.md) · [Install help](daily.en.md) · [Privacy](privacy.en.md)
