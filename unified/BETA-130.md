# 随身输入 beta.130

[English](#english) · [Android 安装包](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.130/suishen-input-test-beta130-arm64.apk) · [SHA-256 校验](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.130/SHA256SUMS.txt)

1. 在手机文件管理器里打开 APK，点「安装」或「更新」。
2. 首次安装时，打开「随身输入（测试版）」，点「启用随身输入」并选中它。键盘就绪后点「试打」。

## 用拼音打公式

切到中文，连续输入一整段拼音。在候选栏看到公式后，按空格或点候选上屏。

| 想输入 | 雾凇全拼 | 小鹤双拼 |
| --- | --- | --- |
| `3²` | `sandepingfang` | `sjdepkfh` |
| `3²=9` | `sandepingfangdengyujiu` | `sjdepkfhdgyujq` |
| `2/5` | `wufenzhier` | `wuffvier` |
| `√49` | `genhaosishijiu` | `gfhcsiuijq` |
| `1+2` | `yijiaer` | `yijxer` |

「一加二」这种只有加减乘除的短算式保留普通候选在前，点 `1+2` 即可。完整的等式、分数、根号或上下标可以直接按空格。数字的整数部分支持 0 到 99，也可以拼「点」和逐位小数。例子里的公式都是可复制的 Unicode 文本。 [试打和对照样本](tests/keyboard-b130-formulas.tsv) · [原有平方、立方和下标快捷键](BETA-111.md#安装与试打)

## 电脑和手机

Windows 上依然可以用离线听写窗口说「三的平方等于九」。核对原稿后点「整理」，便可插入 `3²=9`。手机与电脑通过各自的本地听写处理录音，词频可通过专用 Drive 目录或 USB 交换。 [Windows 设置和试用包](../desktop/DICTATION.md) · [Drive 配对](README.md#有-google-账号时试用-drive-自动同步)

## English

[简体中文](#随身输入-beta130) · [Android installer](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.130/suishen-input-test-beta130-arm64.apk) · [SHA-256 checksums](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.130/SHA256SUMS.txt)

1. Open the APK in the phone’s file manager and choose **Install** or **Update**.
2. On a first install, open **Suishen Input (Test)**, tap **Enable Suishen Input**, and select the keyboard. Open **Practice** when the keyboard is ready.

### Type a formula in Pinyin

Switch to Chinese and type the entire formula phonetically. Press Space to insert the first suggestion or tap the formula in the candidate bar.

| To enter | Full Pinyin | Xiaohe Double Pinyin |
| --- | --- | --- |
| `3²` | `sandepingfang` | `sjdepkfh` |
| `3²=9` | `sandepingfangdengyujiu` | `sjdepkfhdgyujq` |
| `2/5` | `wufenzhier` | `wuffvier` |
| `√49` | `genhaosishijiu` | `gfhcsiuijq` |
| `1+2` | `yijiaer` | `yijxer` |

For a standalone calculation such as 一加二, the usual text stays first and `1+2` is available by tapping. Complete equations, fractions, roots and scripts can be inserted with Space. The whole-number part supports 0 through 99. Decimal digits can be spelled one by one after 点. The result is copyable Unicode text. [Practice and control cases](tests/keyboard-b130-formulas.tsv) · [Square, cube, and subscript shortcuts](BETA-111.md#english)

### Windows and Android

The Windows offline dictation window can format spoken “三的平方等于九” as `3²=9` after you review the raw text and choose **Format**. Each device processes speech locally. Use the dedicated Drive folder or USB to exchange learned words. [Windows setup and preview](../desktop/DICTATION.md#english) · [Drive setup](README.md#有-google-账号时试用-drive-自动同步)
