# 随身输入 1.0.0-beta.106

[English](#english) · [私人下载与校验清单](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.106)

## 手机打字和听写

1. 在安卓文件管理中打开 ARM64 安装包，点「更新」。首次安装时，从随身输入首页启用键盘。
2. 要输入 `2²`，先按 `2`，再打「的平方」并按空格。全拼用 `depingfang`，小鹤双拼用 `depkfh`。也可以到「123」页点 `²`。输入「立方符号」「求和符号」「积分符号」可得到 `³`、`∑`、`∫`。

装好离线语音包后，长按空格，说「二的平方等于四」。先看原稿，再点「整理」，可得到 `2²=4`。英语可以说 “two raised to the fifth power equals thirty-two”，整理为 `2⁵=32`。也支持转写稿中的 `5th power`。听成 “rays” 等近音时，另一遍识别须核对出相同的底数、指数和等式右侧，才会给出建议。看过文字后点「采用公式」，可用「换回原稿」撤销整理。 [语音包下载](../README.md#按需下载增强包)

## Windows 听写和词频

解压 Windows 试用包，按指南准备本地模型，再运行 `desktop/Start-Dictation.ps1`。按 **Ctrl+Alt+R** 开始听写，再按一次出原稿。整理后，按 **Ctrl+Alt+D** 把文字插到支持的原生编辑框，也可复制到其他应用。 [Windows 安装和快捷键](../desktop/DICTATION.md)

手机和 Windows 通过私人 Google Drive 共用中英文词频。用 Windows 在专用文件夹创建两份电脑快照和两份手机快照，再在安卓端授权这四个文件。两端在各自设备上识别、整理语音。手机没有 Google 账号时，可通过 USB 交换词频。 [Drive 设置](../desktop/DICTATION.md#手机和电脑交换词频) · [USB 设置](../desktop/WINDOWS.md)

## 静音对照

| 70 段新算式 | beta.105 | beta.106 直接整理 | beta.106 含确认正确建议 |
| --- | ---: | ---: | ---: |
| Redmi Note 12 Turbo（12 GB） | 33 | 37 | 40 |
| Windows 预览版 | 33 | 36 | 37 |

两版用相同的模型和 120 段新 PCM，按题配对。两端原稿逐条一致，50 段普通句子的处理结果也一致。安卓从空白测试词频通过 22 组候选和 14 次实际按键上屏，Windows 独立原生编辑框通过插入、撤销和恢复原稿。Drive 测试目录的中英文快照已读回核验，在隔离副本中收发各两份，重复运行零写入，拒绝了未写完和较旧的快照。

错听底数、指数或右侧数值的算式仍可能留在原稿。此次是静音回放。实体麦克风和已登录安卓手机的息屏自动同步仍待实测。

## English

[Private downloads and SHA-256](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.106)

### Maths on Android

1. Open the ARM64 APK in Android’s file manager and choose **Update**. On a first install, enable the keyboard from the app home.
2. Enter `2`, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, then press Space for `2²`. You can also tap `²` on **123**. Typing the Chinese names for cube, summation and integration inserts `³`, `∑` and `∫`.

With the offline speech pack installed, hold Space to dictate. Review the draft and choose **Format**. “Two raised to the fifth power equals thirty-two” can format as `2⁵=32`. Ordinals like `5th power` also work. For a possible “rays” mishearing, a second reading must agree on the base, exponent and right-hand side before a suggestion appears. Check it and choose **Apply formula**. **Restore draft** brings back the original. [Speech packs](../README.en.md#add-offline-packs)

### Windows dictation and learned words

Extract the Windows preview, prepare the model, and run `desktop/Start-Dictation.ps1`. Use **Ctrl+Alt+R** to start and stop. After reviewing the draft, press **Ctrl+Alt+D** to insert it into a supported native editor, or copy it to another app. [Windows setup and shortcuts](../desktop/DICTATION.md#english)

Android and Windows can share Chinese and English learning snapshots through a private Google Drive folder. Initialize the four exchange files on Windows, then grant access to them on Android. Each device handles its own audio and drafts. Phones without a Google account can exchange snapshots over USB. [Drive setup](../desktop/DICTATION.md#english) · [USB setup](../desktop/WINDOWS.en.md)

### Silent comparison

On 70 fresh synthetic equations, Android rose from 33 to 37 direct matches and Windows from 33 to 36. Accepting the correct review suggestions yielded 40 matches on Android and 37 on Windows. Both versions used the same models and PCM. Raw drafts and all 50 plain-text control results were identical within each platform. With empty test learning data, Android passed 22 candidate checks and 14 key-driven insertions. A separate native Windows editor verified insertion, undo and draft restoration. Tests read both language snapshots back from Drive and checked two imports, two exports, idempotence and rejection of incomplete or stale data in an isolated copy. Physical microphone capture and signed-in Android syncing with the screen off still need device testing.
