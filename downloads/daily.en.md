# Daily phone

[Download](../README.en.md) · [简体中文](daily.md) · [Using a test phone?](test.en.md)

**[Small APK for an update or keyboard only](https://github.com/example.invalid/archived-input/releases/latest/download/suishen-input-arm64.apk)**　|　**[First install with offline speech](https://github.com/example.invalid/archived-input/releases/latest/download/suishen-input-starter-arm64.apk)**

Both install the same Daily keyboard. Choose one. Sign in to GitHub with an authorized account. If mobile downloads are slow, [download on a computer](assistant.en.md) and copy the APK to the phone’s Download folder over USB.

## Start typing

1. Open the APK in your file manager and confirm installation. Open the app, tap **Enable Suishen Input** and turn on the keyboard in Android. Return and tap **Choose Suishen Input**. Use **Switch** on the home screen to return to your previous keyboard.
2. When the dictionary is ready, tap **Try**. In Full Pinyin, type `nihao` and select 你好. Use the Chinese/English key to change input language. Adjust the interface separately under **Advanced → App language**.
3. If you installed the starter, tap **Set up speech and sentences**. Leave room for the unpacked models as shown on the screen. If interrupted, use **Resume setup**. Installed packs are skipped. Apply pending changes if prompted. If you previously switched sentence ranking off, check its toggle under On-device features.

## Make it yours

- **Fewer controls**　Choose Simple under Keyboard for one optional shortcut. Full has a separate order. Turn off “Show Pinyin above the keyboard” to hide the hint line.
- **Names and replies**　Add a name in Keyboard → My dictionary. Use My phrases for longer replies. Apply shortcuts after assigning letters.
- **Quick speech**　Set up speech and allow microphone access on first use. Hold the space bar, wait for recording to start, then release when done. For both languages in one sentence, select mixed speech under Voice → Speech language.
- **Long dictation**　Open long dictation from the keyboard. You can pause to think, finish, edit the draft, then insert it. Use Format and confirm suggested word changes. You can return to your draft or skip a second check and continue formatting.
- **Find a setting**　Tap Search settings on the home screen and try “Pinyin”, “microphone”, “phrases” or “updates”.

## Pick a speech language

Go to **Voice → Speech language**. If you see just one option, add the [speech packs](packs.en.md) you need.

| What you say | Try |
| --- | --- |
| “打开 Google Drive” in a single sentence | **Mixed speech**, especially for brands or initials |
| Mandarin in one sentence and English in the next | **Auto**, usually quicker |
| One language throughout | **Mandarin** or **English**. Try **Precision English** if installed. |

<details>
<summary>What changed in an offline comparison?</summary>

On one Android test phone, both modes received the same 81 code-switched clips. Mixed speech preserved all English letters in 54 clips, compared with 36 for Auto. The full sentence matched in 26 and 17 clips respectively. Auto kept the English in three clips where Mixed speech missed it. In the repeat run, median decoding took 453 ms for Mixed speech and 193 ms for Auto.

This test used offline audio and the unedited output of a beta.535 development build, ignoring spaces, punctuation and case. Times exclude microphone startup, cold model loading and insertion. Results vary by voice, device and recording.

</details>

<details>
<summary>Will I spend less time looking for a candidate?</summary>

We compared test builds of beta.532 and beta.535 on one phone with the same dictionaries and a fresh start. Across 690 distinct sentences in two sets, the intended sentence appeared in the top three for 423 and 522 Full Pinyin entries respectively. Xiaohe Double Pinyin went from 474 to 517. Five Full Pinyin results moved from first to second or third. Sentence ranking also adds some latency. These counts describe candidate positions. Tap savings depend on your keyboard width and how you choose words.

In a separate replay of 720 non-speech clips, unintended direct insertions fell from 41 to 27. The keyboard holds some uncertain results for review. Recognition can still produce incorrect text.

</details>

## Update in place

Choose Advanced → Download daily update. Use the small APK. Previously installed packs stay in place. Finish setting up any included packs first, or [add them later as ZIPs](packs.en.md). For periodic checks, use the [automatic update guide](updates.en.md).

**Stop if Android reports a signature conflict or downgrade**. Keep the existing app installed. Check the Daily label, download source and version. A very early debug build may have a different signer. Before any migration, back up your learning data, phrases and speech terms and check that they can be restored. Installing an APK does not connect your account or enable cloud sync.
