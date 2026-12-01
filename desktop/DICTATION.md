# Windows 离线口述验证

[English](#english) · [现有手机和电脑词频同步](../unified/README.md#有-google-账号时试用-drive-自动同步)

Windows 原型可用同一批 SenseVoice 和 X-ASR 模型读本地录音，在终端给出原稿。试用原型需要独立 Python 环境和 `sherpa-onnx==2.0.3`。从随身输入发布页的语音 ZIP 解压相应模型目录，然后在仓库根目录运行以下命令。输入文件为 16 kHz、单声道、16 位 PCM WAV。 [SenseVoice 官方接口](https://k2-fsa.github.io/sherpa/onnx/sense-voice/python-api.html) · [X-ASR 官方接口](https://k2-fsa.github.io/sherpa/onnx/x-asr/python-api.html)

```powershell
python desktop/dictation_probe.py input.wav --model-dir PATH_TO_SPEECH --language zh
python desktop/dictation_probe.py input.wav --model-dir PATH_TO_MIXED_SPEECH --model x-asr
```

桌面版的下一步是独立口述窗口。按用户自定义快捷键开始录音，结束后先显示原稿，点「整理」查看整理稿或术语建议，再确认插入。插入前核对原输入窗口和焦点，焦点变化时显示预览供复制。用普通编辑框验证中文、英文、中英混说和 `x²` 等 Unicode 文本后，再验证全局快捷键。 [Windows 全局快捷键](https://learn.microsoft.com/en-us/windows/win32/api/winuser/nf-winuser-registerhotkey) · [Windows Unicode 键盘输入](https://learn.microsoft.com/en-us/windows/win32/api/winuser/ns-winuser-keybdinput)

电脑和手机各自在本机识别。两端先用现有 Drive 通道来回交换中英文选词快照。语音原稿和录音由发起端处理。同步验收用独立测试目录和测试身份，逐一核对两份快照及双向回读。手机无 Google 账号时走 USB。 [Drive 配置](../unified/README.md#有-google-账号时试用-drive-自动同步) · [Windows USB 同步](WINDOWS.md)

## English

The Windows probe reads a local 16 kHz mono 16-bit PCM WAV and prints the raw transcript. Run it in a separate Python environment with `sherpa-onnx==2.0.3`. Extract the model directory from the corresponding Android speech pack and use the commands above. [SenseVoice API](https://k2-fsa.github.io/sherpa/onnx/sense-voice/python-api.html) · [X-ASR API](https://k2-fsa.github.io/sherpa/onnx/x-asr/python-api.html)

The next desktop milestone is a separate dictation window with a configurable shortcut, raw draft, optional formatting, and confirmed insertion. If focus has moved, keep the draft available for copying. Both devices run inference locally. Drive exchanges the existing Chinese and English learning snapshots. Use a separate QA exchange folder to verify both directions, or use USB on a phone without a Google account. [Drive setup](../unified/README.md#有-google-账号时试用-drive-自动同步) · [Windows USB sync](WINDOWS.en.md)
