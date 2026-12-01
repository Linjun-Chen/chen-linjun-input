# beta.60 候选排序与词库 / Candidate ranking and vocabulary

[English](#english) · [构建与回归](BUILD.md) · [上一版](BETA-59.md)

## 中文

1. 在 ARM64 测试手机上打开 APK，按 Android 提示安装。已有同包名、同签名的测试版可以覆盖更新。手机没有 GitHub 登录时，可用电脑下载并通过 USB 复制。 [下载测试 APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.60/suishen-input-test-beta60-arm64.apk)
2. 首次安装后打开「随身输入」，点「启用随身输入」，在系统键盘列表选中它。到「键盘 → 输入方案」选择雾凇全拼或小鹤双拼，再打开「试打」。

词库随 APK 安装。需要离线语音或长句模型时，在「键盘 → 离线增强包 → 下载与管理」导入对应 ZIP。已安装的增强包可继续使用。长按空格可短听写，普通文本输入框默认插入原稿，随后可点「整理」或查看术语建议。 [增强包及用法](../README.md#按需下载增强包)

### 可以怎么试

- 输入 `linlanying` 查「林兰英」，输入 `anwenjianmingpaixu` 查「按文件名排序」。小鹤键序 `ljyapwdvmoui` 是「蓝牙配对模式」。这批新增 361 个词，两种方案的完整编码扩展表累计收录 13,276 个词面。 [词条和编码](tests/keyboard-b60-catalog.json) · [补词明细](dictionaries/editorial-beta60.tsv) · [词表清单](dictionaries/exact-words.json)
- 本轮独立题库新增 2,400 个词面，覆盖医疗、地名、IT、财经、法律、饮食、汽车、历史人物、成语和短语。在全拼、小鹤各测一次，另有 160 组近音对照，共 5,440 条输入。题库在修改排序和导入词库前冻结。 [冻结用例](tests/keyboard-b60-holdout.json) · [读音、编码和来源](tests/keyboard-b60-holdout.tsv)

新增词的 722 条完整编码全部进入前七。553 条末键补全中有 551 条进入前七。「梅花鲈」和「金银鲈」在前七被完整候选占满时需要输入完整拼音 `meihualu` 和 `jinyinlu`。

用最终签名包与 beta.59 对照了 18,443 条键序。已有首选、前七和前二十命中全部保留。新独立词汇的 4,800 条全拼和小鹤用例中，4,769 条进入前七。另外验证了 348 条候选数与模糊音设置，以及 45 条数字、符号和组合键用例。

这一版沿用 beta.59 的排序。试验曾把全拼 `zhisi` 的「致死」从第九提到第七，同时使 `cujian` 的「锄奸」从第七掉到第八。保留两组对照用例，方便后续测试模糊音与准确拼音的排序。

Windows Rime 与自己的 beta.59 对照，逐题开新会话，候选只读。Redmi Note 12 Turbo 触屏逐题从空词频和空个人短语开始，并核验原有测试状态恢复。语音回归使用断网静音 PCM。实际麦克风留待单独验收。

真机的 9 个目标都能正确点选。8 个可从候选栏直接点选，「致死」在首次展开后可点选。「林兰英」在 beta.59 已查的两页中未出现，现在显示于候选栏。

34 条离线 PCM 的原稿和整理结果与 beta.59 逐条一致。文字整理 26/26，事实检查 8/8。部署和真机测试记录到 0 次崩溃或 ANR。

独立题库从 CC-CEDICT 提取简体词目和读音，用清华开放词库的类别和频次选样，用万象基础表和雾凇 8105 核对读音。冻结 JSON 和 TSV 的改编数据按 CC BY-SA 4.0 提供。新增的地点、物种和材料术语来自词表清单记录的固定版本万象数据，按 CC BY 4.0 提供。 [CC-CEDICT](https://www.mdbg.net/chinese/dictionary?page=cc-cedict) · [清华开放中文词库](https://github.com/thunlp/THUOCL) · [词表来源与许可](dictionaries/SOURCES.md)

复算词库时，在仓库根目录运行下方命令。将 `wanxiang-topics` 换成存有清单中固定版本 `diming`、`huaxue` 和 `wuzhong` 三张词表的目录。生成文件写入 `out/exact-beta60`，可与词表清单核对 SHA-256。

```text
python unified/build_exact_dictionary.py --batch beta60 --extend-existing --prior-apk suishen-input-test-beta59-arm64.apk --topics wanxiang-topics --editorial unified/dictionaries/editorial-beta60.tsv --exclusions unified/dictionaries/exact-exclusions-b60.json --output out/exact-beta60
```

## English

1. Open the APK on an ARM64 test phone and follow Android’s installation prompt. An existing test installation with the same package name and signature can be updated in place. If the phone has no GitHub login, download the APK on a computer and copy it over USB. [Download the test APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.60/suishen-input-test-beta60-arm64.apk)
2. On first launch, open Suishen Input, tap **Enable Suishen Input**, and choose it in Android’s keyboard picker. Select Rime Ice Full Pinyin or Xiaohe under **Keyboard → Input schemes**, then open **Practice**.

The APK includes the typing dictionaries. For offline dictation or sentence ranking, import the relevant ZIP under **Keyboard → Offline packs → Downloads and management**. Packs already installed for this test app can be reused. Hold Space for short dictation. In a regular text field, the keyboard inserts the transcript first and offers **Format** or term suggestions. [Pack downloads and usage](../README.en.md#add-offline-packs)

### Try these inputs

- Type `linlanying` for 林兰英 and `anwenjianmingpaixu` for 按文件名排序. In Xiaohe, type `ljyapwdvmoui` for 蓝牙配对模式. The 361 additions bring the complete-code catalogue to 13,276 written forms in each scheme. [Entries and codes](tests/keyboard-b60-catalog.json) · [Editorial entries](dictionaries/editorial-beta60.tsv) · [Dictionary manifest](dictionaries/exact-words.json)
- The held-out set adds 2,400 forms from medicine, places, IT, finance, law, food, cars, historical figures, idioms, and phrases. Each has Full Pinyin and Xiaohe cases. Another 160 near-spelling groups bring the new set to 5,440 inputs. The fixture was frozen before the ranking and dictionary changes. [Frozen inputs](tests/keyboard-b60-holdout.json) · [Readings, codes, and sources](tests/keyboard-b60-holdout.tsv)

All 722 complete codes reach the first seven. Of the 553 cases typed one key short, 551 reach the first seven. Existing candidates take all seven slots for the shortened spellings of 梅花鲈 and 金银鲈. Type `meihualu` or `jinyinlu` to find them.

The final signed APK and beta.59 were compared on 18,443 keystroke sequences. All existing first-place choices and top-seven and top-twenty hits were retained. Of the 4,800 new held-out Full Pinyin and Xiaohe cases, 4,769 reached the first seven. The additional checks covered 348 page-size and fuzzy Pinyin cases and 45 number, symbol, and key-combination cases.

This release uses the beta.59 ranking. A trial moved 致死 for `zhisi` from ninth to seventh and moved 锄奸 for `cujian` from seventh to eighth. Both cases are available for future tests of fuzzy and exact spelling.

Both builds use fresh sessions in the Windows Rime replay. Android touch trials on the same Redmi Note 12 Turbo start with empty learning data and personal phrases. The test verifies restoration of the original QA state after each trial. Offline dictation uses silent PCM fixtures. Microphone capture has its own acceptance check.

All nine touchscreen targets committed correctly. Eight were selectable directly from the candidate bar. 致死 was selectable on the first expanded page. 林兰英 now appears in the candidate bar, after being absent from the two pages checked on beta.59.

All 34 offline PCM fixtures produced the same raw and formatted text as beta.59. The formatting and fact checks passed 26/26 and 8/8 respectively. The device recorded zero app crashes or ANRs during deployment and testing.

The held-out fixtures adapt Simplified Chinese forms and readings from CC-CEDICT. THUOCL supplies categories and sampling frequencies. Wanxiang and the Rime Ice 8105 table supply reading checks. The adapted fixtures use CC BY-SA 4.0. The new place, species, and materials terms use the pinned Wanxiang data under CC BY 4.0. [CC-CEDICT](https://www.mdbg.net/chinese/dictionary?page=cc-cedict) · [THUOCL](https://github.com/thunlp/THUOCL) · [Dictionary sources and licenses](dictionaries/SOURCES.md)

Run the regeneration command in the Chinese section from the repository root. Replace `wanxiang-topics` with the directory containing the pinned `diming`, `huaxue`, and `wuzhong` tables. Compare the output in `out/exact-beta60` with the manifest SHA-256 values.

## 安装包校验 / APK checksum

- `suishen-input-test-beta60-arm64.apk`
- SHA-256 `80245ae4861a9149ec77b9b2e78c1b8f28c428a732402746f85ff667d9acf3a4`
- 构建提交 / Build commit `c4ed142330b9a3e8aff0ad092be228c438bfd1c2`
