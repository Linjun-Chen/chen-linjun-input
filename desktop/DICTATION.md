# Windows 离线听写

[English](#english) · [手机和电脑的 Drive 词频同步](../unified/README.md#有-google-账号时试用-drive-自动同步)

## 试用听写窗口

1. 准备 `uv` 和 JDK 21，在 PATH 上确认 `uv`、`java` 和 `javac` 可用。
2. 下载离线语音包 ZIP。解压后找到同时包含 `model.int8.onnx` 和 `tokens.txt` 的目录。 [语音包下载](../README.md#按需下载增强包)
3. 在仓库根目录运行下面的命令。把模型路径换成第 2 步的目录，等窗口显示「离线模型已就绪」。首次运行由 `uv` 准备 Python 3.12 和依赖。

```powershell
uv run --python 3.12 --with sherpa-onnx==2.0.3 --with sounddevice==0.5.5 python desktop/dictation_window.py --model-dir 'D:\RimeLab\sensevoice' --language zh
```

点「开始录音」，说完点「停止并识别」。每段录音最多三分钟。窗口显示可编辑的原稿，点「整理」可把「的平方」变为 `²`，点「换回原稿」可撤回整理。确认后点「复制」，粘贴到所需的应用。音频和识别都在电脑本地处理。也可从「打开 WAV」导入 16 kHz、单声道、16 位 PCM 录音。 [Windows 音频输入接口](https://python-sounddevice.readthedocs.io/en/0.5.5/api/raw-streams.html) · [数学口述示例](../unified/BETA-64.md)

普通话用 `--language zh`，英语用 `--language en`。一句话混说中英文时，解压混说增强包，用 `--model x-asr`，把 `--model-dir` 换成包含 `encoder-epoch-99-avg-1.int8.onnx` 的目录。窗口语言默认跟随系统，也可用 `--ui-language zh` 或 `--ui-language en`。

## 静音验证

beta.64 的 Windows 和 Android 在相同的 64 条合成 PCM 上得到相同原稿。48 条公式逐字匹配，16 条普通句对照通过。窗口也验证了打开 WAV、整理、恢复、复制和录音控件的输入回调。真实麦克风和跨应用直接插入待验收。

命令行可单独核验原稿和整理稿。另需 JDK 21。 [SenseVoice 接口](https://k2-fsa.github.io/sherpa/onnx/sense-voice/python-api.html) · [X-ASR 接口](https://k2-fsa.github.io/sherpa/onnx/x-asr/python-api.html)

```powershell
uv run --python 3.12 --with sherpa-onnx==2.0.3 python -X utf8 desktop/dictation_probe.py input.wav --model-dir 'D:\RimeLab\sensevoice' --language zh --format
```

## 手机和电脑交换词频

Drive 通道交换中英文选词快照，两端语音在各自设备上处理。私人 Drive 演练回读了两份电脑快照和两份模拟手机快照，四份校验值正确，文件 ID 保留。Windows 收到两份快照，重复运行时导入零份。测试手机没有 Google 账号，先通过 USB 交换。登录后可用独立同步目录核验手机和 Windows 息屏或后台时的双向交换。 [Drive 设置](../unified/README.md#有-google-账号时试用-drive-自动同步) · [USB 设置](WINDOWS.md)

## English

1. Install `uv` and JDK 21. Make sure `uv`, `java`, and `javac` are on PATH.
2. Extract the offline speech pack and locate the folder containing `model.int8.onnx` and `tokens.txt`. [Download the speech packs](../README.en.md#add-offline-packs)
3. From the repository root, run the first command above with your model directory. The first run uses `uv` to prepare Python 3.12 and its dependencies. Wait until **Offline model ready** appears.

Select **Record**, then **Stop and transcribe** when you finish speaking. Each recording can run for up to three minutes. Edit the raw draft, choose **Format** to turn “superscript two” into `²`, or choose **Restore draft** to undo formatting. Use **Copy** to paste the result into another app. Audio and recognition stay on the computer. **Open WAV** accepts 16 kHz mono 16-bit PCM files. [Audio input API](https://python-sounddevice.readthedocs.io/en/0.5.5/api/raw-streams.html) · [Math examples](../unified/BETA-64.md#english)

Use `--language en` for English. For a mix of Chinese and English in the same sentence, extract the mixed speech pack, add `--model x-asr`, and set `--model-dir` to the folder with `encoder-epoch-99-avg-1.int8.onnx`. The window follows the system language. Use `--ui-language en` or `--ui-language zh` to override it.

With beta.64, Windows and Android matched raw transcripts across 64 synthetic PCM clips. All 48 formulas matched and all 16 ordinary-text controls passed. The window was also tested with WAV import, formatting, draft restoration, copying, and simulated input to the recording controls. Physical microphone input and direct insertion into other Windows apps still need testing. The second command above verifies the raw and formatted drafts in the terminal.

Drive exchanges Chinese and English learning snapshots. Audio is processed on each device. A private Drive trial read back two Windows snapshots and two simulated phone snapshots with matching checksums and file IDs. Windows received both and skipped them on the second run. Use USB with a phone that has no Google account. Background updates in both directions still need a handset signed in to Drive. [Drive setup](../unified/README.md#有-google-账号时试用-drive-自动同步) · [USB setup](WINDOWS.en.md)
