# 随身输入 1.0.0-beta.90

[English](#english) · [私人下载及校验清单](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.90)

## 手机怎么打公式

1. 打开 APK，点「安装」或「更新」。首次使用时，在首页启用随身输入，再选为键盘。HyperOS 拒绝通过 USB 安装时，把校验后的 APK 复制到「下载」，从手机文件管理器打开。出现备案提示时，核对文件后点「继续安装」，等安装页显示「随身输入（测试版）」再确认。
2. 输入 `2`，全拼打 `depingfang` 或小鹤双拼打 `depkfh`，按空格得到 `2²`。「123」页也有 `²`、`³` 和 `√`。 [更多次方与下标](BETA-81.md)

安装离线语音包后，长按空格说「公式是三的平方等于九」，点「整理」得到「公式是 3²=9」。停顿后把「乘以」听成「胜，以」时，键盘会在能核对完整算式的情况下给出改词建议。核对后点「采用公式」。点「换回原稿」可随时恢复。 [语音包和可选数字复核包](../README.md#按需下载增强包)

## Windows 听写和 Drive 词频

解压 Windows 试用包，运行 `desktop/Start-Dictation.ps1`，选择本地语音模型。按 **Ctrl+Alt+R** 开始或停止录音，点「整理」审阅公式。在支持的编辑框按 **Ctrl+Alt+D** 插入，其他编辑器可以用「复制」。 [Windows 安装与操作](../desktop/DICTATION.md)

两端各自离线处理语音，用专用 Drive 文件夹同步中英文词频。已用四份合成词频快照验证 Windows 从真实 Drive 读写，本轮再次核对了文件 ID 和 SHA-256。手机登录后可授权这四份文件，没有 Google 账号可用 USB。 [Drive 与 USB 设置](../desktop/DICTATION.md#手机和电脑交换词频)

## 同批音频对比 beta.89

使用相同的 PCM、主识别模型和可选复核模型，按整理或确认后的完整公式计分。断网手机是 12 GB Redmi Note 12 Turbo。Windows 在隔离桌面运行发布包。

| 样本 | 断网安卓 | 隔离 Windows |
| --- | --- | --- |
| 40 条上一轮公式 | 27/40 → 34/40 | 27/40 → 34/40 |
| 44 段新公式（22 题 × 两种声线） | 28/44 → 36/44 | 28/44 → 37/44 |

124 条手机语音原稿一致。40 条对照句在两端均无新增误改，Windows 的 72 条中英文及混说录音和 634 条历史转写整理结果一致。手机以空白词频通过 12 条实际按键测试。Windows 通过快捷键、审阅、插入、撤销和恢复原稿测试。新题仍有手机 8 条、Windows 7 条不符，涉及短音节漏听、较重的运算词误听和公式标签识别。

物理麦克风、第三方 Windows 编辑器及手机登录 Drive 后的后台交换待实测。复测使用 Microsoft Kangkang（语速 −1）与 Microsoft Yaoyao（语速 +2），输出 16 kHz、单声道、16 位 PCM，经文件静音回放。每条保留原稿、整理稿和确认稿。 [测试题目与参考答案](tests/dictation-b90-pcm.tsv) · [文字测试](BUILD.md)

## English

1. Open the APK and tap **Install** or **Update**. For a first install, enable Suishen Input and select it as the keyboard. If HyperOS rejects USB installation, verify the APK, copy it to Downloads, and open it from the phone's file manager. If a filing notice appears, tap **Continue installing** after verifying the file. Confirm when the package review identifies **Suishen Input (Test)**.
2. Type `2`, enter `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space to enter `2²`. The **123** page also provides `²`, `³`, and `√`. [Powers and subscripts](BETA-81.md#english)

Install the offline speech pack and hold Space to dictate a formula. Review the original, then tap **Format** and confirm any proposed operator or number. **Restore draft** brings back the original. [Offline speech and optional number review models](../README.en.md#add-offline-packs)

Unzip the Windows preview, run `desktop/Start-Dictation.ps1`, and choose a local model. **Ctrl+Alt+R** starts or stops recording. Review with **Format**, then insert with **Ctrl+Alt+D** in a supported editor or use **Copy**. Each device recognizes speech offline. A dedicated Drive folder exchanges Chinese and English learning snapshots. Windows previously read and wrote four synthetic snapshots through Drive. This round rechecked their IDs and hashes. A phone can authorize the files after sign-in or exchange them over USB. [Windows, Drive, and USB setup](../desktop/DICTATION.md#english)

The paired tests used identical PCM and models. The offline 12 GB Redmi Note 12 Turbo scored 27/40 → 34/40 on 40 previous clips and 28/44 → 36/44 on 44 new clips (22 prompts recorded with two synthetic voices). The Windows preview scored 27/40 → 34/40 and 28/44 → 37/44 on the same clips. Both passed 40 controls with no new incorrect edits. All 124 raw Android transcripts matched. Android also passed 12 keyboard checks starting with empty learning data. Windows preserved the output for 72 language recordings and 634 historical transcripts, and passed shortcut, review, insertion, undo, and restore checks. Some clipped syllables and misheard operators or formula introductions still cause errors.

Physical microphones, third-party Windows editors, and Android background sync after Drive sign-in await live checks. Reproduce with the same 16 kHz mono 16-bit PCM files generated with Microsoft Kangkang at rate −1 and Microsoft Yaoyao at rate +2. Compare raw, formatted, and confirmed drafts. [Prompts and expected results](tests/dictation-b90-pcm.tsv) · [Text tests](BUILD.md)
