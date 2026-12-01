# 随身输入 beta.50

[English](#english) · [构建与验收](BUILD.md) · [词库来源](dictionaries/SOURCES.md)

beta.50 在全拼和小鹤双拼补充地名、动植物名、实验室和临床词。整句词表增加「合并旧表」「再试一轮」「经过建安」等可重复使用的短语。

## 试打

- 导入万象语法包并部署。在「打字 → 更多整句候选」查看开关。用雾凇全拼输入 `shenhewanzaihebingjiubiao`，点选「审核完再合并旧表」并核对上屏。
- 「升级之后需要再试一轮」在小鹤双拼的按键见整句题。带音节分隔的对照可以区分拼音拆分和同音排序，例如「西安」可输入 `xi'an`。
- 用全拼输入 `xiwoshiku` 试打「西沃石窟」。在小鹤双拼按词库题里的按键复测。截短一字母或一音节，核对已有候选。

[整句与疑难输入](tests/keyboard-b50-sentences.json) · [新增词和截短对照](tests/keyboard-b50-catalog.json)

## 复现

1. 按 [构建说明](BUILD.md) 生成隔离 APK。核对包名 `local.rime.unified.qa`、版本 `1.0.0-beta.50`、APK 哈希和签名。
2. 用 beta.49 与 beta.50 回放同一批样本。固定万象模型、输入方案和模糊音配置。每条从空白学习库开始，记录首选、前七和可点选的页面。真机恢复原隔离设置后，再开始下一条。
3. 语音回归使用诊断页的固定 PCM。从应用内把音频交给识别器，保持断网，关闭麦克风权限。
4. 构建直接读取已生成的词典。复算需要上一版隔离 APK、固定版万象 `jichu.dict.yaml` 和四份话题表。在源码根目录运行下列命令。

```sh
python unified/build_exact_dictionary.py --extend-existing --batch beta50 --prior-apk BETA49_APK --wanxiang-base WANXIANG_BASE --topics WANXIANG_TOPICS --reviewed unified/dictionaries/reviewed_exact_words_b50.txt --exclusions unified/dictionaries/exact-exclusions-b50.json --output build/beta50-exact
```

话题目录保存 `diming.dict.yaml`、`yixue.dict.yaml`、`huaxue.dict.yaml` 和 `wuzhong.dict.yaml`。来源版本和 SHA-256 见 [词库清单](dictionaries/exact-words.json)。

## English

Beta.50 adds place, species, laboratory and clinical vocabulary to Rime Ice Full Pinyin and Xiaohe Double Pinyin. The sentence table adds reusable phrases around tables, devices and geographical names.

Import the Wanxiang grammar pack and enable **Keyboard → More sentence candidates**. Try `shenhewanzaihebingjiubiao` for 审核完再合并旧表. Use the Full Pinyin and Xiaohe keys in the fixtures to verify the candidate and committed text. Replay the beta.49 and beta.50 fixtures with the same grammar model, option settings and empty learning state. Offline speech diagnostics hand the same PCM to the recognizer with the microphone permission off.

[Build and install](BUILD.md) · [Sentence and spelling cases](tests/keyboard-b50-sentences.json) · [Vocabulary and prefix cases](tests/keyboard-b50-catalog.json) · [Sources](dictionaries/SOURCES.md)
