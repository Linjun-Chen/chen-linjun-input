# 随身输入 beta.170

[English](#english) · [Android APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.170/suishen-input-test-beta170-arm64.apk) · [Windows 听写试用包](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.170/suishen-input-windows-beta170-dictation-preview.zip)

## 打字和口述

先打出底数，再输入「得平方」的全拼 `depingfang` 或小鹤 `depkfh`，按空格就能在数字或字母后加 `²`。也可在手机键盘的「123」页点 `²`。 [根号、幂和键码](BETA-168.md) · [分式与上下标](BETA-152.md)

手机上长按空格开始离线语音。Windows 试用包准备好模型后，在目标编辑框按 **Ctrl+Alt+R** 录音，再按一次显示原稿。两端都先显示原稿，点「整理」生成公式，需要时可以换回原稿。

| 口述 | 整理结果 |
| --- | --- |
| 得平方 | `²` |
| 二的平方等于四 | `2²=4` |
| 九的平方根等于三 | `√9=3` |
| 八的立方根等于二 | `∛8=2` |
| The cube root of eight equals two | `∛8=2` |

带分数或多个运算的根式可读出「左括号」和「右括号」来明确范围。「我们继续讨论平方根」等日常句子保留文字。输出为可复制的 Unicode 文本。

Windows 的 **Ctrl+Alt+D** 可把内容插到支持的原生编辑框。浏览器里可以点「复制」再粘贴。 [安装、模型和快捷键](../desktop/DICTATION.md)

## 手机与电脑同步

两端分别离线听写。Google Drive 的专用目录交换中文和英文选词快照。手机登录 Drive 并授权四个快照文件后可以安排后台同步。无账号的手机可以用 USB。 [Drive 设置](README.md#有-google-账号时试用-drive-自动同步) · [USB 设置](../desktop/WINDOWS.md)

## 拼音候选对照

全拼和简拼混打时，候选尾部优先收回读音与输入更贴合的词。两组预先冻结的留出样本共 1,710 条，前七项命中由 1,446 提升到 1,452。所有样本的前五项顺序一致。4,587 条常用输入和 640 条完整拼音对照的前七项顺序一致。

## English

[简体中文](#随身输入-beta170) · [Android APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.170/suishen-input-test-beta170-arm64.apk) · [Windows dictation preview](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.170/suishen-input-windows-beta170-dictation-preview.zip)

To append `²` to an existing number or letter, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe and press Space. On Android, the **123** panel also has a `²` key. [Keystrokes for roots and powers](BETA-168.md#english) · [Fractions and scripts](BETA-152.md#english)

Hold Space on Android to start offline dictation. On Windows, press **Ctrl+Alt+R** in a supported editor to record and press it again to get the raw draft. Choose **Format** on either device to see the equation. You can restore the original draft.

| Say | Formatted text |
| --- | --- |
| 得平方 | `²` |
| Two squared equals four | `2²=4` |
| 九的平方根等于三 | `√9=3` |
| 八的立方根等于二 | `∛8=2` |
| The cube root of eight equals two | `∛8=2` |

Speak both parentheses to indicate a fraction or arithmetic under a radical. Ordinary prose about roots stays as text. Equations use Unicode text.

On Windows, **Ctrl+Alt+D** inserts the draft in supported native controls. For browser editors, use **Copy** and paste. [Setup, speech models, and shortcuts](../desktop/DICTATION.md#english)

Google Drive exchanges Chinese and English learning snapshots. Each device runs dictation offline. Sign in and grant access to the four snapshot files to schedule background sync on Android. USB works without a Drive account. [Learning sync setup](../desktop/DICTATION.md#phone-and-computer-learning-sync) · [USB setup](../desktop/WINDOWS.en.md)

The mixed full and abbreviated Pinyin change raised top-seven hits from 1,446 to 1,452 across 1,710 frozen holdout cases. The first five candidates stayed in the same order. The top seven also stayed in order for 4,587 common controls and 640 full-spelling controls.
