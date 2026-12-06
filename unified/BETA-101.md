# 随身输入 1.0.0-beta.101

[English](#english) · [私人下载和校验](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.101)

## 安装和使用

1. 打开 ARM64 APK，点「安装」或「更新」。首次安装时，在首页点「启用随身输入」，在 Android 的键盘列表选中它。
2. 输入 `2`，再打全拼 `depingfang` 或小鹤 `depkfh`，按空格得到 `2²`。长按空格口述「二的平方等于四」，看过原稿后点「整理」。有不确定的数字时，可以核对建议再确认。 [完整数学键序](BETA-100.md#手机安装和数学输入)

这版修正了 Android 长段听写的接合。识别片段在半句话中间切开时，原稿会保留识别器给出的标点，并在相邻的英文或数字片段之间补空格。「整理」继续由你点一下触发，推测改词可逐项确认，原稿可恢复。已导入的离线语音包可以继续使用。

Windows 仍使用 beta.99 听写试用包。手机和电脑可以通过专用 Google Drive 目录传递中英文词频，音频和原稿保存在设备本地。无 Google 账号的测试机可以用 USB。 [Windows 听写和词频同步](../desktop/DICTATION.md) · [USB 设置](../desktop/WINDOWS.md)

## 同一台手机的复测

12 GB Redmi Note 12 Turbo 在飞行模式下，两版各跑 154 条相同的冻结 WAV。模型文件、PCM 校验值和测试进程启动条件相同。13 条原稿只在分段接合处变化，共去掉 13 个临时添入的句号，其中中英混说 5 条、纯英文 8 条。42 条纯中文原稿一致，全部样本的文字和英文词序一致。36 条短段和空音频原稿逐字一致。全拼和小鹤复测了 18 个候选结果和 12 次真实上屏，包括 `2²`、`2⁻¹²`、`2₋₃`、`π` 和 `∫`。另用 3 组拆开的解码文字验证了拼接后再整理公式。

另用同一批 293 条录音试验了候选模型。100 条普通话朗读的编辑错误从 105 降到 32。50 条加入背景噪声的普通话的错误从 41 增到 85，有一条整句漏识，英文和中英混说也退步。Windows 的 62 段普通话录音同样未过门槛，另测了 56 条合成无语音信号。保留现有默认识别器。 [候选模型及运行方式](https://k2-fsa.github.io/sherpa/onnx/qwen3-asr/pretrained.html)

测试把 PCM 直接交给识别器，全程静音。实体麦克风与 Android 登录 Drive 后的息屏自动同步仍待验证。APK SHA-256 为 `705f000153314e97a721ecd3ec7c733983b4c88623edc84b9c1533c5c14054b3`。

## English

[Private download and checksums](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.101) · [中文](#随身输入-100-beta101)

### Install and type maths

1. Open the ARM64 APK and choose **Install** or **Update**. For a first install, enable Suishen Input and select it in Android's keyboard list.
2. Enter `2`, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, then press Space for `2²`. Hold Space to dictate. Review the raw draft and choose **Format**. Check any suggested number change before applying it. [Maths shortcuts](BETA-100.md#english)

This version preserves the recognizer's punctuation when adjoining sections of a long draft on Android and keeps spaces between English words. Choose **Format** when you want an edited draft, confirm proposed corrections and use **Restore original** to return to the raw draft. Existing offline packs still work.

The beta.99 preview supplies Windows dictation. Android and Windows can exchange Chinese and English learning snapshots through a dedicated Drive folder. Audio and drafts stay on their original devices. USB exchange is available without a Google account. [Windows dictation and Drive](../desktop/DICTATION.md#english) · [USB setup](../desktop/WINDOWS.en.md)

### Paired replay on the same phone

On the offline 12 GB Redmi Note 12 Turbo, each build processed 154 identical, frozen WAV inputs with the same model and fresh process conditions. Only 13 drafts changed at adjoining sections, with 13 inserted sentence marks removed. Changes occurred in five mixed-language drafts and eight English drafts. All 42 Mandarin drafts matched exactly, and words and their order matched throughout. All 36 short or silent controls matched exactly. Full Pinyin and Xiaohe repeated 18 candidate checks and 12 actual insertions, including `2²`, `2⁻¹²`, `2₋₃`, `π` and `∫`. Three additional text fixtures verify formula formatting after adjoining decoder fragments.

The separate 293-clip model trial reduced edit errors in read Mandarin from 105 to 32 and increased errors in Mandarin with added noise from 41 to 85, including one entirely missing transcript. English and mixed speech also regressed. Another 62 Mandarin samples and 56 synthetic inputs on Windows did not qualify the candidate for deployment. The existing decoder stays in place. [Candidate model documentation](https://k2-fsa.github.io/sherpa/onnx/qwen3-asr/pretrained.html)

Tests fed PCM to the recognizer with all playback disabled. Physical microphones and signed-in Android background Drive sync still need device validation. APK SHA-256 is `705f000153314e97a721ecd3ec7c733983b4c88623edc84b9c1533c5c14054b3`.
