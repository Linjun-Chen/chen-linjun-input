# 英文下一词联想

英文模式中，单词上屏后最多显示三个下一词。点候选才会插入。继续打字可照常使用英文补全。可在「打字 → 英文下一词联想」关闭。

词频根据 Tatoeba 贡献者提供的英文句子统计，使用最长四个词的前文，长语境的候选也会参考较短的搭配。数据包只保存接续次数产生的候选次序。生成时按规范化后的句子分组，留出验证集和测试集。保留项目原有的常用搭配和 CC0 表作为回退。 [Tatoeba 下载与署名](https://tatoeba.org/en/downloads) · [CC BY 2.0 FR](https://creativecommons.org/licenses/by/2.0/fr/) · [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) · [校验清单](keyboard/english_continuation.json)

用清单校验英文导出，再执行 `python unified/build_english_continuation.py PATH_TO_EXPORT PATH_TO_NEW_TSV`。输出文件需尚未存在。对照同一份清单核验结果。Tatoeba 的下载链接会更新，复现需保留清单对应的源快照。

## English

In English mode the candidate bar offers up to three next words after you commit a word. Tap a suggestion to insert it, or keep typing for regular spelling and completion. To turn this off, go to **Typing → Predict the next English word**.

The continuation frequencies are derived from English sentences by Tatoeba contributors. The table stores ranked words for contexts of up to four words. Longer contexts also use counts from their shorter suffixes. The build groups normalized sentences and holds out validation and test groups. Existing common phrases and the original CC0 table are retained as backoffs. [Tatoeba source and attribution](https://tatoeba.org/en/downloads) · [CC BY 2.0 FR](https://creativecommons.org/licenses/by/2.0/fr/) · [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/) · [Checksums](keyboard/english_continuation.json)

Verify the English export against the manifest, then run `python unified/build_english_continuation.py PATH_TO_EXPORT PATH_TO_NEW_TSV`. Use a new output path and verify it against the same manifest. The live URL changes over time, so retain the matching corpus snapshot to reproduce this table.
