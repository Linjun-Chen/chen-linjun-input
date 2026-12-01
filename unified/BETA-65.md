# beta.65 英文下一词联想

[English](#english) · [数学输入](BETA-64.md) · [Windows 离线听写](../desktop/DICTATION.md)

1. 打开 [beta.65 ARM64 安装包](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.65/suishen-input-test-beta65-arm64.apk)，按 Android 提示安装或更新隔离测试版。
2. 在「试打」打开键盘的「工具 → 输入模式」，切到英文联想。输入 `is happy and` 再按空格，点 `healthy`。继续打字可以直接回到正常补全。
3. 到「打字 → 英文下一词联想」可关闭。密码框和要求关闭个性化学习的输入框会隐藏这组候选。

候选最多参考前面三个英文词，显示最多三项。随安装包提供的联想表覆盖 111,829 个接续语境，预测在手机上离线完成。 [生成方法、数据来源和许可](ENGLISH-CONTINUATION.md)

全拼仍可打 `depingfang`，小鹤双拼打 `depkfh`，直选 `²`。「123」也能点平方、立方和根号。装好语音包后可长按空格口述公式，先出原稿，点「整理」转成平方、分数等符号。 [公式例子与语音包操作](BETA-64.md)

### 只和 beta.64 对照

| 固定样本 | 首选命中 | 前三命中 |
|---|---:|---:|
| 96 条手机候选栏 | 20/96 → 27/96 | 31/96 → 43/96 |
| 300 条留出短句，离线评分 | 52/300 → 79/300 | 90/300 → 128/300 |
| 400 条既有英语片段，离线评分 | 20/400 → 30/400 | 38/400 → 60/400 |

在同一台 Redmi Note 12 Turbo 上，两版从空学习词频开始。锁定相同的前文、输入设置和测试编辑器，读回按空格后的候选栏。手机前三新增 18 条命中，丢失 6 条，净增 12 条。较长词进前三由 3/48 到 10/48，旧英语片段的较长词由 4/200 到 9/200。手机短词的改善仍需更多样本确认。

候选点选、`hell` 补成 `hello`、`teh` 纠成 `the` 及密码框隐藏均通过。数学复测覆盖两种拼音、8 条首屏候选和数字页的 `2²+3³`。同一批 64 条合成音频经 PCM 静音回放，两版原稿逐条一致。48 条公式整理和 140 条文字回归通过。真机发现空格提交 `were` 时，Rime 可能先选 `we're`。可从候选栏点选 `were`。两版的隔离 Rime 回放均复现了相同排序。物理麦克风与手机 Drive 后台同步待独立验收。

APK SHA-256 为 `e8756318f3c84dbbe942052946ed17bf4f6f34d60098492c522e54e9da0d56d7`，构建提交为 `830f14dcafe5d954834d34b358142331fce5edcf`。 [下载校验清单](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.65/SHA256SUMS.txt)

## English

1. Open the [beta.65 ARM64 APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.65/suishen-input-test-beta65-arm64.apk) and follow Android’s prompt to install or update the isolated preview.
2. In **Practice**, open **Tools → Input mode** and select English prediction. Type `is happy and`, press space and tap `healthy`. Keep typing to use regular completion.
3. Turn it off under **Typing → Predict the next English word**. Password fields and fields that disable personalized learning hide suggestions.

The offline table contains 111,829 candidate contexts. Suggestions use up to three preceding words and display up to three choices at once. [Rebuild instructions, source and licenses](ENGLISH-CONTINUATION.md#english)

For math, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe and select `²`. The **123** panel also offers superscripts and square roots. With a voice pack installed, hold space to dictate. Choose **Format** on the raw draft to render powers and fractions. [Math examples](BETA-64.md#english) · [Windows offline dictation](../desktop/DICTATION.md#english)

### Comparison with beta.64

| Frozen test set | First suggestion | Top three |
|---|---:|---:|
| 96 on-device candidate strips | 20/96 → 27/96 | 31/96 → 43/96 |
| 300 held-out short sentences, offline scoring | 52/300 → 79/300 | 90/300 → 128/300 |
| 400 earlier English snippets, offline scoring | 20/400 → 30/400 | 38/400 → 60/400 |

Both builds used the same Redmi Note 12 Turbo, the same settings and empty learning history. On the phone, 18 targets entered the top three and 6 dropped out. The longer-word group went from 3/48 to 10/48 on the phone and from 4/200 to 9/200 on the earlier snippets. More phone trials are needed to confirm the increase on short words.

Touch selection, English completion, spelling correction and the password-field checks passed. Eight first-page math cases and `2²+3³` on the number panel passed. Silent PCM replay produced identical raw text on all 64 synthetic clips. All 48 formatted formulas and 140 text checks passed. On the phone, pressing space after `were` can commit `we're`. Tap `were` in the candidate bar to keep the literal spelling. The same ranking was reproduced with both builds in an isolated Rime profile. Physical microphone input and automatic mobile Drive sync await separate verification. [APK checksum](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.65/SHA256SUMS.txt)
