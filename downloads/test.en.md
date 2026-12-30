# Isolated test edition

[简体中文](test.md) · [Daily keyboard](daily.en.md)

**[Test APK](https://github.com/Linjun-Chen/chen-linjun-input/releases/latest/download/chen-linjun-input-test-arm64.apk)** · [Check for test updates](https://chenlinjun.com/input/test/?lang=en)

This app has a Test label and can coexist with the daily keyboard. Learning is separate and frequency sync is disabled. Please keep private backups and personal text out of testing.

1. Install, enable and choose the keyboard marked **Test**.
2. Open **Keyboard → Try**, type `nihao` and select 你好. [Add offline packs](packs.en.md) separately for speech and sentence ranking.
3. To measure bundled examples, use **Advanced → Diagnostics and self-test → Run self-test**. The report stays on the device. Real microphone capture and insertion in other apps require separate testing.
4. When finished, switch back to your usual keyboard with the system picker.

For [automatic checks](updates.en.md), verify the Test label and a package ID ending in `.qa`. Test packages use a separate test signature. A developer build may be signed differently. Keep it installed until you have checked the source.
