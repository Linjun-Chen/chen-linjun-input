# 随身输入 1.0.0-beta.107

[English](#english) · [私人下载与校验清单](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.107)

## 安装与使用

1. 用安卓文件管理器打开 `suishen-input-test-beta107-arm64.apk`，点「更新」。首次安装时，在随身输入首页点「启用随身输入」，按系统提示选择键盘。
2. 打开「试打」，输入 `2`，再打全拼 `depingfang` 或小鹤双拼 `depkfh`，按空格得到 `2²`。数字页可以直接点 `²`。 [更多数学输入](BETA-106.md#手机打字和听写)

装好离线语音包后，长按空格听写。轻声语音里有足够安静间隙时，随身输入会提高语音检测的灵敏度，并把原始音频交给识别模型。短语音和长段都先上屏原稿，点「整理」后可核对建议，也可以恢复原稿。 [语音增强包](../README.md#按需下载增强包)

## 静音对照

在 12 GB 的 Redmi Note 12 Turbo 上断网回放，用 beta.106 与本版逐条对照同一 PCM、识别模型和空白上下文。复验有 168 段新音频和 4 段已知回归。

| 样本 | 有声草稿 beta.106 → beta.107 | 无人声误出草稿 beta.106 → beta.107 |
| --- | ---: | ---: |
| 开发回归 197 段 | 102/104 → 104/104 | 1/93 → 1/93 |
| 复验 172 段 | 95/98 → 98/98 | 1/74 → 1/74 |

两组已有的有声草稿及其整理结果逐条一致。本轮回放从文件读取，实体麦克风有待单独验证。 [对照记录与文件校验](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.107/beta107-silent-verification.json) · [AISHELL](https://www.openslr.org/33/) · [LibriSpeech](https://www.openslr.org/12/) · [MELI](https://doi.org/10.5683/SP3/5WMRUO) · [DEMAND](https://zenodo.org/records/1227121)

## Windows 和手机交换词频

Windows 试用包用 **Ctrl+Alt+R** 听写，核对后用 **Ctrl+Alt+D** 插入支持的编辑框。两端在本地处理录音，通过私人 Google Drive 交换中英文词频快照。没有 Google 账号的手机可以用 USB。 [Windows 试用包](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.106-windows.1) · [安装、快捷键与同步](../desktop/DICTATION.md)

## English

[Private download and checksums](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.107)

### Install and try

1. Open `suishen-input-test-beta107-arm64.apk` in Android’s file manager and tap **Update**. On a first install, tap **Enable Suishen Input** on the app home and select the keyboard in Android settings.
2. In **Practice**, enter `2`, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, then press Space for `2²`. You can also tap `²` on the symbols page. [More maths examples](BETA-106.md#english)

With an offline speech pack installed, hold Space to dictate. The app raises its speech detection sensitivity for quiet recordings with enough quieter gaps and passes the original audio to the recognizer. Short and long dictation both insert a raw draft first. Tap **Format** to review changes. You can restore the original draft. [Offline packs](../README.en.md#add-offline-packs)

### Silent device tests

On a 12 GB Redmi Note 12 Turbo in airplane mode, paired beta.106 and beta.107 tests used identical PCM, local models and empty context. The confirmation set contains 168 new and 4 regression clips.

| Samples | Speech drafts beta.106 → beta.107 | False drafts from non-speech beta.106 → beta.107 |
| --- | ---: | ---: |
| Development and regression, 197 clips | 102/104 → 104/104 | 1/93 → 1/93 |
| Confirmation, 172 clips | 95/98 → 98/98 | 1/74 → 1/74 |

Previously recognized speech drafts and their formatted results matched clip by clip. These checks fed audio from files. Physical microphone capture remains to be tested separately. [Verification report](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.107/beta107-silent-verification.json) · [AISHELL](https://www.openslr.org/33/) · [LibriSpeech](https://www.openslr.org/12/) · [MELI](https://doi.org/10.5683/SP3/5WMRUO) · [DEMAND](https://zenodo.org/records/1227121)

### Windows and phone sync

Use **Ctrl+Alt+R** to dictate in the Windows preview and **Ctrl+Alt+D** to insert the reviewed text into a supported editor. Each device processes audio locally. A private Google Drive folder exchanges Chinese and English learning snapshots. Use USB for a phone without a Google account. [Windows preview](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.106-windows.1) · [Setup, shortcuts and sync](../desktop/DICTATION.md#english)
