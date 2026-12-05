# 随身输入 1.0.0-beta.93

[English](#english) · [私人下载和 SHA-256](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.93)

## 手机打字和口述

1. 打开 APK，点「安装」或「更新」。首次安装后，在首页点「启用随身输入」，然后在系统列表里选中它。
2. 在「试打」输入 `2`，回到拼音键面，打「得平方」的全拼 `depingfang` 或小鹤双拼 `depkfh`，按空格得到 `2²`。「123」键面有 `²`、`³`、`√` 和运算符。 [次方、下标和分数示例](BETA-81.md)

安装离线语音包后，长按空格说「公式是一百二十除以八等于十五，折痕留在最后一列」。先看原稿，再点「整理」。软件可给出 `120÷8=15` 的建议，核对后点「采用公式」。备注沿用原识别文字，点「换回原稿」可以撤销。口述开头明确说「请保留原文」时，整理会保留整段原稿。 [离线语音包](../README.md#按需下载增强包)

## Windows 听写和词频同步

1. 解压 Windows 试用包。准备 uv、JDK 21 和离线语音包，再运行 `desktop/Start-Dictation.ps1`。选择含 `tokens.txt` 的模型目录。
2. 在支持的编辑框按 **Ctrl+Alt+R** 开始或停止。整理并核对原稿后，按 **Ctrl+Alt+D** 插入，也可以复制。 [Windows 安装和听写](../desktop/DICTATION.md)

语音在各自设备上识别。两边通过私人 Drive 目录交换中英文选词快照，本轮复核了四份测试文件的 ID 和 SHA-256。Windows 在临时目录走通了接收和发布，重复执行时没有重复记录。手机登录 Drive 后，可在「词频 → Google Drive」连接四份快照。这台测试机无 Google 账号，使用 USB 交换。手机登录后的后台自动同步仍待真机验收。 [Drive 设置](../unified/README.md#有-google-账号时试用-drive-自动同步) · [USB 设置](../desktop/WINDOWS.md)

## 与 beta.92 同题对照

每对使用相同离线模型与 PCM。安卓是断网的 12 GB Redmi Note 12 Turbo，Windows 使用解压后的试用包。以下命中数按整理或确认后的完整公式计算。

| 样本 | 断网安卓 | Windows |
| --- | --- | --- |
| 本轮固定题集的 16 段公式 | 4 → 16 / 16 | 4 → 16 / 16 |
| 复验前一批 24 段公式 | 9 → 24 / 24 | 11 → 24 / 24 |

固定题集使用两种合成声线，包括 20 段对照。本轮用它发现并复验了「十一的平方」错听成「十亿的平方」且紧接备注的情形。安卓 88 段原稿与 beta.92 逐字一致。另外静音回放 36 段公开真人录音，中文、英文和中英混说各 12 段。两版原稿和整理结果一致。真机以空白学习状态通过 12 条数学按键测试。Windows 通过插入、撤销、恢复原稿和快捷键检查。

本轮按完整公式计分。备注里的同音字沿用语音识别。物理麦克风和第三方 Windows 编辑器仍待验收。

PowerShell 7 可静音重现固定题集的 36 段 16 kHz 单声道 16 位 WAV，需要 Microsoft Kangkang 和 Microsoft Yaoyao 两种声线。 [试题和预期输出](tests/dictation-b93-pcm.tsv) · [生成工具](tests/Write-DictationPcm.ps1)

```powershell
.\unified\tests\Write-DictationPcm.ps1 -FixtureFile .\unified\tests\dictation-b93-pcm.tsv -Cohort acceptance -OutputDirectory .\math-acceptance-wav
```

## English

### Android

Open the APK, then tap **Install** or **Update**. On a first install, enable Suishen Input and select it as your keyboard. Type `2`, return to Pinyin, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space for `2²`. Find more symbols under **123**. [Math shortcuts](BETA-81.md#english)

With the offline speech pack installed, hold Space to dictate. Review the raw draft, choose **Format**, and apply a formula suggestion after reviewing it. The note keeps its recognized wording. **Restore draft** recovers the original. Start with “please keep the original wording” to leave the raw draft verbatim. [Offline packs](../README.en.md#add-offline-packs)

### Windows and Drive

Extract the Windows preview. With uv, JDK 21 and the offline speech pack ready, run `desktop/Start-Dictation.ps1` and select the folder containing `tokens.txt`. In a supported editor, **Ctrl+Alt+R** starts or stops dictation and **Ctrl+Alt+D** inserts the reviewed text. Inference runs locally. The private Drive folder exchanges four Chinese and English learning snapshots. The Windows exchange command sent and received both languages in a temporary fixture. A second run made zero writes. This test phone uses USB. Drive background sync awaits a signed-in Android test. [Windows setup](../desktop/DICTATION.md#english) · [Drive setup](../unified/README.md#有-google-账号时试用-drive-自动同步)

### Paired tests against beta.92

| Fixture group | Offline Android | Windows |
| --- | --- | --- |
| 16 formula clips in the frozen set | 4 → 16 / 16 | 4 → 16 / 16 |
| 24 formula clips in the preceding round | 9 → 24 / 24 | 11 → 24 / 24 |

The frozen set uses two synthetic voices and includes 20 control clips. It exposed the mishearing of “eleven squared” with a trailing note and verified the fix. Across 88 paired clips the Android raw transcripts were identical. A separate replay of 36 public recordings gave identical raw and formatted output. 12 math keyboard cases passed with empty learning data. The Windows preview passed hotkey, insertion, undo, and restore checks. These scores cover complete equations. The surrounding notes retain the recognizer's wording. Physical microphones and third-party Windows editors still need testing.

The PowerShell example above generates the 36 frozen clips as 16 kHz mono, 16-bit WAV files with no playback. [Fixtures and answers](tests/dictation-b93-pcm.tsv) · [Build](BUILD.md)
