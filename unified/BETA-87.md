# 随身输入 1.0.0-beta.87

[English](#english) · [私人下载](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.87)

## 手机输入数学

1. 打开 APK 点「更新」。第一次安装时，在首页启用随身输入并选为键盘。
2. 输入 `2`，回拼音页打 `depingfang`（全拼）或 `depkfh`（小鹤），按空格得到 `2²`。「123」页也有 `²`、`³` 和 `√`。 [更多数学输入](BETA-81.md)

装好离线语音包后，长按空格说「公式是十的四次方等于一万，再检查指数」。先看原稿，点「整理」可把算式写成 `10⁴=10000`。写有 `23万` 的表达式也能用完整数值排版。听写把「十」写成「时」或「十0」时，复听必须支持整条算式才会给建议。只有点选建议才会改词，仍可恢复原稿。 [离线语音包](../README.md#按需下载增强包)

## Windows 听写和词频同步

解压 Windows 试用包，按指南选择离线语音模型。按 **Ctrl+Alt+R** 开始或结束录音，点「整理」核对结果，按 **Ctrl+Alt+D** 插入支持的 Windows 编辑框。其他编辑器可用「复制」。 [Windows 安装与使用](../desktop/DICTATION.md)

专用 Drive 目录交换两端的中英文选词快照。语音在各自设备上处理。没有 Google 账号的手机可以用 USB 交换快照。Windows 试用包通过了 5 条快照校验与重复同步测试。 [Drive 与 USB 设置](../desktop/DICTATION.md#手机和电脑交换词频)

## 与 beta.86 对照

两版使用同一组录音和同一语音模型。按整理或确认后的公式精确匹配计分，并检查普通句和默认原稿。Android 在断网的 Redmi Note 12 Turbo 上回放 286 条 PCM，Windows 在独立桌面上测试。全程静音。

| 公式样本 | Android | Windows |
| --- | --- | --- |
| 116 条两端共有的历史公式 | 113/116 → 116/116 | 113/116 → 116/116 |
| 36 条本轮新公式 | 17/36 → 24/36 | 15/36 → 22/36 |
| 20 条代码封版后录制的公式 | — | 7/20 → 16/20 |

Android 从空白词频开始通过了 12 条键盘操作。本轮新增的 6 条复听建议在点「整理」后出结果，耗时中位数 1.68 秒。Windows 的 4 条公式实测均完成了查看原稿、确认建议、插入、撤销和恢复。另有 634 条历史转写的整理结果在两版间一致。

新题里，「乘一」有时在两次解码中都漏掉「一」。这类结果继续保留给用户核对。物理麦克风和手机登录 Drive 后的自动后台同步仍待实测。

复测用 PowerShell 7 的 `System.Speech`，选 Microsoft Kangkang（语速 −1）和 Microsoft Yaoyao（语速 +2），用 `SetOutputToWaveFile` 直接生成 16 kHz、单声道、16 位 PCM。固定 WAV 和 PCM 的 SHA-256，再向两版回放同一文件。记录原稿、整理稿和确认后的结果。以 `holdout87-` 开头的条目在代码封版后生成。 [样本和预期](tests/dictation-b87-pcm.tsv) · [文字测试命令](BUILD.md)

## English

Open the APK and tap **Update**. On a first install, enable Suishen Input and select it as your keyboard. Type `2`, then enter `depingfang` in Full Pinyin or `depkfh` in Xiaohe and press Space to get `2²`. The **123** page has squares, cubes, and roots. [More math shortcuts](BETA-81.md#english)

After adding an offline speech pack, hold Space to dictate. Check the raw draft and tap **Format** to render an equation such as `10⁴=10000`. It also handles mixed written quantities such as `23万` inside an equation. If Mandarin recognition writes `时` or `十0` for ten, a second pass must confirm the complete equation before offering a suggestion. Choose whether to apply it. **Restore draft** returns to the original. [Offline speech packs](../README.en.md#add-offline-packs)

Unzip the Windows preview and select a local speech model. **Ctrl+Alt+R** starts or stops recording and **Ctrl+Alt+D** inserts the reviewed text in supported editors. Use **Copy** in other editors. The devices process audio locally and exchange Chinese and English learning snapshots through a dedicated Drive folder. USB exchange also works with a phone that has no Google account. Five local snapshot tests passed. [Windows and Drive setup](../desktop/DICTATION.md#english)

With matched, silent PCM, beta.86 to beta.87 scored 113/116 → 116/116 on 116 shared historical equations and 17/36 → 24/36 on 36 new equations on Android. Windows scored 113/116 → 116/116 and 15/36 → 22/36 on the same sets, plus 7/20 → 16/20 on 20 equations recorded after the source was frozen. All 12 Android keyboard checks started with empty learning data. The 6 new second-pass suggestions took a median of 1.68 s after tapping **Format**. Four Windows GUI checks covered draft, confirmation, insertion, undo and restoration. Physical microphones and background sync on a signed-in phone are pending. [Recording prompts and expected equations](tests/dictation-b87-pcm.tsv)
