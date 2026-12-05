# 随身输入 1.0.0-beta.94

[English](#english) · [私人下载与 SHA-256](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.94)

## 手机上怎么输入

1. 打开 APK，点「安装」或「更新」。首次安装时，从首页点「启用随身输入」，在系统列表中选中它。
2. 要打 `2²`，先打 `2`，再用全拼输入 `depingfang`，或用小鹤双拼输入 `depkfh`，按空格上屏。也可以直接点「123」里的 `²`。
3. 要打 `(2+3)²≥24`，在「123」同一页直接点括号、上标和比较符号。该页有 `(` `)` `<` `>` `≤` `≥` `≠`。 [次方、下标和分数](BETA-81.md)

安装离线语音包后，长按空格，说「三的平方小于等于十」。先看到原稿，点「整理」得到 `3²≤10`。英文「three squared is less than or equal to ten」也可这样处理。出现数字复核建议时，核对后点「采用公式」。点「换回原稿」可恢复。 [离线语音包](../README.md#按需下载增强包)

## Windows 听写和 Drive 词频

解压 Windows 试用包，准备 uv、JDK 21 和离线语音包。运行 `desktop/Start-Dictation.ps1`，选含 `tokens.txt` 的模型目录。在支持的编辑框按 **Ctrl+Alt+R** 开始或停止。点「整理」并核对，按 **Ctrl+Alt+D** 插入。网页编辑器可用「复制」再粘贴。 [安装和快捷键](../desktop/DICTATION.md)

两端各自在本地识别，私人 Drive 目录交换中英文词频快照。本轮回读该测试目录里的四份文件，核对原 ID 和 SHA-256。Windows 用副本接收手机两份、写入电脑两份，再跑一次收到和写入均为零。测试手机继续使用 USB。登录 Drive 后的 Android 后台自动同步仍需真机验证。 [Drive 设置](../unified/README.md#有-google-账号时试用-drive-自动同步) · [USB 设置](../desktop/WINDOWS.md)

## 同题对照 beta.93

安卓使用断网的 12 GB Redmi Note 12 Turbo，按键测试从空白用户词频开始。Windows 使用解压后的试用包。语音沿用同一模型与同一批静音 PCM 回放。分数按完整公式统计。

| 验收项目 | 安卓 | Windows |
| --- | --- | --- |
| 英文关系式 | 0 → 22/22 | 0 → 22/22 |
| 中文关系式 | 4 → 6/6 | 4 → 6/6 |
| 中英混说关系式 | 4/4 | 4/4 |
| 新增括号停顿题 | 1 → 3/6 | 0 → 3/6 |
| 旧公式回归 | 8/8 | 8/8 |
| 直接按键数学用例 | 8 → 20/20 | — |

两端各回放 74 段，原稿逐字一致。22 段普通文字对照的整理结果一致。括号停顿专项仍有漏项，安卓 3 段，Windows 3 段。其中一种原稿把「右」识别成「又」，需要单独复核。Windows 实测比较式插入、撤销和恢复原稿。文本回归共通过 1,401 项。

未验证物理麦克风输入和第三方 Windows 编辑器的直接插入。语音样本使用合成声线。测试没有涉及日用词频。

PowerShell 7 可用 Microsoft Kangkang、Yaoyao、David、Zira 声线静音生成测试音频。 [关系式试题](tests/dictation-b94-pcm.tsv) · [括号停顿试题](tests/dictation-b94-pauses.tsv) · [生成工具](tests/Write-DictationPcm.ps1)

```powershell
.\unified\tests\Write-DictationPcm.ps1 -FixtureFile .\unified\tests\dictation-b94-pcm.tsv -Cohort acceptance -OutputDirectory .\math-acceptance-wav
```

## English

### Android typing and dictation

Open the APK and tap **Install** or **Update**. On a first install, enable Suishen Input and select it as your keyboard. For `2²`, type `2`, return to Pinyin, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space. You can also tap `²` on **123**. Parentheses and `<` `>` `≤` `≥` `≠` are on the same page. [Other math shortcuts](BETA-81.md#english)

With the offline speech pack installed, hold Space and say “three squared is less than or equal to ten.” Review the draft, then tap **Format** for `3²≤10`. Confirm any suggested number correction. **Restore draft** brings back the original. [Offline packs](../README.en.md#add-offline-packs)

### Windows and Drive

Extract the Windows preview. With uv, JDK 21 and an offline speech pack ready, run `desktop/Start-Dictation.ps1` and choose the model folder that contains `tokens.txt`. In a supported editor, **Ctrl+Alt+R** starts or stops dictation and **Ctrl+Alt+D** inserts reviewed text. Use **Copy** to paste into a browser editor. Both devices recognize audio locally. [Windows setup](../desktop/DICTATION.md#english)

The private Drive folder exchanges Chinese and English learning snapshots. Readback matched the four Drive IDs and SHA-256 values. The Windows command received two phone snapshots and wrote two desktop snapshots in a local copy. A repeat made zero writes. The Android test device uses USB. Background sync still needs a signed-in Android test. [Drive setup](../unified/README.md#有-google-账号时试用-drive-自动同步) · [USB setup](../desktop/WINDOWS.en.md)

### Paired tests against beta.93

| Check | Offline Android | Windows |
| --- | --- | --- |
| English relations | 0 → 22/22 | 0 → 22/22 |
| Mandarin relations | 4 → 6/6 | 4 → 6/6 |
| Mixed-language relations | 4/4 | 4/4 |
| Separate bracket-pause cases | 1 → 3/6 | 0 → 3/6 |
| Previous formula cases | 8/8 | 8/8 |
| Touch keyboard math cases | 8 → 20/20 | — |

Each platform replayed 74 clips with identical raw drafts across versions. Formatting was unchanged on all 22 prose controls. The bracket-pause set still had 3 Android misses and 3 Windows misses. One error mode was misrecognition of the spoken closing bracket. The Windows preview passed relation insertion, undo, and draft restoration. 1,401 deterministic text checks passed.

The clips use synthetic voices. This run did not exercise microphones or direct insertion into third-party Windows editors. The PowerShell example above generates silent 16 kHz PCM fixtures. [Relation fixtures](tests/dictation-b94-pcm.tsv) · [Bracket pause fixtures](tests/dictation-b94-pauses.tsv) · [Build instructions](BUILD.md)
