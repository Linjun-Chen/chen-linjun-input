# 第三方组件

随身输入改自同文。整合后的 Android 应用按 GPL-3.0-or-later 提供，开源审阅包的 `LICENSE` 提供 GPL 文本，`LICENSE.MIT` 保留安装桥和语音组件原有的 MIT 声明。

| 组件 | 构建所用来源 |
| --- | --- |
| 同文源码与 ARM64 运行库 | [Trime v3.3.13](https://github.com/osfans/trime/tree/v3.3.13) · [同版 APK](https://github.com/osfans/trime/releases/tag/v3.3.13) |
| 雾凇拼音和 Easy English | [固定版本的雾凇源码与 GPL](https://github.com/iDvel/rime-ice/tree/927e1cf1d3eeb9bf4be85e3f684dba4dd485b6f6) |
| 语音运行时 | [sherpa-onnx 2.0.3](https://github.com/k2-fsa/sherpa-onnx/tree/v2.0.3) · [同版静态链接 AAR](https://github.com/k2-fsa/sherpa-onnx/releases/tag/v2.0.3) |
| SenseVoice Small INT8 模型 | [模型作者与上游模型](https://huggingface.co/FunAudioLLM/SenseVoiceSmall) · [固定版本的 ONNX 转换](https://huggingface.co/csukuangfj/sherpa-onnx-sense-voice-zh-en-ja-ko-yue-2024-07-17/tree/2365baeacb507f821a0c8120fcee3d484dba7a07) · [模型条款](../voice/licenses/FunASR-Model.txt) |
| X-ASR INT8 模型 | [模型与 Apache 2.0 许可说明](MIXED-SPEECH-NOTICE.md) |
| 小鹤双拼编码 | [Rime 双拼方案](https://github.com/rime/rime-double-pinyin) |
| 离线翻译运行时 | [Foxlet Translate v0.5.0 源码及预编译 AAR](https://github.com/yinvoke/foxlet-translate/releases/tag/v0.5.0) · [组件清单](https://github.com/yinvoke/foxlet-translate/tree/v0.5.0) |
| 简体中文与英文翻译模型 | [Mozilla 模型与 MPL-2.0](https://github.com/mozilla/firefox-translations-models) · [构建用模型清单与 SHA-256](translation-models.json) |

构建脚本记录输入与校验值。安装包中的 `assets/licenses/` 附有许可文本、Foxlet 随 AAR 提供的声明及两条翻译模型的来源。语音的运行时、图标和模型说明见 [语音组件声明](../voice/NOTICE.md)。公开构建选用雾凇原版词库和本项目补丁，保持雾凇词库中的来源声明。

私人测试 APK 使用 `prepare.py --profile` 构建，沿用已有雾凇方案和中文扩展表，并在可选 ZIP 提供万象简体 LTS 组句模型。扩展表中筛选了万象、THUOCL 和 CC-CEDICT 的词条，保留 `assets/rime/cn_dicts/expansion-sources.txt`、对应许可和编码说明。构建用词库底包的 SHA-256 固定在 `prepare.py`。设备学习词频由用户另行交换。 [万象数据](https://github.com/amzxyz/rime-wanxiang-data/tree/264df876c77ebafd59949bc5aa9b516f4a66543b) · [LTS 模型](ENHANCEMENT-NOTICE.md) · [THUOCL](https://github.com/thunlp/THUOCL/tree/a30ce79d895d01ab5132a5c74c29703ff7efb4cc) · [CC-CEDICT](https://www.mdbg.net/chinese/dictionary?page=cc-cedict)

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
