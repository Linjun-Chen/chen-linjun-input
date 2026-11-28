# 随身输入 1.0.0-beta.17

## 安装

下载一个 ARM64 APK，用手机文件管理打开。已有旧版随身输入时点「更新」即可。首次安装后打开「随身输入」，点「启用随身输入」，按提示选择为当前键盘。手机没有 Google 账号时，从电脑用 USB 复制同一个 APK。已在 12 GB 的 Redmi Note 12 Turbo、Android 15 上验收。 [当前 GitHub 下载](../README.md) · [最新版本](BETA-18.md)

## 使用和自定义

1. 在「语音」授权麦克风。试打时按住空格，看到「正在听」后说一句，松手开始识别。轻点空格照常输入，键盘上的麦克风用于较长听写。
2. 在「语音 → 长按空格」选择按住说、停顿结束或关闭。触发时间可选 320、450 或 650 毫秒，录音上限可选 8、15 或 30 秒。停顿结束可选 0.9 或 1.7 秒。
3. 在「高级 → 界面语言」选择跟随系统、简体中文或 English。在「语音 → 识别」可独立选择自动、普通话、英语。用键盘上的「中/英」切换打字。

**English** · Hold the spacebar, wait for the recording indicator, speak, then release. Use **Voice → Hold the spacebar** to change the gesture, delay and recording limit. Use **Advanced → App language** to switch the interface, **Voice → Recognition** to set the speech language, and **ZH/EN** to switch typing.

## 键盘回归

真机验证了按住录音、松手结束、松手后继续录音至上限、关闭长按和静音不插入。触发后两次麦克风就绪分别用时 86 和 115 毫秒，手势判定的时间另计。实打 `nihao` 后短按空格上屏「你好」，切到英文后输入 `ab c`。英文的五个设置页已逐一打开，改回跟随系统后页面恢复中文。

在同一台 12 GB 手机，用相同词库重跑 50 条原生候选用例。30 条固定样本首选和前七均命中 26 条。20 条保留样本首选命中 15 条，前七命中 16 条。本轮四项结果与 beta.16 一致。听写整理自检通过 26/26，事实校验通过 8/8。

覆盖更新前后，在同一台手机核对了日常版中英文学习库的每个文件，SHA-256 一致。修复了打开设置时 USB 词频任务抢先调用 WorkManager 导致的冷启动退出。测试版和日常版各通过五次强制冷启动。日常版装好后长按空格复测，手势触发后 93 毫秒麦克风就绪，静音未插入文字。Windows USB 同步任务在更新后的实际运行返回成功。

日常安装包为 `1.0.0-beta.17`（`versionCode 10017`），大小 656,273,484 字节。SHA-256 为 `20fa99e3d8da877f0a9e88ebe51e7a57e51ddfd476320dd802a57275530f6643`。

## 离线识别复测

使用手机上的隔离安装包直接读取 16 段固定 PCM，实测自动、英语、普通话三种模式及模式切换，未使用扬声器。静音在三种模式下均返回空文本。英文测词错误率，普通话测字符错误率，计算时去除标点并规范化大小写。

| 样本 | 自动识别 | 指定语言 |
| --- | --- | --- |
| 8 段英语合成语音 | 8/8 句完全匹配，0/64 词错误 | 英语 8/8，0/64 |
| 8 段普通话 FLEURS 公开语音 | 3/8 句完全匹配，7/217 字符错误 | 普通话 3/8，7/217 |

模式切换时装载模型实测 3.71–4.08 秒。录音可以先开始。英文分段按英文标点衔接，中文按中文标点。本次样本较小，自然英语、混说、口音和噪声需要同样本扩测。 [FLEURS 语料](https://huggingface.co/datasets/google/fleurs)

## 更强的本地模型

- 针对术语和上下文，在 Windows 用 Qwen3‑0.6B Q4 做了 20 条固定二选一试验。每条交换两个候选的位置，两次一致才采纳。1 条一致且保留原文，8 条应该修正的都未命中，总体仍是 12/20。这个结果支持保留当前的规则整理与手动术语确认。 [此前手机的自由整理试验](BETA-16.md)
- 识别阶段优先比较 FireRedASR2 CTC INT8 和当前 SenseVoice。FireRed 支持中英文和多种方言，公开 Android 示例可运行，ONNX 模型约 740 MiB。Qwen3‑ASR‑0.6B 也有 ARM64 方案。两者均待用同批手机语音验证短句错误率、中英混说、专名、首次响应和峰值内存。通过验证后可在 12 GB 手机上按需经 USB 导入模型，安装仍只需一个 APK。 [FireRedASR2 Android 与模型](https://k2-fsa.github.io/sherpa/onnx/FireRedAsr/pretrained.html) · [Qwen3‑ASR](https://k2-fsa.github.io/sherpa/onnx/qwen3-asr/index.html)

[Windows 双向同步](../desktop/WINDOWS.md) · [完整使用说明](README.md) · [构建和验收步骤](BUILD.md)
