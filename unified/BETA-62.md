# beta.62 数学输入与词库 / Math symbols and vocabulary

[English](#english) · [Windows 口述验证](../desktop/DICTATION.md)

1. 安装 [beta.62 隔离测试 APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.62/suishen-input-test-beta62-arm64.apk)，在随身输入首页打开「试打」。
2. 输入 `depingfang`，点候选 `²`。小鹤用 `depkfh`。要输入 `x²`，先打好 `x`，再接平方；在「123」上方也能直接点 `²`、`³`、`√`、`×`、`÷`、`±` 和 `π`。例如在同一面板点 `2`、`²`、`+`、`3`、`³` 可输入 `2²+3³`。

全拼和小鹤还支持输入「立方」「根号」「乘法符号」「除法符号」「正负号」查对应符号。用完整说法查乘除符号可保留普通短码候选，例如「程颢」仍能在全拼 `chenghao` 的前七找到。复杂公式可用这些字符组合，显示以当前应用的字体和编辑框为准。 [数学候选用例](tests/keyboard-b62-math.json)

新增 239 个词面，包括「平方根化简」「上下标输入」「观景台步道」和材料术语。完整编码扩展表分别收录 13,836 个词面，其中包括修正后的「一矢中的」。该成语的「的」念 `di`，在全拼输入 `yishizhongdi`，在小鹤输入 `yiuivsdi`。「一是种地」保留同码首选。新增成语「一矢之地」是另一组输入。 [词表和读音变更](dictionaries/exact-words.json) · [一矢之地](https://dict.revised.moe.edu.tw/dictView.jsp?ID=149683&la=0&powerMode=0) · [中的读音](https://dict.concised.moe.edu.tw/dictView.jsp?ID=40239&la=0&powerMode=0)

每个回放题从空白学习状态开始。独立题集另收录 3,200 个未用于导入的词面以及 160 组近音对照。对照基线是 beta.61。 [独立词表](tests/keyboard-b62-holdout.tsv) · [成语和同音对照](tests/keyboard-b62-readings.json)

维护者可用 beta.61 APK 和 [固定来源](dictionaries/exact-words.json) 中的万象 `huaxue.dict.yaml` 复算两张表。

```sh
python unified/build_exact_dictionary.py --prior-apk BETA61_APK --extend-existing --batch beta62 --topics TOPIC_DIRECTORY --editorial unified/dictionaries/editorial-beta62.tsv --output OUTPUT_DIRECTORY
```

## English

1. Install the [isolated beta.62 APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.62/suishen-input-test-beta62-arm64.apk) and open **Practice** on the app home screen.
2. Type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, then tap `²`. Commit the base first to write `x²`. The top row under **123** also offers `²`, `³`, `√`, `×`, `÷`, `±`, and `π`. For example, tap `2`, `²`, `+`, `3`, and `³` in that order to type `2²+3³`.

Both schemes also recognize the Chinese names for cubed, square root, and plus or minus. Use 乘法符号 for multiplication and 除法符号 for division to keep ordinary short-code candidates in place. The destination app's font and text field determine how these characters display. [Math fixtures](tests/keyboard-b62-math.json)

This release adds 239 new forms across maths, everyday phrases, and materials terminology. Each exact-code table contains 13,836 forms. The idiom 一矢中的 is available with the corrected `di` reading. The homophone 一是种地 stays first for the same keys. A separate entry covers 一矢之地. [Dictionary manifest](dictionaries/exact-words.json) · [Reading cases](tests/keyboard-b62-readings.json)

The beta.61 comparison starts every case without learned words. The held-out set contains 3,200 forms and 160 near-homophone pairs. Use the command above and the pinned `huaxue.dict.yaml` snapshot to regenerate the packaged tables. [Held-out vocabulary](tests/keyboard-b62-holdout.tsv) · [Windows dictation prototype](../desktop/DICTATION.md#english)
