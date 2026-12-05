# 随身输入 1.0.0-beta.85

[English](#english) · [私人下载](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.85)

## 手机上打公式

1. 在手机打开 APK。同签名测试版可直接点「更新」。初次安装时，在首页启用并选中随身输入。
2. 输入 `2`，回到拼音。全拼打 `depingfang`，小鹤双拼打 `depkfh`，按空格得到 `2²`。也可以在「123」直接点 `²`、`³` 或 `√`。

导入离线语音包后，长按空格说「公式是二的立方等于八」。先看原稿，再点「整理」，得到 `公式是 2³=8`。如果「算式是七」被听成「算式十七」，整理时会用完整的简单等式判断是否值得给建议。看到「公式建议」后，可以先核对整段，然后点「采用这条建议」。原稿可以恢复。 [更多数学输入](BETA-81.md) · [离线语音包](../README.md#按需下载增强包)

## Windows 听写和手机词频

解压 Windows 试用包，按包内说明准备离线语音模型。打开听写窗口，按 **Ctrl+Alt+R** 开始录音，再按一次出原稿。点「整理」后核对建议，确认后点「采用公式」。按 **Ctrl+Alt+D** 插入支持的编辑框，也可以复制。 [Windows 安装与使用](../desktop/DICTATION.md)

手机和电脑分别在本地识别语音。专用 Drive 文件夹同步两端的中英文学习词频。电脑端用独立的 Rime 目录生成快照，手机端可在「词频」授权文件并启用后台同步。无 Google 账号的手机可用 USB 交换。 [Drive 与 USB 设置](../desktop/DICTATION.md#手机和电脑交换词频)

## 静音对照

按数学表达式逐字匹配计分，用户可以接受公式建议。两版使用相同模型、输入 PCM 和测试状态。所有录音直接交由识别器处理。

| 样本 | Android beta.84 → beta.85 | Windows beta.84 → beta.85 |
| --- | --- | --- |
| 32 条历史公式 | 25/32 → 31/32 | 26/32 → 32/32 |
| 36 条新公式 | 24/36 → 34/36 | 24/36 → 34/36 |
| 16 条 Windows 留出公式 | — | 9/16 → 11/16 |

每端 56 条普通或歧义句的结果一致。Windows 额外核对了 16 条独立对照、244 条历史转写及 390 条公开普通话转写。手机的 12 条键盘测试均用空白学习词频。Windows 在独立桌面验证了录音快捷键、建议确认、原生编辑框插入、撤销和恢复原稿。 [合成用例与预期](tests/dictation-b85-pcm.tsv) · [文字测试命令](BUILD.md)

复测时可将样本用 Microsoft Kangkang 和 Microsoft Yaoyao 直接合成为 16 kHz 单声道、16 位 PCM。固定每条录音的 SHA-256，再用两版回放同一个文件。分别记录原稿、整理稿、候选建议和用户确认后的结果。保留日用键盘与个人词频，用隔离的试打框跑键盘测试。

「十」听成「一」、「十一」听成「十亿」或公式和下一句之间缺少停顿时，仍可能整理不到。物理麦克风、第三方编辑器以及手机登录 Google Drive 后的息屏同步仍待实测。四份词频快照的云端校验见上一版。 [beta.84 同步验收](BETA-84.md#静音测试)

## English

Open the APK and tap **Update** if the existing test build has the same signature. On a first install, enable Suishen Input in Android settings and select it as your keyboard. Type a number, enter `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space to add `²`. Tap **123** for squares, cubes, and roots. [Math shortcuts](BETA-81.md#english)

With the offline speech pack installed, hold Space to dictate and choose **Format** after checking the raw draft. When a Mandarin formula heading sounds like a number, a complete arithmetic equality can provide enough evidence to show a suggestion. Review the proposed formula before applying it. **Restore draft** brings back the original. [Offline speech packs](../README.en.md#add-offline-packs)

Unzip the Windows preview and follow its setup guide. **Ctrl+Alt+R** starts and stops dictation. If **Format** offers a suggestion, check it before choosing **Apply formula**. **Ctrl+Alt+D** inserts the result into a supported editor, and **Copy** works for other editors. Speech stays local on each device. Drive exchanges the two languages’ learning snapshots through a dedicated folder. USB works for phones without a Google account. [Windows and Drive setup](../desktop/DICTATION.md#english)

Using identical synthetic PCM, Android improved from 49/68 to 65/68 and Windows improved from 50/68 to 66/68 on 68 complete formulas. The additional 16 held-out Windows formulas improved from 9/16 to 11/16. All 56 ordinary or ambiguous controls per platform matched the baseline. Windows verified the suggestion, insertion, undo, and raw draft restoration in an isolated native editor. Physical microphones, third-party editors, and screen-off sync on a signed-in phone still need testing. [Recording prompts and expected output](tests/dictation-b85-pcm.tsv)
