# 随身输入 1.0.0-beta.73

[English](#english) · [私人 GitHub 下载](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.73)

下载一个 ARM64 APK，覆盖安装同签名的测试版，继续使用已装的增强包。普通录音在「中英增强」模式下超过 40 秒时，会按停顿分段识别，避免整段丢稿。连续录音沿用原来的分段方式。

## 输入公式

先打 2，再输入全拼 depingfang，按空格上屏 2²。小鹤双拼用 depkfh。也能从「123」顶行直接点平方、立方、根号和运算符。短语音与长语音先显示原稿。点「整理」看公式和术语建议，确认后才采用推测改词。 [更多公式示例](BETA-72.md#手机输入数学公式)

## Android 真机回放

同一台 12 GB Redmi Note 12 Turbo、同一份识别模型、同一批 PCM。对照 beta.72 的 144 个用例中，普通录音模式下的 14 段超 40 秒录音从全部解码失败变为全部出稿。每段结果都与旧版连续录音模式的结果一致。其余 130 条原稿逐条相同。公式另通过 18 条按键和三次触屏回归。 [LibriSpeech](https://www.openslr.org/12/) · [MELI](https://doi.org/10.5683/SP3/5WMRUO)

给连续录音延长识别窗口的实验在 73 段纯英文里把错误数从 287 降到 271，在 4 段混说里从 26 增到 29。本版保留通过回归的丢稿修复。混说样本量仍有限。

## Windows 听写与同步

Windows 可以离线听写并整理公式。用独立桌面复核了 16 段短音频、三分钟的模拟录音回调、在另一进程的原生编辑框插入文字，以及中文和英文界面确认公式与恢复原稿。手机和电脑通过专用 Drive 目录交换中英文词频快照。实体麦克风和手机登录 Drive 后的息屏同步还待实测。 [Windows 听写和同步](../desktop/DICTATION.md)

构建提交 0b4352e536e76d224da7e77030b9f9fac8b041c8

APK SHA-256 69e3ac2d2507e619959cf0ef1980ac5673607b808f1f27e839a78b510864cd97

## English

Install one ARM64 APK over a test build signed with the same key and reuse the installed speech pack. **Mixed+** now splits normal recordings over 40 seconds near pauses to prevent lost drafts. Continuous recording uses its existing segmentation.

Type 2, then depingfang in Full Pinyin or depkfh in Xiaohe, and press Space to enter 2². The top row of **123** provides squares, cubes, roots and operators. Dictation shows the raw draft first. Choose **Format** to review suggestions and confirm any inferred substitutions. [Formula examples](BETA-72.md#english)

The same 12 GB Redmi Note 12 Turbo and model replayed 144 matched offline PCM cases. All 14 normal recordings over 40 seconds returned a draft, from zero in beta.72. The recovered drafts match the previous continuous-mode results. The other 130 drafts matched exactly. Formula entry passed 18 key sequences and three touch cases. [LibriSpeech](https://www.openslr.org/12/) · [MELI](https://doi.org/10.5683/SP3/5WMRUO)

An experimental longer context lowered English errors from 287 to 271 and raised mixed-speech errors from 26 to 29. This release takes the narrower lost-draft fix. The mixed sample is small.

The isolated Windows desktop retest covered 16 short WAV files, a three-minute simulated capture, native editor insertion and formula review in two UI languages. Android and Windows exchange Chinese and English learning snapshots through a dedicated Drive folder. Physical microphone capture and signed-in Android screen-off sync are pending. [Windows dictation and sync](../desktop/DICTATION.md#english)
