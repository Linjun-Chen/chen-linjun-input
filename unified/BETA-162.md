# 随身输入 beta.162

[English](#english) · [Android 测试 APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.162/suishen-input-test-beta162-arm64.apk) · [Windows 离线听写与词频同步](../desktop/DICTATION.md)

连续输入 `tangmumaileliangche`，展开「更多」点「汤姆买了辆车」。5–7 字的完整拼音短句在靠前的候选之后可多显示一个同音整句。已有的前三项和前七中的整句候选优先保留。

在试打框先输入 `2`，用全拼打 `depingfang`，再按空格得到 `2²`。小鹤双拼用 `depkfh`。 [输入和口述公式](BETA-158.md)

## 空词频对照

两版使用同一份词库、组句模型和键序。每版从空学习目录开始，测候选时不点选。

| 题集 | 条数 | beta.160 前七 | beta.162 前七 | 两版首选 |
| --- | ---: | ---: | ---: | ---: |
| 新冻结的完整短句 | 240 | 193 | 204 | 146 |
| 旧独立百科片段 | 120 | 82 | 87 | 58 |
| 回归题 | 1,524 | 809 | 822 | 579 |

回归集的首选顺序未变，也没有目标跌出原有前七。110 条公式及边界题中，109 条候选一致。「比较余弦与正弦」仍排第二，第四位增加一个普通同音句。新完整短句和百科片段分别来自下列语料。 [Tatoeba](https://tatoeba.org/en/downloads) · [UD Chinese-GSDSimp](https://universaldependencies.org/treebanks/zh_gsdsimp/)

在 12 GB Redmi Note 12 Turbo 上，8 条从对照中选出的漏选样本，前七可见从 0 条增至 8 条。实际点选了其中两条，文字正确上屏。另外 4 条常用全拼、简拼和小鹤的候选栏一致，两版都可输入 `2²`。全程断网、静音，两个版本从同样的空词频状态起步。

## English

[简体中文](#随身输入-beta162) · [Android test APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.162/suishen-input-test-beta162-arm64.apk) · [Windows dictation and learning sync](../desktop/DICTATION.md#english)

Type `tangmumaileliangche` in Full Pinyin and open **More** to select 汤姆买了辆车. Complete five-to-seven-character sentences can show another whole sentence after the leading candidates. To type `2²`, enter `2`, then `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space. [Type and dictate maths](BETA-158.md#english)

Both versions started with empty learning data and used the same dictionary, grammar model and keystrokes. Among 240 newly frozen utterances, targets in the first seven rose from 193 to 204. First-choice hits stayed at 146. Among 1,524 regression inputs, no original first choice changed and no target fell out of the first seven. One math boundary check added a plain-text homophone at position four, with its existing text remaining at position two. [Tatoeba](https://tatoeba.org/en/downloads) · [UD Chinese-GSDSimp](https://universaldependencies.org/treebanks/zh_gsdsimp/)

On a 12 GB Redmi Note 12 Turbo, all eight selected misses appeared on the first expanded page or candidate strip in beta.162. Two were selected and committed. Four common Full Pinyin, initials and Xiaohe inputs kept the same candidate strip. Both builds entered `2²`. Each run was offline and silent.
