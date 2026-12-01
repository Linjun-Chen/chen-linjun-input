# 随身输入 beta.68

[English](#english)

下载一个 ARM64 APK。已有同签名的 beta.67 时，在手机打开 APK，点「更新」。 [私有下载页与校验清单](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.68)

## 试打

- **数学输入**　全拼打 `depingfang`，或小鹤双拼打 `depkfh`，按空格上屏 `²`。键盘「123」面板有平方、立方、根号和运算符。长按空格口述后，先看原稿，再点「整理」。 [数学输入示例](BETA-67.md#手机输入公式)
- **英文拼写**　在英文联想模式打 `shes` 或 `recieve`，按空格选 `she's` 或 `receive`。候选栏也保留原拼写。可在「打字 → 英文拼写纠错」关闭此功能。
- **大小写和补全**　打 `windows` 时可点选普通词 `windows` 或品牌 `Windows`。打 `beau` 时按空格保留原词，也可点选 `beautiful`。
- **电脑和手机**　Windows 的独立离线听写窗口可录音或打开 WAV，整理结果可复制，或用 Ctrl+Alt+D 插入支持的原生编辑框。两端通过专用 Drive 文件夹交换中英文词频。 [Windows 听写与同步设置](../desktop/DICTATION.md)

## 同机对照

在 12 GB 的 Redmi Note 12 Turbo 上，对 beta.67 和 beta.68 使用同一批按键、同样的空白学习配置。108 条按空格上屏的英文用例，从 87 条命中增加到 106 条。其中既有的 67 条从 63 条增加到 66 条。按空格仍会保留有效词 `beau`，所以这一条未计为命中 `beautiful`。另有句首单字母 `i` 仍会误选 `ID`。 [补充测试样本](tests/keyboard-b68-english.tsv)

16 条真机触控用例从通过 13 条增加到全部通过，包含原拼写和修正词点选、大小写词和英文接续。用打包词库在隔离 Windows Rime 环境验证了 28 条开关和候选用例。1,422 条旧回归样本中，只有预期的 `shes` 候选排序发生了变化。

全拼和小鹤的 4 个平方、立方快捷输入和 14 条邻近词回归均通过。真机在同一个输入框内先点数字 `2`，再切回拼音键盘输入后缀，核对了 `2²` 和 `2³`。断网静音回放的 64 段合成 PCM 中，48 条公式按预期输出，16 条普通文本保持原有结果。158 条公式和普通文本整理样例也通过。物理麦克风和登录 Drive 后的手机后台同步待实机验证。

Android 构建源码为 `6383fda1fc117520640ee85f0a82716855e16a17`。APK SHA-256 为 `fe06dec2df53434efa5b29e33e5401a6fefb6475ba7946cbb90feadf1aa2f234`。

## English

Download one ARM64 APK. To update beta.67 with the same signature, open the file on your phone and tap **Update**. [Private download and checksums](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.68)

### Try it

- **Math**　Type `depingfang` in Full Pinyin or `depkfh` in Xiaohe and press space to insert `²`. Open **123** for powers, roots and operators. For dictation, hold space, review the raw draft, then tap **Format**. [Math examples](BETA-67.md#type-or-dictate-formulas)
- **English spelling**　In English suggestions mode, type `shes` or `recieve` and press space to select `she's` or `receive`. The typed spellings are also in the candidate bar. This feature can be turned off under **Typing → English spelling correction**.
- **Case and completion**　Type `windows` to choose either `windows` or `Windows`. When you type `beau`, space keeps that word. Tap `beautiful` in the candidate bar to complete it.
- **Windows and Android**　The offline Windows dictation window records or opens WAV files. Copy the formatted text or press Ctrl+Alt+D in a supported native editor. A dedicated Drive folder exchanges Chinese and English learning snapshots. [Windows dictation and sync setup](../desktop/DICTATION.md#english)

### Paired tests

Both builds used the same key sequences and blank learning profiles on a 12 GB Redmi Note 12 Turbo. Exact spacebar commits improved from 87 to 106 out of 108, including 63 to 66 out of the original 67. The exact metric still counts `beau` as a miss when the target is `beautiful`. A leading `i` can still commit as `ID`. [Additional fixtures](tests/keyboard-b68-english.tsv)

The phone passed all 16 touch cases, up from 13. They included selecting typed and corrected spellings, both letter cases, and next words. The packaged dictionary passed 28 option and candidate checks in an isolated Windows Rime profile. Of 1,422 existing regression cases, the expected `shes` ranking was the only change.

All four power shortcuts and 14 neighboring-word controls passed in Full Pinyin and Xiaohe. The phone produced `2²` and `2³` in a single text field by entering `2` on the number panel and the suffix on the Pinyin keyboard. In silent offline replay of 64 synthetic PCM clips, 48 formulas matched their targets and 16 ordinary-text controls matched the previous output. All 158 text formatting cases passed. Physical microphones and background sync on a phone signed into Drive are pending.
