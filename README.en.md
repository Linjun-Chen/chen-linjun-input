# Suishen Input

[简体中文](README.md) · English

Suishen Input is a Rime keyboard for Android. One APK includes Rime Ice Full Pinyin, Xiaohe Double Pinyin, English completion, numbers and symbols, clipboard, and editing tools.

**[Download the isolated beta.177 APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.177/suishen-input-test-beta177-arm64.apk)** · [Windows beta.177 offline dictation and learning sync preview](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.177/suishen-input-windows-beta177-dictation-preview.zip)

**Type maths on Android.** Type `2`, then enter `depingfang` in Full Pinyin or `depkfh` in Xiaohe and press Space for `2²`. You can also tap `²` on the **123** panel. Enter `sanxdepingfangjiaerxdengyujiu` in Full Pinyin and press Space for `3x²+2x=9`. To dictate an equation, hold Space and choose **Format** after the raw draft appears. [Math input on Android and Windows](unified/MATH-INPUT.md#english) · [Keystrokes for radicals](unified/BETA-168.md#english) · [Functions and factorials](unified/BETA-156.md#english) · [Fractions and scripts](unified/BETA-152.md#english)

**Short Full Pinyin sentences.** Type `tangmumaileliangche` and open **More** to select 汤姆买了辆车. On 240 held-out sentences, 204 targets reached the first seven candidates, up from 193. [Beta.162 examples and test results](unified/BETA-162.md#english)

**Names and professional vocabulary.** Full Pinyin can now complete selected terms one key early. For example, type `weinisiwa` and tap 威尼斯湾. Full Pinyin and Xiaohe include 48,645 statistics terms, media terms and place names. [Completion examples and tests](unified/BETA-166.md#english) · [Vocabulary sources](unified/BETA-165.md#english)

**English predictions, spelling and completion.** In **Tools → Input mode → English suggestions**, type `What` in an empty field and press Space to see `do`, `is`, and `are`. Type `seperate` and press Space for `separate`, or type `analys` for `analysis`. Type `shouldve` and press Space for `should've`. [Contractions](unified/BETA-140.md#english) · [Prediction results](unified/BETA-110.md#english)

**Windows dictation and learned words.** Dictate, format, and insert formulas locally. You can change the shortcuts for recording and inserting. The isolated APK exchanges Chinese and English learning snapshots with Windows over USB. Windows can also use a private Google Drive exchange folder. [Windows setup, shortcuts, and Drive](desktop/DICTATION.md#english)

[Optional packs](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.27)

Android beta.200 indexes Full Pinyin initials for 5,849 technical terms. [Installation and input](unified/BETA-200.md#english) · [Civil engineering and sociology glossaries in beta.199](unified/BETA-199.md#english) · [Optional precision English pack](unified/BETA-198.md#english)

Full Pinyin and Xiaohe can compose Chinese with capitalized acronyms in phrases such as 重连 VPN 后再试. Digits can also stay inside acronyms like `SHA256`. [Full Pinyin and Xiaohe keystrokes](unified/BETA-128.md#mixed-input) · [Acronyms with digits](unified/BETA-48.md#english)

English suggestions can correct some neighboring-key slips. For example, type `docunent`, then select `document` or tap the typed spelling to keep it. [Try neighboring-key correction](unified/BETA-129.md#try-neighboring-key-spelling-correction)

The beta.40 preview added 23,500 entries for places, medicine, drug names, chemistry, and species. [Dictionary and test notes](unified/BETA-40.md#english)

The beta.28 source bundles additional idioms, proverbs, phrases, names, places and technical terms. Add your own phrases under **Sync → Dictionary and phrases → Custom phrases**. To prefill a phrase from a missed result, use **Advanced → Diagnostics and self-test**, run a test and tap **Add a phrase from missed cases**. Deploy the dictionary after saving. [Dictionary sources](unified/dictionaries/SOURCES.md)

The isolated beta.29 preview supports mixed Chinese and English sentences in Full Pinyin. In **Practice**, type `jidelianjieusbtiaoshi` to select 记得连接 USB 调试. For two-letter acronyms, use capitals as in `woxuyaotijiaoPR`. [Test results in Chinese](unified/BETA-29.md)

The isolated beta.39 preview adds more sentence candidates when you type five to eight Pinyin initials. Open **More** to see them. This round adds 650 test sentences. [Preview and test guide](unified/BETA-39.md#english)

In the isolated beta.30 preview, both voice entry points insert the original transcript first. Tap **Format** on the keyboard to tidy it, **Term suggestions** to review individual changes, and **Restore original** to undo the edit. If the editor can no longer locate the transcript, copy the draft from the preview.

Use an ARM64 phone with Android 8 or newer. This beta was tested on a phone with 12 GB of RAM. Sign in to GitHub with repository access to download. You can also download on a computer and copy the APK and ZIP files you need to your phone’s Downloads folder over USB.

## Start typing in two steps

1. Open `suishen-input-test-beta177-arm64.apk` from your phone’s file manager and choose **Install** or **Update**.
2. Open Suishen Input and tap **Enable Suishen Input**. Switch it on in Android settings, return to the app, and select Suishen Input from the keyboard list. Once the dictionary is ready, type `nihao` in **Practice** and select 你好.

## Add offline packs

In the app, open **Keyboard → Offline packs → Downloads and installed packs**. Tap **Import ZIP** and select the downloaded file. Keep the file zipped and import one pack at a time.

| Add | Download | After importing |
| --- | --- | --- |
| Offline Mandarin and English dictation | [Dictation · 156 MB](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.27/suishen-speech-v1.zip) | Allow microphone access in Voice, then hold the keyboard’s spacebar to speak |
| Dictation that mixes Mandarin and English in a sentence | [Enhanced dictation · 131 MB](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.27/suishen-mixed-speech-v1.zip) | Choose **Enhanced Chinese and English** under **Voice → Recognition → Speech language**. This pack can be used on its own |
| Recheck a possible missing multiplier in a Mandarin equation | [Formula number review · 289 MB](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.88/suishen-number-review-v1.zip) | Install the dictation pack first. Dictate an equation, tap **Format**, and review any suggested change |
| Use more context to suggest the next English word | [English context suggestions · 52 MB](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.138/suishen-english-next-v1.zip) | Select **English suggestions** under **Tools → Input mode**. The model switch is under **Keyboard → Typing and candidates** |
| Ranking for longer Full Pinyin and Xiaohe sentences | [Wanxiang sentence model · 360 MB](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.27/suishen-grammar-v1.zip) | Open **Sentence model** beneath the pack, turn on Wanxiang, then tap **Save and deploy** |
| Simplified Chinese–English translation | [Offline translation · 75 MB](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.27/suishen-translate-v1.zip) | Tap **Open offline translation** beneath the pack. Requires Android 9 or newer |

Allow about 3 GB of storage to import all packs. If a ZIP copied by USB is missing from the Xiaomi or Redmi file picker’s Downloads list, open its sidebar, select the phone’s name, and open `Download`.

## Settings and updates

- **Language and dark mode**　Under **Advanced → App language and privacy → App language**, choose English, 简体中文, or Device language. The app follows the phone's light or dark mode. Tap **中/英** for direct English typing, or open **Tools → Input mode** for English suggestions.
- **Switch back to your usual keyboard**　Tap **Switch keyboard** in the app or open Android’s keyboard picker.
- **Update an existing installation**　Open the new APK and tap **Update** if its package name and signature match. Back up learned words, phrases and terms under **Sync** before updating. If Android reports a signature conflict, verify the source and signature before migrating.
- **Verify a download**　Compare the SHA-256 value with the release’s checksum list. On Windows, use `Get-FileHash .\suishen-input-test-beta177-arm64.apk -Algorithm SHA256`. On macOS, use `shasum -a 256 suishen-input-test-beta177-arm64.apk`. On Linux, use `sha256sum suishen-input-test-beta177-arm64.apk`. [Beta.177 checksums](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.177/SHA256SUMS.txt) · [Other pack checksums](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.27/SHA256SUMS.txt)
- **Sync learned words with a computer**　Use USB to exchange learned words between the phone and Windows without a Google account on the phone. Direct background Drive sync on the phone requires a connection, a Drive sign-in, and permission for the four exchange files. Background sync still needs device testing. Other desktop systems can exchange Rime snapshots manually. [Windows USB setup](desktop/WINDOWS.en.md) · [Drive setup](desktop/DICTATION.md#english)

[Build from source](unified/BUILD.md) · [Components and licenses](unified/THIRD_PARTY.md)
