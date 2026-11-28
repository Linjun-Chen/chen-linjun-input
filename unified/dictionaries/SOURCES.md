# 公共扩展词库 / Public dictionary additions

这三张表只收录随包雾凇词库和编辑词表中尚无的词面。同一个词保留一条经过拼音核验的编码。来源的频次用于筛选，入库时统一使用低权重。常用词的学习频次由各设备保存。

These tables add word forms absent from the bundled Rime Ice and editorial tables. Each form has one checked reading. Source frequencies guide selection. The imported entries have a low, uniform weight, and each device keeps its own learned frequencies.

| 数据 / Dataset | 处理与许可 / Changes and license |
| --- | --- |
| [THUOCL, 清华大学自然语言处理与社会人文计算实验室](https://github.com/thunlp/THUOCL/tree/a30ce79d895d01ab5132a5c74c29703ff7efb4cc) | 按类别与文档频次选词。用万象基础表中的唯一词读音，或用雾凇 8105 中无歧义的单字拼音标注。THUOCL 原数据使用 [MIT](THUOCL-MIT.txt)。 Selected by category and document frequency. Annotated with an unambiguous Wanxiang word reading or unambiguous Rime Ice character readings. |
| [万象拼音 / Wanxiang Pinyin contributors](https://github.com/amzxyz/rime-wanxiang-data/tree/264df876c77ebafd59949bc5aa9b516f4a66543b) · [基础词表 / Base word list](https://github.com/amzxyz/rime-wanxiang/tree/6ab77371f1ba72154e74645965e53a287ce3cb39) | 筛选分类词表并移除声调。项目数据及本表按 [CC BY 4.0](Wanxiang-CC-BY-4.0.txt) 提供。 Selected entries from the topic dictionaries and removed tone marks. Source data and this adaptation are available under CC BY 4.0. |
| [CC-CEDICT contributors and MDBG](https://www.mdbg.net/chinese/dictionary?page=cc-cedict) · 2026-11-16T07:16:40Z | 提取简体词目，规范拼音，筛除单纯异体或方言指引，并标记成语、俗语。本改编表与原作同用 [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/)。 Extracted Simplified Chinese headwords, normalized Pinyin, and grouped idioms and proverbs. This adaptation is shared under CC BY-SA 4.0. The source acknowledges CEDICT, copyright © 1997, 1998 Paul Andrew Denisowski. |
| [雾凇拼音 / Rime Ice](https://github.com/iDvel/rime-ice/tree/927e1cf1d3eeb9bf4be85e3f684dba4dd485b6f6) | 以已启用的词表去重，用 8105 字表校验音节和已知字音。上游数据使用 [GPL-3.0](https://github.com/iDvel/rime-ice/blob/927e1cf1d3eeb9bf4be85e3f684dba4dd485b6f6/LICENSE)。 Deduplicated against the enabled dictionaries and checked syllables and known readings against its 8105 character table. |

[index.json](index.json) 记录输入文件的 SHA-256、输出词表的 SHA-256 和各类别新增数。普通 APK 构建使用仓库中已生成的词表。维护者可用 `../build_dictionary.py --help` 从校验过的输入重新生成。清华文件本地保存为 `IT.txt`、`chengyu.txt` 等短文件名，两份来源许可保存为各自目录下的 `LICENSE`。CC-CEDICT 下载随上游更新，复现相同字节需要清单所列的快照。

The index records SHA-256 values for the inputs and output tables, along with the counts by category. APK builds use the checked-in tables. Maintainers can use `../build_dictionary.py --help` to regenerate them from verified snapshots. Save the THUOCL inputs as short filenames such as `IT.txt` and `chengyu.txt`, with a `LICENSE` in each source folder. Reproducing the same bytes requires the dated CC-CEDICT snapshot identified in the index.
