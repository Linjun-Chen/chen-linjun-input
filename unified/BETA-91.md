# 随身输入 1.0.0-beta.91

[English](#english) · [私人下载及校验清单](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.91)

## 手机打字和口述

1. 用文件管理器打开 APK，点「安装」或「更新」。首次使用，在随身输入首页点「启用随身输入」，再在系统输入法里选中它。安装后可在首页「试打」验证。
2. 输入 `2`，再打全拼 `depingfang` 或小鹤双拼 `depkfh`，按空格得到 `2²`。「123」键面有 `²`、`³` 和 `√`。 [次方和下标示例](BETA-81.md)

装好离线语音包后，长按空格说「算式是三的平方等于九，写在第二行」。先看原稿，再点「整理」，得到「算式是 3²=9，写在第二行」。算式后停一下，整理会把能识别的公式和后面的备注分开。短段的乘数有歧义时，可选复核模型会再听一次。检查「采用公式」的预览后再确认，点「换回原稿」可恢复。 [语音及复核包](../README.md#按需下载增强包)

## Windows 听写和词频同步

1. 解压 Windows 试用包。准备 uv、JDK 21 和解压后的离线语音包，再运行 `desktop/Start-Dictation.ps1`。选含 `tokens.txt` 的模型目录。
2. 在支持的编辑框按 **Ctrl+Alt+R** 开始或停止听写。点「整理」核对，按 **Ctrl+Alt+D** 插入。浏览器等编辑器可用「复制」。 [Windows 完整指引](../desktop/DICTATION.md)

手机和电脑各自在本机识别语音。Drive 使用专用目录交换中英文选词快照。电脑可在隔离的 Rime 配置下初始化，再安排定时交换。手机登录 Drive 后，在「词频 → Google Drive」授权同一目录的四份快照。测试机通过 USB 使用，本轮在 Windows 端复核了 Drive 四份测试快照的文件 ID 和 SHA-256。 [Drive 设置](../unified/README.md#有-google-账号时试用-drive-自动同步) · [无 Google 账号时用 USB](../desktop/WINDOWS.md)

## 与 beta.90 同题对比

两版用相同的本地模型和 PCM。安卓为断网的 12 GB Redmi Note 12 Turbo。Windows 使用隔离试用包。本表按整理或确认后的完整公式计分，口述备注另外核对。

| 样本 | 断网安卓 | Windows |
| --- | --- | --- |
| 上轮 44 段公式 | 36 → 43 / 44 | 37 → 42 / 44 |
| 本轮 44 段开发题 | 7 → 32 / 44 | 6 → 31 / 44 |
| 24 段独立留出题 | 0 → 19 / 24 | 0 → 19 / 24 |

安卓 234 段公式与对照音频的原稿逐字一致，82 段对照无新增误改。另有 36 段公开真人录音，中文、英文和中英混说各 12 段，原稿和整理结果与上一版一致。在 13 段两版都成功给出语音复核建议的录音中，beta.91 的复核中位耗时为 5.0 秒。另通过空白词频下的 12 条真机键盘测试，以及 Windows 的快捷键、插入、还原和撤销测试。

留出题中还有五段待修，涉及负数乘法、乘号误听和识别结果缺少公式与备注之间的标点。物理麦克风、第三方 Windows 编辑器和手机登录 Drive 后的后台同步待验收。

在安装了 Microsoft Kangkang 和 Microsoft Yaoyao 声线的 Windows 上，可以用下面的命令静音重现留出题的 36 个 WAV。两组声线的语速分别为 −1 和 +2，输出为 16 kHz 单声道 16 位 PCM。 [题目、参考答案和分组](tests/dictation-b91-pcm.tsv) · [生成脚本](tests/Write-DictationPcm.ps1) · [构建与测试](BUILD.md)

```powershell
.\unified\tests\Write-DictationPcm.ps1 -Cohort acceptance -OutputDirectory .\math-acceptance-wav
```

## English

### Android

Open the APK from the file manager and tap **Install** or **Update**. On a first install, enable Suishen Input and choose it as the keyboard. Type `2`, then `depingfang` in Full Pinyin or `depkfh` in Xiaohe and press Space for `2²`. The **123** layout also includes `²`, `³`, and `√`. [Powers and subscripts](BETA-81.md#english)

With the offline speech pack installed, hold Space to dictate. The raw transcript appears first. Tap **Format** to write an equation in Unicode and keep the surrounding note. An optional local recheck can help when a short Mandarin formula contains an unclear multiplier. Review it before **Apply formula**, or use **Restore draft**. [Speech and optional review packs](../README.en.md#add-offline-packs)

### Windows and learning sync

Extract the Windows preview, prepare uv, JDK 21 and the offline speech pack, and run `desktop/Start-Dictation.ps1`. Choose the model folder containing `tokens.txt`. In a supported editor, **Ctrl+Alt+R** starts or stops recording. Choose **Format** to review and **Ctrl+Alt+D** to insert. Use **Copy** in other editors. Both devices decode speech locally. Drive exchanges four dedicated Chinese and English learning snapshots after the phone signs in and grants access. Use USB on a phone without a Google account. The Windows-side Drive test verified the IDs and hashes of all four snapshots. [Windows setup](../desktop/DICTATION.md#english) · [Drive and USB setup](../unified/README.md#有-google-账号时试用-drive-自动同步)

### Paired tests against beta.90

The same PCM and local models were used in each pair. Android tests ran offline on a 12 GB Redmi Note 12 Turbo. Formula matches per group tested the formatted or confirmed equation.

| Fixture group | Offline Android | Windows preview |
| --- | --- | --- |
| 44 previous equations | 36 → 43 / 44 | 37 → 42 / 44 |
| 44 new development equations | 7 → 32 / 44 | 6 → 31 / 44 |
| 24 independent held-out equations | 0 → 19 / 24 | 0 → 19 / 24 |

The raw transcript matched beta.90 in 234 Android formula and control clips. The 82 controls gained no new incorrect edits. An additional 36 public recordings, 12 each in Mandarin, English and mixed speech, kept both the raw and formatted output unchanged. Recheck took a median 5.0 seconds over 13 clips for which both versions produced a recheck suggestion. Twelve additional keyboard cases passed on the test phone with fresh learning data. Windows shortcut, insert, restore and undo tests passed.

Five held-out clips still need work. They cover negative multiplication, a misheard multiplication operator, and a missing separator between an equation and its note. Physical microphones, third-party Windows editors, and Android background Drive sync after sign-in await testing. The PowerShell command above writes the 36 held-out WAV files without playback. [Fixtures and expected output](tests/dictation-b91-pcm.tsv) · [Generator](tests/Write-DictationPcm.ps1) · [Build and test notes](BUILD.md)
