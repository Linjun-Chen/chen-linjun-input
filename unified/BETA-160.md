# 随身输入 beta.160

[English](#english) · [Android 测试 APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.160/suishen-input-test-beta160-arm64.apk) · [Windows 离线听写](../desktop/DICTATION.md)

全拼和小鹤新增 11,844 个词。六份词表随 APK 安装。

| 词表 | 净新增 |
| --- | ---: |
| 教育 | 1,106 |
| 图书馆学 | 1,115 |
| 音乐家译名 | 2,423 |
| 物理学家译名 | 311 |
| 心理学 | 4,837 |
| 体育 | 2,052 |

可以试「佚名作品」「电视素养」和「马雅尼」。输入数字后，全拼打 `depingfang`，小鹤打 `depkfh`。按空格上屏 `²`。 [中文公式输入](BETA-158.md)

## 空词频对照

同一套 Rime 引擎和组句模型逐条对比 beta.158。两个版本从空学习目录起步，按键相同，测量候选时无选词提交。词库条目初始权重为 1。首轮有 40 个词因候选冲突或未进前七而暂缓，复测覆盖这些输入和原有回归题。

| 新增词的输入模式 | beta.158 前七 | beta.160 前七 | beta.158 首选 | beta.160 首选 |
| --- | ---: | ---: | ---: | ---: |
| 全拼 | 4,942 / 11,844 | 11,844 / 11,844 | 4,247 | 11,290 |
| 小鹤 | 5,134 / 11,844 | 11,844 / 11,844 | 4,497 | 11,389 |
| 新词简拼抽样 | 2 / 416 | 232 / 416 | 0 | 148 |

1,644 条旧回归题的目标词没有跌出候选前七或失去原有首选，110 条公式及边界题的候选顺序一致。抽取的 512 个新词附近前缀中有 266 个首选变化。独立百科短句简拼仍有明显缺口，beta.158 的 224 题仅 8 题进前七，同样的全拼有 136 题。 [词库来源与重建](dictionaries/SOURCES.md#专名与人文词汇--names-and-humanities-terminology) · [独立百科题来源](https://universaldependencies.org/treebanks/zh_gsdsimp/)

在 Redmi Note 12 Turbo 上断网复测。12 个词分别用全拼和小鹤双拼输入，24 个样本中，当前候选栏可见的从 10 个增至 24 个，首选命中从 10 个增至 21 个。「你好」在两种方案中都保持首选，两版均能输入 `2²`。

## English

[简体中文](#随身输入-beta160) · [Android test APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.160/suishen-input-test-beta160-arm64.apk) · [Windows offline dictation](../desktop/DICTATION.md#english)

The APK adds 11,844 entries to Full Pinyin and Xiaohe. They cover education, library science, musicians’ names, physicists’ names, psychology, and sports. Try typing 佚名作品, 电视素养, or 马雅尼. To append `²` after a number, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, then press Space. [Math input on Android and Windows](BETA-158.md#english)

With the same Rime engine, grammar model, keystrokes, and empty learning data, coverage in the first seven candidates rose from 4,942 to 11,844 in Full Pinyin and from 5,134 to 11,844 in Xiaohe. The first seven candidates stayed in the same order for all 110 math cases. Forty forms were held back after full-code candidate checks. First candidates changed on 266 of the 512 sampled prefixes near new words. Independent encyclopedia fragments remain a weak spot for initials. [Dataset sources and reproduction](dictionaries/SOURCES.md#专名与人文词汇--names-and-humanities-terminology) · [Independent encyclopedia corpus](https://universaldependencies.org/treebanks/zh_gsdsimp/)

During offline testing on a Redmi Note 12 Turbo, the candidate strip showed 10 of 24 words on beta.158 and all 24 on beta.160. First-choice hits rose from 10 to 21. The test used 12 words in each input scheme. 你好 ranked first in both schemes, and both builds entered `2²` successfully.
