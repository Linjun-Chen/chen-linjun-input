# 随身输入 1.0.0-beta.103

[English](#english) · [私人下载与 SHA-256](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.103)

## 手机输入数学

1. 在手机的文件管理打开 ARM64 安装包，点「更新」。首次安装时点「安装」，再从随身输入首页启用键盘。
2. 输入 `2`，全拼打 `depingfang`，小鹤双拼打 `depkfh`，按空格得到 `2²`。键盘「123」页也有 `²`。打「求和符号」或「积分符号」再按空格可输入 `∑` 或 `∫`。

装好离线语音包后长按空格，说「二的平方等于四」。先看原稿，再点「整理」得到 `2²=4`。英语可以说 “Seven cubed equals three hundred forty-three”，整理成 `7³=343`。英语的百位、千位和逐位口述的小数也能排成算式。说错数字时请对照原稿核对，出现改词建议时可以逐项确认。 [语音增强包](../README.md#按需下载增强包)

## Windows 听写与 Drive

解压 Windows 试用 ZIP，按指南准备语音模型，再运行 `desktop/Start-Dictation.ps1`。在支持的编辑框按 **Ctrl+Alt+R** 开始，再按一次出原稿。点「整理」后按 **Ctrl+Alt+D** 插入，或点「复制」。 [Windows 安装和语音模型](../desktop/DICTATION.md)

Google Drive 的专用目录用来交换中英文词频快照。录音、原稿和整理在各自设备上处理。已从 Drive 回读四份测试快照，Windows 首次导入手机的两份词频，重复运行时导入零份。无 Google 账号的测试机可用 USB 交换，登录 Drive 的安卓手机息屏同步还需真机验收。 [Drive 设置](../desktop/DICTATION.md#手机和电脑交换词频) · [USB 设置](../desktop/WINDOWS.md)

## 同题对照

| 入口 | 上一版 | beta.103 |
| --- | ---: | ---: |
| 公式文字 | 7/35 | 35/35 |
| 12 GB Redmi Note 12 Turbo 静音回放 | 13/70 | 68/70 |
| Windows 试用包静音回放 | 13/71 | 69/71 |

手机和 Windows 两版各用同一套模型和同一批 PCM。两端的原稿逐条一致，42 条普通句子和不完整算式在两端都逐字保留。残余两错来自录音里的 “a thousand” 被听成 “eight thousand”，以及 “eight” 被听成 “eighth”。Windows 在隔离桌面验证了打开录音、看原稿、整理、插入、撤销和恢复原稿。实体麦克风待验收。

手机两版各从空白词频开始，22 组候选一致，实际按键上屏 14 项，覆盖全拼、小鹤、平方、积分和「平方米」。

## English

[Private downloads and SHA-256](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.103) · [简体中文](#随身输入-100-beta103)

### Maths on Android

1. Open the ARM64 APK in Android’s file manager and tap **Update**. On a first install, tap **Install** and enable the keyboard from the app home.
2. Enter `2`, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space for `2²`. The **123** page also includes `²`. Full symbol names such as 「求和符号」 and 「积分符号」 insert `∑` and `∫`.

With the offline speech pack installed, hold Space, dictate, and check the raw draft. Say “Seven cubed equals three hundred forty-three” and choose **Format** for `7³=343`. English hundreds, thousands and individually spoken decimal digits work inside formulas. Check dictated values in the raw draft and review any suggested edits before applying them. [Offline speech packs](../README.en.md#add-offline-packs)

### Windows and Drive

Extract the Windows preview ZIP, prepare the model, and run `desktop/Start-Dictation.ps1`. In a supported editor, press **Ctrl+Alt+R** to start and stop, choose **Format**, then use **Ctrl+Alt+D** to insert or choose **Copy**. [Windows setup and model](../desktop/DICTATION.md#english)

A dedicated Drive folder exchanges Chinese and English learning snapshots. Each device processes its own audio and drafts. The test read back four synthetic snapshots from Drive. Windows imported the two phone snapshots once, then skipped them on the second run. USB transfer is available for a phone without a Google account. Signed-in Android background sync with the screen off still needs device testing. [Drive setup](../desktop/DICTATION.md#english) · [USB setup](../desktop/WINDOWS.en.md)

### Paired tests

Exact formula matches rose from 7/35 to 35/35 in text, from 13/70 to 68/70 on the 12 GB Redmi Note 12 Turbo, and from 13/71 to 69/71 in the Windows preview. Each version used the same models and PCM. Raw recognition matched within each pair and all 42 prose or incomplete-expression controls stayed verbatim on both platforms. The two remaining recognition errors were “a thousand” transcribed as “eight thousand” and “eight” as “eighth”. The isolated Windows desktop verified formatting, insertion, undo, and raw draft restoration. Physical microphone testing remains pending.

With empty learning data on both Android versions, all 22 tested candidate lists matched and all 14 real insertions passed, including squared, integral, and 「平方米」 in Full Pinyin and Xiaohe.
