# 公共扩展词库 / Public dictionary additions

扩展表收录随包雾凇词库和编辑词表中尚无的词面。中文词项保留经过核验的读音，中英混输支持全拼和小鹤双拼。来源频次用于筛选。小批核验过的人名、计算机术语和成语采用类别权重，便于在简拼和同音候选中找到。大批专业词采用最低权重。各批权重见 `expansion.json`，个人词频在选词时积累。

These tables add word forms absent from the bundled Rime Ice and editorial tables. Chinese entries have a checked reading, and mixed-language entries support full Pinyin and Xiaohe. Source frequencies guide selection. Reviewed batches use the category weights in `expansion.json`. Bulk topic entries have the lowest weight. Each device keeps its own learned frequencies.

| 数据 / Dataset | 处理与许可 / Changes and license |
| --- | --- |
| [THUOCL, 清华大学自然语言处理与社会人文计算实验室](https://github.com/thunlp/THUOCL/tree/a30ce79d895d01ab5132a5c74c29703ff7efb4cc) | 按类别与文档频次选词。用万象基础表中的唯一词读音，或用雾凇 8105 中无歧义的单字拼音标注。THUOCL 原数据使用 [MIT](THUOCL-MIT.txt)。 Selected by category and document frequency. Annotated with an unambiguous Wanxiang word reading or unambiguous Rime Ice character readings. |
| [万象拼音 / Wanxiang Pinyin contributors](https://github.com/amzxyz/rime-wanxiang-data/tree/264df876c77ebafd59949bc5aa9b516f4a66543b) · [基础词表 / Base word list](https://github.com/amzxyz/rime-wanxiang/tree/6ab77371f1ba72154e74645965e53a287ce3cb39) | 筛选分类词表并移除声调。项目数据及本表按 [CC BY 4.0](Wanxiang-CC-BY-4.0.txt) 提供。 Selected entries from the topic dictionaries and removed tone marks. Source data and this adaptation are available under CC BY 4.0. |
| [CC-CEDICT contributors and MDBG](https://www.mdbg.net/chinese/dictionary?page=cc-cedict) · 2026-11-16T07:16:40Z、2026-11-30T03:03:10Z | 提取简体词目，规范拼音，筛除单纯异体或方言指引，并标记成语、俗语。第二份快照按 `reviewed_cedict_words.txt` 筛选，保留唯一且可核验的词读音。本改编表与原作同用 [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/)。 Extracted Simplified Chinese headwords, normalized Pinyin, and grouped idioms and proverbs. The second snapshot uses the reviewed list and retains only verified, unambiguous readings. This adaptation is shared under CC BY-SA 4.0. The source acknowledges CEDICT, copyright © 1997, 1998 Paul Andrew Denisowski. |
| [雾凇拼音 / Rime Ice](https://github.com/iDvel/rime-ice/tree/927e1cf1d3eeb9bf4be85e3f684dba4dd485b6f6) | 以已启用的词表去重，用 8105 字表校验音节和已知字音。上游数据使用 [GPL-3.0](https://github.com/iDvel/rime-ice/blob/927e1cf1d3eeb9bf4be85e3f684dba4dd485b6f6/LICENSE)。 Deduplicated against the enabled dictionaries and checked syllables and known readings against its 8105 character table. |
| [言泉词库 / Cassotis Lexicon, shenmin and contributors](https://github.com/shenmin/cassotis-lexicon/tree/94532d843ab8621b2ecc4d6e511fd297f34c416b) | 从项目维护的词表筛选短语、人名、成语和术语，保留项目给出的简体词面，核对紧凑拼音的音节，补注可验证的读音。日常短语经过人工筛选。 Filtered the project's own lists for phrases, names, idioms and terms. Kept simplified forms, checked the compact Pinyin, and annotated entries with a verified reading. Daily phrases were reviewed individually. [CC BY-SA 4.0](Cassotis-CC-BY-SA-4.0.txt) |
| [妙笔词典 / Miaob Dictionary, cobola and contributors](https://github.com/cobola/miaob-dictionary/tree/2c7725a0e89d44648b115d424a959f521b25f8c1) | 提取简体成语词目，保留万象基础表中有唯一可验证读音的词项。该项目注明词典数据源自 [Chinese-Xinhua](https://github.com/pwxcoo/chinese-xinhua)。 Extracted Simplified Chinese idiom headwords with a single verifiable reading in the Wanxiang base table. Miaob credits Chinese-Xinhua for its dictionary data. [CC BY-SA 4.0](Cassotis-CC-BY-SA-4.0.txt) |

[index.json](index.json) 记录输入文件的 SHA-256、输出词表的 SHA-256 和各类别新增数。普通 APK 构建使用仓库中已生成的词表。维护者可用 `../build_dictionary.py --help` 从校验过的输入重新生成。清华文件本地保存为 `IT.txt`、`chengyu.txt` 等短文件名，两份来源许可保存为各自目录下的 `LICENSE`。CC-CEDICT 下载随上游更新，复现相同字节需要清单所列的快照。

The index records SHA-256 values for the inputs and output tables, along with the counts by category. APK builds use the checked-in tables. Maintainers can use `../build_dictionary.py --help` to regenerate them from verified snapshots. Save the THUOCL inputs as short filenames such as `IT.txt` and `chengyu.txt`, with a `LICENSE` in each source folder. Reproducing the same bytes requires the dated CC-CEDICT snapshot identified in the index.

新增批次的来源、校验值和净增量记录在 [expansion.json](expansion.json)。同一混输词在两种拼音里的编码只算一次。用固定快照和以下命令复算。停用某个中文批次时，在其清单条目加 `"enabled": false`，混输单独用顶层 `"include_mixed": false`。重新打包、安装并部署配置即可使用对应词表组合。

[expansion.json](expansion.json) records the inputs, checksums and net additions for the extra batches. A mixed-language word counts once across both input schemes. Rebuild from the pinned snapshots with the command below. To remove a Chinese batch, set `"enabled": false` on its manifest entry. To remove mixed entries, set `"include_mixed": false` at the top level. Rebuild, install and deploy the profile.

```sh
python unified/expand_dictionary.py --rime-ice PATH_TO_ZIP --inputs PATH_TO_INPUTS --wanxiang PATH_TO_WANXIANG --thuocl PATH_TO_THUOCL --cedict PATH_TO_SNAPSHOT/cedict-b43.gz
```

`--cedict` 使用 2026-11-30T03:03:10Z 的 CC-CEDICT 1.0 gzip 快照，SHA-256 为 `aba81874375dfbb580537dc1e1f19604e90781e26baed33efd9dc5e331b1fe5a`。生成命令同时检查这些词在已有扩展表中是否已经收录。

`--cedict` takes the CC-CEDICT 1.0 gzip snapshot dated 2026-11-30T03:03:10Z, with SHA-256 `aba81874375dfbb580537dc1e1f19604e90781e26baed33efd9dc5e331b1fe5a`. The generator checks the reviewed words against the existing expansion tables.

[topics.json](topics.json) 记录第二批万象分类词表的来源、校验值和净增量，覆盖地名、医学、药名、化学和物种。与随包词库去重，规范拼音，跳过分类表中读音互相冲突的词。保留上游类目，以来源频次和词条形式筛选，写入最低权重。各表可单独在清单中设为 `"enabled": false`，重新打包后部署。

[topics.json](topics.json) lists the sources, checksums and net additions for the second batch of Wanxiang topic dictionaries. The batch covers places, medicine, medicines, chemistry and species. We normalized readings, removed existing word forms and skipped entries with conflicting readings across the source tables. Rank signals from the source guided selection. Added words receive the lowest weight. Disable individual tables with `"enabled": false` in the manifest before rebuilding and deploying.

药名表中同一全拼且只差一个字的词面，先留待核对。可确认的用字及核验来源列在清单的 `medicine_review`。这道筛选针对本批导入的词项。 [2025 年版《中国药典》一部目录](https://www.nmpa.gov.cn/directory/web/nmpa/images/1742899061887079524.pdf) · [仿制药参比制剂目录第八批](https://amr.hainan.gov.cn/himpa/ztzl/fzy/201712/t20171208_1591613.html)

Medicine entries with identical full Pinyin that differ by one character are held for review. The manifest’s `medicine_review` records verified spellings and references. This check applies to the new imports.

处方用名「大黄䗪虫胶囊」和「大黄蛰虫胶囊」分别按目录登记保留。两者用全拼 `dahuangzhechongjiaonang` 查找。雾凇 8105 字表收录了这两个字的 `zhe` 拼音。 [「䗪」用名出处](https://ylbz.tj.gov.cn/xwzx/tzgg/202412/W020241217555076485828.pdf) · [「蛰」用名出处](https://ylbz.tj.gov.cn/xwzx/tzgg/202509/W020250930623799595211.pdf)

The official catalog lists both 大黄䗪虫胶囊 and 大黄蛰虫胶囊. Both spellings are available with `dahuangzhechongjiaonang`. Rime Ice's 8105 character table includes `zhe` for both characters.

简拼回归发现「柠檬酸铜水」这个疑似截断的试剂名会抢占日常候选。产品资料用名为「柠檬酸铜」。排除的词面及核验出处记在 `chemistry_review`。 [生工柠檬酸铜产品资料](https://store.sangon.com/productImage/SDS/A500338/A500338_ZH_S.pdf)

The initials regression caught a likely truncated reagent name, 柠檬酸铜水, displacing everyday candidates. The manufacturer's sheet lists it as 柠檬酸铜. Exclusions and their sources are recorded under `chemistry_review`. [Manufacturer’s sheet](https://store.sangon.com/productImage/SDS/A500338/A500338_ZH_S.pdf)

```sh
python unified/extend_topic_dictionary.py --rime-ice PATH_TO_ZIP --wanxiang PATH_TO_WANXIANG
```

[wanxiang-reviewed.json](wanxiang-reviewed.json) 记录第三批万象词库所用的基础表快照、本批净增词数和 SHA-256。选词先从已安装词库中排重，再核对 8105 所收字音与上游读音，保留来源明确、可单独输入的词和短语。采用权重 1。只收入全拼和小鹤完整读音都能进入前七、截短输入下旧首选仍在前七的条目。 [万象基础表固定快照](https://github.com/amzxyz/rime-wanxiang-data/blob/92b32292f36285a8ddf98efcfb8b371fddc0b225/dicts/jichu.dict.yaml) · [CC BY 4.0](Wanxiang-CC-BY-4.0.txt)

[wanxiang-reviewed.json](wanxiang-reviewed.json) records the pinned Wanxiang base dictionary, the count of new forms and the SHA-256 checksums. The selection excludes existing word forms, checks source readings against the 8105 character table and keeps forms that can be entered on their own. All entries use weight 1. They must reach the top seven on complete Full Pinyin and Xiaohe input and keep the previous first choice in the top seven for the tested prefixes. [Pinned Wanxiang source](https://github.com/amzxyz/rime-wanxiang-data/blob/92b32292f36285a8ddf98efcfb8b371fddc0b225/dicts/jichu.dict.yaml) · [CC BY 4.0](Wanxiang-CC-BY-4.0.txt)

[exact-words.json](exact-words.json) 对应独立的完整拼音表，收录地名、物种名称和经过筛选的日常短语及技术术语。上游数据用于选词，清单记录快照、许可、校验值及暂缓词面。生成时核对字音、剔除已有词面并避免表内同码。全拼和小鹤的每个编码只收一个词面。

[exact-words.json](exact-words.json) tracks the separate full-spelling lookup tables for places, species, and reviewed everyday phrases and technical terms. It records the source snapshots, licenses, checksums, and held entries. The generator verifies pronunciations, removes existing forms, and keeps one form per code in both Full Pinyin and Xiaohe.

beta.46 对照 beta.45 APK 扩充完整编码表，新增交通与地点、花草树木和经筛选的日常短语、工程及财会术语。`extension` 记录本批净增词数和上一版词表清单的 SHA-256，`counts` 记录累计词数。先校验旧表，再预留全部旧编码。普通构建直接使用仓库里的校验表。 [复算命令与试打](../BETA-46.md)

Beta.46 extends the exact-code tables from the beta.45 APK with transport and place names, plants and trees, and reviewed phrases and terms from engineering and accounting. `extension` records the additions and the SHA-256 of the previous manifest. `counts` holds the cumulative totals. The generator verifies the prior tables and reserves their codes. Ordinary APK builds use the checked-in tables. [Rebuild and typing checks](../BETA-46.md#english)

beta.47 使用 `--batch beta47` 追加景点和公共场所、医学检查与解剖术语、化学词、动物及野生花草名，以及经复核的常用短语和术语。继续保留已有完整编码和来源记录。 [生成与试打](../BETA-47.md)

Beta.47 uses `--batch beta47` to add landmarks, clinical and chemistry terms, wildlife and wildflowers, and reviewed phrases and terms. It carries forward the previous codes and source records. [Rebuild and typing checks](../BETA-47.md#english)

beta.48 使用 `--batch beta48` 继续追加地点、物种、化学与医学词和技术短语。暂缓词面包括拼写待查的术语、句子片段和未通过候选测试的词。 [生成与试打](../BETA-48.md)

Beta.48 uses `--batch beta48` to add place names, species, chemical and medical terms, and technical phrases. The exclusions include unverified spellings, sentence fragments, and entries that failed candidate checks. [Rebuild and typing checks](../BETA-48.md#english)

beta.49 使用 `--batch beta49` 从固定版本的万象话题表继续补充地名、动植物名和临床词，用全拼和小鹤双拼查找。扩词先避开已有完整编码，再逐条检查新增词与旧版候选。存疑词面和原因见 [筛选记录](exact-exclusions-b49.json)。[生成与试打](../BETA-49.md)

Beta.49 uses `--batch beta49` to extend the complete-code tables with place names, plant and animal names, and clinical terms from the pinned Wanxiang topic dictionaries. It reserves existing codes and checks new entries in Full Pinyin and Xiaohe Double Pinyin. [Excluded forms](exact-exclusions-b49.json) · [Rebuild and typing checks](../BETA-49.md#english)

beta.50 使用 `--batch beta50` 补充地点和公共设施、动植物名、实验室及临床词。完整编码表用上一版 APK 核对词面、读音和编码。筛选记录保留字音、词形和候选检查中的待核对项目。「新安」一词的读音来自同一份已校验的万象基础表。 [筛选记录](exact-exclusions-b50.json) · [生成与试打](../BETA-50.md)

Beta.50 uses `--batch beta50` for additional places, public facilities, species, laboratory terms and clinical terms. It checks forms, readings and complete codes against the previous APK. The reading for 新安 in the sentence dictionary comes from the same pinned Wanxiang base table. [Excluded forms](exact-exclusions-b50.json) · [Rebuild and typing checks](../BETA-50.md#english)

beta.51 使用 `--batch beta51` 补充地名、物种、医学影像和材料术语。「候选字号」「音量步进」「门店自提码」等短语和声调已省略的拼音由项目编写，记在 [短语清单](editorial_exact_words_b51.tsv)。生成时核对雾凇 8105 字音、用旧包排重并保留已占用的完整编码。 [生成与试打](../BETA-51.md)

Beta.51 uses `--batch beta51` for place names, species, medical imaging terms and materials. The project-authored phrases and untoned pronunciations are in the [phrase list](editorial_exact_words_b51.tsv). The generator checks the readings against Rime Ice 8105, checks the previous APK for duplicates and reserves its exact codes. [Rebuild and typing checks](../BETA-51.md#english)

beta.52 使用 modood 和贡献者发布的 2023 年乡级行政区划快照。保留可用雾凇 8105 字音确定读法的街道、镇和乡，同名合并，并预留上一版已占用的全拼和小鹤编码。 [固定数据版本](https://github.com/modood/Administrative-divisions-of-China/tree/c49d495b40ac73eb1a66f6eeae5f8fd10696f035) · [WTFPL-2.0 许可](https://raw.githubusercontent.com/modood/Administrative-divisions-of-China/c49d495b40ac73eb1a66f6eeae5f8fd10696f035/LICENSE) · [生成与试打](../BETA-52.md)

Beta.52 uses the 2023 open administrative-division snapshot from modood and contributors. It keeps subdistricts, towns, and townships whose readings can be determined from Rime Ice 8105, merges duplicate names and reserves Full Pinyin and Xiaohe codes from the previous APK. [Pinned snapshot](https://github.com/modood/Administrative-divisions-of-China/tree/c49d495b40ac73eb1a66f6eeae5f8fd10696f035) · [WTFPL-2.0 license](https://raw.githubusercontent.com/modood/Administrative-divisions-of-China/c49d495b40ac73eb1a66f6eeae5f8fd10696f035/LICENSE) · [Rebuild and typing checks](../BETA-52.md#english)

beta.53 从固定的万象分类表中挑选物种与分类名、化学和试剂名、解剖术语、药品剂型名。每个词面都要有唯一可核对的拼音，并且在雾凇和已装扩展词库中未收录。独立的补全表在构建时从完整编码生成。只有少最后一键、扩展表内只有一个匹配、当前编码不是表内完整编码时才生成补全项。 [复算命令和试打](../BETA-53.md)

Beta.53 selects taxonomy, chemistry, anatomy and drug-form names from the pinned Wanxiang topic dictionaries. Each selected form has one verified reading and is absent from the installed stock and expansion dictionaries. The build generates one-key completions from these exact-code tables. It omits a prefix if the catalog already has that exact code or if more than one longer code starts with it. [Rebuild and try it](../BETA-53.md)

beta.54 继续使用固定版本的万象地名、物种和医学分类词表。乡级地名简拼来自同一份 2023 年公开行政区划快照，要求地名已在完整编码表中、读音一致、简拼在已核实读音的地名中唯一。生成时避开已有人工审校简拼、常用简拼索引、中英混输和扩展词码。该表由全拼读取。 [完整编码校验清单](exact-words.json) · [地名简拼校验清单](township-initials.json) · [数据许可证](https://raw.githubusercontent.com/modood/Administrative-divisions-of-China/c49d495b40ac73eb1a66f6eeae5f8fd10696f035/LICENSE)

Beta.54 adds more terms from the pinned Wanxiang place, species and medical dictionaries. Township abbreviations come from the same open 2023 administrative snapshot. A name must match its bundled Full Pinyin reading and have a unique abbreviation among verified public readings. The generator reserves reviewed abbreviations, short-word entries, mixed codes and catalog codes. Full Pinyin loads the resulting table. [Complete codes](exact-words.json) · [Abbreviation checksums](township-initials.json) · [Data license](https://raw.githubusercontent.com/modood/Administrative-divisions-of-China/c49d495b40ac73eb1a66f6eeae5f8fd10696f035/LICENSE)

## 数学和物理词库 / Mathematics and physics

词表取自國家教育研究院 2015 年发布的两份两岸学术名词资料。使用明确标为中国大陆译名的词面，另加入逐条核对的数学读音。生成器先对照 beta.96 APK 中的公开词表去重，再用已有词的明确读音和雾凇 8105 字表核对拼音。多音字仍有歧义的候选留待复核。新增词的初始权重为 1，便于保留日常候选的位置。 [兩岸數學學術名詞](https://data.gov.tw/dataset/15445) · [兩岸對照名詞－物理學學術名詞](https://data.gov.tw/dataset/15274) · [政府資料開放授權條款第 1 版](https://data.gov.tw/license)

The new tables adapt two 2015 cross-strait terminology datasets from the National Academy for Educational Research. We use their explicit Mainland Chinese forms and add a small set of individually reviewed maths readings. The generator checks the public dictionaries from the beta.96 APK for duplicates, then validates the Pinyin using established phrase readings and the Rime Ice 8105 table. It holds ambiguous readings for review. New entries start with weight 1 to preserve the usual choices. [Mathematics glossary](https://data.gov.tw/dataset/15445) · [Physics glossary](https://data.gov.tw/dataset/15274) · [Taiwan Open Government Data License 1.0](https://data.gov.tw/license)

从上述数据页各下载对应的 CSV，在同一目录分别保存为 `naer-math-cn.csv` 和 `naer-physics-cn.csv`。用 [science.json](science.json) 核对源文件、beta.96 APK 和输出词表的 SHA-256。普通构建使用已校验并提交的词表。

Download the cross-strait CSVs from the dataset pages above. Save them together as `naer-math-cn.csv` and `naer-physics-cn.csv`. Check the CSVs, the beta.96 APK and the generated tables against [science.json](science.json). Regular builds use the checked-in tables.

```sh
python unified/extend_science_dictionary.py --apk BETA96_APK --sources CSV_DIRECTORY --output OUTPUT_DIRECTORY
```

### 学术词库补充 / Additional academic terminology

beta.98 补充國家教育研究院发布的数学、物理学术名词和学校教材词表。大陆译名优先。其余词经 OpenCC 1.1.9 转为简体并统一部分地区用语。保留语料中用方括号标明的短可选成分所形成的词形。加入前核对 beta.97 已装词面、雾凇字音和小鹤编码。读音有歧义的词留待复核。每条新增词的初始权重为 1。 [數學學術名詞](https://data.gov.tw/dataset/15443) · [物理學學術名詞](https://data.gov.tw/dataset/15317) · [政府資料開放授權條款第 1 版](https://data.gov.tw/license)

Beta.98 adds maths, physics, and textbook terminology from the National Academy for Educational Research. Explicit Mainland forms take precedence when a glossary lists them. OpenCC 1.1.9 converts the other forms to simplified script and normalizes some regional wording. The generator expands short optional components marked in square brackets, checks the bundled beta.97 vocabulary for duplicates, and validates readings against Rime Ice and Xiaohe. Ambiguous readings are held for review. Each new entry starts at weight 1. [Mathematics glossary](https://data.gov.tw/dataset/15443) · [Physics glossary](https://data.gov.tw/dataset/15317) · [Taiwan Open Government Data License 1.0](https://data.gov.tw/license)

从 [清单](science-supplement.json) 中的数据页下载七份 CSV，按 `filename` 保存并核对 SHA-256。清单记录了候选回归测试中留待复核的词。普通 APK 构建使用已提交的词表，从源数据重建时才需要 OpenCC。 [OpenCC 1.1.9](https://github.com/BYVoid/OpenCC/releases/tag/ver.1.1.9)

Download the seven CSVs from the dataset pages in the [manifest](science-supplement.json). Use the listed filenames and check their SHA-256 values before regenerating. The manifest lists the terms held for further candidate review. Regular APK builds consume the checked-in dictionaries. OpenCC is a dependency of the regeneration step. [OpenCC 1.1.9](https://github.com/BYVoid/OpenCC/releases/tag/ver.1.1.9)

```sh
python -m pip install OpenCC==1.1.9
python unified/expand_academic_glossaries.py --apk BETA97_APK --sources CSV_DIRECTORY --exclusions unified/dictionaries/science-supplement.json --output OUTPUT_DIRECTORY
```

## 工程词库 / Engineering terminology

beta.125 从國家教育研究院发布的五份公开资料中筛选计算机、材料科学、机构与机器原理、通信工程术语。同一英文术语有明确的大陆译名时优先采用该译名。计算机资料中的方括号成分和缩写标注按原表含义解析。生成时用 beta.124 已装词表去重，核对全拼读音和小鹤编码，并记录源表错字与候选测试中暂缓加入的词。 [数据集与 SHA-256](engineering.json) · [政府资料开放授权条款第 1 版](https://data.gov.tw/license)

Beta.125 adapts five open glossaries published by the National Academy for Educational Research. They cover computing, materials science, mechanisms, and communications engineering. The generator prefers explicit Mainland forms, reads optional components and acronym annotations in the computing glossaries, checks each reading and Xiaohe code, and checks the beta.124 APK for duplicates. The manifest tracks source errors and forms held for candidate review. [Datasets and SHA-256](engineering.json) · [Taiwan Open Government Data License 1.0](https://data.gov.tw/license)

从清单中的数据页下载五份 CSV，按指定文件名保存并核对 SHA-256。下列命令使用 beta.124 APK 重建。常规构建使用已提交的词表。

Download the five CSVs under the names in the manifest and verify their SHA-256 values. Rebuild from the beta.124 APK using the command below. Regular builds use the checked-in dictionaries.

从已有 Android 构建目录更新词库时，用 `unified/prepare.py` 重建资源和 `assets/checksums.json`。应用升级时根据这份清单部署词库。

When reusing an Android build directory, regenerate the assets and `assets/checksums.json` with `unified/prepare.py`. The app uses that manifest to deploy dictionaries during an update.

```sh
python -m pip install OpenCC==1.1.9
python unified/expand_academic_glossaries.py --batch engineering --apk BETA124_APK --sources CSV_DIRECTORY --exclusions unified/dictionaries/engineering.json --output OUTPUT_DIRECTORY
```

### 通用专业词汇补充 / Additional professional terminology

beta.147 补充会计、行政、管理、天文、地理、地质和生命科学家译名。源表来自國家教育研究院。地理和地质优先使用有大陆译名的对照表，管理表采用大陆译名列。其他词经 OpenCC 1.1.9 转为简体，再核对全拼和小鹤编码。科学家表仅提取公开的译名。每条的初始权重为 1。 [来源、用列和 SHA-256](reference-terms.json) · [政府资料开放授权条款第 1 版](https://data.gov.tw/license)

Beta.147 adds accounting, public administration, management, astronomy, geography, geology, and Chinese transliterations of life scientists’ names. The data comes from the National Academy for Educational Research. The generator prefers the cross-strait geography and geology glossaries and uses the Mainland column of the management glossary. OpenCC 1.1.9 converts the other forms before Full Pinyin and Xiaohe validation. The scientists’ glossary contributes the published Chinese name forms. Each entry starts at weight 1. [Source fields and SHA-256](reference-terms.json) · [Taiwan Open Government Data License 1.0](https://data.gov.tw/license)

将初筛的 26,346 条与 beta.146 的同一批按键结果逐条比较。暂缓 98 条发生完整编码首选冲突的新增词，随后用相同样本和空白学习数据复测。暂缓名单保存在清单的 `excluded_from_release` 中。

The first pass compared 26,346 entries with beta.146 on the same keystrokes. The manifest’s `excluded_from_release` list records the 98 additions held back after first-candidate conflicts on complete codes. A second pass uses the same inputs and empty learning data.

Save the CSV files linked from their dataset pages under the filenames in the manifest. Verify them with the pinned checksums and run with Python 3.12 and OpenCC 1.1.9.

```sh
python unified/expand_academic_glossaries.py --batch reference --apk BETA146_APK --sources CSV_DIRECTORY --exclusions unified/dictionaries/reference-terms.json --output OUTPUT_DIRECTORY
```

### 力学术语 / Mechanics terminology

beta.157 从國家教育研究院的力学学术名词表补充材料力学、流体力学、动力学等术语。用 beta.156 已装词表去重，将文形转为简体，检查读音和小鹤编码。初始权重为 1。 [数据集与校验清单](mechanics-terms.json) · [政府资料开放授权条款第 1 版](https://data.gov.tw/license)

Beta.157 adds terminology for solid mechanics, fluid mechanics, dynamics, and related fields from the National Academy for Educational Research. The generator checks for duplicates against the beta.156 APK, converts headwords to Simplified Chinese and validates their Pinyin and Xiaohe codes. Each entry starts at weight 1. [Dataset and checksums](mechanics-terms.json) · [Taiwan Open Government Data License 1.0](https://data.gov.tw/license)

用清单里的下载链接和 SHA-256 保存 `naer-mechanics.csv`，在 Python 3.12 和 OpenCC 1.1.9 下运行。

Use the manifest’s dataset link and SHA-256 to save `naer-mechanics.csv`, then run with Python 3.12 and OpenCC 1.1.9.

```sh
python unified/expand_academic_glossaries.py --batch mechanics --apk BETA156_APK --sources CSV_DIRECTORY --exclusions unified/dictionaries/mechanics-terms.json --output OUTPUT_DIRECTORY
```

### 专名与人文词汇 / Names and humanities terminology

从國家教育研究院的六份开放词表补充教育、图书馆学、心理学、体育术语，以及音乐家和物理学家的公开中文译名。用 beta.158 已装词库去重。保持初始权重为 1，并保存会挤掉旧首选或未进入候选前七的暂缓条目。 [数据集、用列与校验清单](names-and-humanities.json) · [政府资料开放授权条款第 1 版](https://data.gov.tw/license)

Six open glossaries from the National Academy for Educational Research add terminology for education, library science, psychology, and sports, along with published Chinese name forms for musicians and physicists. Entries start at weight 1 and are deduplicated against the beta.158 APK. The manifest records forms held back after candidate checks. [Datasets, columns and checksums](names-and-humanities.json) · [Taiwan Open Government Data License 1.0](https://data.gov.tw/license)

从数据集页面下载 CSV，按清单中的文件名保存并核对 SHA-256。使用 Python 3.12 和 OpenCC 1.1.9 重建。

Download the CSVs from the dataset pages, save them under the manifest’s filenames, and verify their SHA-256 values. Rebuild with Python 3.12 and OpenCC 1.1.9.

```sh
python unified/expand_academic_glossaries.py --batch humanities --apk BETA158_APK --sources CSV_DIRECTORY --exclusions unified/dictionaries/names-and-humanities.json --output OUTPUT_DIRECTORY
```

### 统计、新闻传播与外国地名 / Statistics, media and place names

从國家教育研究院的三份公开词表补充统计学、新闻传播和外国地名译名。用 beta.164 已装词表去重，经 OpenCC 1.1.9 转为简体，再核对全拼和小鹤编码。各词初始权重为 1。用全码对照保留原有的完整编码首选，暂缓名单随词表保存。 [数据集、用列与校验清单](statistics-media-places.json) · [政府资料开放授权条款第 1 版](https://data.gov.tw/license)

Three open glossaries from the National Academy for Educational Research add statistical terms, media terminology and Chinese renderings of foreign place names. OpenCC 1.1.9 converts the forms to Simplified Chinese. The generator checks encoded readings and deduplicates against the beta.164 APK. Each entry starts at weight 1. The manifest records forms held back after candidate checks. [Sources, columns and checksums](statistics-media-places.json) · [Taiwan Open Government Data License 1.0](https://data.gov.tw/license)

从数据集页面下载 CSV 并核对清单中的 SHA-256。用列出的文件名保存，使用 Python 3.12 和 OpenCC 1.1.9 重建。

Download the CSVs from the dataset pages. Save them under the filenames in the manifest, check their SHA-256 values, and rebuild with Python 3.12 and OpenCC 1.1.9.

```sh
python unified/expand_academic_glossaries.py --batch statistics-media-places --apk BETA164_APK --sources CSV_DIRECTORY --exclusions unified/dictionaries/statistics-media-places.json --output OUTPUT_DIRECTORY
```

### 经济学与电工学 / Economics and electrical engineering

从國家教育研究院的两份公开词表补充经济学和电工学术语。经济学词条用 OpenCC 1.1.9 转为简体，电工学词条取两岸对照表中的大陆列。两表都与 beta.191 APK 内的词库去重，核对全拼和小鹤编码，词条初始权重为 1。复测后仍可保留原有完整编码首选的词条才加入安装包。 [来源、用列与校验清单](economics-electrical.json) · [政府资料开放授权条款第 1 版](https://data.gov.tw/license)

The National Academy for Educational Research provides two open glossaries for economics and electrical engineering. OpenCC 1.1.9 converts the economics headwords, and the electrical engineering glossary supplies the Mainland Chinese terms. The generator deduplicates against beta.191 and checks full Pinyin and Xiaohe codes. Entries start at weight 1. The manifest records terms held back after candidate checks. [Sources, columns and checksums](economics-electrical.json) · [Taiwan Open Government Data License 1.0](https://data.gov.tw/license)

从清单对应的数据集页面下载 CSV，按清单保存文件名并核对 SHA-256，再用 Python 3.12 和 OpenCC 1.1.9 重建。

Download the CSVs from the linked dataset pages and verify their names and SHA-256 values against the manifest. Rebuild with Python 3.12 and OpenCC 1.1.9.

```sh
python unified/expand_academic_glossaries.py --batch economics-electrical --apk BETA191_APK --sources CSV_DIRECTORY --exclusions unified/dictionaries/economics-electrical.json --output OUTPUT_DIRECTORY
```

### 土木工程与社会学 / Civil engineering and sociology

词条来自國家教育研究院的开放土木工程和社会学词表。先转为简体、与 beta.198 的已装词库去重，再核对全拼和小鹤编码。初始权重为 1。清单列出在候选对照后暂缓的词条。 [来源、用列与校验清单](civil-social.json) · [政府资料开放授权条款第 1 版](https://data.gov.tw/license)

The National Academy for Educational Research provides both open glossaries. The generator converts headwords to Simplified Chinese, deduplicates against beta.198 and checks Full Pinyin and Xiaohe codes. Entries start at weight 1. The manifest records terms held back after candidate checks. [Sources, columns and checksums](civil-social.json) · [Taiwan Open Government Data License 1.0](https://data.gov.tw/license)

从清单链接下载两份 CSV，按列出的文件名保存，核对 SHA-256。使用 Python 3.12 和 OpenCC 1.1.9 重建。

Download both CSVs from the manifest links, save them under the specified filenames and check their SHA-256 values. Rebuild with Python 3.12 and OpenCC 1.1.9.

```sh
python unified/expand_academic_glossaries.py --batch civil-social --apk BETA198_APK --sources CSV_DIRECTORY --exclusions unified/dictionaries/civil-social.json --output OUTPUT_DIRECTORY
```

### 工程图学、海洋科学与水利工程 / Engineering graphics, marine science and hydraulic engineering

四份词表来自國家教育研究院。海洋科学先采用两岸对照表的大陆译名，再从综合表补词。生成工具转为简体、与 beta.210 安装包的既有词表去重，核对全拼和小鹤双拼。新增词的初始权重为 1。清单记录会改变旧词完整编码首选、占用既有简拼或省一键补全的暂缓收录词条。 [词表来源和校验清单](graphics-marine-hydraulics.json) · [政府资料开放授权条款第 1 版](https://data.gov.tw/license)

The National Academy for Educational Research supplies these four glossaries. Marine science uses published Mainland Chinese terms first, supplemented by the general glossary. The generator converts terms to Simplified Chinese, deduplicates against the beta.210 APK, and checks full Pinyin and Xiaohe codes. Entries start at weight 1. The manifest lists terms held back to preserve existing first choices, initial-only lookups, and one-key completions. [Sources and checksums](graphics-marine-hydraulics.json) · [Taiwan Open Government Data License 1.0](https://data.gov.tw/license)

从清单链接下载 CSV，按列出的文件名保存并核对 SHA-256。使用 Python 3.12 和 OpenCC 1.1.9 重建。

Download the CSVs from the manifest links, verify their filenames and SHA-256 values, and rebuild with Python 3.12 and OpenCC 1.1.9.

```sh
python unified/expand_academic_glossaries.py --batch graphics-marine-hydraulics --apk BETA210_APK --sources CSV_DIRECTORY --exclusions unified/dictionaries/graphics-marine-hydraulics.json --output OUTPUT_DIRECTORY
```

### 音译专名与地名 / Transliterated names and places

这批词条取自 Silas S. Brown 整理的 CedPane。保留源表的简体词面和普通话注音，按已写出的拼音边界切分音节，用雾凇 8105 字表校验每个字的读音，并核对小鹤双拼编码。拼音冲突的词面留待核对。与 beta.214 启用的中文主词库去重后，新词使用权重 1。 [固定版本](https://github.com/ssb22/CedPane/tree/2fb75d6857f913d88acf637095b89c3cb094b8c7) · [公有领域许可](CedPane-Unlicense.txt) · [校验清单](cedpane-names.json)

This table uses Simplified Chinese forms and Mandarin readings from CedPane by Silas S. Brown. Its generator respects the source syllable boundaries, checks character readings against Rime Ice 8105, and verifies Xiaohe codes. It skips conflicting readings, removes forms already in beta.214’s active Chinese dictionary, and assigns weight 1.

从清单取得 TSV 和许可文件，核对校验值后运行以下命令。`held_back` 保留候选回归中发现的冲突词与输入码。需要停用时，在清单的词表条目添加 `"enabled": false`，重新打包后部署。

Download the TSV and license file from the manifest and verify their checksums before running the command. The `held_back` list records words and codes that displaced existing candidates during testing. To disable the table, add `"enabled": false` to its manifest entry and rebuild the profile.

```sh
python unified/expand_cedpane_names.py --apk BETA214_APK --cedpane PATH_TO_TSV --license PATH_TO_LICENSE --exclusions unified/dictionaries/cedpane-names.json --output OUTPUT_DIRECTORY
```

### 化学、生态学与地球科学 / Chemistry, ecology and earth science

词表取自國家教育研究院的四份公开资料。优先采用两岸教材化学词表中的大陆译名，其余词用 OpenCC 1.1.9 转为简体。用 beta.216 已装词表排重，再核对全拼读音和小鹤双拼编码。新增词初始权重为 1。 [化学术语](https://data.gov.tw/dataset/14845) · [中小学化学](https://data.gov.tw/dataset/15159) · [生态学](https://data.gov.tw/dataset/15246) · [地球科学](https://data.gov.tw/dataset/15248) · [政府资料开放授权条款第 1 版](https://data.gov.tw/license)

The National Academy for Educational Research supplies these four public glossaries. The generator prefers explicit Mainland chemistry terms from the textbook glossary, converts other forms with OpenCC 1.1.9 and checks the beta.216 installer for duplicates. It verifies full Pinyin readings and Xiaohe codes. New entries start at weight 1.

[清单](science-education.json) 记录源文件名、校验值和暂缓词项。从数据页下载对应 CSV 并核对 SHA-256。普通 APK 构建使用随仓库提供的词表。重建词表使用 Python 3.12 和 OpenCC 1.1.9。

The [manifest](science-education.json) records source filenames, checksums and words held for additional candidate and shortcut review. Download the CSVs from the dataset pages and verify their SHA-256 values. Regular APK builds use the checked-in dictionaries. Regenerate them with Python 3.12 and OpenCC 1.1.9.

```sh
python unified/expand_academic_glossaries.py --batch science-education --apk BETA216_APK --sources CSV_DIRECTORY --exclusions unified/dictionaries/science-education.json --output OUTPUT_DIRECTORY
```

### 计量经济学术语 / Econometrics terms

Independently reviewed terms with author-supplied pinyin. See [econometrics.json](econometrics.json) for the term-level source references.

### 数学名词 / Mathematics terms

國家教育研究院（2015），《數學名詞・兩岸數學學術名詞》。依政府資料開放授權條款第 1 版釋出。各詞採用來源所列大陸譯名，拼音由隨身輸入校對。

National Academy for Educational Research (2015), Mathematics terms across the Taiwan Strait. Released under the Open Government Data License v1.0. The Rime dictionary adapts the Mainland Chinese forms and adds reviewed Pinyin.

[來源 / Source](https://data.gov.tw/dataset/15445) · [授權條款 / License](https://data.gov.tw/license) · [選詞記錄 / Term manifest](math-readings.json)

### 中英混输术语与字母别名 / Mixed Chinese-English terms and letter aliases

本批是随身输入编写的中英术语，涵盖设备、文档、网络、开发和数学。汉字读音用安装包的雾凇字表校验。全拼与小鹤扩展表均使用权重 1。现有的 Wi-Fi 和 5G 词条沿用全拼的字母别名，并补齐小鹤编码。

This batch contains original Suishen Input editorial terms for devices, documents, networking, development, and mathematics. Character readings are checked against the bundled Rime Ice dictionaries. Both full Pinyin and Xiaohe expansion tables use weight 1. Existing Wi-Fi and 5G aliases are carried forward for full Pinyin and added to Xiaohe.

## Beta.236 补充词库 / Vocabulary supplement

本批从校验过的公开文件提取简体词形和可核对的读音。新增词使用权重 1，「下标索引」使用权重 10。相同编码的「下表索引」保留为相邻候选。词目排重和候选测试使用 beta.234 固定安装包。

The new tables use checked Simplified Chinese forms and validated Pinyin from pinned public files. The default weight is 1. The subscript-index term uses 10 and its table-index homophone remains available. Deduplication and ranking checks use the pinned beta.234 APK.

- [Chinese Open Wordnet 1.1](https://github.com/bond-lab/cow/releases/tag/v1.1) by Francis Bond, Shan Wang, Luís Morgado da Costa and contributors. The adaptation extracts and filters simplified lexical forms, normalizes Pinyin, and adds low Rime weights. The COW terms retain the [original copyright and disclaimer](COW-LICENSE.txt). COW credits [CC-CEDICT and its contributors](https://www.mdbg.net/chinese/dictionary?page=cc-cedict) for Pinyin. The selection includes composed readings checked against the packaged 8105 readings or verified phrase readings. Any CC-CEDICT-derived annotations in the adaptation retain [CC BY-SA 4.0](Cassotis-CC-BY-SA-4.0.txt).
- [THUOCL](https://github.com/thunlp/THUOCL/tree/a30ce79d895d01ab5132a5c74c29703ff7efb4cc) by Tsinghua University NLP Lab supplies historical names, an idiom and computing phrases. The source terms retain [MIT](THUOCL-MIT.txt). The adaptation adds Pinyin checked against the packaged readings and [Wanxiang](https://github.com/amzxyz/rime-wanxiang/tree/6ab77371f1ba72154e74645965e53a287ce3cb39) ([CC BY 4.0](Wanxiang-CC-BY-4.0.txt)).
- [Miaob Dictionary](https://github.com/cobola/miaob-dictionary/tree/2c7725a0e89d44648b115d424a959f521b25f8c1) by cobola and contributors supplies idiom forms. Miaob credits Chinese-Xinhua. The adaptation selects and reviews forms, checks the pronunciation and applies a low Rime weight. It retains [CC BY-SA 4.0](Cassotis-CC-BY-SA-4.0.txt).
- [本批校验清单 / Supplement manifest](vocabulary-b256.json) includes the input hashes, selected counts, and output hashes.

## Beta.238 数学词库 / Math vocabulary

新增词条及搭配摘自 LibreMath（K12 开源数学教辅）的开放资料。随身输入筛选短语、校验简体拼音并添加词库权重。逐条出处、原页面链接及输入文件校验值见 [来源清单](libremath-sources.json)。适配保留 CC BY 4.0 署名。

The math words and short phrases come from LibreMath's open K12 materials. Suishen Input selected phrases, added verified Simplified Chinese Pinyin and assigned dictionary weights. The [source manifest](libremath-sources.json) lists original page links and source checksums.

[LibreMath](https://libremath.cn/) · [来源许可 / Source notice](https://libremath.cn/license/) · [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)

## Beta.239 数学搭配 / Math collocations

数学搭配选自 LibreMath 的开放数学教辅。随身输入筛选搭配、校验简体拼音并设定词库权重。逐条出处及数据来源见 [数学搭配清单](libremath-collocations.json)。

The collocations come from LibreMath's open teaching materials. Suishen Input selected the phrases, verified their Simplified Chinese Pinyin, and assigned weights. See the [collocation manifest](libremath-collocations.json) for attribution and source pages.

[LibreMath](https://libremath.cn/) · [来源许可 / Source notice](https://libremath.cn/license/) · [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)

## Beta.240 集合与区间搭配 / Set and interval expressions

词表收录 LibreMath 公开教辅中的数学搭配，以及随身输入校订的集合术语组合。逐条出处、拼音和上下文限制见[集合词表清单](set-context-beta240.json)。

The set dictionary includes expressions from LibreMath teaching materials and additional set terminology reviewed for Suishen Input. See the [set dictionary manifest](set-context-beta240.json) for source pages, readings, and context rules.

[LibreMath](https://libremath.cn/) · [来源许可 / Source notice](https://libremath.cn/license/) · [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)

## Beta.241 数学短语与候选对齐 / Aligned mathematical collocations

本表包含随身输入校订的集合与区间短语，以及已有数学短语。清单记录词条读音、是否净新增和可核对的 LibreMath 出处。组句按完整键码和相邻词限定搭配，净新增词条支持全拼与小鹤双拼。

This table contains reviewed set and interval expressions and reused mathematical terms. The manifest records pronunciations, new forms, and available LibreMath source pages. Phrase ranking checks the typed syllables and adjacent terms in both Full Pinyin and Xiaohe.

[LibreMath](https://libremath.cn/) · [来源许可 / Source notice](https://libremath.cn/license/) · [逐条清单 / Entry manifest](math-collocations-beta241.json)

## Beta.242 数学术语 / Mathematical terminology

词表改编自 LibreMath 依据 CC BY 4.0 提供的数学术语和教辅短语。随身输入补充简体拼音和小鹤双拼键码，并核对典型近音词同一位置的数学上下文。

This vocabulary adapts mathematical terms and short teaching expressions from LibreMath under CC BY 4.0. Suishen Input adds Full Pinyin and Xiaohe codes and checks mathematical context around reviewed confusions.

[LibreMath 来源与许可 / Source and license](https://libremath.cn/license/) · [逐条出处 / Entry manifest](math-context-beta242.json)
