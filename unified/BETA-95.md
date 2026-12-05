# 随身输入 1.0.0-beta.95

[English](#english) · [私人下载与 SHA-256](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.95)

## 手机上打字和口述

1. 打开 APK，点「安装」或「更新」。首次安装时，从首页点「启用随身输入」，再从系统键盘列表选择它。
2. 要打 `2²`，先输入 `2`，再打「得平方」的全拼 `depingfang` 或小鹤双拼 `depkfh`，按空格上屏。「123」也能直接点 `²`、`³`、`√`、括号和比较符号。 [更多次方、下标和分数](BETA-81.md)
3. 装好离线语音包后，长按空格，说「三的平方小于等于十」。先看原稿，点「整理」得到 `3²≤10`。听到的「右括号」若变成「又，括号」，完整算式可提示复核。核对后点「采用公式」，也可以点「换回原稿」。 [离线语音包](../README.md#按需下载增强包)

## Windows 口述和 Drive 词频

解压 Windows 试用包。准备 uv、JDK 21 和离线语音包后，运行 `desktop/Start-Dictation.ps1`，选择含 `tokens.txt` 的模型目录。支持的编辑框可用 **Ctrl+Alt+R** 开始或停止录音。点「整理」核对公式，按 **Ctrl+Alt+D** 插入。浏览器等编辑器可用「复制」再粘贴。 [安装和快捷键](../desktop/DICTATION.md)

手机和电脑分别在本地识别语音，通过专用私人 Drive 文件夹交换中文和英文词频。本轮回读了四份测试快照的 ID 和 SHA-256。用解压后的 Windows 试用包测试副本，首次接收和写入各两份，第二次接收和写入均为零。无 Google 账号的测试手机走 USB。登录后的 Android 后台自动同步仍待真机验证。 [Drive 设置](../unified/README.md#有-google-账号时试用-drive-自动同步) · [USB 设置](../desktop/WINDOWS.md)

## 同题对照 beta.94

| 验收项目 | 断网安卓 | Windows |
| --- | --- | --- |
| 上轮括号停顿算式 | 3 → 6/6 | 3 → 6/6 |
| 本轮新留出的括号算式 | 7 → 8/12 | 8/12 |
| 英文、中文、中英混说关系式 | 32/32 | 32/32 |
| 旧公式回归 | 8/8 | 8/8 |
| 普通文本对照 | 34/34 整理一致 | 34/34 整理一致 |
| 全拼与小鹤数学按键 | 20/20 | — |

两端各用同一批固定的 98 段 PCM 对照原稿和整理结果。原稿逐字一致，修正须点选确认。12 道新算式在改代码前冻结。两端各有 4 道漏项，涉及「乘」被识别为「剩」或「胜」等复合错误。Windows 通过公式插入、撤销和还原。另通过 1,424 项文本检查。

安卓使用 12 GB Redmi Note 12 Turbo，按键测试使用空白词频。所有语音测试用合成声线静音回放。实际麦克风和第三方 Windows 编辑器的直接插入待测。 [关系式试题](tests/dictation-b94-pcm.tsv) · [上轮括号停顿试题](tests/dictation-b94-pauses.tsv) · [本轮冻结题](tests/dictation-b95-pcm.tsv) · [静音音频生成工具](tests/Write-DictationPcm.ps1)

## English

### Android typing and dictation

Open the APK and tap **Install** or **Update**. On first install, enable Suishen Input and choose it in the system keyboard picker. To type `2²`, enter `2`, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space. The **123** page also has powers, roots, parentheses, and comparison signs. [Math shortcuts](BETA-81.md#english)

With the offline speech pack installed, hold Space and say “three squared is less than or equal to ten.” Review the draft and tap **Format** for `3²≤10`. Complete formulas can show a suggestion when Mandarin dictation mishears a closing bracket. Check it before tapping **Apply formula**. **Restore draft** brings back the original. [Offline packs](../README.en.md#add-offline-packs)

### Windows and Drive

Extract the preview, prepare uv, JDK 21 and the offline speech pack, and run `desktop/Start-Dictation.ps1`. Choose the model directory containing `tokens.txt`. Use **Ctrl+Alt+R** to start or stop dictation in a supported editor. Review the result with **Format**, then press **Ctrl+Alt+D** to insert. **Copy** works for browser editors. [Windows setup](../desktop/DICTATION.md#english)

Both devices recognize speech locally. A dedicated private Drive folder exchanges Chinese and English learning snapshots. The four test files matched their recorded IDs and SHA-256 hashes. The packaged Windows exchange command received and wrote two snapshots on the first run in a local copy. A repeat wrote zero. The Android test phone uses USB. Drive background sync still needs a signed-in Android test. [Drive setup](../unified/README.md#有-google-账号时试用-drive-自动同步) · [USB setup](../desktop/WINDOWS.en.md)

### Paired tests against beta.94

| Check | Offline Android | Windows |
| --- | --- | --- |
| Earlier bracket-pause formulas | 3 → 6/6 | 3 → 6/6 |
| New held-out bracket formulas | 7 → 8/12 | 8/12 |
| English, Mandarin and mixed-language relations | 32/32 | 32/32 |
| Previous formula cases | 8/8 | 8/8 |
| Prose controls with identical formatting | 34/34 | 34/34 |
| Math typing in Full Pinyin and Xiaohe | 20/20 | — |

Each platform replayed the same 98 frozen clips with identical raw drafts across versions. The new 12-formula set was frozen before the change. Both platforms missed four formulas involving compound recognition errors such as a misheard multiply operator. Proposed corrections require confirmation. Insertion, undo, and draft restoration passed in the Windows preview. All 1,424 deterministic text checks passed.

Android typing started with empty learning data on a 12 GB Redmi Note 12 Turbo. Speech tests used silent synthetic PCM replay. Physical microphones and direct insertion into third-party Windows editors still need testing. [Relation cases](tests/dictation-b94-pcm.tsv) · [Earlier bracket pauses](tests/dictation-b94-pauses.tsv) · [New held-out cases](tests/dictation-b95-pcm.tsv) · [PCM generator](tests/Write-DictationPcm.ps1)
