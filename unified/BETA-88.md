# 随身输入 1.0.0-beta.88

[English](#english) · [私人下载](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.88)

## 手机上的数学输入

1. 打开 APK 点「更新」。第一次安装时，在首页启用随身输入并选为键盘。若 HyperOS 拒绝电脑端的 USB 安装，可把已核对 SHA-256 的 APK 复制到「下载」，在手机的「文件」里打开。
2. 输入 `2`，用全拼打 `depingfang` 或用小鹤打 `depkfh`，按空格就得到 `2²`。也可在「123」页直接点 `²`、`³` 或 `√`。 [次方、下标和更多示例](BETA-81.md)

安装普通话语音包后，长按空格说「公式是三的平方等于九」。先出原稿，点「整理」可得到「公式是 3²=9」。如果经常念算式，可在 **键盘 → 离线增强包 → 下载与管理** 导入 289 MB 的「公式数字复核」ZIP。它会在你点「整理」后复听部分疑似漏掉「乘一」的普通话算式。核对建议后再点「采用公式」，也可换回原稿。 [增强包下载](../README.md#按需下载增强包) · [模型与许可](NUMBER-REVIEW-NOTICE.md)

## Windows 听写和手机词频

解压 Windows 试用包，用 `desktop/Start-Dictation.ps1` 选择本地离线语音模型。用 **Ctrl+Alt+R** 开始或停止录音，核对原稿和整理结果，再用 **Ctrl+Alt+D** 将含公式的文字插入支持的编辑框。其他编辑器可用「复制」。扩展模型可用 `-NumberReviewDirectory` 指定。 [Windows 安装与操作](../desktop/DICTATION.md)

两端语音都在设备上处理。用专用 Drive 文件夹交换中英文选词快照，电脑通过 Drive for desktop 挂载目录，手机需要登录 Drive 并授权访问。无 Google 账号的设备可用 USB 交换。Windows 试用包的 5 条本地快照测试通过。 [Drive 与 USB 设置](../desktop/DICTATION.md#手机和电脑交换词频)

## 和 beta.87 静音对照

两版使用同一组音频和同一主识别模型。表里按整理或确认后的完整公式计分。Android 在断网的 Redmi Note 12 Turbo（12 GB）上测，Windows 在独立桌面测。

| 同批公式 | Redmi Note 12 Turbo | Windows |
| --- | --- | --- |
| 40 条新公式 | 22/40 → 33/40 | 23/40 → 33/40 |
| 36 条历史公式 | — | 22/36 → 26/36 |
| 20 条上一版留出的公式 | — | 16/20 → 20/20 |

手机从空白词频开始通过了 12 条实际按键测试，覆盖两种拼音方案的平方、负指数、下标和「平方米」「平方根」。两版的 56 条语音原稿一致。16 条对照在两端均无新增误改。Windows 的 72 条普通话、英文及中英混说录音和 634 条历史转写，整理结果与上一版一致。手机验证了接受建议、恢复原稿和拒绝后保留原文。手机本轮成功补回数字的片段，复听耗时中位数约 7 秒。Windows 的 3 条界面测试都完成了确认、插入、撤销和恢复。

40 条新题还剩 7 条，包括省略「以」的「乘一」、同时听错两个数字，以及带后续文字的除法。物理麦克风、第三方 Windows 编辑器和登录 Drive 后的手机后台同步待实测。

复测可以在 PowerShell 7 里用 `System.Speech` 的 `SetOutputToWaveFile` 生成 16 kHz、单声道、16 位 PCM。每条分别使用 Microsoft Kangkang（语速 −1）和 Microsoft Yaoyao（语速 +2）。固定 PCM 校验值，向两版回放同一文件。分别记录原稿、整理稿和确认后的稿件。 [录音题目和参考答案](tests/dictation-b88-pcm.tsv) · [文字测试命令](BUILD.md)

## English

1. Open the APK and tap **Update**. For a first install, enable Suishen Input and select it as your keyboard. If HyperOS rejects installation from the computer over USB, verify the APK checksum, copy it to Downloads, and open it with the file manager on the phone.
2. Type `2`, then enter `depingfang` in Full Pinyin or `depkfh` in Xiaohe. Press Space to get `2²`. The **123** page has powers and roots. [More math shortcuts](BETA-81.md#english)

Install the Mandarin speech pack, then hold Space to dictate. Review the raw draft and choose **Format** to render an equation. The optional 289 MB **Formula number review** pack can recheck a possible missing multiplier in short Mandarin equations after you tap **Format**. Confirm any proposed change yourself. **Restore draft** brings back the original. [Offline packs](../README.en.md#add-offline-packs) · [Model and license](NUMBER-REVIEW-NOTICE.md)

Unzip the Windows preview, then run `desktop/Start-Dictation.ps1` and select a local model. **Ctrl+Alt+R** starts or stops recording. Review the draft and press **Ctrl+Alt+D** to insert it in a supported editor. Use **Copy** for other editors. Both devices process audio locally and exchange Chinese and English learning snapshots through a dedicated Drive folder. USB exchange is available for a phone without a Google account. The Windows package passed five local snapshot tests. [Windows, Drive, and USB setup](../desktop/DICTATION.md#english)

In silent matched PCM tests, 40 new equations scored 22/40 to 33/40 on an offline Redmi Note 12 Turbo with 12 GB RAM and 23/40 to 33/40 on a separate Windows desktop. In 12 Android keyboard checks with empty learning data, both Pinyin schemes entered powers and subscripts and preserved the ordinary words for square meter and square root. The new version preserved all 56 raw transcripts on Android, introduced no new incorrect edits on the 16 controls on either platform, and left 72 recorded language controls and 634 historical transcripts unchanged on Windows. Android checks covered accepting or declining a suggestion and restoring the draft. The successful number rechecks had a median review time of about 7 seconds on the test phone. Three Windows workflow checks covered confirmation, insertion, undo, and restoration. Seven new equations still need improvement. Physical microphones, third-party Windows editors, and background sync after Google Drive sign-in remain to be tested. [Prompts and expected results](tests/dictation-b88-pcm.tsv)
