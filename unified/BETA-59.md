# beta.59 候选排序与词库 / Candidate ranking and vocabulary

[English](#english) · [构建与回归](BUILD.md) · [上一版](BETA-58.md)

## 中文

1. 在 ARM64 测试手机打开 APK，按 Android 提示安装。同一测试版包名和签名可直接覆盖更新。手机没有 GitHub 登录时，可先在电脑下载，再通过 USB 复制。 [隔离测试 APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.59/suishen-input-test-beta59-arm64.apk)
2. 首次安装打开「随身输入」，点「启用随身输入」，从系统键盘列表选择它。到「键盘 → 输入方案」选择雾凇全拼或小鹤双拼，再打开「试打」。

打字所需词库随 APK 安装。需要离线语音或长句模型时，在「键盘 → 离线增强包 → 下载与管理」导入对应 ZIP。同一测试应用已装的增强包可继续用。 [增强包下载与用法](../README.md#按需下载增强包)

### 可以怎么试

- 在全拼输入 `jinzhi` 查「进制」，输入 `shixian` 查「实线」。首选仍是「禁止」和「实现」。两字完整编码只在模糊音挤占候选最后一位时调整。每种模糊读法至少保留其已进入当前页的最靠前候选。
- 在全拼输入 `daozhantixing` 查「到站提醒」，在小鹤输入 `ulpbbuqr` 查「双拼补全」。编辑补词和万象物种词合计净增 129 个，两种方案的扩展表收录 12,915 个词面。 [新增词和编码](tests/keyboard-b59-catalog.json) · [补词明细](dictionaries/editorial-beta59.tsv) · [词表校验](dictionaries/exact-words.json)
- 独立题库增加 1,500 个医疗、地名及机构、成语、短语词面。每个词测试全拼和小鹤，另有 384 条全拼近音及显式分音节用例。题库在排序改动前冻结，与本轮导入词分开。 [冻结输入用例](tests/keyboard-b59-holdout.json) · [读音、编码和来源](tests/keyboard-b59-holdout.tsv)

对两版签名包回放 11,728 条固定输入。旧独立题库前七由 3,988/4,000 到 3,990/4,000，原有首选及已命中项全部保留。新词的完整编码 258/258 和末键补全 229/229 进前七。Redmi Note 12 Turbo 实测，「进制」和「实线」都从展开后可点变成候选栏直接可点。

与自己的 beta.58 对照。Windows Rime 回放为每题新建会话，不选候选。Android 触屏逐题从空白学习和个人短语开始，并校验原测试状态恢复。报告分别记录 Rime 前七和触屏可见位置，触屏候选栏可见数量随字宽变化。断网语音回归使用静音 PCM，实际麦克风留待单独验收。

独立题库从 CC-CEDICT 提取简体词目及读音，选样与分类使用清华词库，并用万象基础表和雾凇字表校对。冻结 JSON 和 TSV 改编数据采用 CC BY-SA 4.0。新增物种来自固定版本的万象物种表，采用 CC BY 4.0。 [词库来源](dictionaries/SOURCES.md) · [CC-CEDICT](https://www.mdbg.net/chinese/dictionary?page=cc-cedict) · [THUOCL](https://github.com/thunlp/THUOCL) · [万象物种表](https://github.com/amzxyz/rime-wanxiang-data/blob/264df876c77ebafd59949bc5aa9b516f4a66543b/dicts/wuzhong.dict.yaml)

## English

1. Open the APK on an ARM64 test phone and follow Android’s installation prompt. You can update an existing installation with the same test package name and signature. To install without a GitHub login on the phone, use a computer to download the file and copy it over USB. [Isolated test APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.59/suishen-input-test-beta59-arm64.apk)
2. On first launch, open Suishen Input, tap **Enable Suishen Input**, and choose it in Android’s keyboard picker. Select Full Pinyin or Xiaohe under **Keyboard → Input schemes**, then open **Practice**.

The APK includes the typing dictionaries. For offline dictation or sentence ranking, import the relevant ZIP under **Keyboard → Offline packs → Downloads and management**. Existing packs for the same test app can be used after the update. [Pack downloads and usage](../README.en.md#add-offline-packs)

### Try these inputs

- In Full Pinyin, type `jinzhi` for 进制 and `shixian` for 实线. 禁止 and 实现 still rank first. The ranking rule can replace the last slot for a complete two-character input when fuzzy matching fills it. Each fuzzy reading keeps its highest-ranked candidate if it was already on the page.
- Type `daozhantixing` in Full Pinyin for 到站提醒 or `ulpbbuqr` in Xiaohe for 双拼补全. The 129 additions bring the complete-code catalogue to 12,915 unique written forms in both schemes. [New entries and codes](tests/keyboard-b59-catalog.json) · [Editorial entries](dictionaries/editorial-beta59.tsv) · [Dictionary manifest](dictionaries/exact-words.json)
- The held-out set adds 1,500 written forms across medicine, places and institutions, idioms, and phrases. Each has Full Pinyin and Xiaohe cases. Another 384 cases cover near spellings and explicit syllable boundaries. The fixture was frozen before the ranking change and excludes this release’s dictionary additions. [Frozen cases](tests/keyboard-b59-holdout.json) · [Readings, codes, and sources](tests/keyboard-b59-holdout.tsv)

The signed builds were compared on 11,728 frozen inputs. On the earlier held-out set, the number of targets in the first seven rose from 3,988/4,000 to 3,990/4,000. Previously correct first choices and hits were retained. All 258 complete codes and 229 one-key-short codes for the added words reach the first seven. On the Redmi Note 12 Turbo, 进制 and 实线 can now be selected directly from the candidate bar.

Compare with beta.58. Each Windows Rime replay uses a fresh session without selecting a candidate. Each Android touch trial starts with empty learning data and personal phrases, then verifies restoration of the original test state. Report the first seven Rime candidates and the visible positions on the phone separately because the number of visible candidates depends on their width. Offline dictation uses silent PCM fixtures. Microphone capture has its own acceptance check.

The held-out data adapts Simplified Chinese forms and readings from CC-CEDICT. THUOCL supplies categories and sampling frequencies. Wanxiang and Rime Ice provide reference tables. The adapted JSON and TSV use CC BY-SA 4.0. The added species names come from the pinned Wanxiang species table under CC BY 4.0. [Dictionary sources](dictionaries/SOURCES.md) · [CC-CEDICT](https://www.mdbg.net/chinese/dictionary?page=cc-cedict) · [THUOCL](https://github.com/thunlp/THUOCL) · [Wanxiang species table](https://github.com/amzxyz/rime-wanxiang-data/blob/264df876c77ebafd59949bc5aa9b516f4a66543b/dicts/wuzhong.dict.yaml)

## 安装包校验 / APK checksum

- `suishen-input-test-beta59-arm64.apk`
- SHA-256 `5ab45eab1bc75552ccdeb547ad5da397043c92a4311928b22d9f319c70898bde`
- 构建提交 / Build commit `48f11d2b7a969af93de8d755db37c12fddbe05a4`
