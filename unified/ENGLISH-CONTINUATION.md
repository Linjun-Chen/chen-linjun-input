# 英文下一词联想

英文模式中，单词上屏后最多显示三个下一词。点候选才会插入。继续打字可照常使用英文补全。可在「打字 → 英文下一词联想」关闭。

词频根据 Tatoeba 贡献者提供的英文句子统计，使用最长四个词的前文，长语境的候选也会参考较短的搭配。数据包只保存接续次数产生的候选次序。生成时按规范化后的句子分组，留出验证集和测试集。保留项目原有的常用搭配和 CC0 表作为回退。 [Tatoeba 下载与署名](https://tatoeba.org/en/downloads) · [CC BY 2.0 FR](https://creativecommons.org/licenses/by/2.0/fr/) · [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) · [校验清单](keyboard/english_continuation.json)

用清单校验英文导出，再执行 `python unified/build_english_continuation.py PATH_TO_EXPORT PATH_TO_NEW_TSV`。输出文件需尚未存在。对照同一份清单核验结果。Tatoeba 的下载链接会更新，复现需保留清单对应的源快照。

## 英文补词

拼写来自公有领域的 ENABLE2K。筛选时去掉已有拼写与纠错规则的替换键，每个新增词须出现在至少 24 条去重的英文训练句里。训练句来自同一份 Tatoeba 英文导出。验证和测试句均留出，出现次数仅用于筛选词条。原表的权重和用户选词记录照常生效。 [ENABLE2K 固定版本](https://github.com/en-wl/wordlist/blob/cbd0e208d5ac3786e221166f95e805efaeb2316f/other/enable2k.zip) · [Tatoeba 贡献者与许可](https://tatoeba.org/en/downloads)

用下方命令生成词库。脚本会校验三个输入的 SHA-256。输出须指向一个新文件。

```sh
python unified/build_english_exact.py BETA81.apk enable2k.zip eng_sentences.tsv.bz2 expanded.dict.yaml
```

## 英文拼写纠错和补全

纠错补充表筛选有单一更正拼写、能在词库里找到的条目。生成时核对 ENABLE2K、现有词条及其无撇号编码、旧纠错和补全前缀，并要求更正词有足够的英文训练句支持。输入完整单词时优先使用词库和学习记录。较长的前缀在训练句词频差距足够大时会调整原有候选的顺序。 [生成条件](refine_english_model.py) · [crate-ci/typos 校对表](https://github.com/crate-ci/typos/blob/60a2afeaf487a76eaa8b72f1dae230838b6cd720/crates/typos-dict/assets/words.csv) · [MIT 许可](TYPOS-MIT.txt)

## English

In English mode the candidate bar offers up to three next words after you commit a word. Tap a suggestion to insert it, or keep typing for regular spelling and completion. To turn this off, go to **Typing → Predict the next English word**.

The continuation frequencies are derived from English sentences by Tatoeba contributors. The table stores ranked words for contexts of up to four words. Longer contexts also use counts from their shorter suffixes. The build groups normalized sentences and holds out validation and test groups. Existing common phrases and the original CC0 table are retained as backoffs. [Tatoeba source and attribution](https://tatoeba.org/en/downloads) · [CC BY 2.0 FR](https://creativecommons.org/licenses/by/2.0/fr/) · [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) · [Checksums](keyboard/english_continuation.json)

Verify the English export against the manifest, then run `python unified/build_english_continuation.py PATH_TO_EXPORT PATH_TO_NEW_TSV`. Use a new output path and verify it against the same manifest. The live URL changes over time, so retain the matching corpus snapshot to reproduce this table.

### English dictionary coverage

Spellings come from the public-domain ENABLE2K list. A new word must appear in at least 24 distinct Tatoeba training sentences. Selection excludes existing spellings, keys covered by replacement rules, and both held-out folds. The counts determine eligibility. Existing dictionary weights and learned choices continue to apply. Use the command above to reproduce the dictionary. It checks all three inputs by SHA-256. [Pinned ENABLE2K archive](https://github.com/en-wl/wordlist/blob/cbd0e208d5ac3786e221166f95e805efaeb2316f/other/enable2k.zip) · [Tatoeba contributors and licenses](https://tatoeba.org/en/downloads)

### Spelling corrections and completions

Each added correction has one documented target in the keyboard dictionary, supported by distinct English training sentences. The build guards existing dictionary words and their apostrophe-free spellings, ENABLE2K spellings, correction keys, and completion prefixes. Complete words and learned selections keep their usual priority. Longer prefixes can reorder existing choices when there is a clear frequency difference in the training data. [Build rules](refine_english_model.py) · [crate-ci/typos word list](https://github.com/crate-ci/typos/blob/60a2afeaf487a76eaa8b72f1dae230838b6cd720/crates/typos-dict/assets/words.csv) · [MIT license](TYPOS-MIT.txt)
