# 随身输入 1.0.0-beta.86

[English](#english) · [私人下载](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.86)

## 手机上打公式

1. 打开 APK 点「更新」。首次安装时，在首页启用随身输入并选为键盘。
2. 输入 `2` 后回到拼音。全拼打 `depingfang`，小鹤打 `depkfh`，再按空格，即可得到 `2²`。「123」页也能直接输入 `²`、`³` 和 `√`。 [更多数学输入](BETA-81.md)

装好离线语音包后，长按空格可以口述「公式是五的平方等于二十五，下一行留空」。看完原稿再点「整理」，公式会写成 `5²=25`，后面的文字会保留。如果数字被识别成了近音，只有完整等式能验证唯一改法时，这一轮新增的数字规则才会给建议。核对后点「采用这条建议」，也可以恢复原稿。 [离线语音包](../README.md#按需下载增强包)

## Windows 听写和手机词频

解压试用包并按说明加载离线模型。按 **Ctrl+Alt+R** 开始录音，再按一次出原稿。点「整理」后可以核对或采用公式建议。按 **Ctrl+Alt+D** 将结果插入支持的编辑框，其他编辑器可用「复制」。 [Windows 安装与使用](../desktop/DICTATION.md)

两端各自在本地识别语音。专用 Drive 文件夹保存手机和电脑各自的中英文学习快照。电脑用独立 Rime 目录，手机在「词频」授权文件并启用后台同步。无 Google 账号的手机可通过 USB 交换。 [Drive 与 USB 设置](../desktop/DICTATION.md#手机和电脑交换词频) · [四份快照的云端回读](BETA-84.md#静音测试)

本轮用试用包里的同步程序复跑了 5 条快照测试，覆盖重复同步、顺序和文件校验。

## 与 beta.85 对照

两版用相同语音模型和录音，按整理后的表达式逐字匹配计分。有建议时同时检查确认后的结果。「下一行留空」等后续文字另外核对。录音直接交给识别器。

| 样本 | Android | Windows |
| --- | --- | --- |
| 68 条历史公式 | 65/68 → 68/68 | 66/68 → 68/68 |
| 32 条本轮新公式 | 8/32 → 30/32 | 8/32 → 30/32 |
| 16 条上轮 Windows 留出公式 | — | 11/16 → 16/16 |
| 16 条本轮 Windows 留出公式 | — | 4/16 → 15/16 |

两端都核对了 32 条新公式后的文字。Android 的 88 条和 Windows 的 120 条普通或歧义句在两版输出一致。Android 的 12 条键盘测试从空白词频开始。Windows 在独立桌面验证了听写快捷键、建议确认、插入、撤销和恢复原稿。

复测时可用 Microsoft Kangkang 和 Microsoft Yaoyao 合成 16 kHz 单声道、16 位 PCM，分别将语速设为 −1 和 +2。先固定录音及 PCM 的 SHA-256，再用两个版本回放同一文件。以 `blind86-` 开头的是在这版代码定稿后冻结的留出样本。分别保留原稿、整理稿和确认后的结果。 [合成样本及预期](tests/dictation-b86-pcm.tsv) · [文字测试步骤](BUILD.md)

错例集中在「十」转成「时」或「十0」，以及数字缺字。物理麦克风、第三方编辑器和手机登录 Drive 后的息屏同步仍待实测。

## English

Open the APK and tap **Update**. On a first install, enable Suishen Input and select it as your keyboard. To type `2²`, enter `2`, then `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space. The **123** page also offers squares, cubes, and roots. [More math shortcuts](BETA-81.md#english)

With the offline speech pack installed, hold Space to dictate. Check the raw draft, then choose **Format** to turn a spoken equation into symbols while keeping the words that follow. The new number rules offer a correction only when a single change satisfies the complete equation. Review the suggestion before applying it. **Restore draft** returns to the original. [Offline speech packs](../README.en.md#add-offline-packs)

Unzip the Windows preview and follow its setup guide. **Ctrl+Alt+R** starts and stops recording. Choose **Format** to review a draft, and **Ctrl+Alt+D** to insert it into a supported editor. Use **Copy** in other editors. Both devices recognize speech locally and exchange their Chinese and English learning snapshots through a dedicated Drive folder. Phones without a Google account can exchange snapshots over USB. All five snapshot integrity and update tests passed with the packaged Windows script. [Windows and Drive setup](../desktop/DICTATION.md#english)

With identical PCM and speech models, Android scored 65/68 to 68/68 on 68 historical equations and 8/32 to 30/32 on 32 new equations. Windows scored 66/68 to 68/68 and 8/32 to 30/32 on the same sets, plus 11/16 to 16/16 on 16 previously held-out equations and 4/16 to 15/16 on a new 16-equation holdout. We checked the words following the 32 new equations on both devices. All ordinary controls matched, and all 12 Android keyboard trials passed from empty learning data. Remaining errors include a homophone or malformed numeral for ten and a missing digit. Physical microphones, third-party editors, and background sync on a signed-in phone are pending. [Recording prompts and expected equations](tests/dictation-b86-pcm.tsv)
