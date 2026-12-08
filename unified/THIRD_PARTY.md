# 第三方组件

随身输入改自同文。整合后的 Android 应用按 GPL-3.0-or-later 提供，开源审阅包的 `LICENSE` 提供 GPL 文本，`LICENSE.MIT` 保留安装桥和语音组件原有的 MIT 声明。

| 组件 | 构建所用来源 |
| --- | --- |
| 同文源码与 ARM64 运行库 | [Trime v3.3.13](https://github.com/osfans/trime/tree/v3.3.13) · [同版 APK](https://github.com/osfans/trime/releases/tag/v3.3.13) |
| 雾凇拼音和 Easy English | [固定版本的雾凇源码与 GPL](https://github.com/iDvel/rime-ice/tree/927e1cf1d3eeb9bf4be85e3f684dba4dd485b6f6) |
| 英文补全、拼写纠错与基础下一词表 | [Tatoeba 英文 CC0 导出](https://downloads.tatoeba.org/exports/per_language/eng/) · [快照和生成表的 SHA-256](keyboard/english_model.json)。少量常用会话搭配由项目编写，同样按 CC0 提供 |
| 补充英文纠错与前缀排序 | 从固定的 [crate-ci/typos 校对表](https://github.com/crate-ci/typos/blob/60a2afeaf487a76eaa8b72f1dae230838b6cd720/crates/typos-dict/assets/words.csv) 筛选拼写对，按 [MIT](TYPOS-MIT.txt) 提供。检索排序使用完整 Tatoeba 英文导出的训练分组。 [构建输入及校验](keyboard/english_model.json) |
| 扩展英文下一词表 | 基于 Tatoeba 贡献者的完整英文导出统计，按 CC BY 2.0 FR 与 CC0 分发。 [来源、处理方式及许可](ENGLISH-CONTINUATION.md) · [快照和生成表的 SHA-256](keyboard/english_continuation.json) |
| 英文上下文联想增强包与 Android 运行库 | DistilGPT2 的固定 INT8 转换按 Apache 2.0 分发。ONNX Runtime Android 1.23.2 按 MIT 分发。 [模型和索引来源](ENGLISH-NEXT-NOTICE.md) · [运行库许可](ONNXRUNTIME-LICENSE.txt) · [传递依赖许可](ONNXRUNTIME-THIRD-PARTY.txt) |
| 英文纠错中的有效拼写核验 | Alan Beale 和 ENABLE 贡献者发布到公有领域的 `WORD.LST`，来自 [固定版本 ENABLE2K 源包](https://github.com/en-wl/wordlist/blob/cbd0e208d5ac3786e221166f95e805efaeb2316f/other/enable2k.zip)。压缩包内的 `README` 记录来源与声明 |
| 语音运行时 | [sherpa-onnx 2.0.3](https://github.com/k2-fsa/sherpa-onnx/tree/v2.0.3) · [同版静态链接 AAR](https://github.com/k2-fsa/sherpa-onnx/releases/tag/v2.0.3) |
| SenseVoice Small INT8 模型 | [模型作者与上游模型](https://huggingface.co/FunAudioLLM/SenseVoiceSmall) · [固定版本的 ONNX 转换](https://huggingface.co/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17/tree/2365baeacb507f821a0c8120fcee3d484dba7a07) · [模型条款](../voice/licenses/FunASR-Model.txt) |
| Silero 语音活动检测模型 | [Silero Team](https://github.com/snakers4/silero-vad) · [MIT](../voice/licenses/Silero-MIT.txt) |
| X-ASR INT8 模型 | [模型与 Apache 2.0 许可说明](MIXED-SPEECH-NOTICE.md) |
| Parakeet v2 INT8 英语听写模型 | [原始模型、固定转换版本及 CC BY 4.0 许可](PRECISION-ENGLISH-NOTICE.md) |
| 小鹤双拼编码 | [Rime 双拼方案](https://github.com/rime/rime-double-pinyin) |
| 万象简体 LTS 组句模型 | [原始模型、固定校验值与 CC BY 4.0](ENHANCEMENT-NOTICE.md) |
| 离线翻译运行时 | [Foxlet Translate v0.5.0 源码及预编译 AAR](https://github.com/yinvoke/foxlet-translate/releases/tag/v0.5.0) · [组件清单](https://github.com/yinvoke/foxlet-translate/tree/v0.5.0) |
| 简体中文与英文翻译模型 | [Mozilla 模型与 MPL-2.0](https://github.com/mozilla/firefox-translations-models) · [构建用模型清单与 SHA-256](translation-models.json) |

构建脚本记录输入与校验值。安装包中的 `assets/licenses/` 附有许可文本、Foxlet 随 AAR 提供的声明及两条翻译模型的来源。语音的运行时、图标和模型说明见 [语音组件声明](../voice/NOTICE.md)。默认构建使用固定版本的雾凇词库，并加入清华 THUOCL、万象、CC-CEDICT、言泉和妙笔词典的独立扩展表。扩展表分别按各自条款分发，随包的 `assets/licenses/suishen-dictionary/` 提供来源、处理说明、校验值和许可信息。 [扩展词库声明](dictionaries/SOURCES.md)

`prepare.py --profile` 支持另行提供经校验的底包，保留包内词表来源和编码说明。底包所用 SHA-256 固定在 `prepare.py`。设备学习词频由用户另行交换。

诊断使用 ASCEND、FLEURS 和 LibriSpeech 的公开录音，附有原始标识、转换方式及使用条款。 [录音声明](res-selftest/voice-audio-v1/NOTICE.md)

## 同文依赖的对应版本

构建从上游同版 APK 取 ARM64 本地库，原生代码及其依赖可从固定版本的同文源码和子模块取得。获取完整工程时，可检出 `v3.3.13` 后运行 `git submodule update --init --recursive`。发布二进制时应连同对应源码、构建脚本和第三方版权声明提供。 [Trime 子模块清单](https://github.com/osfans/trime/blob/v3.3.13/.gitmodules)

| 组件 | 对应源码 |
| --- | --- |
| librime | [56737cd](https://github.com/rime/librime/tree/56737cd29a4d393a104a2098ece3697aa2810465) |
| librime-lua | [6da5d6c](https://github.com/hchunhui/librime-lua/tree/6da5d6cedb853380ed1b5b9b6979cb1a9c028353) · [第三方依赖](https://github.com/hchunhui/librime-lua/tree/9e5bb71db1544913f8005dadc3df8439c00d08b7) |
| librime-octagram | [bd12863](https://github.com/lotem/librime-octagram/tree/bd12863f45fbbd5c7db06d5ec8be8987b10253bf) |
| librime-predict | [67c2881](https://github.com/rime/librime-predict/tree/67c2881914a0242fc14ec7d6877782771b75800c) |
| Snappy | [9c28114](https://github.com/google/snappy/tree/9c28114a38866f6deeaa826db918293bc28ae410) |
| Rime 预设与基础词库 | [Prelude](https://github.com/rime/rime-prelude/tree/3803f09458072e03b9ed396692ce7e1d35c88c95) · [朙月拼音](https://github.com/rime/rime-luna-pinyin/tree/46acf03142c12b5aeed7002675046bf7255eed35) · [笔画](https://github.com/rime/rime-stroke/tree/7c9874c6b2e0b94947653e9a7de6f99623ff27e4) · [八股文](https://github.com/rime/rime-essay/tree/0766c929ec3e578c2c80861e988decd3703a1c3d) |
