# beta.56 词库和整句候选 / Vocabulary and sentence candidates

[English](#english) · [安装和构建](BUILD.md) · [上一版](BETA-55.md)

## 中文

beta.56 隔离测试版新增 22 个已经核过拼音的短语，包括「语音断句」「术语热词」「端侧推理」。完整编码词表累计 12,773 个词面。这些词支持全拼和小鹤双拼，部分可以省最后一键。 [新词及拼音](dictionaries/reviewed-beta56.tsv) · [词表校验清单](dictionaries/exact-words.json)

打开「试打」，切换到表中的输入方案，再按「更多候选」找到目标并点选。整句示例需要启用万象语法模型及「更多整句候选」。

| 输入方案 | 按键 | 目标 |
| --- | --- | --- |
| 全拼 | `tongmacizu` | 同码词组 |
| 小鹤双拼 | `tsmacizu` | 同码词组 |
| 全拼，省最后一键 | `tongmaciz` | 同码词组 |
| 全拼 | `qingbazhuangdingxianchongxinliangyixia` | 请把装订线重新量一下 |

签名 beta.55 与 beta.56 在 Windows 用同一 librime 1.17.0、万象模型和模糊音配置对照。每一题新建空白会话。候选读取期间没有提交选词。整句前七命中由 657/966 增至 690/966，两版整句首选命中都是 465/966。22 个新词的 44 条全拼和小鹤完整编码全部进前七，上一版为 3/44。17 项模式对照及 45 项数字混输和键序回归逐项一致。

新增的 48 句涵盖日常、同音、分音边界和工作场景。根据题目的 `scheme` 输入 `keys`，再核对 `target`。 [新句 TSV](tests/keyboard-b56-independent.tsv) · [102 条冻结输入用例](tests/keyboard-b56-independent.json)

维护者可用签名 beta.55 APK 和同一份审校词表复算。正常构建直接使用仓库里的词表。

```sh
python unified/build_exact_dictionary.py --extend-existing --prior-apk PATH_TO_BETA55_APK --editorial unified/dictionaries/reviewed-beta56.tsv --output build/beta56-dictionary
```

## English

The isolated beta.56 build adds 22 phrases with verified readings, including terms for speech and software. The exact-code catalog now contains 12,773 word forms. The new phrases support Full Pinyin and Xiaohe Double Pinyin. Some also appear with the final key omitted. [Reviewed phrases and readings](dictionaries/reviewed-beta56.tsv) · [Catalog checksums](dictionaries/exact-words.json)

In **Practice**, select the scheme from the table above, enter the listed keys, and tap the target in **More candidates**. The sentence example requires the Wanxiang grammar model and **More sentence choices**.

The signed beta.55 and beta.56 profiles ran on Windows with the same librime 1.17.0, Wanxiang model, and spelling settings. Every lookup started in a fresh session without learned entries or candidate selections. Sentence top-seven hits rose from 657 of 966 to 690 of 966. Both builds had 465 first-choice hits. All 44 complete Full Pinyin and Xiaohe routes for the new terms reached the top seven, up from 3. The 17 mode checks and 45 mixed-digit and key-sequence checks had identical results.

The 48 new sentences cover everyday, homophone, syllable-boundary, and workplace examples. Enter `keys` using the specified `scheme` and check the `target`. [Sentence TSV](tests/keyboard-b56-independent.tsv) · [102 frozen input routes](tests/keyboard-b56-independent.json)

Maintainers can regenerate the catalog with the signed beta.55 APK and the command above. Ordinary builds use the checked-in tables.
