# 随身输入 beta.158

[English](#english) · [Android 测试 APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.158/suishen-input-test-beta158-arm64.apk) · [Windows 听写试用包](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.158/suishen-input-windows-beta158-dictation-preview.zip)

## 输入平方

底数已经上屏时，雾凇全拼输入 `depingfang` 再按空格，把 `²` 接在底数后。小鹤双拼用 `depkfh`。例如打完 `2` 再输入「的平方」，上屏就是 `2²`。也可以一次输入 `xdepingfang` 得到 `x²`。 [其他数学按键](BETA-156.md)

## 口述函数

手机长按空格开始听写。Windows 打开听写窗口后，用 **Ctrl+Alt+R** 开始和结束。两边都先出原稿，点「整理」转换可以明确识别的公式。说出两边的括号，明确函数的参数范围。

| 说法 | 整理后 |
| --- | --- |
| 余弦左括号零右括号等于一 | `cos(0)=1` |
| 自然对数左括号一右括号等于零 | `ln(1)=0` |
| 公式是 cosine 左括号零右括号等于一 | 公式是 `cos(0)=1` |

支持正弦、余弦、正切、反三角函数、自然和常用对数、绝对值。整理后可以换回原稿。Windows 按 **Ctrl+Alt+D** 插入支持的编辑框。网页编辑框可复制粘贴。 [Windows 安装和快捷键](../desktop/DICTATION.md)

## 连接手机和电脑

Google Drive 的专用目录交换中英文词频。键盘和听写在各自设备上运行。登录了 Google 账号的手机可授权词频文件并开启自动同步。没有 Google 账号的手机可用 USB 交换。 [Drive 设置](../desktop/DICTATION.md#手机和电脑交换词频) · [USB 设置](../desktop/WINDOWS.md)

## Android 静音对照

两版使用相同的本地模型和音频，每次从空的测试词频开始。54 道中、英和混说的函数文本，上一版转换 0 道，本版转换 54 道。另测 16 条常见表达及不完整算式，均保留原文。5 条已有算式照常整理。10 段合成公式音频从 0 段正确整理到 9 段，另有一段把「一」听成「移」，保留原稿。真机实测连续输入 `2` 和「的平方」得到 `2²`。

## English

[简体中文](#随身输入-beta158) · [Android test APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.158/suishen-input-test-beta158-arm64.apk) · [Windows dictation preview](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.158/suishen-input-windows-beta158-dictation-preview.zip)

### Type an exponent

After entering a base, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe and press Space. That appends `²`, so `2` becomes `2²`. You can also type `xdepingfang` in one composition for `x²`. [More math keystrokes](BETA-156.md#english)

### Dictate a function

Hold Space on Android to start dictating. With the Windows dictation window open, press **Ctrl+Alt+R** to start and again to stop. Review the raw draft, then choose **Format**. Speak both parentheses to mark the argument.

| Say | Formatted result |
| --- | --- |
| cosine open parenthesis zero close parenthesis equals one | `cos(0)=1` |
| natural log open parenthesis one close parenthesis equals zero | `ln(1)=0` |
| 公式是 cosine 左括号零右括号等于一 | 公式是 `cos(0)=1` |

The formatter supports sine, cosine, tangent, inverse trigonometric functions, natural and common logarithms, and absolute value. You can restore the original draft. Press **Ctrl+Alt+D** to insert into a supported Windows editor, or copy and paste into a browser field. [Windows setup and keyboard shortcuts](../desktop/DICTATION.md#english)

### Connect the phone and computer

A dedicated Google Drive folder exchanges Chinese and English learning snapshots. Both devices recognize speech locally. Sign in to Google on the phone to grant access to the snapshot files and enable automatic sync. USB exchange also works. [Drive setup](../desktop/DICTATION.md#phone-and-computer-learning-sync) · [USB setup](../desktop/WINDOWS.en.md)

### Silent Android comparison

Both builds used the same local models and audio and started with empty test learning data. Correct formatting increased from 0 to 54 out of 54 Chinese, English and mixed function transcripts. All 16 ordinary or incomplete phrases were preserved, and five existing formulas still formatted correctly. Ten synthetic recordings improved from 0 to 9 correctly formatted results. In the remaining recording the recognizer heard 移 for 一 and the formatter kept the draft. A phone test entered `2²` by typing the base, then appending the exponent.
