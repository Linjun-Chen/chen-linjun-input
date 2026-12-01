# beta.62 数学输入与词库 / Math symbols and vocabulary

[English](#english) · [Windows 口述验证](../desktop/DICTATION.md)

1. 安装 [beta.62 隔离测试 APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.62/suishen-input-test-beta62-arm64.apk)，在随身输入首页打开「试打」。
2. 输入 `depingfang`，点候选 `²`。小鹤用 `depkfh`。要输入 `x²`，先打好 `x`，再接平方。「123」面板顶部也能直接点 `²`、`³`、`√`、`×`、`÷`、`±` 和 `π`。例如在同一面板点 `2`、`²`、`+`、`3`、`³` 可输入 `2²+3³`。点 `ABC` 回到字母键盘。

全拼和小鹤还支持输入「立方」「根号」「乘法符号」「除法符号」「正负号」查对应符号。用完整说法查乘除符号可保留普通短码候选，例如「程颢」仍能在全拼 `chenghao` 的前七找到。复杂公式可用这些字符组合，显示以当前应用的字体和编辑框为准。 [数学候选用例](tests/keyboard-b62-math.json)

新增 239 个词面，包括「平方根化简」「上下标输入」「观景台步道」和材料术语。完整编码扩展表分别收录 13,836 个词面，其中包括修正后的「一矢中的」。该成语的「的」念 `di`，在全拼输入 `yishizhongdi`，在小鹤输入 `yiuivsdi`。「一是种地」保留同码首选。新增成语「一矢之地」是另一组输入。 [词表和读音变更](dictionaries/exact-words.json) · [一矢之地](https://dict.revised.moe.edu.tw/dictView.jsp?ID=149683&la=0&powerMode=0) · [中的读音](https://dict.concised.moe.edu.tw/dictView.jsp?ID=40239&la=0&powerMode=0)

与 beta.61 对照回放 34,030 条键序，每题从空白学习状态开始。数学符号的前七命中从 4/16 提高到 16/16，新增词的 946 条完整拼音和补全用例均进前七。普通候选通过回归。独立题集收录 3,200 个未用于导入的词面以及 160 组近音对照。 [独立词表](tests/keyboard-b62-holdout.tsv) · [成语和同音对照](tests/keyboard-b62-readings.json)

Redmi Note 12 Turbo 已通过全拼和小鹤的 4 条符号候选点选，也用「123」输入并回读了 `2²+3³`。Windows 原型已用同一批公开录音和本地模型跑通中文、英文和混说。 [电脑口述与同步验证](../desktop/DICTATION.md)

beta.62 ARM64 安装包的 SHA-256 为 `76f7eb9827a91fbd8795590a132b17dedbf847c79366c45b5847298c67f923ce`。构建提交为 `34ae2c535ecf4cd275212b8db779e787f003457d`。 [下载校验清单](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.62/SHA256SUMS.txt)

维护者可用 beta.61 APK 和固定版本的万象 `huaxue.dict.yaml` 复算两张表。 [来源与版本](dictionaries/exact-words.json)

```sh
python unified/build_exact_dictionary.py --prior-apk BETA61_APK --extend-existing --batch beta62 --topics TOPIC_DIRECTORY --editorial unified/dictionaries/editorial-beta62.tsv --output OUTPUT_DIRECTORY
```

## English

1. Install the [isolated beta.62 APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.62/suishen-input-test-beta62-arm64.apk) and open **Practice** on the app home screen.
2. Type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, then tap `²`. Commit the base first to write `x²`. The top row under **123** also offers `²`, `³`, `√`, `×`, `÷`, `±`, and `π`. For example, tap `2`, `²`, `+`, `3`, and `³` in that order to type `2²+3³`. Tap `ABC` to return to letters.

Both schemes also recognize the Chinese names for cubed, square root, and plus or minus. Use 乘法符号 for multiplication and 除法符号 for division to keep ordinary short-code candidates in place. The destination app's font and text field determine how these characters display. [Math fixtures](tests/keyboard-b62-math.json)

This release adds 239 new forms across maths, everyday phrases, and materials terminology. Each exact-code table contains 13,836 forms. The idiom 一矢中的 is available with the corrected `di` reading. The homophone 一是种地 stays first for the same keys. A separate entry covers 一矢之地. [Dictionary manifest](dictionaries/exact-words.json) · [Reading cases](tests/keyboard-b62-readings.json)

The beta.61 comparison replayed 34,030 input sequences, starting each case without learned words. Math symbol hits in the top seven rose from 4 of 16 to 16 of 16. All 946 full-code and completion cases for the new entries reached the top seven. The held-out set contains 3,200 forms and 160 near-homophone pairs. Use the command above and the pinned `huaxue.dict.yaml` snapshot to regenerate the packaged tables. [Held-out vocabulary](tests/keyboard-b62-holdout.tsv) · [Windows dictation prototype](../desktop/DICTATION.md#english) · [APK checksum](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.62/SHA256SUMS.txt)

Four touchscreen Pinyin checks passed on the Redmi Note 12 Turbo. Entering `2²+3³` from **123** also passed on the same handset.
