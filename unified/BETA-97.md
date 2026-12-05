# 随身输入 1.0.0-beta.97

[English](#english) · [私人下载与 SHA-256](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.97)

## 手机安装和数学输入

1. 打开 APK，点「安装」或「更新」。首次安装时，在随身输入首页点「启用随身输入」，再从系统键盘列表选择它。
2. 输入 `2`，再打「得平方」的全拼 `depingfang` 或小鹤双拼 `depkfh`，按空格得到 `2²`。「123」里可直接点 `²`、`³`、`√`、括号和比较符号。 [次方、下标和分数](BETA-81.md)

词库净增 3,714 个词，其中 3,617 个数学词、97 个物理词。全拼可以输入 `duichenshuangxianxingxing` 找「对称双线性型」，或输入 `yuanziciju` 找「原子磁矩」。 [词库来源和重建方法](dictionaries/SOURCES.md#数学和物理词库--mathematics-and-physics) · [词表校验](dictionaries/science.json)

## 口述和 Drive

手机装好离线语音包后，可以长按空格开始口述。先看原稿，再点「整理」。有推测的改词时，确认后才应用，也可以换回原稿。Windows 继续使用 beta.96 离线试用包，按 **Ctrl+Alt+R** 开始或停止，核对后按 **Ctrl+Alt+D** 插入支持的编辑框。 [Windows 启动说明](../desktop/DICTATION.md) · [口述公式测试](BETA-96.md)

专用私人 Drive 目录用于交换中英文选词快照。beta.96 从云端回读四份测试快照，核对了 ID 和 SHA-256。本轮在 Windows 再跑通五项交换回归。没有 Google 账号的安卓测试机使用 USB。登录后的 Drive 后台同步仍待真机验证。 [Windows 与 Drive 设置](../desktop/DICTATION.md)

## 和 beta.96 同题比较

| 桌面 Rime 对照 | beta.96 前七 | beta.97 前七 |
| --- | ---: | ---: |
| 41 个独立数学词，全拼 | 28 | 31 |
| 41 个独立数学词，小鹤双拼 | 28 | 32 |
| 41 个独立数学词，简拼 | 6 | 9 |
| 280 个新词的简拼抽样 | 0 | 147 |
| 3,714 个新词按完整全拼输入 | 1,483 | 3,714 |
| 3,714 个新词按完整小鹤双拼输入 | 1,622 | 3,714 |

8,942 条键序使用相同引擎和模型，每条开始一个新的输入会话。独立物理词和长句样本的前七命中数持平，109 项日常、中英混输、英文和数学符号对照的前七顺序一致。900 条截短或显式分音键序中有 282 条换了首选。对照旧版公开词表和完整编码，其中没发现被挤掉的旧版精确首选。 [独立样本](tests/keyboard-b97-independent.tsv)

在断网的 12 GB Redmi Note 12 Turbo 上，23 条事先选定的触屏样本有 17 → 17 条进入可见候选，首选 15 → 15。另用「对称双线性型」和「原子磁矩」验证新词，两种完整编码共四项，首选 0 → 4。全拼和小鹤都实测上屏 `2²`。每版从空白词频开始，全程静音。

## English

[Private downloads and SHA-256](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.97) · [中文](#随身输入-100-beta97)

### Install and type maths

1. Open the APK and choose **Install** or **Update**. On a first install, open Suishen Input, enable it, and select it from the Android keyboard list.
2. Enter `2`, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space for `2²`. Open **123** for powers, roots, brackets, and comparisons. [Powers, subscripts, and fractions](BETA-81.md#english)

This build adds 3,714 new entries, including 3,617 maths terms and 97 physics terms. Type `duichenshuangxianxingxing` for 对称双线性型 or `yuanziciju` for 原子磁矩. [Sources and rebuild instructions](dictionaries/SOURCES.md#数学和物理词库--mathematics-and-physics) · [Dictionary checksums](dictionaries/science.json)

### Dictation and Drive

After installing the offline speech pack, hold Space to start dictating on Android. Review the draft and tap **Format**. Confirm inferred corrections before applying them. You can restore the original draft. The beta.96 Windows preview still uses **Ctrl+Alt+R** to start or stop and **Ctrl+Alt+D** to insert in supported editors. [Windows setup](../desktop/DICTATION.md#english) · [Spoken formula tests](BETA-96.md#english)

The dedicated private Drive folder exchanges Chinese and English learning snapshots. The beta.96 check read back four cloud files and verified their IDs and SHA-256 hashes. All five Windows exchange regression tests passed again. The Android test phone uses USB. Background Drive sync still needs a signed-in Android test. [Windows and Drive setup](../desktop/DICTATION.md#english)

### Paired tests against beta.96

| Rime replay | Beta.96 top seven | Beta.97 top seven |
| --- | ---: | ---: |
| 41 independent maths terms, Full Pinyin | 28 | 31 |
| 41 independent maths terms, Xiaohe | 28 | 32 |
| 41 independent maths terms, initials | 6 | 9 |
| Initials sample of 280 new terms | 0 | 147 |
| All 3,714 new terms, complete Full Pinyin | 1,483 | 3,714 |
| All 3,714 new terms, complete Xiaohe | 1,622 | 3,714 |

The 8,942 input trials used the same engine and model, with a fresh session for every case. Independent physics terms and long sentences retained their hit counts. All 109 everyday, mixed-language, English, and maths-symbol checks kept the same top-seven order. The first result changed in 282 of 900 nearby truncated or explicitly segmented inputs. Comparing those changes with the bundled public entries and their exact codes found zero displaced exact first choices. [Independent cases](tests/keyboard-b97-independent.tsv)

On the offline 12 GB Redmi Note 12 Turbo, 17 → 17 of 23 preselected touch trials reached the visible candidate strip, and 15 → 15 were first. Two catalogue entries tested under both complete spellings rose from 0 to 4 first choices out of four. Both layouts inserted `2²` on the phone. Each build started with empty learning data and the tests ran silently.
