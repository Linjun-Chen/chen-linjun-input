# 英文下一词联想

英文模式中，单词上屏后最多显示三个下一词。点候选才会插入。继续打字可照常使用英文补全。可在「打字 → 英文下一词联想」关闭。

词频根据 Tatoeba 贡献者提供的英文句子统计，使用最长四个词的前文，长语境的候选也会参考较短的搭配。数据包只保存接续次数产生的候选次序。生成时按规范化后的句子分组，留出验证集和测试集。保留项目原有的常用搭配和 CC0 表作为回退。 [Tatoeba 下载与署名](https://tatoeba.org/en/downloads) · [CC BY 2.0 FR](https://creativecommons.org/licenses/by/2.0/fr/) · [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) · [校验清单](keyboard/english_continuation.json)

用清单校验英文导出，再执行 `python unified/build_english_continuation.py PATH_TO_EXPORT PATH_TO_NEW_TSV`。输出文件需尚未存在。对照同一份清单核验结果。Tatoeba 的下载链接会更新，复现需保留清单对应的源快照。

## 英文补词

本批次补充词至少出现在 12 条去重训练句里。其中 13 个新词与已有的强补全同编码。已有补全在训练语料中至少出现 200 次，且至少是新词的 16 倍时，会排在新完整词前面，已学习的个人选词仍优先。补全与新词都可直接选，在关闭英文补全排序时优先显示完整拼写。

拼写来自公有领域的 ENABLE2K。筛选时去掉已有拼写与纠错规则的替换键，原批次的新增词须出现在至少 24 条去重的英文训练句里。训练句来自同一份 Tatoeba 英文导出。验证和测试句均留出，出现次数仅用于筛选词条。原表的权重和用户选词记录照常生效。 [ENABLE2K 固定版本](https://github.com/en-wl/wordlist/blob/cbd0e208d5ac3786e221166f95e805efaeb2316f/other/enable2k.zip) · [Tatoeba 贡献者与许可](https://tatoeba.org/en/downloads)

用下方命令生成词库。脚本会校验三个输入的 SHA-256。输出须指向一个新文件。

```sh
python unified/build_english_exact.py BETA81.apk enable2k.zip eng_sentences.tsv.bz2 expanded.dict.yaml
```

## 英文拼写纠错和补全

纠错补充表筛选有单一更正拼写、能在词库里找到的条目。生成时核对 ENABLE2K、现有词条及其无撇号编码、旧纠错和补全前缀，并要求更正词有足够的英文训练句支持。输入完整单词时优先使用词库和学习记录。较长的前缀在训练句词频差距足够大时会调整原有候选的顺序。 [生成条件](refine_english_model.py) · [crate-ci/typos 校对表](https://github.com/crate-ci/typos/blob/60a2afeaf487a76eaa8b72f1dae230838b6cd720/crates/typos-dict/assets/words.csv) · [MIT 许可](TYPOS-MIT.txt)

### QWERTY 邻键纠错

完整英文词误按一个邻键时，候选栏可显示更正和原拼写。新增键序的长度为 5 到 18。生成时保留已知拼写、无撇号缩写、原有纠错、词库前缀和补全前缀。若两个有效单词都可能产生同一错拼，就跳过它。词频沿用 Tatoeba 的训练分组，每个目标词至少出现在 24 条不同的训练句里。最多取出现次数最高的 4,000 个词，控制键盘加载的表大小。 [生成脚本](build_english_neighbors.py) · [来源和校验值](keyboard/english_model.json)

```sh
python unified/build_english_neighbors.py BETA128.apk enable2k.zip eng_sentences.tsv.bz2 BETA128_english_model.json NEW_OUTPUT_DIR
```

## English

In English mode the candidate bar offers up to three next words after you commit a word. Tap a suggestion to insert it, or keep typing for regular spelling and completion. To turn this off, go to **Typing → Predict the next English word**.

The continuation frequencies are derived from English sentences by Tatoeba contributors. The table stores ranked words for contexts of up to four words. Longer contexts also use counts from their shorter suffixes. The build groups normalized sentences and holds out validation and test groups. Existing common phrases and the original CC0 table are retained as backoffs. [Tatoeba source and attribution](https://tatoeba.org/en/downloads) · [CC BY 2.0 FR](https://creativecommons.org/licenses/by/2.0/fr/) · [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) · [Checksums](keyboard/english_continuation.json)

Verify the English export against the manifest, then run `python unified/build_english_continuation.py PATH_TO_EXPORT PATH_TO_NEW_TSV`. Use a new output path and verify it against the same manifest. The live URL changes over time, so retain the matching corpus snapshot to reproduce this table.

### English dictionary coverage

This supplement adds spellings with at least 12 distinct training sentences. 13 of these new words share a key sequence with an established completion. The existing completion comes before the new spelling when it has at least 200 training sentences and sixteen times as many as the spelling. Learned choices stay first. The full word is available alongside the completion and leads with enhanced completion turned off.

Spellings come from the public-domain ENABLE2K list. The original batch required at least 24 distinct Tatoeba training sentences per word. Selection excludes existing spellings, keys covered by replacement rules, and both held-out folds. The counts determine eligibility. Existing dictionary weights and learned choices continue to apply. Use the command above to reproduce the dictionary. It checks all three inputs by SHA-256. [Pinned ENABLE2K archive](https://github.com/en-wl/wordlist/blob/cbd0e208d5ac3786e221166f95e805efaeb2316f/other/enable2k.zip) · [Tatoeba contributors and licenses](https://tatoeba.org/en/downloads)

### Spelling corrections and completions

Each correction imported from crate-ci/typos has one documented target in the keyboard dictionary, supported by distinct English training sentences. The build guards existing dictionary words and their apostrophe-free spellings, ENABLE2K spellings, correction keys, and completion prefixes. Complete words and learned selections keep their usual priority. Longer prefixes can reorder existing choices when there is a clear frequency difference in the training data. [Build rules](refine_english_model.py) · [crate-ci/typos word list](https://github.com/crate-ci/typos/blob/60a2afeaf487a76eaa8b72f1dae230838b6cd720/crates/typos-dict/assets/words.csv) · [MIT license](TYPOS-MIT.txt)

### Neighboring keys on QWERTY

For a whole English word with one neighboring-key substitution, the candidate bar can show the correction and the typed spelling. The new rules cover keys of 5 to 18 letters. The build protects valid words, apostrophe-free spellings, existing correction keys, dictionary prefixes, and completion prefixes. If two valid words can produce the same misspelling, that rule is skipped. Each correction target must occur in at least 24 distinct sentences from the Tatoeba training split. The build takes up to 4,000 of those words by frequency to limit the size of the loaded table. Use the command above with the signed beta.128 APK, the pinned sources, and its original spelling manifest. [Build rules](build_english_neighbors.py) · [Sources and checksums](keyboard/english_model.json)

## 空格后的提示 · Suggestions after Space

英文模式下，打完一个词再按空格。如果候选栏还空着，会查一份小词表。点一下才会输入。关掉「提示下一个英文单词」也会关闭这项提示。

In English, finish a word and press Space. If the suggestion strip is empty, a small table can offer a word. Tap to insert it. Turning off next-word suggestions also disables these hints.

The separate english_finished.tsv contains 8,938 links for 6,707 words. Derived from the training partition of the same English export credited above. Only recurring continuations in the shipped vocabulary are kept. The file contains no sentences or user history. Credit to Tatoeba contributors under CC BY 2.0 FR and CC0. Corpus SHA-256 00e8f4618f4eadc799a55956af237ed70fdcbd7163151c81711971d71ef40302.

## 逗号后接着写 · Continue after a comma

在英文模式下，输入 Yes 加英文逗号和空格，试着找 I。原来有选项时保持原样，没选就不会插入。可在英文接词设置关闭「逗号后也提示」。

Try Yes followed by a comma and a space. If the strip is empty, look for I. Tap to insert. Turn off Suggest after a comma to hide these suggestions.

The separate english_comma.tsv contains 3,049 links across 1,058 patterns. Recurring phrase boundaries were derived from the training partition of the same Tatoeba export credited above. Only common continuation words are retained. Credit to Tatoeba contributors under CC BY 2.0 FR and CC0. Corpus SHA-256 00e8f4618f4eadc799a55956af237ed70fdcbd7163151c81711971d71ef40302.
