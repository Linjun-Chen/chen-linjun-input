# 随身输入 1.0.0-beta.96

[English](#english) · [私人下载与 SHA-256](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.96)

## 手机上的数学输入

1. 打开 APK，点「安装」或「更新」。首次安装时，从首页点「启用随身输入」，再从系统键盘列表选择它。
2. 先输入 `2`，再打「得平方」的全拼 `depingfang` 或小鹤双拼 `depkfh`，按空格得到 `2²`。「123」也能直接点 `²`、`³`、`√`、括号和比较符号。 [更多次方、下标和分数](BETA-81.md)
3. 装好离线语音包后，长按空格，说「二十乘左括号十五减十右括号，大于等于一百」。先看原稿，再点「整理」。若把「乘」听成「胜」，或把「十」缩成 `1`，有足够依据时会提示 `20×(15−10)≥100`。你可以点「采用公式」，也可以用「换回原稿」恢复。 [离线语音包](../README.md#按需下载增强包)

## Windows 口述和 Drive 词频

解压 Windows 试用包。准备 uv、JDK 21 和离线语音包后，运行 `desktop/Start-Dictation.ps1`，选择含 `tokens.txt` 的模型目录。在支持的编辑框按 **Ctrl+Alt+R** 开始或停止录音。点「整理」核对，按 **Ctrl+Alt+D** 插入。浏览器等编辑器可用「复制」再粘贴。 [Windows 安装和快捷键](../desktop/DICTATION.md)

手机和电脑分别在本地识别语音，专用私人 Drive 文件夹用于交换中文和英文词频。本轮回读了四份测试快照的 ID 和 SHA-256。用解压后的 Windows 试用包在测试目录运行，首次接收两份并写入两份，重复运行时接收和写入均为零。这台无 Google 账号的安卓测试机使用 USB。登录 Android 后的 Drive 后台同步仍待真机验证。 [Drive 设置](../unified/README.md#有-google-账号时试用-drive-自动同步) · [USB 设置](../desktop/WINDOWS.md)

## 同题对照 beta.95

| 验收项目 | 断网安卓 | Windows |
| --- | --- | --- |
| 首批新算式（36 段） | 8 → 25/36 | 7 → 22/36 |
| 数字复核新算式（16 段） | 1 → 11/16 | 1 → 11/16 |
| 上轮留出的嵌套算式 | 8 → 12/12 | 8 → 12/12 |
| 中英文及混说回归 | 10/10 | 10/10 |
| 普通文本对照 | 50/50 一致 | 50/50 一致 |
| 全拼与小鹤数学按键 | 20/20 | — |

两端各回放 124 段冻结的合成音频，原稿逐字一致。表格按目标写法计分，保留了 `√(25)` 与 `√25` 的排版差异。Windows 通过本地编辑框的插入、撤销和还原。另通过 1,452 项文本检查。

安卓使用 12 GB Redmi Note 12 Turbo，按键从空白词频开始。PCM 测试全程静音。实际麦克风和第三方 Windows 编辑器的直接插入仍待验证。 [首批新题](tests/dictation-b96-pcm.tsv) · [数字复核新题](tests/dictation-b96-number-pcm.tsv) · [上轮留出题](tests/dictation-b95-pcm.tsv) · [静音音频生成工具](tests/Write-DictationPcm.ps1)

## English

### Android typing and dictation

Open the APK and tap **Install** or **Update**. On first install, enable Suishen Input and choose it in the system keyboard picker. To type `2²`, enter `2`, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, then press Space. The **123** page includes powers, roots, parentheses, and comparison signs. [Math shortcuts](BETA-81.md#english)

With the offline speech pack installed, hold Space and dictate your expression. For example, the Mandarin reading of “twenty times open parenthesis fifteen minus ten close parenthesis is at least one hundred” can produce `20×(15−10)≥100`. The first screen shows the draft. Tap **Format** to review a possible correction, **Apply formula** to use it, and **Restore draft** to bring back the original. The formatter checks a second reading when grouped multiplication includes an ambiguous `1`. [Offline packs](../README.en.md#add-offline-packs)

### Windows and Drive

Extract the preview, prepare uv, JDK 21 and the offline speech pack, and run `desktop/Start-Dictation.ps1`. Choose the model directory containing `tokens.txt`. Use **Ctrl+Alt+R** to start or stop dictation in a supported editor. Review the result with **Format**, then press **Ctrl+Alt+D** to insert. **Copy** works for pasting into browser editors. [Windows setup](../desktop/DICTATION.md#english)

Speech recognition runs locally on each device. A dedicated private Drive folder exchanges Chinese and English learning snapshots. All four test files matched their recorded IDs and SHA-256 hashes. The packaged Windows tool received two snapshots and wrote two on its first run in a test copy. The next run received and wrote zero. The Android test phone uses USB. Drive background sync still needs a signed-in Android test. [Drive setup](../unified/README.md#有-google-账号时试用-drive-自动同步) · [USB setup](../desktop/WINDOWS.en.md)

### Paired tests against beta.95

| Check | Offline Android | Windows |
| --- | --- | --- |
| First set of new formulas (36 clips) | 8 → 25/36 | 7 → 22/36 |
| New number review formulas (16 clips) | 1 → 11/16 | 1 → 11/16 |
| Previously held-out nested formulas | 8 → 12/12 | 8 → 12/12 |
| Mandarin, English and mixed-language checks | 10/10 | 10/10 |
| Prose controls with identical formatting | 50/50 | 50/50 |
| Math typing in Full Pinyin and Xiaohe | 20/20 | — |

Each platform replayed 124 frozen synthetic PCM clips with identical raw drafts across versions. The table uses exact target notation and keeps the distinction between `√(25)` and `√25`. Insertion, undo, and draft restoration passed in a local native Windows editor. All 1,452 deterministic text checks passed.

Android typing started with empty learning data on a 12 GB Redmi Note 12 Turbo. Tests played no audio through speakers. Physical microphones and direct insertion into third-party Windows editors still need testing. [New cases](tests/dictation-b96-pcm.tsv) · [Number review cases](tests/dictation-b96-number-pcm.tsv) · [Earlier held-out cases](tests/dictation-b95-pcm.tsv) · [PCM generator](tests/Write-DictationPcm.ps1)
