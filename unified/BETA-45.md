# beta.45 隔离测试版

## 安装后试打

1. 在隔离测试机上安装新版 APK，打开「随身输入（测试版）」。等主页显示「键盘已就绪」，在测试框里输入。
2. 用全拼打 `wanguchengcun`，点选「万谷城村」。切到小鹤双拼后，输入 `wjguigcy` 查同一个词。补充词需要连续输入完整编码。
3. 输入「每一批货先称重再贴标签」的完整拼音，查看整句首选。试打 `wanguchengcu`，检查少敲一键时的原有候选。

完整拼音表覆盖地名、物种名、日常短语和技术术语。它保留已有首选和完整候选，利用其后的候选位展示补充词。简拼、带显式分隔符的拼音和繁体模式沿用原方案。

## 构建和验证

普通 APK 构建使用仓库中已校验的两份表。维护者可以用同一个 beta.44 APK 和 [来源清单](dictionaries/exact-words.json) 中的固定快照复算。将万象的 `diming.dict.yaml` 和 `wuzhong.dict.yaml` 放入 `PATH_TO_TOPICS`，再将清单的 `exclusions` 对象保存为单独的 JSON 文件。

```sh
python unified/build_exact_dictionary.py --prior-apk PATH_TO_BETA44_APK --wanxiang-base PATH_TO_JICHU --topics PATH_TO_TOPICS --reviewed unified/dictionaries/reviewed-exact-words.txt --exclusions PATH_TO_EXCLUSIONS_JSON --output PATH_TO_OUTPUT
```

两个版本使用同一模型和空白词频，逐题开新会话。每个新词都查全拼和小鹤的完整编码。对抽样的截短输入和显式分隔符逐条比较前七顺序。候选回归包括「没一批」和「每一批」，以及加入「把仙豆」时出现过的「八仙都」反例。 [新长句题](tests/keyboard-b45-holdout.json) · [词库验证样本](tests/keyboard-b45-catalog.json)

## English

Install the preview APK on the dedicated test phone. Open Suishen Input (Test) and wait until the keyboard is ready. Type `wanguchengcun` in Full Pinyin or `wjguigcy` in Xiaohe to select 万谷城村. Then type the full spelling for 每一批货先称重再贴标签 and check the leading sentence candidate.

The supplemental tables cover places, species, everyday phrases, and technical terms. New entries use complete, uninterrupted Full Pinyin or Xiaohe codes. Initials, explicit syllable separators, and Traditional Chinese continue through the existing input scheme. The supplement keeps existing leading and complete candidates in their original order.

To reproduce the tables, use the command above, the beta.44 APK, and the pinned snapshots in the [source manifest](dictionaries/exact-words.json). Run both builds with the same grammar model, empty learning data, and identical key sequences. The tests include truncated codes, explicit syllable boundaries, and fresh whole sentences. [Sentence cases](tests/keyboard-b45-holdout.json) · [Vocabulary cases](tests/keyboard-b45-catalog.json)
