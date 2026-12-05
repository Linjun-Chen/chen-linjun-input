# 随身输入 1.0.0-beta.84

[English](#english) · [私人下载与校验](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.84)

## 手机

1. 打开 APK，按系统提示安装。已经装了同签名测试版时，直接点「更新」。
2. 首次安装时，在首页点「启用随身输入」，打开系统开关，再选随身输入。

先在「123」输入 `2`，回到拼音。全拼打 `depingfang`，小鹤双拼打 `depkfh`，按空格得到 `2²`。「123」也有 `²`、`³` 和 `√`。 [次方和下标](BETA-81.md)

导入离线语音包后，长按空格说「二的平方等于四」。先看原稿，再点「整理」生成 `2²=4`。笔记里可以说「公式是三的平方等于九，最后填题号」，整理时会保留后面的笔记。数字有疑问时先看建议，确认后再采用。 [离线语音包](../README.md#按需下载增强包)

## Windows 和手机怎样连接

解压 Windows 试用包，按包内说明准备离线语音模型。打开听写窗口，按 **Ctrl+Alt+R** 开始录音，再按一次出原稿。点「整理」，核对后按 **Ctrl+Alt+D** 插入支持的编辑框，或点「复制」。原稿可以恢复，插入可以撤销。 [Windows 配置](../desktop/DICTATION.md)

语音在手机和电脑各自离线识别。用 Drive 专用目录交换两端的中文和英文选词快照。电脑先从独立的 Rime 生成词频，再运行 `sync`。手机在「词频」授权四份文件后可开启后台同步。一台电脑使用一个交换目录。两份电脑快照会先核对设备身份、版本和校验值。 [Drive 与 USB 设置](../desktop/DICTATION.md#手机和电脑交换词频)

## 静音测试

- 用空白测试词频在 Redmi Note 12 Turbo 上打了 12 条。全拼和小鹤的平方、四次方、负次方、下标及普通词全部通过。
- 与 beta.83 对比，两端都用同样的 54 段合成录音，其中 32 段含完整公式。旧题 16 段，整理正确从 12 段升至 14 段。新增 16 段中，手机从 0 段升至 11 段，Windows 从 0 段升至 12 段。每端 20 段普通句的整理结果一致。
- 在 Windows 验证了录音快捷键、插入 `2²`、撤销和恢复原稿。Drive 核对了四份合成快照的文件 ID 和 SHA-256。重复运行跳过相同快照，过期快照和另一台电脑的写入均被拦截。
- 仍有数字听错的录音。物理麦克风、第三方编辑器和手机登录 Drive 后的息屏自动同步仍待实测。无 Google 账号的测试机可用 USB 传输。

## English

Open the APK and tap **Update** if the matching test build is already installed. On a first install, tap **Enable Suishen Input**, turn it on in Android settings, and select it as your keyboard.

Enter `2`, return to Pinyin, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space for `2²`. The **123** layout also offers squares, cubes, and roots. With the speech pack installed, hold Space to dictate and choose **Format** after checking the draft. Formulas in Mandarin notes can appear before follow-up instructions. Review any suggested number changes before applying them. [Math shortcuts](BETA-81.md#english) · [Speech packs](../README.en.md#add-offline-packs)

Unzip the Windows preview and set up the local speech model. Press **Ctrl+Alt+R** to start and stop recording, choose **Format**, then use **Ctrl+Alt+D** in a supported native editor or choose **Copy**. The devices process speech locally. Drive exchanges Chinese and English learning snapshots in a dedicated folder. The desktop checks both outgoing snapshots for matching identity, valid checksums, and current counters before writing. [Windows and Drive setup](../desktop/DICTATION.md#english)

Twelve touchscreen cases passed with empty learning data, covering powers, subscripts, and ordinary words in both Pinyin schemes. Each platform replayed 54 identical synthetic clips against beta.83. Correct formatting on the 16 prior complete formulas rose from 12 to 14 on both platforms. On 16 new formulas it rose from 0 to 11 on Android and from 0 to 12 on Windows. Formatting of 20 ordinary clips per platform matched the baseline. Windows passed simulated capture, insertion and undo. Drive readback matched all four file IDs and checksums, and rejected stale or conflicting writes. Some spoken numbers were still misrecognized. Physical microphones, third-party editors, and screen-off sync on a signed-in phone still need testing.
