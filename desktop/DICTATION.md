# Windows 离线口述验证

[English](#english) · [现有手机和电脑词频同步](../unified/README.md#有-google-账号时试用-drive-自动同步)

Windows 原型可用同一批 SenseVoice 和 X-ASR 模型读本地录音，在终端给出原稿。试用时用独立的 Python 3.12 环境和 `sherpa-onnx==2.0.3`。从随身输入发布页的语音 ZIP 解压相应模型目录，将下面的模型路径换成解压后的目录，再在仓库根目录运行命令。输入文件为 16 kHz、单声道、16 位 PCM WAV。 [SenseVoice 官方接口](https://k2-fsa.github.io/sherpa/onnx/sense-voice/python-api.html) · [X-ASR 官方接口](https://k2-fsa.github.io/sherpa/onnx/x-asr/python-api.html)

```powershell
python -m pip install sherpa-onnx==2.0.3
python desktop/dictation_probe.py input.wav --model-dir PATH_TO_SPEECH --language zh
python desktop/dictation_probe.py input.wav --model-dir PATH_TO_MIXED_SPEECH --model x-asr
```

用 `--format` 可在终端同时查看原稿和整理稿。将 JDK 21 的 `java` 和 `javac` 加入 PATH，再运行下面的命令。

```powershell
python -X utf8 desktop/dictation_probe.py input.wav --model-dir PATH_TO_SPEECH --language zh --format
```

用手机测试包对应的本地模型和同一批公开 PCM 样本验证。Windows 和手机的 SenseVoice 原稿有 15/17 条逐字一致，X-ASR 有 16/17 条逐字一致。Windows 从独立进程复跑得到相同原稿。

beta.63 用 52 条相同的合成 PCM 验证了 Windows 听写和 Android 共用的整理规则。Windows 原稿逐条与 Android 基线一致，整理后 40 条公式中 24 条逐字匹配，12 条只差变量大小写。桌面验证使用文件输入，结果输出到终端。 [公式用法](../unified/BETA-63.md)

独立桌面口述窗口的设计是先在后台加载模型。用自定义快捷键开始麦克风采集，停止后先显示原稿，再由用户点「整理」或确认术语建议。插入前核对原输入窗口和焦点。焦点变化或目标窗口需要更高权限时，保留预览供复制。验收用例包括快捷键冲突、中英混说、连续口述、切换输入窗口和 `x²` 等 Unicode 文本。 [Windows 全局快捷键](https://learn.microsoft.com/en-us/windows/win32/api/winuser/nf-winuser-registerhotkey) · [本地音频采集](https://learn.microsoft.com/en-us/windows/win32/coreaudio/capturing-a-stream) · [Windows 文本插入限制](https://learn.microsoft.com/en-us/windows/win32/api/winuser/nf-winuser-sendinput)

电脑和手机各自在本机识别。两端先用现有 Drive 通道来回交换中英文选词快照。语音原稿和录音由发起端处理。同步验收用独立测试目录和测试身份，逐一核对两份快照及双向回读。手机无 Google 账号时走 USB。 [Drive 配置](../unified/README.md#有-google-账号时试用-drive-自动同步) · [Windows USB 同步](WINDOWS.md)

已在隔离目录验证四份快照的读写和校验、重复同步以及拒收过期快照。beta.63 在私人 Drive 演练目录回读两份电脑快照和两份模拟手机快照，四份校验值正确，文件 ID 保留。Windows 收取两份，重复运行时导入零份。手机登录 Google Drive 后，再验收真机和电脑的后台双向同步。

## English

The Windows probe reads a local 16 kHz mono 16-bit PCM WAV and prints the raw transcript. Run it in a separate Python 3.12 environment with `sherpa-onnx==2.0.3`. Extract the model directory from the corresponding Android speech pack and use the commands above. [SenseVoice API](https://k2-fsa.github.io/sherpa/onnx/sense-voice/python-api.html) · [X-ASR API](https://k2-fsa.github.io/sherpa/onnx/x-asr/python-api.html)

Add `--format` to see both drafts in the terminal. This option uses JDK 21. Add `java` and `javac` to PATH.

On the same public PCM samples, Windows and Android produced identical transcripts for 15 of 17 SenseVoice cases and 16 of 17 X-ASR cases. A fresh Windows process reproduced the same transcripts.

In beta.63, the terminal probe matched the Android baseline’s raw transcript on all 52 synthetic PCM clips. Applying the shared Android formatter gave 24 exact matches out of 40 formulas, with another 12 differing only in variable case. [Formula entry guide](../unified/BETA-63.md#english)

The proposed desktop window preloads the model and offers a configurable shortcut to capture microphone audio. It shows a raw draft with optional formatting and confirmed insertion. If the original field lost focus or the target app requires higher privileges, keep the draft available for copying. [Windows hotkeys](https://learn.microsoft.com/en-us/windows/win32/api/winuser/nf-winuser-registerhotkey) · [Local audio capture](https://learn.microsoft.com/en-us/windows/win32/coreaudio/capturing-a-stream) · [Text insertion restrictions](https://learn.microsoft.com/en-us/windows/win32/api/winuser/nf-winuser-sendinput)

Both devices run inference locally. Drive exchanges Chinese and English learning snapshots. Use a separate QA exchange folder to verify both directions, or use USB on a phone without a Google account. [Drive setup](../unified/README.md#有-google-账号时试用-drive-自动同步) · [Windows USB sync](WINDOWS.en.md)

An isolated local exchange passed checks for all four snapshots, repeated synchronization, and rejection of older snapshots. A private Drive trial also read back two Windows snapshots and two simulated phone snapshots. All four checksums and file IDs matched. Windows received both phone fixtures and skipped them on the second run. Background updates in both directions still need a handset signed in to Drive.
