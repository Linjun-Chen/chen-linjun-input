# 随身输入 1.0.0-beta.92

[English](#english) · [私人下载及校验清单](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.92)

## 手机打字和口述

1. 打开 APK，点「安装」或「更新」。首次使用，在随身输入首页点「启用随身输入」，再从系统输入法列表选中随身输入。
2. 在首页「试打」输入 `2`，再打全拼 `depingfang` 或小鹤双拼 `depkfh`，按空格得到 `2²`。「123」键面也有 `²`、`³` 和 `√`。 [次方和下标示例](BETA-81.md)

装好离线语音包后，长按空格说「算式是负十二乘以七等于负八十四，旁边贴蓝色标签」。先看原稿，再点「整理」。公式后的停顿漏掉时，检查建议的公式和逗号再点「采用公式」。启用可选公式复核包后，负数乘法的疑似误听会交给第二次本地识别核对。「换回原稿」可撤销整理。 [语音及复核包](../README.md#按需下载增强包)

## Windows 听写和词频同步

1. 解压 Windows 试用包。准备 uv、JDK 21 和离线语音包，再运行 `desktop/Start-Dictation.ps1`。选择含 `tokens.txt` 的模型目录。
2. 在支持的编辑框按 **Ctrl+Alt+R** 开始或停止听写。点「整理」核对，按 **Ctrl+Alt+D** 插入。也可用「复制」。 [Windows 完整指引](../desktop/DICTATION.md)

手机和电脑各自在本机识别语音。Drive 专用目录交换中英文选词快照，电脑端已按原文件 ID 和 SHA-256 核对四份测试快照。手机登录 Drive 后，可在「词频 → Google Drive」授权同一目录。这台无 Google 账号的测试机使用 USB。手机的 Drive 后台自动同步仍待真机验收。 [Drive 设置](../unified/README.md#有-google-账号时试用-drive-自动同步) · [USB 设置](../desktop/WINDOWS.md)

## 与 beta.91 同题对照

两版使用相同的 PCM 和模型。安卓为断网的 12 GB Redmi Note 12 Turbo，Windows 使用解压后的隔离试用包。表中统计整理或确认后的完整公式。

| 样本 | 断网安卓 | Windows |
| --- | --- | --- |
| 上轮 24 段公式 | 19 → 24 / 24 | 19 → 24 / 24 |
| 本轮 24 段开发题 | 13 → 21 / 24 | 12 → 21 / 24 |
| 新留出集 28 段公式 | 13 → 24 / 28 | 13 → 24 / 28 |

留出集每题使用两种合成声线。安卓 136 段公式和对照音频的原稿与 beta.91 逐字相同，60 段对照无新增误改。另外测了 36 段公开真人录音，中文、英文和中英混说各 12 段，原稿和整理结果与 beta.91 一致。空白词频下通过 12 条真机键盘测试。Windows 试用包通过了四条公式界面流程，以及快捷键、插入、撤销和恢复原稿检查。

留出集仍有未命中公式，涉及备注内部词语被当作公式边界和备注开头的同音误听。物理麦克风和第三方 Windows 编辑器待验收。

装有 Microsoft Kangkang 和 Microsoft Yaoyao 声线的 Windows 可用 PowerShell 7 静音重现留出集的 52 个 WAV。输出为 16 kHz 单声道 16 位 PCM。 [题目与答案](tests/dictation-b92-pcm.tsv) · [构建与测试](BUILD.md)

```powershell
.\unified\tests\Write-DictationPcm.ps1 -FixtureFile .\unified\tests\dictation-b92-pcm.tsv -Cohort acceptance -OutputDirectory .\math-acceptance-wav
```

## English

### Android

Open the APK and tap **Install** or **Update**. On a first install, enable Suishen Input and choose it as the keyboard. Type `2`, then `depingfang` in Full Pinyin or `depkfh` in Xiaohe and press Space for `2²`. The **123** layout also includes `²`, `³`, and `√`. [Powers and subscripts](BETA-81.md#english)

With the offline speech pack installed, hold Space to dictate. Read the raw transcript, then tap **Format**. If the transcript missed a pause between an equation and its note, check the suggested equation and comma before tapping **Apply formula**. The optional review pack can recheck ambiguous signed multiplication using a second local decode. Use **Restore draft** to undo formatting. [Offline packs](../README.en.md#add-offline-packs)

### Windows and learning sync

Extract the Windows preview. With uv, JDK 21, and the offline speech pack ready, run `desktop/Start-Dictation.ps1`. Choose the model folder containing `tokens.txt`. In a supported editor, **Ctrl+Alt+R** starts or stops dictation and **Ctrl+Alt+D** inserts the reviewed text. **Copy** is also available. [Windows setup](../desktop/DICTATION.md#english)

Both devices decode speech locally. Drive exchanges Chinese and English learning snapshots. The Windows-side check verified the file IDs and SHA-256 values of all four snapshots. On a phone with a signed-in Drive account, authorize the dedicated folder under **Learning → Google Drive**. This test phone uses USB. Android background Drive sync still needs a signed-in device test. [Drive and USB setup](../unified/README.md#有-google-账号时试用-drive-自动同步)

### Paired tests against beta.91

The same PCM and local models were used in each pair. Android tests ran offline on a 12 GB Redmi Note 12 Turbo. Scores count the complete formatted or confirmed equations.

| Fixture group | Offline Android | Windows preview |
| --- | --- | --- |
| 24 earlier equations | 19 → 24 / 24 | 19 → 24 / 24 |
| 24 new development equations | 13 → 21 / 24 | 12 → 21 / 24 |
| 28 held-out equations | 13 → 24 / 28 | 13 → 24 / 28 |

Each held-out prompt uses two synthetic voices. The APK produced identical raw transcripts across 136 formula and control clips. The 60 controls gained no incorrect edits. In a separate set of 36 public recordings, 12 each in Mandarin, English, and mixed speech, raw and formatted output matched beta.91. All 12 keyboard cases passed with an empty learning state. The Windows preview passed four UI cases and tests for hotkeys, insertion, undo, and raw draft restoration.

Remaining misses involve a word inside a note being treated as an equation boundary and a homophone at the start of a note. Physical microphones and third-party Windows editors await testing. The PowerShell 7 command above writes the 52 held-out WAV files without playback. [Fixtures and answers](tests/dictation-b92-pcm.tsv) · [Generator](tests/Write-DictationPcm.ps1) · [Build and test notes](BUILD.md)
