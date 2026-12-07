# 随身输入 beta.146

[English](#english) · [Android 隔离测试 APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.146/suishen-input-test-beta146-arm64.apk) · [Windows 听写试用包](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.146/suishen-input-windows-beta146-preview.zip) · [SHA-256 校验](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.146/SHA256SUMS.txt)

## 听写和数学

- 手机和 Windows 会拦截几乎为固定电平的音频，例如音频设备卡在一个采样值时留下的录音。
- Windows 空录音和读取失败会保留已有稿件、待确认建议和「换回原稿」。识别出下一段文字后，窗口显示新的原稿。
- 手机上已输入底数时，全拼打 `depingfang`，小鹤打 `depkfh`，按空格输入 `²`。听写时可以说「公式是三的平方等于九」，再点「整理」得到「公式是 3²=9」。 [数学输入示例](BETA-145.md)

Windows 用 `Ctrl+Alt+R` 开始或结束录音，检查稿件后用 `Ctrl+Alt+D` 插入支持的编辑框。手机和电脑可通过专用 Drive 目录交换中英文词频，没有 Google 账号的手机可用 USB。 [Windows 安装和词频同步](../desktop/DICTATION.md)

## English

[简体中文](#随身输入-beta146) · [Isolated Android APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.146/suishen-input-test-beta146-arm64.apk) · [Windows dictation preview](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.146/suishen-input-windows-beta146-preview.zip) · [SHA-256 checksums](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.146/SHA256SUMS.txt)

- Android and Windows now discard nearly flat audio, such as a recording from an input device stuck on one sample value.
- On Windows, an empty audio result or a file read failure preserves your draft, pending suggestions and **Restore draft**. A successful new transcription appears as a new draft.
- After entering a base on Android, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, then press Space for `²`. In dictation, say “three squared equals nine,” then choose **Format** for `3²=9`. [Math input examples](BETA-145.md#english)

On Windows, press `Ctrl+Alt+R` to start or stop recording. Review the draft, then press `Ctrl+Alt+D` to insert it into a supported editor. A dedicated Drive folder can exchange learned Chinese and English words. Phones without a Google account can use USB. [Windows setup and learning sync](../desktop/DICTATION.md#english)
