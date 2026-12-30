# 英文扩展词表 · Supplemental English vocabulary

在独立英文键盘中输入至少四个字母时，扩展词表可补充原有候选。完整拼写仍可查询。关闭英文补全后，扩展词表不再提供更长的单词。它不会在输入法列表中多出一套键盘，也不需要账户。此表采用固定权重，不写入日用个人词频库。原有词库的学习开关不变。

The standalone English keyboard can offer additional entries after at least four letters. Turning off completion suppresses longer suggestions from this supplement while preserving exact matches. The table is a dependency of the English keyboard. It has fixed weights and its own user dictionary is disabled. The original personal English dictionary settings remain unchanged.

完整拼写在前七个候选里仍找不到时，扩展表可以把完全匹配的词移到第七位。前六位保持不变，原第七位顺延。这条规则只检查有限数量的候选。遇到已经给出的纠错词时，后面重复显示的同名公共候选会被合并。大小写不同的写法与个人学过的词仍分别保留。

An exact supplementary spelling outside the first seven may move into slot seven. The original first six stay in place and the old seventh entry moves down. The lookahead is bounded. Repeated public labels that already have a full-input spelling correction are collapsed. Learned entries and differently cased variants remain distinct.

## 组成与来源 · Sources and selection

- 16,200 个普通拼写来自公有领域的 [ENABLE2K](https://github.com/en-wl/wordlist/blob/cbd0e208d5ac3786e221166f95e805efaeb2316f/other/enable2k.zip)，各自在至少两份去重训练文档里出现过小写形式。
- 1,032 个首字母大写形式，包含人名与地名。只取至少五份文档中间位置出现大写、且这类位置中至少 95% 使用首字母大写的写法。它们是从公开语料提取的拼写，未经身份或地名核验。
- 训练数据来自 [Tatoeba 贡献者](https://tatoeba.org/en/downloads)的英文快照，沿用项目固定的规范化和切分。仅用 1,904,268 份去重训练文档。许可说明见 [CC BY 2.0 FR](https://creativecommons.org/licenses/by/2.0/fr/) 和 [CC0](https://creativecommons.org/publicdomain/zero/1.0/)。只保留单词、编码和统一权重，不包含完整例句、个人词频或历史输入。

The 16,200 ordinary public-domain ENABLE2K words require lowercase evidence in at least two distinct training documents. Another 1,032 forms have at least five noninitial title-case observations and a title-case rate of at least 95% in that position. These include name-like and place-like spellings. Tatoeba contributors supplied the English snapshot under the terms linked above. Only the training partition contributed counts. The derived table contains isolated spellings, codes and uniform weights. Existing keyboard spellings, input codes and spellcheck pairs are excluded. The count is a table size. Some words can already be assembled from smaller entries.

## 离线重建 · Offline rebuild

使用 Python 3.10 或以上，在 Android 源码根目录运行。需要与脚本记录的 SHA-256 匹配的两份本地公开数据，输出路径须尚未存在。脚本会核对母表、输入快照、去重文档数和最终字节。快照会更新，当前下载版本不一定匹配。

From the Android source root, use Python 3.10 or later with the two pinned local snapshots and a fresh output filename. The builder checks parent assets, snapshot hashes, distinct document count and output SHA-256. Later downloads can have different hashes.

```sh
python script/build_english_supplement.py app/src/main/assets/rime enable2k.zip eng_sentences_full_20261128.tsv.bz2 rebuilt.dict.yaml
```

Dictionary SHA-256 `93ff714aa24adee65ff303f83a4c24a58243eaf28d869d3732e218a50ee4958e`
