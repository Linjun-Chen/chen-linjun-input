# Offline voice keyboard

The standalone voice keyboard code is MIT licensed. Its binary includes sherpa-onnx with ONNX Runtime, Kotlin Standard Library, Material Icons, and one inference model. Its model identifier is in `assets/speech/engine.txt`. Suishen Input uses the same voice components with sherpa-onnx 2.0.3 and separately installed speech models.

| Component | Upstream and license |
| --- | --- |
| Sherpa-ONNX and native libraries | [Sherpa-ONNX](https://github.com/k2-fsa/sherpa-onnx), Apache-2.0. [ONNX Runtime](https://github.com/microsoft/onnxruntime), MIT. |
| X-ASR INT8 for Suishen Input | [X-ASR model](https://huggingface.co/GilgameshWind/X-ASR), Apache-2.0. [ONNX conversion](https://k2-fsa.github.io/sherpa/onnx/x-asr/index.html). |
| Silero speech activity detection model | [Silero Team](https://github.com/snakers4/silero-vad), [MIT](licenses/Silero-MIT.txt). The APK includes the [Sherpa-ONNX export](https://k2-fsa.github.io/sherpa/onnx/vad/silero-vad.html). |
| Kotlin Standard Library 2.1.0 | [Kotlin](https://github.com/JetBrains/kotlin), Apache-2.0. |
| Microphone, stop, and back icons | [Material Icons](https://github.com/google/material-design-icons), Google, Apache-2.0. The vector drawables use the icons' path data. |
| SenseVoice Small INT8 | [FunAudioLLM and Alibaba Group](https://huggingface.co/FunAudioLLM/SenseVoiceSmall). [ONNX conversion by the sherpa-onnx project](https://huggingface.co/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17). Model weights are governed by the [FunASR Model Open Source License Agreement](https://github.com/modelscope/FunASR/blob/main/MODEL_LICENSE). |
| Paraformer Small INT8 | [FunASR](https://github.com/modelscope/FunASR) and [ONNX conversion](https://huggingface.co/csukuangfj/sherpa-onnx-paraformer-zh-small-2024-03-09). See the upstream model's terms for this variant. |

The app license is bundled as `assets/LICENSE.txt`. Third-party terms and notices are in `assets/licenses/`.
