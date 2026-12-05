# Suishen Input

[简体中文](README.md) · English

Suishen Input is a Rime keyboard for Android. One APK includes Rime Ice Full Pinyin, Xiaohe Double Pinyin, English completion, numbers and symbols, clipboard, and editing tools.

**[Download the isolated beta.78 APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.78/suishen-input-test-beta78-arm64.apk)** · [Install and test](unified/BETA-78.md#english) · [Windows offline dictation preview](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.78/suishen-input-windows-beta78-preview.zip)

In English prediction mode, type `is happy and`, press space, then tap `healthy`. Find the toggle under **Typing → Predict the next English word**.

Type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, then press Space to insert `²`. Under **123**, use the formula keys or tap **Superscript** or **Subscript** for multi-digit input such as `2⁻¹²` or `a₁₂`. To dictate subscripts, fractions and negative powers, hold Space, speak, and choose **Format**. Review the proposed changes together before applying a formula or number suggestion. [Math input](unified/BETA-78.md#english) · [Windows offline dictation](desktop/DICTATION.md#english)

[Standard beta.27 APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.27/suishen-input-arm64.apk) · [Optional packs](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.27)

Digits can stay inside a mixed input such as 核对 SHA256 校验值. [Keystroke examples](unified/BETA-48.md#english)

The beta.40 preview added 23,500 entries for places, medicine, drug names, chemistry, and species. [Dictionary and test notes](unified/BETA-40.md#english)

The beta.28 source bundles additional idioms, proverbs, phrases, names, places and technical terms. Add your own phrases under **Sync → Dictionary and phrases → Custom phrases**. To prefill a phrase from a missed result, use **Advanced → Diagnostics and self-test**, run a test and tap **Add a phrase from missed cases**. Deploy the dictionary after saving. [Dictionary sources](unified/dictionaries/SOURCES.md)

The isolated beta.29 preview supports mixed Chinese and English sentences in Full Pinyin. In **Practice**, type `jidelianjieusbtiaoshi` to select 记得连接 USB 调试. For two-letter acronyms, use capitals as in `woxuyaotijiaoPR`. [Test results in Chinese](unified/BETA-29.md)

The isolated beta.39 preview adds more sentence candidates when you type five to eight Pinyin initials. Open **More** to see them. This round adds 650 test sentences. [Preview and test guide](unified/BETA-39.md#english)

In the isolated beta.30 preview, both voice entry points insert the original transcript first. Tap **Format** on the keyboard to tidy it, **Term suggestions** to review individual changes, and **Restore original** to undo the edit. If the editor can no longer locate the transcript, copy the draft from the preview.

Use an ARM64 phone with Android 8 or newer. This beta was tested on a phone with 12 GB of RAM. Sign in to GitHub with repository access to download. You can also download on a computer and copy the APK and ZIP files you need to your phone’s Downloads folder over USB.

## Start typing in two steps

1. Open `suishen-input-test-beta76-arm64.apk` from your phone’s file manager and follow Android’s installation prompts.
2. Open Suishen Input and tap **Enable Suishen Input**. Switch it on in Android settings, return to the app, and select Suishen Input from the keyboard list. Once the dictionary is ready, type `nihao` in **Practice** and select 你好.

## Add offline packs

In the app, open **Keyboard → Offline packs → Downloads and installed packs**. Tap **Import ZIP** and select the downloaded file. Keep the file zipped and import one pack at a time.

| Add | Download | After importing |
| --- | --- | --- |
| Offline Mandarin and English dictation | [Dictation · 156 MB](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.27/suishen-speech-v1.zip) | Allow microphone access in Voice, then hold the keyboard’s spacebar to speak |
| Dictation that mixes Mandarin and English in a sentence | [Enhanced dictation · 131 MB](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.27/suishen-mixed-speech-v1.zip) | Choose **Enhanced Chinese and English** under **Voice → Recognition → Speech language**. This pack can be used on its own |
| Ranking for longer Full Pinyin and Xiaohe sentences | [Wanxiang sentence model · 360 MB](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.27/suishen-grammar-v1.zip) | Open **Sentence model** beneath the pack, turn on Wanxiang, then tap **Save and deploy** |
| Simplified Chinese–English translation | [Offline translation · 75 MB](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.27/suishen-translate-v1.zip) | Tap **Open offline translation** beneath the pack. Requires Android 9 or newer |

Allow about 3 GB of storage to import all packs. If a ZIP copied by USB is missing from the Xiaomi or Redmi file picker’s Downloads list, open its sidebar, select the phone’s name, and open `Download`.

## Settings and updates

- **Language and dark mode**　Under **Advanced → App language and privacy → App language**, choose English, 简体中文, or Device language. The app follows the phone's light or dark mode. Tap **中/英** for direct English typing, or open **Tools → Input mode** for English suggestions.
- **Switch back to your usual keyboard**　Tap **Switch keyboard** in the app or open Android’s keyboard picker.
- **Update an existing installation**　Open the new APK and tap **Update** if its package name and signature match. Back up learned words, phrases and terms under **Sync** before updating. If Android reports a signature conflict, verify the source and signature before migrating. beta.27 is a debug-signed beta built from public dictionary sources.
- **Verify a download**　Compare the SHA-256 value with the release’s checksum list. On Windows, use `Get-FileHash .\suishen-input-test-beta76-arm64.apk -Algorithm SHA256`. On macOS, use `shasum -a 256 suishen-input-test-beta76-arm64.apk`. On Linux, use `sha256sum suishen-input-test-beta76-arm64.apk`. [Beta.76 checksums](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.76/SHA256SUMS.txt) · [Optional pack checksums](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.27/SHA256SUMS.txt)
- **Sync learned words with a computer**　Windows supports USB exchange and Drive testing. Rime snapshots can also be exchanged manually on other desktop systems. [Windows USB setup](desktop/WINDOWS.en.md) · [Drive setup](desktop/DICTATION.md#english)

[Build from source](https://github.com/example.invalid/archived-input/blob/v1.0.0-beta.27/unified/BUILD.md) · [Components and licenses](https://github.com/example.invalid/archived-input/blob/v1.0.0-beta.27/unified/THIRD_PARTY.md)
