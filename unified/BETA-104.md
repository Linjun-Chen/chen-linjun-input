# 随身输入 1.0.0-beta.104

[English](#english) · [私人下载与 SHA-256](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.104)

## 手机打字和听写

1. 在文件管理打开 ARM64 安装包，点「更新」。首次安装后从随身输入首页启用键盘。
2. 输入 `2`，全拼打 `depingfang`，小鹤双拼打 `depkfh`，按空格得到 `2²`。也可在「123」页点 `²`。打「立方符号」「求和符号」「积分符号」可输入 `³`、`∑`、`∫`。

装好离线语音包后长按空格，说「二的平方等于四」，查看原稿并点「整理」，即可得到 `2²=4`。混说时可说「公式是」，停一下，再继续念算式。安装混说增强包和离线语音包后，可能听错的英文数字会由第二个本地模型复听。数字建议需要确认，随时可恢复原稿。 [语音包下载](../README.md#按需下载增强包)

## Windows 听写和词频

解压 Windows 试用包，按指南准备离线模型，运行 `desktop/Start-Dictation.ps1`。按 **Ctrl+Alt+R** 开始录音，再按一次出原稿。点「整理」后可通过 **Ctrl+Alt+D** 插入支持的原生编辑框，或复制到其他应用。混说模式可以加配 SenseVoice 来复听数字。 [Windows 安装和快捷键](../desktop/DICTATION.md)

手机和电脑可以用专用 Google Drive 目录交换中英文词频。录音和稿件由各自设备本地处理。Windows 已用从 Drive 回读的四份测试快照验证首次导入两份手机词频、重复导入零份，并拒绝未写完的快照。无 Google 账号的手机可以用 USB。安卓登录 Drive 后的息屏同步待测。 [Drive 设置](../desktop/DICTATION.md#手机和电脑交换词频) · [USB 设置](../desktop/WINDOWS.md)

## 静音对照

| 同一批算式 | beta.103 | beta.104 |
| --- | ---: | ---: |
| 12 GB Redmi Note 12 Turbo 新题 | 72/76 | 75/76 |
| Windows 新题 | 72/76 | 75/76 |
| Windows 旧题，含用户确认的建议 | 68/70 | 69/70 |

两版使用相同的模型和 PCM。新题来自 54 条合成语句，每条做两种语速或音色，包含 76 段算式和 32 段普通句子或不完整算式。混说停顿规则在查看试验录音结果后调整。两端原稿逐条相同，18 段故意念错的算式保留了实际口述的数字。另有 Windows 42 段旧对照，整理结果和原版一致。

手机安装最终包后，在空白学习词频下复验了 22 组候选和 14 次实际按键上屏。相较于本轮第一个试包，最终包把手机上触发复听的片段从 44 段降到 11 段，跳过的片段之前复听耗时的中位数为 1.71 秒。

Windows 已验证数字建议确认、插入、撤销和恢复原稿。两端仍有 “a thousand” 听成 “eight thousand” 的样本，手机另有 “eight” 听成 “eighth” 的样本。实体麦克风待验收。

另在 Windows 上用 Whisper base int8 复听了 70 段英文录音，找回 3 段数字错读。这个模型占 153 MiB，仍待手机速度和准确率验证，本版使用现有语音包。

## English

[Private downloads and SHA-256](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.104) · [简体中文](#随身输入-100-beta104)

### Maths on Android

Open the ARM64 APK in Android’s file manager and tap **Update**. On the first install, enable the keyboard from the app home. Enter `2`, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space for `2²`. The **123** page also includes `²`. The full Chinese symbol names insert `³`, `∑`, and `∫`.

With the offline speech pack installed, hold Space to dictate. Check the raw draft and choose **Format**. “Two squared equals four” becomes `2²=4`. With both the mixed and standard speech packs installed, a second offline model can recheck likely number errors. You can review any proposal and restore the original draft. [Speech packs](../README.en.md#add-offline-packs)

### Windows and learned words

Extract the Windows preview ZIP and prepare an offline model. Run `desktop/Start-Dictation.ps1`. Press **Ctrl+Alt+R** to start and stop recording. After formatting and reviewing the draft, press **Ctrl+Alt+D** in a supported native editor, or choose **Copy**. In mixed mode, you can add SenseVoice for number review. [Windows setup](../desktop/DICTATION.md#english)

A dedicated Google Drive folder exchanges Chinese and English learning snapshots. Each device processes audio and drafts locally. Windows read back four synthetic snapshots from Drive, imported the two phone snapshots once, skipped them on the next run, and rejected an incomplete snapshot. Use USB on a phone without a Google account. Signed-in Android syncing with the display off still needs device testing. [Drive settings](../desktop/DICTATION.md#english) · [USB setup](../desktop/WINDOWS.en.md)

### Silent comparison

Android and Windows each went from 72/76 to 75/76 exact matches on the same new equations. The Windows regression set went from 68/70 to 69/70 after confirming one suggestion. Models and PCM were held constant and paired raw drafts were identical. The new recordings were synthesized from 54 prompts, each read twice. Pause handling was adjusted after inspecting the trial output. All 18 deliberately incorrect equations kept the numbers that were spoken. The final Android build also verified 22 candidate lists and 14 insertions from empty learning data.

The first build in this round rechecked 44 Android clips. The final build rechecked 11. The removed checks took a median of 1.71 seconds each in the first build. The Windows preview confirmed the suggestion, insertion, undo and draft restoration flow. Both devices still had “a thousand” transcribed as “eight thousand” in some samples. Android also had “eight” transcribed as “eighth”. Physical microphone testing remains pending.

A separate Windows experiment recovered three number errors with Whisper base int8 across 70 English clips. The model adds 153 MiB and still needs mobile timing and accuracy tests. This release uses the existing speech packs.
