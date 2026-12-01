# beta.55 全拼整句候选 / Full Pinyin sentence candidates

[English](#english) · [安装和构建](BUILD.md) · [上一版](BETA-54.md)

## 中文

开启万象语法模型和「更多整句候选」后，较长的全拼输入可以补出最多两个与完整拼写一致的整句。候选保留原首选、前三项和已经在前七的同码完整候选。补出的整句可点选上屏。

在「练习」切换到全拼，然后输入下表中的按键。在候选横栏或「更多候选」中点目标，核对上屏文字。

| 按键 | 目标 |
| --- | --- |
| `dengtongshihuilaiyihouzaishixinbanben` | 等同事回来以后再试新版本 |
| `shengjizhihouxuyaozaishiyilun` | 升级之后需要再试一轮 |

两版回放使用相同的 librime 1.17.0、万象模型和初始配置。每题新建空白会话，候选读取阶段不提交选词。670 条问题复现和既有回归的前七命中从 423 增至 443，首选命中均为 306。新增的 60 句冻结为 130 个输入用例，前七命中从 94 增至 97，首选命中均为 73。两组的原首选和已有目标前七命中均保留。

新题文件包含对应词句、全拼、小鹤双拼和显式分音输入。可以按一组的 `keys` 输入，按 `target` 核对结果。对比两个版本时逐题重置隔离学习状态，并保持模型、模糊音和更多候选开关一致。 [待测词句 TSV](tests/keyboard-b55-independent.tsv) · [冻结按键用例](tests/keyboard-b55-independent.json)

## English

With the Wanxiang grammar model and **More sentence choices** enabled, longer Full Pinyin inputs can surface up to two additional whole sentences whose readings match the full spelling. The ranking keeps the original top three and existing whole-input matches in the top seven.

In **Practice**, choose **Full Pinyin**, type the keys in the table above, and tap the target in the candidate strip or **More candidates**. Check the committed text.

Both builds used librime 1.17.0, the same Wanxiang model, and identical starting settings. Each lookup began in a fresh session without learned entries or candidate selections. Across 670 reproductions and regression cases, top-seven hits rose from 423 to 443 and top-one hits stayed at 306. A separate set of 60 newly authored sentences covers 130 input routes. Top-seven hits rose from 94 to 97 and top-one hits stayed at 73. Every original first choice and top-seven target was retained.

Play back `keys` in the specified scheme and check `target`. Reset the isolated learning state for each case and keep the model and spelling settings the same across builds. [Sentence TSV](tests/keyboard-b55-independent.tsv) · [Frozen input routes](tests/keyboard-b55-independent.json)
