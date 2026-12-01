# Windows 离线口述验证

[English](#english) · [现有手机和电脑词频同步](../unified/README.md#有-google-账号时试用-drive-自动同步)

Windows 原型可用同一批 SenseVoice 和 X-ASR 模型读本地录音，在终端给出原稿。试用时用独立的 Python 3.12 环境和 `sherpa-onnx==2.0.3`。从随身输入发布页的语音 ZIP 解压相应模型目录，将下面的模型路径换成解压后的目录，再在仓库根目录运行命令。输入文件为 16 kHz、单声道、16 位 PCM WAV。 [SenseVoice 官方接口](https://k2-fsa.github.io/sherpa/onnx/sense-voice/python-api.html) · [X-ASR 官方接口](https://k2-fsa.github.io/sherpa/onnx/x-asr/python-api.html)

```powershell
python -m pip install sherpa-onnx==2.0.3
python desktop/dictation_probe.py input.wav --model-dir PATH_TO_SPEECH --language zh
python desktop/dictation_probe.py input.wav --model-dir PATH_TO_MIXED_SPEECH --model x-asr
```

用手机测试包对应的本地模型和同一批公开 PCM 样本验证。Windows 和手机的 SenseVoice 原稿有 15/17 条逐字一致，X-ASR 有 16/17 条逐字一致。Windows 从独立进程复跑得到相同原稿。

桌面版的下一步是独立口述窗口，首次启动时在后台加载模型。按用户自定义快捷键开始录音，结束后先显示原稿，点「整理」查看整理稿或术语建议，再确认插入。插入前核对原输入窗口和焦点，焦点变化时显示预览供复制。验收用例包括中英混说、连续口述、键盘误触和 `x²` 等 Unicode 文本。口述公式可在「整理」中提供待确认的写法，例如把「x 的平方」整理成 `x²`。 [Windows 全局快捷键](https://learn.microsoft.com/en-us/windows/win32/api/winuser/nf-winuser-registerhotkey) · [Windows Unicode 键盘输入](https://learn.microsoft.com/en-us/windows/win32/api/winuser/ns-winuser-keybdinput)

电脑和手机各自在本机识别。两端先用现有 Drive 通道来回交换中英文选词快照。语音原稿和录音由发起端处理。同步验收用独立测试目录和测试身份，逐一核对两份快照及双向回读。手机无 Google 账号时走 USB。 [Drive 配置](../unified/README.md#有-google-账号时试用-drive-自动同步) · [Windows USB 同步](WINDOWS.md)

已在隔离目录验证四份快照的读写和校验、重复同步以及拒收过期快照。手机登录 Google Drive 后，再验收真机和电脑的后台双向同步。

## English

The Windows probe reads a local 16 kHz mono 16-bit PCM WAV and prints the raw transcript. Run it in a separate Python 3.12 environment with `sherpa-onnx==2.0.3`. Extract the model directory from the corresponding Android speech pack and use the commands above. [SenseVoice API](https://k2-fsa.github.io/sherpa/onnx/sense-voice/python-api.html) · [X-ASR API](https://k2-fsa.github.io/sherpa/onnx/x-asr/python-api.html)

On the same public PCM samples, Windows and Android produced identical transcripts for 15 of 17 SenseVoice cases and 16 of 17 X-ASR cases. A fresh Windows process reproduced the same transcripts.

The next desktop milestone is a separate dictation window with a configurable shortcut, raw draft, optional formatting, and confirmed insertion. The planned formatter can suggest math notation such as `x²` for review. If focus has moved, keep the draft available for copying. Both devices run inference locally. Drive exchanges the existing Chinese and English learning snapshots. Use a separate QA exchange folder to verify both directions, or use USB on a phone without a Google account. [Drive setup](../unified/README.md#有-google-账号时试用-drive-自动同步) · [Windows USB sync](WINDOWS.en.md)

An isolated local exchange passed checks for all four snapshots, repeated synchronization, and rejection of older snapshots. The next sync check needs a handset signed in to Drive so background updates can be verified in both directions.
