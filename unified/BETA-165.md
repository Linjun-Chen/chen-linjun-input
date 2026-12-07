# 随身输入 beta.165

[English](#english) · [Android 测试 APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.165/suishen-input-test-beta165-arm64.apk) · [Windows 离线听写](../desktop/DICTATION.md)

全拼与小鹤双拼新增 **48,645 个词**，涵盖 7,385 个统计术语、8,311 个新闻传播术语和 32,949 个外国地名译名。词库随安装包更新。 [词库来源和重建方法](dictionaries/SOURCES.md#统计新闻传播与外国地名--statistics-media-and-place-names)

## 数学与语音

先输入底数，再用全拼打 `depingfang`，或用小鹤双拼打 `depkfh`。按空格上屏 `²`。语音先出原稿，点「整理」检查公式。Windows 继续用 beta.164 听写试用包。Drive 交换中英文选词记录，两端各自离线识别。 [Windows 操作和词频同步](../desktop/DICTATION.md)

## 候选对照

两版从空学习目录开始，逐项重放同一按键，观察候选时不提交选词。比较使用相同的 Rime 引擎和组句模型。暂缓 190 个发生候选冲突或打全码仍未进前七的词。

| 新增词输入方式 | beta.164 前七 | beta.165 前七 |
| --- | ---: | ---: |
| 全拼 | 10,473 / 48,645 | 48,645 / 48,645 |
| 小鹤双拼 | 10,501 / 48,645 | 48,645 / 48,645 |
| 简拼抽样 | 1 / 300 | 188 / 300 |

2,014 条既有回归题的目标保住了原有首选和前七命中。110 条公式题的前七候选顺序一致。邻近新增词的 1,000 个前缀中，627 个首选变化。另测 2,497 个旧词和句子前缀，0 条失去原有首选，0 条跌出原有前七。

在 12 GB Redmi Note 12 Turbo 上，两版断网静音比较 12 个新增词输入样本，键盘候选栏命中从 0 到 12 个。两版都能输入 `2²`。

## English

The APK adds **48,645 entries** in Full Pinyin and Xiaohe, including 7,385 statistics terms, 8,311 media terms and 32,949 Chinese place-name forms. All retained forms reached the first seven candidates with the complete code in both schemes. The paired replay used identical keystrokes, engine and grammar model with empty learning data. The manifest lists 190 forms held back after candidate checks. [Dataset sources and reproduction](dictionaries/SOURCES.md#统计新闻传播与外国地名--statistics-media-and-place-names)

The prior first-choice and top-seven hits held across 2,014 regression cases. The candidate order matched in 110 math cases. Within 1,000 prefixes near new words, 627 first candidates changed. On 2,497 existing word and sentence prefixes, 0 lost a first-choice hit and 0 lost a top-seven hit. In silent offline testing on the 12 GB Redmi, the candidate strip showed 0 of 12 selected new-word inputs before and 12 after.

Type `depingfang` in Full Pinyin or `depkfh` in Xiaohe and press Space to append `²`. The beta.164 Windows preview provides local dictation with the original transcript and a separate format step. Drive exchanges learning snapshots. [Windows dictation and learning sync](../desktop/DICTATION.md#english)
