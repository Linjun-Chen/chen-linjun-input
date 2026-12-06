# 随身输入 beta.126

[English](#english) · [Android 安装包](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.126/suishen-input-test-beta126-arm64.apk) · [SHA-256 校验清单](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.126/SHA256SUMS.txt)

1. 在手机上打开 APK，点「安装」或「更新」。
2. 首次安装时，打开随身输入，点「启用随身输入」，在系统键盘列表选中它。回到首页打开「试打」。

## 小鹤混输

在「键盘 → 输入与候选 → 输入方案」选择小鹤双拼。试打下面的编码，整条选词再上屏。

| 按键 | 候选 |
| --- | --- |
| `xqfuVPNlmjp` | 修复 VPN 连接 |
| `qkiakj'csv'fujm` | 请查看 CSV 附件 |
| `baJSONvrigCSV` | 把 JSON 转成 CSV |

在拼音还没上屏时，长按左下角的「分词」键切到大写，再长按一次回到小写。也可点「分词」在识别的英文缩写两端各加一个 `'`。

相同空白学习档下，69 条预先固定的小鹤混输样本首选命中从 33 条增至 56 条，前七从 33 条增至 57 条。计分忽略空格。1,605 条回归样本的候选顺序一致。「UART 接口」等少数同音词仍需分段选。 [试打样本](tests/keyboard-b126-xiaohe-mixed.tsv)

## 数学输入和电脑听写

手机先打 `2`，再用全拼打 `depingfang`，或用小鹤打 `depkfh`，按空格得到 `2²`。直接连打 `xdepingfang` 或 `xdepkfh` 可输入 `x²`。手机长按空格听写。Windows 打开听写窗口后用 **Ctrl+Alt+R** 开始和结束录音，核对原稿后点「整理」预览公式。 [Windows 离线听写试用包](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.124/suishen-input-windows-beta124-preview.zip) · [整理和撤销](../desktop/DICTATION.md)

有 Google 账号时，手机和电脑通过专用 Drive 目录交换中英文词频。语音在各自设备上处理。没有 Google 账号的手机可用 USB。 [Drive 配对](README.md#有-google-账号时试用-drive-自动同步) · [USB 配对](../desktop/WINDOWS.md)

## English

[简体中文](#随身输入-beta126) · [Android APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.126/suishen-input-test-beta126-arm64.apk) · [SHA-256 checksums](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.126/SHA256SUMS.txt)

1. Open the APK on your phone and tap **Install** or **Update**.
2. On first install, tap **Enable Suishen Input** and select it in Android's keyboard picker. Then open **Practice**.

### Mixed input in Xiaohe

Choose Xiaohe Double Pinyin in **Keyboard → Input and candidates → Input scheme**. Type one of the following sequences, then select the complete phrase.

| Keys | Candidate |
| --- | --- |
| `xqfuVPNlmjp` | 修复 VPN 连接 |
| `qkiakj'csv'fujm` | 请查看 CSV 附件 |
| `baJSONvrigCSV` | 把 JSON 转成 CSV |

While composing, hold the split key at the bottom left to switch to capitals. Hold it again to switch back. You can also tap it to put an apostrophe on each side of a recognized acronym.

Starting with empty learning profiles and ignoring spaces when scoring, first-choice hits rose from 33 to 56 on 69 fixed Xiaohe mixed-input trials. Hits in the top seven rose from 33 to 57. Candidate order matched across all 1,605 regression trials. Some homophones, such as 接口 after UART, still need to be selected separately. [Trial inputs](tests/keyboard-b126-xiaohe-mixed.tsv)

### Maths and Windows dictation

Enter `2`, then type `depingfang` in Full Pinyin or `depkfh` in Xiaohe and press Space for `2²`. Type `xdepingfang` or `xdepkfh` together for `x²`. Hold Space on Android to dictate. In the Windows dictation window, press **Ctrl+Alt+R** to start or stop recording, then review the draft and select **Format** to preview the formula. [Windows offline dictation preview](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.124/suishen-input-windows-beta124-preview.zip) · [Format and undo](../desktop/DICTATION.md#english)

A dedicated Google Drive folder can exchange learned Chinese and English words with a phone. Each device processes speech locally. Use USB pairing on a phone without a Google account. [Drive setup](README.md#有-google-账号时试用-drive-自动同步) · [USB setup](../desktop/WINDOWS.en.md)
