# beta.64 数学输入

[English](#english) · [Windows 听写与词频同步](../desktop/DICTATION.md)

1. 打开 [beta.64 ARM64 安装包](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.64/suishen-input-test-beta64-arm64.apk)，按 Android 提示安装或更新。
2. 打开「试打」。先输入 `x`，再用全拼打 `depingfang`，或用小鹤双拼打 `depkfh`，点候选 `²`。数字、平方、立方、根号和运算符也可以从「123」点选。 [更多数学符号码](BETA-62.md)
3. 导入离线语音包后，在键盘长按空格说话。先看原稿，再点 **整理**。需要回退时点 **换回原文**。 [离线语音包](../README.md#按需下载增强包)

| 说法 | 整理结果 |
| --- | --- |
| 的平方 | `²` |
| 三分之二 | `2/3` |
| 二除以三分之一 | `2÷(1/3)` |
| 左括号二加三右括号的平方 | `(2+3)²` |
| 二的负三次方 | `2⁻³` |

公式以 Unicode 文本上屏，可粘贴到聊天和笔记。请在原稿里核对变量字母、数字和运算符。普通说明句、单位和不完整的算式按原有方式处理。

在 Redmi Note 12 Turbo 上，以空学习词频复测了首屏候选，以及在「123」输入 `2²+3³`。词库与 beta.63 逐文件校验一致。两版回放同一批 64 条合成音频，64 条原稿逐条一致，本轮新增公式的整理逐字命中从 0/48 升到 48/48，16 条普通输入或歧义输入的整理结果与 beta.63 一致。Windows 用同一批音频也得到 48/48。本轮回放走 PCM，无需播放声音。 [中文与英文合成语音样本](tests/dictation-b64-pcm.tsv) · [整理回归样本](tests/dictation.tsv)

安装包 SHA-256 为 `ffcb4261d5f9f00f47a3e4857a0c0149db898b9f5964e33f24f83b43b7934b1e`，构建提交为 `065ad09892cd506ef722e408110f2087f5fa9976`。 [下载校验清单](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.64/SHA256SUMS.txt)

## English

1. Open the [beta.64 ARM64 APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.64/suishen-input-test-beta64-arm64.apk) and follow Android’s install or update prompt.
2. In **Practice**, enter `x`, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and select `²`. **123** also offers superscripts, square roots, and operators. [More math shortcuts](BETA-62.md#english)
3. Import an offline speech pack. Hold space to speak, check the raw draft, and tap **Format**. Tap **Restore original** to undo. [Offline speech packs](../README.en.md#add-offline-packs)

| Say | Result |
| --- | --- |
| superscript two | `²` |
| two thirds | `2/3` |
| open parenthesis two plus three close parenthesis squared | `(2+3)²` |
| two to the power of negative three | `2⁻³` |

The output is Unicode text you can paste into chats and notes. Check the variable letters, numbers, and operators in the raw draft. The usual formatting applies to prose, units, and incomplete expressions.

First-page touch selections and `2²+3³` on the number panel passed on a Redmi Note 12 Turbo with empty learned history. The dictionary files match beta.63 byte for byte. The same 64 synthetic audio clips produced identical raw transcripts in both builds. Exact formatting matches on the new math cases increased from 0/48 to 48/48, and all 16 controls matched beta.63. Windows also matched all 48 formulas. The tests feed PCM directly. [Recording prompts](tests/dictation-b64-pcm.tsv) · [Windows guide](../desktop/DICTATION.md#english) · [APK checksum](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.64/SHA256SUMS.txt)
