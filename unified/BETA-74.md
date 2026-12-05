# 随身输入 1.0.0-beta.74

[English](#english) · [私人 GitHub 下载](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.74)

下载一个 ARM64 APK，打开后点「更新」，可覆盖同签名的测试版。已导入的语音和词库增强包可以继续使用。

## 手机输入公式

- **平方**　先打 `2`，再打「得平方」的全拼 `depingfang`，按空格得到 `2²`。小鹤双拼打 `depkfh`。也可以直接点「123」上的 `²`、`³` 或 `√`。
- **多位上标和下标**　点「123」顶部的「上标」或「下标」。数字键和正负号会切换为对应符号。例如先输 `2`，切上标后输 `-12`，得到 `2⁻¹²`。在 `a` 后切下标输 `12`，得到 `a₁₂`。再点一次当前按钮回到普通数字。
- **口述公式**　长按空格说话，等原稿出现后点「整理」。核对公式建议再采用，也可以换回原稿。公式以 Unicode 文本上屏。 [更多示例](BETA-67.md#手机输入公式)

## Windows 听写和 Drive 词频

Windows 可以离线听写和整理数学公式。核对后复制，或用 Ctrl+Alt+D 插入支持的 Windows 原生编辑框。手机和电脑通过专用 Drive 目录交换中英文选词快照，语音和公式原稿留在各自设备。隔离测试已复验 Windows 的 PCM 回放、模拟录音回调和原生编辑框插入，也通过合成快照核对了两份入站和两份出站数据。实体麦克风及手机登录后的息屏同步仍待验证。 [Windows 操作步骤](../desktop/DICTATION.md) · [手机 Drive 设置](README.md#有-google-账号时试用-drive-自动同步)

## 本轮验证

在 12 GB Redmi Note 12 Turbo 上，以空白学习词频开始。中英文界面各通过四组新公式触屏流程，覆盖 0–9 和正负号。底排完整显示，普通数字与标点同 beta.73。另复测了全拼和小鹤平方、小鹤立方和按键输入 `x²+y³`。静音回放 38 段固定 PCM，对照 beta.73 的原稿逐条一致。

同一批 82 段混说音频在 Windows 上试验扩大搜索宽度。错误从 138 降到 136 或 135，第 90 百分位解码耗时从 340 毫秒升到 431 或 587 毫秒。正式设置维持原值。 [MELI](https://doi.org/10.5683/SP3/5WMRUO)

另在 Windows 用 21 位说话人的 168 段独立录音建立混说基线，4,066 个评测单位中有 376 处识别错误，错误率 9.25%。同一批录音在隔离手机上的识别错误数为 385，错误率 9.47%。 [ASCEND](https://aclanthology.org/2022.lrec-1.788/)

构建提交 b419a299a1f09e9be28365254c8d50f75534b2b1

APK SHA-256 5554e9f16156c22e24b16905d19d0a7a5722883f195da3f878bea145fbc1674a

## English

Download one ARM64 APK and choose **Update** on a test build signed with the same key. Installed speech and dictionary packs remain available.

- **Square**　Type `2`, then `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space for `2²`. The **123** panel also provides `²`, `³`, and `√`.
- **Multi-digit scripts**　Tap **Superscript** or **Subscript** above the **123** keypad. Digits and signs switch in place. Type `2` and then superscript `-12` for `2⁻¹²`. Type `a` and subscript `12` for `a₁₂`. Tap the active button again to return to ordinary digits.
- **Dictate a formula**　Hold Space, speak, and review the draft. Choose **Format** and confirm proposed formula corrections. You can restore the original draft. Formulas use Unicode text. [More examples](BETA-67.md#english)

Windows offline dictation can format formulas, copy them, or insert them in supported native editors with Ctrl+Alt+D. Android and Windows exchange Chinese and English learning snapshots through a dedicated Drive folder. Speech and formula drafts stay local. An isolated Windows session has verified silent PCM replay, simulated capture, and native editor insertion. Physical capture and signed-in Android screen-off sync still need testing. [Windows instructions](../desktop/DICTATION.md#english)

With fresh learning data on a 12 GB Redmi Note 12 Turbo, four touch flows passed in each UI language, including all digits and signs. The entire bottom row is visible and ordinary numbers and punctuation matched beta.73. Full Pinyin and Xiaohe square, Xiaohe cube, and the touch formula `x²+y³` also passed. All 38 silent PCM replays returned the same raw draft as beta.73. Wider search reduced mixed speech errors by two or three across 82 recordings and substantially increased the 90th-percentile decode time, so the release retains the previous setting. [MELI](https://doi.org/10.5683/SP3/5WMRUO)

A separate Windows baseline for 168 recordings from 21 speakers measured 376 errors across 4,066 evaluation units, an error rate of 9.25%. The isolated phone measured 385 errors on the same recordings, an error rate of 9.47%. [ASCEND](https://aclanthology.org/2022.lrec-1.788/)
