# 随身输入 1.0.0-beta.98

[English](#english) · [私人下载与 SHA-256](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.98)

## 手机安装和数学输入

1. 打开 APK，点「更新」或「安装」。首次安装时，在随身输入首页点「启用随身输入」，然后从系统键盘列表选择它。
2. 输入 `2`，再打「得平方」的全拼 `depingfang` 或小鹤双拼 `depkfh`，按空格得到 `2²`。「123」里也可以直接选 `²`、`³`、`√`、括号和比较符号。 [次方、下标和分数](BETA-81.md)

这版净增 19,721 个词，其中 7,206 个数学词、12,515 个物理词。词表随 APK 一起安装。可用 `xiangweipipei` 找「相位匹配」、`hengxiangchiyu` 找「横向弛豫」，或用 `linjiezuni` 找「临界阻尼」。 [词库来源和重建方法](dictionaries/SOURCES.md#学术词库补充--additional-academic-terminology) · [词表校验](dictionaries/science-supplement.json)

## Windows 口述和 Drive

手机装好离线语音包后，长按空格口述。Windows 继续使用 beta.96 离线听写试用包，按 **Ctrl+Alt+R** 开始或停止录音。两端先保留原稿，点「整理」可生成公式，推测的改词需确认。Windows 按 **Ctrl+Alt+D** 可把结果插入支持的编辑框。静音回放复测将「二的平方等于4。」整理为 `2²=4`。 [Windows 启动说明](../desktop/DICTATION.md) · [口述公式测试](BETA-96.md)

专用私人 Drive 目录交换中英文选词快照。本轮重新核对了云端四份测试快照的 ID 和 SHA-256，Windows 词频交换五项回归通过。没有 Google 账号的手机可以走 USB。手机登录后的后台同步和本轮真实麦克风仍待验证。 [Drive 与 USB 说明](../desktop/DICTATION.md#手机和电脑交换词频)

## 和 beta.97 同题对比

| 桌面 Rime 对照 | beta.97 前七 | beta.98 前七 |
| --- | ---: | ---: |
| 独立物理词 36 个，全拼 | 18 | 24 |
| 独立物理词 36 个，小鹤双拼 | 20 | 25 |
| 独立数学词 10 个，全拼 | 6 | 7 |
| 独立数学词 10 个，小鹤双拼 | 6 | 7 |
| 318 个实际收录的新词，简拼抽样 | 0 | 173 |
| 全部 19,721 个新词，完整全拼 | 6,609 | 19,721 |
| 全部 19,721 个新词，完整小鹤双拼 | 7,261 | 19,721 |

715 条独立及回归键序逐条新建会话，使用同一引擎和组句模型。词表批量检查另用 40,278 条键序，每条清空输入且无选词提交。为保护旧版完整编码的首选和新词可达性，留待复核 48 个词。复测中未发现旧版完整编码首选被挤掉。139 条日常、数学符号和混输对照保持目标名次的通过状态，其中 2 条简拼的后排候选有变化。「倏逝波」和「光弹效应」仍在补词范围内。 [独立样本](tests/keyboard-b98-independent.tsv)

在断网的 12 GB Redmi Note 12 Turbo 上，24 条触屏对照的可见候选命中从 10 提升到 16，首选从 10 提升到 16。全拼和小鹤均实际插入 `2²`。两版以空白词频开始，全程静音。

## English

[Private downloads and SHA-256](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.98) · [中文](#随身输入-100-beta98)

### Install and type maths

1. Open the APK and tap **Install** or **Update**. For a first install, open Suishen Input, enable it, and select it from the Android keyboard list.
2. Type `2`, enter `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space to insert `2²`. Open **123** for powers, roots, brackets, and comparison signs. [Powers, subscripts, and fractions](BETA-81.md#english)

The APK includes 19,721 new entries, with 7,206 maths and 12,515 physics terms. Try `xiangweipipei` for 相位匹配 (phase matching) or `linjiezuni` for 临界阻尼 (critical damping). [Sources and rebuild instructions](dictionaries/SOURCES.md#学术词库补充--additional-academic-terminology) · [Dictionary checksums](dictionaries/science-supplement.json)

### Windows dictation and Drive

Hold Space on Android after installing the offline speech pack. In the Windows beta.96 preview, **Ctrl+Alt+R** starts and stops recording. Both show the raw draft first. Choose **Format** to render maths and confirm any inferred changes. Press **Ctrl+Alt+D** to insert text in supported Windows controls. The silent replay rendered an utterance of “two squared equals four” as `2²=4`. [Windows setup](../desktop/DICTATION.md#english) · [Spoken formula tests](BETA-96.md#english)

The private Drive folder exchanges Chinese and English learning snapshots. All four fixture IDs and SHA-256 values matched, and five Windows exchange tests passed. USB works on the test phone without a Google account. Signed-in Android background sync and physical microphone tests remain open. [Drive and USB setup](../desktop/DICTATION.md#english)

### Paired tests against beta.97

| Rime replay | Beta.97 top seven | Beta.98 top seven |
| --- | ---: | ---: |
| 36 independent physics terms, Full Pinyin | 18 | 24 |
| 36 independent physics terms, Xiaohe | 20 | 25 |
| 10 independent maths terms, Full Pinyin | 6 | 7 |
| 10 independent maths terms, Xiaohe | 6 | 7 |
| Initials sample of 318 included entries | 0 | 173 |
| All 19,721 new entries, complete Full Pinyin | 6,609 | 19,721 |
| All 19,721 new entries, complete Xiaohe | 7,261 | 19,721 |

The 715 independent and regression cases used a fresh session for each key sequence and the same engine and grammar model. A separate 40,278-sequence batch cleared composition before each sequence and made zero commits. We held 48 terms for review where they displaced an existing exact first choice or ranked below seven. The final replay found zero displaced exact first choices. The 139 everyday, maths-symbol, and mixed-language controls kept their target hit outcomes. Lower candidates changed in two initials checks. [Independent cases](tests/keyboard-b98-independent.tsv)

On the offline 12 GB Redmi Note 12 Turbo, visible hits rose from 10 to 16 out of 24 and first choices rose from 10 to 16. Both layouts inserted `2²`. Each build started with empty learning data and the tests ran silently.
