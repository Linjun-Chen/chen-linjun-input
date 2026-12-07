# 随身输入 beta.168

[English](#english) · [Android APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.168/suishen-input-test-beta168-arm64.apk)

在雾凇全拼或小鹤双拼下连续输入整串键码，再按空格上屏。已有测试版可以覆盖安装。

| 要输入 | 雾凇全拼 | 小鹤双拼 |
| --- | --- | --- |
| 在已有底数后加 `²` | `depingfang` | `depkfh` |
| `2²=4` | `erdepingfangdengyusi` | `erdepkfhdgyusi` |
| `√9=3` | `genhaoxiajiudengyusan` | `gfhcxxjqdgyusj` |
| `√(25)=5` | `genhaoxiaershiwudengyuwu` | `gfhcxxeruiwudgyuwu` |

输入「根号下」时，多位数和小数会加括号标明范围。根号里包含加减或分式时，可以输入「左括号」「右括号」明确范围。「根号下二的平方」有两种读法，可以用括号明确平方在根号里还是外面。「平方米」和「平方根」仍按拼音选词。

Windows 继续使用 [beta.167 离线听写包](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.167/suishen-input-windows-beta167-dictation-preview.zip)。说「得平方」以后点「整理」，把 `²` 插入底数后面。整句「二的平方等于四」可整理为 `2²=4`，也可以换回原稿。本机复测使用 `Ctrl+Alt+F9` 录音、`Ctrl+Alt+F10` 插入。 [Windows 安装和快捷键](../desktop/DICTATION.md)

手机和电脑各自离线输入。Google Drive 专用目录交换中英文选词快照。手机登录并授权后可以安排自动同步，也可以用 USB 交换。 [Drive 设置](README.md#有-google-账号时试用-drive-自动同步) · [USB 设置](../desktop/WINDOWS.md)

### 对照结果

空词频条件下，两套拼音的 24 个「根号下」测试从首选命中 0 个提高到 24 个。26 个数学边界和原有词条样本、4,587 个中英文对照的候选顺序一致。隔离手机断网复测，两套拼音都显示并上屏了公式。Windows 使用静音录音文件复测 3 段口述、插入、撤销和恢复原稿。Android 云端后台同步与 Windows 麦克风现场输入仍待实测。

## English

[简体中文](#随身输入-beta168) · [Android APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.168/suishen-input-test-beta168-arm64.apk)

Type the entire sequence in one composition, then press Space. Install the APK over an existing test build to update.

| Result | Full Pinyin | Xiaohe |
| --- | --- | --- |
| Append `²` to a base | `depingfang` | `depkfh` |
| `2²=4` | `erdepingfangdengyusi` | `erdepkfhdgyusi` |
| `√9=3` | `genhaoxiajiudengyusan` | `gfhcxxjqdgyusj` |
| `√(25)=5` | `genhaoxiaershiwudengyuwu` | `gfhcxxeruiwudgyuwu` |

The Chinese phrase 根号下 puts parentheses around multi-digit or decimal radicands. Use explicit parentheses for a fraction or arithmetic inside the root. For powers, use parentheses to make clear whether the exponent applies inside or outside the root.

The [Windows beta.167 preview](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.167/suishen-input-windows-beta167-dictation-preview.zip) recognizes speech locally. Say 「得平方」 and choose **Format** to append `²`, or say “two squared equals four” for `2²=4`. The original transcript can be restored. A dedicated Google Drive folder exchanges Chinese and English learning snapshots. Sign in on Android to authorize the files, or use USB. [Windows setup](../desktop/DICTATION.md#english) · [USB setup](../desktop/WINDOWS.en.md)

### Comparison

With empty learning data, first-candidate hits for the 24 new radicand inputs went from 0 to 24 across Full Pinyin and Xiaohe. Candidate order matched for 26 focused safeguards and 4,587 Chinese and English controls. The isolated phone displayed and inserted formulas offline in both schemes. Three silent audio samples verified Windows formatting, insertion, undo, and draft restoration. Signed-in Android background sync and the physical Windows microphone still need testing.
