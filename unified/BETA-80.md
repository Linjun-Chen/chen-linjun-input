# 随身输入 1.0.0-beta.80

[English](#english) · [私人 GitHub 下载](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.80)

## 安装与试打

1. 在发行页下载 ARM64 APK 和 SHA-256 清单，核对后打开 APK 更新同签名的随身输入测试版。更新后可以继续使用已装好的语音和词库增强包。
2. 打开「试打」，在键盘的「工具 → 输入模式」选择「英文联想」。输入 `see you`，按空格，点 `later` 即可上屏。继续打字可使用原有的英文拼写和补全。
3. 在「打字 → 英文下一词联想」打开或关闭这个功能。

最多使用前面四个英文单词。接续表从 111,829 种前文扩到 206,124 种，断网时也可以用。候选最多三个，选中才上屏。 [语料来源与重建步骤](ENGLISH-CONTINUATION.md)

手机上输入 `2` 后，全拼打 `depingfang` 或小鹤双拼打 `depkfh`，按空格可得到 `2²`。长按空格可口述，再点「整理」核对公式。 [数学输入](BETA-79.md) · [Windows 离线听写](../desktop/DICTATION.md)

## 与 beta.79 对照

| 固定留出样本 | beta.79 | beta.80 |
| --- | ---: | ---: |
| 2,400 条英文前文，首选命中 | 669 | 696 |
| 2,400 条英文前文，前三命中 | 1,065 | 1,101 |
| 600 条四词前文，前三命中 | 286 | 303 |
| 400 条书面语，前三命中 | 60 | 65 |

在 2,400 条留出样本中，前三新命中 49 条，失去 13 条。按前文聚类重采样，净增 1.50 个百分点，95% 区间为 0.87 至 2.16 个百分点。用编译后的 Kotlin 预测器重放 4,000 条前文，候选和离线计分逐条一致。书面语的前三命中仍只有 65/400。部分常见人名也会挤到前面，例如在 `is happy and` 后面把 `mary` 放到 `healthy` 之前。

12 GB Redmi Note 12 Turbo 在断网、初始无学习记录时，实打了从留出题集抽取的同一批 64 条。屏幕候选的首选命中为 18/64 → 19/64，前三命中为 30/64 → 30/64。前三新命中 1 条，失去 1 条。两版上屏文字有 1 条同样的偏差，均计入实打成绩。英文词表缺了 `an`，实打时上屏成了 `ana`。在要求禁用建议的输入框中，两版各测 4 条，均未显示联想。全拼、小鹤的幂次快捷输入和符号页输入 `x²+y³` 均通过。另用 PCM 静音重放 38 段离线听写，原稿逐条一致。

APK 构建自 `25b3c1117cf470a937bd107fe45581663d0701fa`，包名为 `local.rime.unified.qa`。

## English

Download the ARM64 APK and SHA-256 file from the private release. Verify the checksum, then open the APK to update the test app signed with the same key. Installed dictionaries and speech packs can be reused.

In **Practice**, open **Tools → Input mode → English suggestions**. Type `see you`, press Space, then tap `later` to insert it. Keep typing to use English spelling and completion. The toggle is under **Typing → Predict the next English word**.

The offline continuation table covers 206,124 contexts, up from 111,829, using up to four preceding words. Suggestions are inserted when tapped. For squares, type `2`, then `depingfang` in Full Pinyin or `depkfh` in Xiaohe and press Space. [Training sources](ENGLISH-CONTINUATION.md#english) · [Math input](BETA-79.md#english) · [Windows offline dictation](../desktop/DICTATION.md#english)

On the 2,400 held-out contexts, first-choice hits went from 669 to 696 and top-three hits went from 1,065 to 1,101. There were 49 newly correct and 13 newly missed top-three cases. The paired 95% interval for the net gain was 0.87 to 2.16 percentage points, with resampling by context. Four-word top-three hits went from 286 to 303 out of 600, and book text went from 60 to 65 out of 400. The Kotlin predictor returned the same suggestions as the evaluator on all 4,000 contexts. A frequent training-corpus name can still outrank a more natural word, as with `mary` before `healthy` after `is happy and`.

On the 12 GB Redmi Note 12 Turbo, both builds started offline with empty learning data. The same 64 held-out contexts were entered on the touchscreen. First-choice hits were 18/64 → 19/64. Top-three hits were 30/64 → 30/64. Newly matched top-three cases totaled 1, with 1 previous matches lost. Identical deviations in committed text were included in both scores (1 total). The spelling dictionary currently omits `an`, which was committed as `ana`. Each build suppressed all four predictions in fields requesting no suggestions. Power shortcuts passed in Full Pinyin and Xiaohe, and the symbols page produced `x²+y³`. A silent PCM replay of 38 offline dictation clips returned the same raw drafts.

The APK was built from `25b3c1117cf470a937bd107fe45581663d0701fa` for `local.rime.unified.qa`.
