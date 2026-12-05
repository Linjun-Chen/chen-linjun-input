# 随身输入 1.0.0-beta.89

[English](#english) · [私人下载与校验清单](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.89)

## 手机上手

1. 打开 APK，点「安装」或「更新」。首次安装后，在首页启用随身输入并选为键盘。HyperOS 拒绝 USB 安装时，把核对过 SHA-256 的 APK 复制到「下载」，从手机文件管理器打开。如果先看到「未查询到此应用的 ICP 备案信息」，核对文件后点「继续安装」，等安装页显示「随身输入（测试版）」再确认。
2. 输入 `2`，全拼打 `depingfang` 或小鹤双拼打 `depkfh`，按空格得到 `2²`。也可以在「123」页直接点 `²`、`³` 或 `√`。 [次方与下标示例](BETA-81.md)

安装离线语音包后，长按空格说「公式是三的平方等于九」。先出原稿，点「整理」得到「公式是 3²=9」。有数字复核建议时，核对后点「采用公式」，也可换回原稿。常念普通话算式可在 **键盘 → 离线增强包 → 下载与管理** 导入「公式数字复核」。两版共用这份可选模型。 [增强包下载](../README.md#按需下载增强包) · [模型与许可](NUMBER-REVIEW-NOTICE.md)

## Windows 听写与手机同步

解压 Windows 试用包，运行 `desktop/Start-Dictation.ps1` 并选本地语音模型。按 **Ctrl+Alt+R** 开始或停止录音，核对原稿后点「整理」。支持的编辑框中按 **Ctrl+Alt+D** 插入，可在编辑框内撤销。其他编辑器可用「复制」。 [Windows 安装与操作](../desktop/DICTATION.md)

手机和电脑各自离线处理语音。使用专用 Drive 文件夹交换中英文词频，Windows 挂载该文件夹，手机登录后一次授权四个快照。没有 Google 账号的手机可以走 USB。用四份测试快照已在真实 Drive 上验证电脑接收和发布，回读的文件 ID 和 SHA-256 一致。 [Drive 与 USB 设置](../desktop/DICTATION.md#手机和电脑交换词频)

## 用同一批音频对比 beta.88

本轮改进了算式里的停顿、算式后紧接说明两种情况。两版使用相同的离线模型、可选复核模型和输入文件。表里按整理或确认后的完整公式计分。单个整数的根号允许 `√49` 和 `√(49)` 两种写法。

| 同批公式 | 断网 Redmi Note 12 Turbo（12 GB） | 隔离 Windows 桌面 |
| --- | --- | --- |
| 40 条上一轮公式 | 33/40 → 38/40 | 33/40 → 38/40 |
| 40 条新公式 | 3/40 → 27/40 | 3/40 → 27/40 |

手机从空白词频开始通过 12 条实际按键测试，覆盖全拼、小鹤双拼、平方、负指数、下标、「平方米」和「平方根」。112 条语音原稿与上一版一致。两组各 16 条语音对照在两端均无新增误改。Windows 的 72 条中英文及混说录音、634 条历史转写整理结果一致，快捷键、确认、插入、撤销及恢复原稿通过测试。新题仍有漏数字和听错运算词的情况。手机在两版都给出公式建议的 14 条相同片段上，复核耗时中位数从 7.1 秒降到 4.9 秒。

物理麦克风、第三方 Windows 编辑器、Android 登录 Drive 后的后台交换待实测。

用 PowerShell 7 和 `System.Speech` 的 `SetOutputToWaveFile` 可复测。每条用 Microsoft Kangkang（语速 −1）和 Microsoft Yaoyao（语速 +2）生成 16 kHz、单声道、16 位 PCM。把同一份带校验值的文件送入两版，分别保存原稿、整理稿和确认稿。 [题目与参考答案](tests/dictation-b89-pcm.tsv) · [文字测试](BUILD.md)

## English

1. Open the APK and tap **Install** or **Update**. For a first install, enable Suishen Input and select it as your keyboard. If HyperOS rejects installation over USB, verify the APK's SHA-256, copy it to Downloads, and open it on the phone. If a filing notice appears first, check the file and tap **Continue installing**. Confirm the install when the package review identifies **Suishen Input (Test)**.
2. Type `2`, enter `depingfang` in Full Pinyin or `depkfh` in Xiaohe, then press Space for `2²`. The **123** page offers powers and roots. After installing the offline speech pack, hold Space to dictate. Review the draft, tap **Format**, and confirm any suggested number change. **Restore draft** brings back the original. [Math shortcuts](BETA-81.md#english) · [Offline packs](../README.en.md#add-offline-packs)

Unzip the Windows preview, run `desktop/Start-Dictation.ps1`, and select a local model. **Ctrl+Alt+R** starts or stops recording. Choose **Format** to review formulas, then press **Ctrl+Alt+D** to insert them in a supported editor. Use **Copy** for other editors. Both devices process speech locally. A dedicated Drive folder exchanges Chinese and English learning snapshots. Windows received and published test snapshots through Drive and verified all four file IDs and SHA-256 hashes. USB exchange is available for a phone without a Google account. [Windows, Drive, and USB setup](../desktop/DICTATION.md#english)

In matched silent PCM tests, 40 previous equations scored 33/40 to 38/40 on the offline 12 GB Redmi Note 12 Turbo and 33/40 to 38/40 on a separate Windows desktop. Forty new equation clips scored 3/40 to 27/40 on Android and 3/40 to 27/40 on Windows. Each version used the same models and audio. Square roots written as √49 or √(49) were scored as equivalent. Both platforms passed 32 controls without new incorrect edits. Android passed 12 keyboard checks starting with empty learning data and preserved all 112 raw drafts. Windows preserved the output for 72 language recordings and 634 historical transcripts and passed shortcut, confirmation, insertion, undo, and restore checks. Missing numbers and misheard operators still account for some errors. On the 14 matched phone clips where both versions offered a formula suggestion, median review time fell from 7.1 to 4.9 seconds.

Physical microphones, third-party Windows editors, and Android background sync after Drive sign-in remain to be tested. Replay the same 16 kHz mono 16-bit PCM files with both versions and record the raw, formatted, and confirmed drafts. The samples use Microsoft Kangkang at rate −1 and Microsoft Yaoyao at rate +2. [Prompts and expected results](tests/dictation-b89-pcm.tsv) · [Text test commands](BUILD.md)
