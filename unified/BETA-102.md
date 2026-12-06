# 随身输入 1.0.0-beta.102

[English](#english) · [私人下载与 SHA-256](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.102)

## 手机输入数学

1. 在手机文件管理打开 ARM64 安装包，点「安装」或「更新」。首次安装时，在随身输入首页点「启用随身输入」，然后在 Android 的键盘列表选中它。
2. 先输入 `2`，再打「的平方」，按空格得到 `2²`。全拼是 `depingfang`，小鹤双拼是 `depkfh`。也可以点键盘「123」里的 `²`。

完整打出「平方符号」「立方符号」「乘法符号」「除法符号」「正负号」「求和符号」「积分符号」，按空格即可输入 `²`、`³`、`×`、`÷`、`±`、`∑`、`∫`。这些是可用于聊天和笔记的 Unicode 字符。「平方米」和「平方根」照常输入。 [次方、上标和下标键序](BETA-100.md#手机安装和数学输入)

装好离线语音包后，长按空格说「二的平方等于四」，先看原稿，再点「整理」得到 `2²=4`。启用数字复核时，可以核对出现的建议再采用，也可以恢复原稿。本版也修复了轻声输入被自动收音结束后直接丢弃的问题。 [语音包与安装](../README.md#按需下载增强包)

## Windows 和 Google Drive

在 Windows beta.99 试用窗口运行听写时，按 **Ctrl+Alt+R** 开始和结束。点「整理」后，可用 **Ctrl+Alt+D** 把核对过的公式插入支持的原生编辑框，或用「复制」粘贴。离线复测把普通话录音整理成 `2²=4`，也把单独一句「的平方」整理成 `²`。英语复测中，识别出的 “Seven cubed equals three hundred forty three” 暂时保留为文字。 [Windows 听写安装](../desktop/DICTATION.md)

两端可以通过一个专用 Drive 目录交换中英文学习词频。音频和听写稿在各自设备本地处理。本轮读回并校验四份测试快照，两份手机快照都合并到独立的 Windows Rime 实例。重复导入为零，英文快照损坏时整次导入停止。手机登录 Drive 后的息屏同步和实体麦克风仍待验收。没有 Google 账号时可用 USB 交换。 [Drive 设置](../desktop/DICTATION.md#手机和电脑交换词频) · [USB 设置](../desktop/WINDOWS.md)

## 与 beta.101 同题复测

12 GB Redmi Note 12 Turbo 两版都从空白词频开始。10 个符号键序的首选命中从 0/10 提高到 10/10，12 个词语对照的候选保持一致。全拼和小鹤实测各上屏 7 项，包括接在数字后面的 `²` 和完整词「平方米」。

在隔离的 Windows Rime 中，两版各从空白会话跑 2,699 个键序。7 个符号按全拼和小鹤各测一次，首选命中从 0/14 提高到 14/14。其余 2,685 个对照的前七候选保持一致。

两版用同一套模型和 133 段离线 PCM 做静音回放。42 段轻声自动结束样本的出稿数从 0 提高到 41，出稿内容和同音频手动结束时一致。28 段无语音样本和 3 段取消样本均为空白。收音未检测到足量语音时，两版都等到 8 秒再自动结束。

## English

[Private download and SHA-256](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.102) · [中文](#随身输入-100-beta102)

### Type maths on Android

1. Open the ARM64 APK in your file manager and tap **Install** or **Update**. On a first install, enable Suishen Input, then choose it in Android's keyboard list.
2. Enter `2`, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space for `2²`. You can also tap `²` on the **123** page.

Type a full symbol name such as 「平方符号」 or 「积分符号」 and press Space to enter `²` or `∫`. The seven shortcuts cover `²`, `³`, `×`, `÷`, `±`, `∑`, and `∫`. Continue typing everyday words such as 「平方米」 and 「平方根」 as usual. [Powers, superscripts and subscripts](BETA-100.md#english)

With the offline speech pack installed, hold Space to dictate. Review the raw draft and select **Format** to turn the Mandarin phrase 「二的平方等于四」 into `2²=4`. If number review is enabled, check any suggestion before applying it. Choose **Restore original** to go back to the raw text. This update also fixes a case where quiet speech could be discarded at automatic stop. [Offline speech pack](../README.en.md#add-offline-packs)

### Windows and Google Drive

Use **Ctrl+Alt+R** in the Windows beta.99 preview to start or stop. Choose **Format**, then press **Ctrl+Alt+D** to insert reviewed text in a supported native editor, or use **Copy**. Silent file replay produced `2²=4` and a standalone `²` from Mandarin clips. The English sample “Seven cubed equals three hundred forty three” remained plain text after formatting. [Windows dictation setup](../desktop/DICTATION.md#english)

The devices can exchange Chinese and English learning snapshots through a dedicated Drive folder. Audio and drafts are processed locally. All four synthetic Drive files matched their checksums, and the isolated Windows Rime profile merged both phone snapshots. A repeat import added zero files, and a corrupt English snapshot prevented either import. Physical microphones and signed-in Android background sync with the display off still need testing. Use USB on a phone without a Google account. [Drive setup](../desktop/DICTATION.md#english) · [USB setup](../desktop/WINDOWS.en.md)

### Paired checks against beta.101

Both builds started with empty learning data on the 12 GB Redmi Note 12 Turbo. The 10 symbol sequences went from 0/10 to 10/10 first choices. The 12 word controls kept the same candidates. Actual insertion passed for seven cases each in Full Pinyin and Xiaohe, including `²` after a digit and the whole word 「平方米」.

In an isolated Windows Rime profile, each build tested 2,699 key sequences with a blank session for each case. The seven symbols in Full Pinyin and Xiaohe went from 0/14 to 14/14 first choices. The other 2,685 controls kept identical top-seven candidates.

Both builds replayed the same 133 offline PCM cases silently with identical models. Automatic stops produced transcripts for 41 of 42 quiet speech clips, up from zero. The 41 transcripts matched the results from manually stopping the same audio. All 28 non-speech clips and all three cancelled clips stayed blank. Both builds waited eight seconds before ending a capture that had detected insufficient speech.
