# beta.63 数学输入 / Math input

[English](#english) · [Windows 离线口述与词频同步](../desktop/DICTATION.md)

1. 打开 [beta.63 ARM64 安装包](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.63/suishen-input-test-beta63-arm64.apk)，按系统提示安装或更新。
2. 在随身输入首页打开「试打」。全拼输入 `depingfang`，小鹤双拼输入 `depkfh`，点候选 `²`。要输入 `x²`，先上屏 `x`。也可以点「123」顶部的 `²`、`³`、`√` 和运算符。 [更多符号码](BETA-62.md)

装好离线语音包后，长按空格说「x 的平方加 y 的平方等于 z 的平方」。先看识别原稿，再点 **整理** 得到 `x²+y²=z²`。「换回原文」可撤销整理。语音支持平方、立方、0 到 99 的整数次方、平方根、四则运算和比较。完整算式可以直接说，或用「公式是」「算式是」开头。文本里的单位、路径和说明句按原有方式处理。 [离线语音包](../README.md#按需下载增强包) · [公式与普通句回归](tests/dictation.tsv)

识别时若把 `z` 听成 `c`，整理沿用识别出来的字母。可以在原稿里修正，或点「换回原文」再编辑。公式输出是可直接粘贴的 Unicode 文本，适合聊天和普通笔记。

净新增 330 个词面，涉及数学、统计、地名和物种。全拼和小鹤的完整编码扩展表各有 14,166 个词面。「室町幕府」增加 `shi ting mu fu`，「阿其所好」按成语读音用 `e qi suo hao`。 [词表来源](dictionaries/exact-words.json) · [「町」的日语地名读音](https://kotobank.jp/zhjaword/%E7%94%BA) · [「阿其所好」读音](https://dict.idioms.moe.edu.tw/idiomView.jsp?ID=1796&la=0&webMd=1)

在 Redmi Note 12 Turbo 上，两个修正读音都能从第一屏点选。「饺子」和平方符号也通过了点选验证，数字页实测可直接输入 `2²+3³`。两版都回放了同一批 52 条合成语音。40 条公式的逐字命中从 0 条升到 24 条，另有 12 条只差变量大小写。12 条普通输入的整理结果逐条一致。识别原稿与 beta.62 相同。

新增词的 660 条完整编码都进前七，少打一键时有 510/660 条进前七。独立题集用 2,600 个词面和 160 组近音词检验旧词排序。每题从空学习词频开始。 [新增词键序](tests/keyboard-b63-catalog.json) · [独立题集](tests/keyboard-b63-holdout.tsv) · [成语与读音](tests/keyboard-b63-readings.json) · [合成音频题目](tests/dictation-b63-pcm.tsv)

用 Windows librime 回放 41,212 条键序。807 条新进前七，两条因修正旧读音退出，其余原本在前七的候选均留在前七。

音频题目表里的 `SAME_AS_BASELINE` 表示整理稿须与 beta.62 一致。

维护者可用 beta.62 APK、固定版本的万象 `diming.dict.yaml` 和 `shengwu.dict.yaml` 复算扩展表。 [固定版本与校验](dictionaries/exact-words.json)

```sh
python unified/build_exact_dictionary.py --prior-apk BETA62_APK --extend-existing --batch beta63 --topics TOPIC_DIRECTORY --editorial unified/dictionaries/editorial-beta63.tsv --output OUTPUT_DIRECTORY
```

ARM64 APK 的 SHA-256 为 `67f7881457704d4843745f3cdd6da2c140f4b6af1db5d5e0c06d3135ae9becff`。构建提交为 `6cdb82babe57374ad83b90997d4c294e3b495ae1`。 [下载校验清单](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.63/SHA256SUMS.txt)

## English

1. Open the [beta.63 ARM64 APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.63/suishen-input-test-beta63-arm64.apk) and follow the Android install or update prompt.
2. In **Practice**, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, then select `²`. To write `x²`, enter `x` first. The top row under **123** also has superscripts, square roots, and operators. [More math shortcuts](BETA-62.md#english)

With an offline voice pack installed, hold space and say “x squared plus y squared equals z squared.” Check the raw transcript, then tap **Format** to write `x²+y²=z²`. Tap **Restore original** to undo the edit. Formatting supports squares, cubes, integer exponents from 0 to 99, square roots, arithmetic and comparisons. It handles complete expressions, keeping units and prose in their usual form. [Offline voice packs](../README.en.md#add-offline-packs) · [Formula and prose cases](tests/dictation.tsv)

Formatting uses the variable that speech recognition heard. If it hears `c` for `z`, check the transcript and edit the letter. The result is Unicode text that can be pasted into a chat or a note.

This release adds 330 terms in maths, statistics, geography and taxonomy. The Full Pinyin and Xiaohe exact-code tables each contain 14,166 terms, with reviewed readings for 室町幕府 and 阿其所好. Use the command above and the pinned source files to regenerate the tables. [Dictionary manifest](dictionaries/exact-words.json) · [APK checksum](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.63/SHA256SUMS.txt)

Touchscreen checks passed on the Redmi Note 12 Turbo, including typing `2²+3³` on the number page. In a paired replay of 52 synthetic speech clips, exact formula matches rose from 0 to 24 out of 40. Another 12 differed only in variable case. The raw transcripts and all 12 ordinary formatting controls matched the beta.62 baseline.

All 660 full codes for the new terms reached the top seven. With the last key omitted, 510 of 660 reached the top seven. The independent set adds 2,600 word forms and 160 sets of similar-sounding words. Each case starts without learned words. [New word cases](tests/keyboard-b63-catalog.json) · [Independent vocabulary](tests/keyboard-b63-holdout.tsv) · [Reading cases](tests/keyboard-b63-readings.json) · [Synthetic speech prompts](tests/dictation-b63-pcm.tsv)

In a Windows librime replay of 41,212 key sequences, 807 targets entered the top seven. Two outdated readings were removed. All other targets that started in the top seven stayed there.

In the audio fixture, `SAME_AS_BASELINE` means the formatted text must match beta.62.
