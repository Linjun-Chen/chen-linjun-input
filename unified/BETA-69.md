# 随身输入 1.0.0-beta.69

[English](#english) · [私人 GitHub 下载](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.69)

用一个 ARM64 APK 更新同签名的 beta.68。安装后从「随身输入」打开「试打」。已有离线语音包可继续使用。

## 打公式

- **平方和立方**　全拼输入 `depingfang`，或小鹤双拼输入 `depkfh`，按空格插入 `²`。立方对应 `delifang` 和 `delifh`。先打 `2`，再输入平方，就得到 `2²`。
- **字母作底数**　切到「英文联想」，输入 `x` 并点候选 `x`，再点「123」顶行的 `²`。这能写出 `x²`。同一面板还有立方、根号和常见运算符。
- **口述公式**　长按空格口述「x 的平方」，等原稿出现，再点「整理」。涉及推测的公式改动会显示建议，可核对后采用，也能恢复原稿。 [更多公式示例](BETA-67.md#手机输入公式)

## 对照和电脑使用

同一台断网手机、空白学习数据下，26 个小写字母按空格上屏从 0/26 提升到 26/26。12 条字母上下文从 1/12 提升到 12/12。沿用的 108 条英文样本从 106/108 提升到 107/108。真机点出了 `x²`、`y³`、`x²+y³`。隔离的 librime 测试覆盖了 52 个大小写字母和 1,474 条回归，另有 64 段断网 PCM 回放和 158 条公式整理用例。

Windows 提供独立离线听写窗口。可打开 WAV，点「整理」后把公式复制到目标应用，或用 Ctrl+Alt+D 插入支持的原生编辑框。Windows 测了 16 段固定音频和中英文界面的公式确认。 [Windows 听写设置](../desktop/DICTATION.md)

手机和电脑通过专用 Google Drive 目录交换中英文词频快照。4 份隔离快照的云端 ID 和 SHA-256 已回读核对。手机登录 Drive 后的后台同步与物理麦克风仍需实机验收。 [同步设置](../desktop/DICTATION.md#手机和电脑交换词频)

构建提交 `e7b34f6de2621c88716f05ca420b2b595191fcd0`

APK SHA-256 `74b6686c4dde216814694931e7920488e635c974533719baf895d82602c80f68`

## English

Install one ARM64 APK to update a beta.68 build signed with the same key. Open **Practice** in Suishen Input. Installed offline speech packs can be reused.

- **Powers**　Type `depingfang` in Full Pinyin or `depkfh` in Xiaohe and press space to insert `²`. For `³`, type `delifang` or `delifh`. Enter `2` before the suffix to make `2²`.
- **Variables**　In English suggestions mode, type and tap `x`, open **123**, and choose `²` from the top row. The same row has cubes, square roots, and common operators.
- **Dictation**　Hold space, dictate a formula, then choose **Format** from the raw draft. Review any suggested formula before applying it. **Restore original** recovers the draft. [More math examples](BETA-67.md#type-or-dictate-formulas)

On the same offline handset with empty learning profiles, lowercase spacebar commits improved from 0/26 to 26/26. The 12 letter-in-context cases went from 1/12 to 12/12. The 108 retained English cases went from 106/108 to 107/108. Touch tests entered `x²`, `y³`, and `x²+y³`. Isolated librime testing covered 52 upper- and lowercase letters and 1,474 regression cases. The run also replayed 64 offline PCM clips and checked 158 formula-formatting cases.

The Windows offline dictation window can open WAV files and copy formatted formulas or insert them into supported native editors with Ctrl+Alt+D. Windows testing replayed 16 fixed clips and checked formula confirmation in both languages. [Windows dictation setup](../desktop/DICTATION.md#english)

A dedicated Google Drive folder exchanges Chinese and English learning snapshots. The four isolated files were read back independently to verify their IDs and SHA-256. Background sync on a phone signed into Drive and physical microphones are pending. [Drive setup](../desktop/DICTATION.md#english)
