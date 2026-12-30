# Your input and permissions

[中文](privacy.md) · [Install](daily.en.md) · [Before reporting a problem](../CONTRIBUTING.md)

**For local typing**, enable the keyboard and start typing. You can leave microphone access off, skip Drive and keep updates manual.

## What stays on the phone

| Feature | What it uses | Your controls |
| --- | --- | --- |
| Keyboard and suggestions | Candidates are generated locally. Learned words, shortcuts, phrases and corrections can reveal personal information. | Manage them under Sync → Dictionary and phrases. You can turn on private mode before entering sensitive text. |
| Voice | Dictation uses the microphone and local models. Long dictation uses a foreground service and can continue after the keyboard closes. | Watch the recording indicator and notification. Stop dictation explicitly. You can revoke microphone access in Android settings. |
| Backup | An exported file can contain learned words, whole phrases and dictation fixes. | Store it in a private location. Keep it out of reports and public folders. |

A keyboard needs access to text being edited. The app receiving text you insert controls what happens to it next. Private mode pauses learning sync. Previously saved records remain.

## When a network connection is used

The distributed keyboard APKs do not request direct internet access. These optional features involve other apps.

- **Downloads and updates** open your browser or use Obtainium if you choose it. The site and GitHub can receive ordinary request information such as your network address. The new download page compares versions in your browser. No vocabulary or speech samples are needed.
- **Google Drive sync** is for daily builds. Prepare the Chinese and English exchange files on a computer. In Sync → Google Drive sync, select the four named documents with the system picker. Two come from your computer and two carry your phone’s changes back. Drive can upload learned words and selection records. Use a separate private exchange folder per phone.
- **Disconnect Drive** to stop automatic sync. Existing files remain in Drive. The default merge uses snapshot times and favors fresh changes on your phone. Battery limits, connectivity and active typing can delay a check.
- **USB sync** checks the folder you select on the phone. Use a local folder and transfer files to and from your computer yourself.

The [test app](test.en.md) keeps separate learning data with computer and cloud exchange disabled. Public downloads include dictionaries, general models and self-test examples. Never submit personal learning files, recordings, clipboard contents, file picker screenshots or cloud links as test data.
