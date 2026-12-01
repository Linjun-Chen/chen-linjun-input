# beta.61 多音字与词库 / Alternate readings and vocabulary

[English](#english) · [从源码构建](BUILD.md) · [上一版](BETA-60.md)

## 中文

1. 在 ARM64 测试机打开 APK 并按提示安装。已有同签名测试版可直接覆盖更新，也可以从电脑通过 USB 复制 APK。 [测试 APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.61/suishen-input-test-beta61-arm64.apk)
2. 首次安装后点「启用随身输入」，在系统键盘列表选中它。打开「试打」。需要切换到小鹤时，进入「键盘 → 输入方案」。

词库随 APK 安装。需要离线语音或长句模型时，在「键盘 → 离线增强包 → 下载与管理」导入对应 ZIP，已有的增强包可继续用。长按空格开始短听写，上屏后可点「整理」。遇到推测改词时，由你确认后才替换。 [增强包和使用方法](../README.md#按需下载增强包)

全拼可打 `bise` 找「鼻塞」、`koujue` 找「口角」或 `cengxiandiechu` 找「层见叠出」。在小鹤双拼打 `kzjt` 找「口角」、`cgxmdpiu` 找「层见叠出」。「鼻塞」仍可用 `bisai` 输入。 [读音试打用例](tests/keyboard-b61-readings.json)

安装包内的完整编码词表净增 320 个词面，覆盖日常消息、出行、购物、学习、软件、社区设施和临床术语。可以试打 `huiyijiyaokanwu` 查「会议纪要勘误」。全拼和小鹤的扩展表分别收录 13,596 个词面。 [词条和编码](tests/keyboard-b61-catalog.json) · [词表清单](dictionaries/exact-words.json)

2,800 个独立词面在扩词前冻结。全拼和小鹤各测一次，另有 160 组近音对照，共 6,240 条键序。独立题库改编自 CC-CEDICT，使用清华开放词库分类与频次选样，并以万象和雾凇字音核对。适用 CC BY-SA 4.0。 [试打题](tests/keyboard-b61-holdout.json) · [来源和读音](tests/keyboard-b61-holdout.tsv) · [CC-CEDICT](https://www.mdbg.net/chinese/dictionary?page=cc-cedict) · [清华开放词库](https://github.com/thunlp/THUOCL)

和 beta.60 的签名包逐条对照了 25,996 条键序。每条从空学习数据开始，候选只读，全部通过回归门槛。新增词条的 640 条完整编码前七命中从 458 提升至 640，639 条末键补全从 247 提升至 639。6 个补充读音在两个方案中的 12 条用例全部进入前七。新增独立词汇前七命中维持 5,563/5,600。

在同一台 Redmi Note 12 Turbo 做了 7 组从空词频开始的触屏对照。3 个补充读音现在都能在候选栏点选，原读音和同码对照保持原位置。

beta.61 仍收录「一矢中的」的旧错码 `yi shi zhong de`。另用完整编码表预演修正，正确读音 `yi shi zhong di` 在两种方案都排第四，同码「一是种地」仍排第一。这组用例保留用于后续回归。 [「的」在「中的」中的读音](https://dict.concised.moe.edu.tw/dictView.jsp?ID=40239&la=0&powerMode=0)

### 生成词表

把 `wanxiang-topics` 换成存有清单中固定版本的 `diming.dict.yaml` 和 `yixue.dict.yaml` 的目录。在仓库根目录运行下方命令，再用词表清单核对生成文件的 SHA-256。日常短语来自项目整理的拼音表。 [短语表](dictionaries/editorial-beta61.tsv) · [词库来源与许可](dictionaries/SOURCES.md)

```text
python unified/build_exact_dictionary.py --batch beta61 --extend-existing --prior-apk suishen-input-test-beta60-arm64.apk --topics wanxiang-topics --editorial unified/dictionaries/editorial-beta61.tsv --output out/exact-beta61
```

### 补充读音依据

- 「口角」读 `kou jue` 时指争吵。 [《重编国语辞典修订本》口角](https://dict.revised.moe.edu.tw/dictView.jsp?ID=77147&q=1&word=32)
- 「鼻塞」的 `bi se` 见于辞典复合词，也见于本轮固定的两份词表。 [鼻塞声重](https://dict.revised.moe.edu.tw/dictView.jsp?ID=17468&la=0&powerMode=0)
- 「枳壳」的 `zhi qiao` 见于南京中医药大学标本馆。 [枳壳](https://zybb.njucm.edu.cn/m/yaocai_info.asp?unid=145)
- 「蓦地里」的 `mo di li` 来自两份固定词表与「蓦地」的辞典读音核对。 [蓦地](https://dict.revised.moe.edu.tw/dictView.jsp?ID=27827)
- 「五行八作」与「层见叠出」分别可用 `wu hang ba zuo` 和 `ceng xian die chu`。 [五行八作](https://dict.revised.moe.edu.tw/dictView.jsp?ID=159546&q=1&word=%E4%BD%9C) · [层见叠出](https://dict.revised.moe.edu.tw/dictView.jsp?ID=142116&la=0&powerMode=0)

## English

1. Open the APK on an ARM64 test phone and follow Android’s installation prompt. Use the same signature to update an existing test app. You can copy the APK from a computer over USB. [Test APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.61/suishen-input-test-beta61-arm64.apk)
2. On first launch, tap **Enable Suishen Input**, select it in Android’s keyboard list, and open **Practice**. **Keyboard → Input schemes** lets you choose Xiaohe.

The APK includes the typing dictionaries. For offline dictation or sentence ranking, import the relevant ZIP under **Keyboard → Offline packs → Downloads and management**. You can reuse packs already installed. Hold Space to dictate, tap **Format** after the transcript appears, and confirm any suggested term replacements you want to apply. [Optional packs](../README.en.md#add-offline-packs)

In Full Pinyin, type `bise` or `bisai` for 鼻塞, `koujue` for 口角, or `cengxiandiechu` for 层见叠出. In Xiaohe, use `kzjt` for 口角 and `cgxmdpiu` for 层见叠出. [Reading checks](tests/keyboard-b61-readings.json)

The APK adds 320 forms across messages, travel, shopping, study, software, community services, and clinical terminology. Each scheme's complete-code extension now covers 13,596 forms. [Words and codes](tests/keyboard-b61-catalog.json) · [Manifest](dictionaries/exact-words.json)

The independent set contains 2,800 forms tested in Full Pinyin and Xiaohe, plus 160 near-spelling groups for a total of 6,240 inputs. It was frozen before the additions. It adapts CC-CEDICT under CC BY-SA 4.0, uses THUOCL for sampling, and checks readings against Wanxiang and Rime Ice. [Held-out inputs](tests/keyboard-b61-holdout.json) · [Readings and provenance](tests/keyboard-b61-holdout.tsv)

All 25,996 paired inputs passed the candidate checks against the signed beta.60 APK. Each input started with empty learning data and candidates were read without selection. The new entries moved from 458 to 640 out of 640 for top-seven hits with complete codes, and from 247 to 639 out of 639 with the last key omitted. All 12 checks for the six alternate readings reached the top seven. The new held-out words stayed at 5,563 top-seven hits across 5,600 inputs.

We ran seven paired touchscreen checks on the same Redmi Note 12 Turbo with empty learning data. All three tested alternate readings became directly selectable in the candidate strip. The existing-reading and same-code controls stayed in the same positions.

Beta.61 still contains the wrong code `yi shi zhong de` for 一矢中的. A separate trial with the complete-code table placed the idiom fourth with `yi shi zhong di` in both schemes and kept the homophone 一是种地 first. These inputs stay in the regression set. [Dictionary reading for 中的](https://dict.concised.moe.edu.tw/dictView.jsp?ID=40239&la=0&powerMode=0)

To regenerate the tables, run the command above from the repository root with the two Wanxiang topic tables pinned in the manifest. The section above links the references for the six added readings. [Editorial phrases](dictionaries/editorial-beta61.tsv) · [Dictionary licenses](dictionaries/SOURCES.md)

## 安装包校验 / APK checksum

- `suishen-input-test-beta61-arm64.apk`
- SHA-256 `0802284998b6a4e5c160f455bb9ab380cd514464d56512e9365bd15aec0f7203`
- 构建提交 / Build commit `bc62d2b17c9d7231f33c287314eba634ee0e6313`
