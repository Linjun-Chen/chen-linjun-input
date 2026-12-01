# 随身输入 beta.51

[English](#english) · [安装与构建](BUILD.md) · [词库来源](dictionaries/SOURCES.md)

全拼和小鹤双拼增加日常设备、音视频、出行短语，以及地点、物种、临床影像和材料词。全拼在开启万象组句和「更多整句候选」时，若整句首选的拼音与输入只有 `in`、`ing` 的差别，可在前三项之后补出最多两条使用实输读音的整句。「静音模式开启以后再测」是其中一条测试用例。

## 试打

1. 在隔离测试包导入并部署万象语法包。在「打字」启用「更多整句候选」。用雾凇全拼输入 `jingyinmoshikaiqiyihouzaice`，在候选中点选「静音模式开启以后再测」，核对上屏。
2. 输入 `tazhengzaishixinjianpan`，从候选点选「他正在试新键盘」。关闭「更多整句候选」，清空试打框，再输同一按键序列。
3. 分别用全拼和小鹤试打新增词。用词库题里的完整编码、短一字母和短一个音节复测，记录目标名次及旧首选的位置。
4. 每次对照都使用同一语法模型、同一组开关，从空白学习库开始。逐题记首选、前七和上屏文字。诊断页的语音测试可直接将固定 PCM 送给识别器。

[整句与音节拆分题](tests/keyboard-b51-sentences.json) · [词库题](tests/keyboard-b51-catalog.json)

## 复算词库

正常构建读取仓库里的生成表。用上一版 beta.50 隔离 APK、万象固定基础表和四份话题表复算。

```sh
python unified/build_exact_dictionary.py --extend-existing --batch beta51 --prior-apk BETA50_APK --wanxiang-base WANXIANG_BASE --topics WANXIANG_TOPICS --reviewed unified/dictionaries/reviewed_exact_words_b51.txt --editorial unified/dictionaries/editorial_exact_words_b51.tsv --exclusions unified/dictionaries/exact-exclusions-b51.json --output build/beta51-exact
```

话题目录包括 `diming.dict.yaml`、`wuzhong.dict.yaml`、`yixue.dict.yaml` 和 `huaxue.dict.yaml`。 [快照版本与 SHA-256](dictionaries/exact-words.json)

## English

Beta.51 adds Full Pinyin and Xiaohe vocabulary for devices, media, travel, places, species, medical imaging and materials. With Wanxiang grammar and **More sentence candidates** enabled, the keyboard can add up to two sentences after the first three when the leading sentence differs from the typed Pinyin only in `in` or `ing`.

Try `jingyinmoshikaiqiyihouzaice` for 静音模式开启以后再测 and `tazhengzaishixinjianpan` for 他正在试新键盘. Tap the candidate and check the committed text. Toggle **More sentence candidates** and repeat the same input. Use the fixtures for Full Pinyin and Xiaohe. Keep the grammar model and options identical and reset learning for each case. The diagnostics page sends fixed PCM directly to the offline recognizer.

[Build and install](BUILD.md) · [Sentence and syllable cases](tests/keyboard-b51-sentences.json) · [Vocabulary cases](tests/keyboard-b51-catalog.json) · [Dictionary sources](dictionaries/SOURCES.md)
