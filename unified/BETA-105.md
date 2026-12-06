# 随身输入 1.0.0-beta.105

[English](#english) · [私人下载与校验清单](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.105)

## 手机打字和听写

1. 用文件管理打开 ARM64 安装包，点「更新」。首次安装时，从随身输入首页启用键盘。
2. 先输入数字或字母，再打「的平方」并按空格。全拼是 `depingfang`，小鹤双拼是 `depkfh`，例如 `2²`。也可在「123」页点 `²`。打「立方符号」「求和符号」「积分符号」可输入 `³`、`∑`、`∫`。

装好离线语音包后，长按空格，说「二的平方等于四」，看原稿后点「整理」，得到 `2²=4`。英语可说 “seven raised to the power of three equals three hundred forty-three”，整理为 `7³=343`。需要复核数字时，可以先核对建议，再点「采用公式」。也可以恢复原稿。 [语音包下载](../README.md#按需下载增强包)

## Windows 听写和词频

解压 Windows 试用包，按指南准备本地模型后运行 `desktop/Start-Dictation.ps1`。按 **Ctrl+Alt+R** 开始听写，再按一次出原稿。整理后，按 **Ctrl+Alt+D** 把文字插入支持的原生编辑框，或复制到其他应用。 [Windows 安装和快捷键](../desktop/DICTATION.md)

手机和 Windows 通过专用 Google Drive 文件夹交换中英文词频。录音和稿件在各自设备上处理。Windows 已复验导入两份测试词频、跳过重复导入、拒绝未写完的快照。手机没有 Google 账号时可用 USB。实体麦克风和已登录安卓手机的息屏同步仍待验收。 [Drive 设置](../desktop/DICTATION.md#手机和电脑交换词频) · [USB 设置](../desktop/WINDOWS.md)

## 静音对照

| 独立新题 | beta.104 | beta.105 |
| --- | ---: | ---: |
| Redmi Note 12 Turbo（12 GB） | 15/38 | 25/38 |
| Windows 预览版 | 15/38 | 24/38 |

两版使用相同的模型和录音。25 条新测试文本各读两遍，其中 38 段是算式，12 段是普通语句。两端原稿逐条相同，普通语句的处理结果也相同。故意念错的等式用于检查程序会否擅自改数字。现有识别器仍会把 “raised” 听成 “rays”，导致一些算式留在原稿里。另在 Windows 用本地小模型复听 40 段新录音。模型找回了 6 个公式，也把一句照读的 “three rays to the fourth power” 误提议成了公式，因此只保留实验结果。

在另一批用于排查问题的 84 段算式上，手机从 72/84 提高到 74/84，Windows 从 71/84 提高到 73/84。手机从空白学习词频复验了 22 组候选和 14 次实际按键上屏。Windows 原生编辑框复验通过插入、撤销、确认建议和恢复原稿。

## English

[Private downloads and SHA-256](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.105)

### Maths on Android

Open the ARM64 APK in the Android file manager and choose **Update**. On a first install, enable the keyboard from the app home. Enter a number or letter, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space. Enter `2` first to produce `2²`. You can also tap `²` on the **123** page. The full Chinese names for the symbols insert `³`, `∑`, and `∫`.

Hold Space to dictate with the offline speech pack. Review the raw draft and choose **Format**. For example, “seven raised to the power of three equals three hundred forty-three” becomes `7³=343`. Check any number suggestion before choosing **Apply formula**. **Restore draft** brings back the original. [Speech packs](../README.en.md#add-offline-packs)

### Windows dictation and learned words

Extract the Windows preview ZIP, prepare the offline model, and run `desktop/Start-Dictation.ps1`. Use **Ctrl+Alt+R** to start and stop dictation. After reviewing the draft, press **Ctrl+Alt+D** in a supported native editor or copy the text to another app. [Windows setup and shortcuts](../desktop/DICTATION.md#english)

The two devices exchange Chinese and English learning snapshots through a dedicated Google Drive folder. Each device processes its own audio and drafts. Windows verified importing two test snapshots, skipping duplicates, and rejecting an incomplete snapshot. A phone without a Google account can use USB. Physical microphones and signed-in Android syncing with the screen off still need device testing. [Drive settings](../desktop/DICTATION.md#english) · [USB setup](../desktop/WINDOWS.en.md)

### Silent comparison

On 38 fresh synthetic equations, exact output rose from 15 to 25 on Android and from 15 to 24 on Windows. Each version used the same models and PCM. Raw drafts were identical in every pair, and output for 12 plain-text controls stayed the same. The test included deliberately wrong equations to catch changes to spoken numbers. The recognizer still sometimes transcribes “raised” as “rays”. An experimental second model on Windows recovered six formulas in a separate 40-clip trial. It also suggested a formula for a deliberately literal reading of “three rays to the fourth power”, so the model stays in the lab.

On 84 separate equations used to investigate errors, Android rose from 72 to 74 exact matches and Windows from 71 to 73. Android verified 22 candidate lists and 14 insertions from empty learning data. The Windows native editor test covered insertion, undo, suggestion confirmation, and restoring the draft.
