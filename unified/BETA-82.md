# 随身输入 1.0.0-beta.82

[English](#english) · [私人下载与校验](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.82)

打开 APK 后，已有同签名测试版的手机可直接点「更新」。首次安装在 App 首页点「启用随身输入」，按系统提示打开开关，再选择随身输入。英文补词已经装在 APK 内。

## 打字和公式

从「工具 → 输入模式」选「英文联想」。打 `an` 或 `oh` 后按空格，键盘会提交原词并显示下一词。词库增加了 2,404 个英文词。每个词都核对了公开拼写词表和去重的训练句。 [词库来源和复现](ENGLISH-CONTINUATION.md)

输入 `2` 后切回拼音。全拼打 `depingfang`，小鹤双拼打 `depkfh`，再按空格就是 `2²`。「123」也有平方、立方和根号快捷键。口述时先出原稿，点「整理」可把「公式是三的平方等于九」变成「公式是 3²=9」。出现数字建议时，核对后再应用。 [次方、下标和口述示例](BETA-81.md)

## 对照结果

固定 4,667 条输入，用同一 Rime 引擎、语法模型和空学习数据对照 beta.81。回放使用的词表与签名 APK 内的词表逐字节相同。2,404 个新词全部进入前三，其中 2,402 个排首位。`lets` 和 `secondhand` 排第二位。

| 样本 | beta.81 首选 | beta.82 首选 |
| --- | ---: | ---: |
| 留出常用词 | 222/240 | 229/240 |
| 留出缺词样本 | 59/240 | 159/240 |
| 既有回归样本 | 1,572/1,783 | 1,579/1,783 |

两组留出样本来自未用于补词的句子，缺词组专测旧词库缺口。4,667 条对照中，原已命中的首选、前三和第一页目标仍在对应范围内。在同一台 Redmi 测试机上，固定 25 条触屏提交从 20 条正确升到 23 条。`an`、`oh` 和 `i found an` 的提交得到修复。`analys` 的首选仍为 `analysts`，`seperate` 仍需手动改。两轮都通过 `2²` 和 `2⁻¹²` 的真机回归。

## Windows 听写和 Drive

Windows 使用独立听写窗口。在支持的编辑框按 **Ctrl+Alt+R** 开始或结束录音。点「整理」后用 **Ctrl+Alt+D** 插入，或复制整理稿。静音 PCM 已验证公式插入、撤销和恢复原稿。 [Windows 下载与设置](../desktop/DICTATION.md)

Drive 交换两端的中英文选词快照。Windows 已从私人测试目录读回两份模拟手机快照，重复接收时跳过同一份数据。测试机通过 USB 使用词频交换。手机登录 Drive、授权文件后的后台同步，以及 Windows 真实麦克风，仍需实测。 [Drive 设置](README.md#有-google-账号时试用-drive-自动同步)

## English

Open the APK and choose **Update** if you already have the matching test build. On a first install, tap **Enable Suishen Input**, turn it on in Android settings, then select it as the keyboard. The APK includes all 2,404 added English words.

In **Tools → Input mode → English suggestions**, type `an` or `oh` and press Space. The keyboard commits that word and shows next-word choices. In Pinyin, enter `2`, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, then press Space for `2²`. Use **Format** on a voice draft to convert a spoken equation. Review number suggestions before applying them. [Math examples](BETA-81.md#english) · [Dictionary sources](ENGLISH-CONTINUATION.md#english)

The Rime replay used 4,667 fixed inputs, the same engine and grammar model, and no learned words. All 2,404 additions appeared in the top three. On 240 held-out gap samples, the first choice improved from 59 to 159 hits. No previously matched first, top-three, or first-page targets were lost in the replay. On the same phone, 23 of 25 inputs produced the intended text, up from 20. Both power shortcuts passed on the device.

The Windows preview ran on a separate desktop with silent PCM. The test covered recording shortcuts, draft formatting, Unicode insertion and undo. Drive readback imported two synthetic phone snapshots once and skipped both on a repeat run. Signed-in Android background sync and a physical Windows microphone still need device tests. [Windows and Drive setup](../desktop/DICTATION.md#english)
