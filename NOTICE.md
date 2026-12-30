# 来源与许可 · Sources and licenses

[首页](README.md) · [English](README.en.md) · [构建](downloads/build.md) · [Build](downloads/build.en.md)

陈林君输入法由「随身输入」更名而来。安装标识、部分文件名和源码标识保留旧称，方便原地更新。下面列出各部分的来源。再分发时请保留相应声明和许可。

Chen Linjun Input was previously called Suishen Input. Package identifiers, some filenames and source identifiers remain for upgrade compatibility. Keep the relevant notices and license texts when redistributing.

## 代码 · Code

- 安卓键盘基于 [Trime / 同文](https://github.com/osfans/trime) 和 [Rime](https://rime.im/)。本项目修改了界面、候选排序、长短听写、词典、同步和安装引导等功能。The Android app builds on Trime and Rime, with changes to the UI, candidate ranking, dictation, dictionaries, sync and setup. See [GPL-3.0](LICENSE), [upstream authors](android/AUTHORS) and [library credits](android/app/licenses/libraries).
- 按文件头和各目录的许可识别例外。See individual SPDX headers. The Python helpers under [tools](tools) use [MIT](LICENSE.MIT). Some icons use [Lucide](downloads/LUCIDE.txt).
- [对应版本的原生源码](downloads/native-sources.json)与安卓源码在[发布页](https://github.com/Linjun-Chen/chen-linjun-input/releases/latest)。For the matching sources download `chen-linjun-input-android-source.zip` and `chen-linjun-input-native-sources.tar.gz` from the same release. The native archive includes pinned Trime submodules and Foxlet. For Foxlet and covered source, see the [source offer](android/app/src/main/assets/licenses/foxlet/SOURCE.txt) and [translation notices](android/app/src/main/assets/licenses/mozilla-translations).

## 词典与语料 · Dictionaries and data

- [雾凇拼音 / Rime Ice](android/app/src/main/assets/licenses/rime-ice/SOURCE.txt) · [补充词表 / supplementary dictionaries](android/app/src/main/assets/licenses/suishen-dictionary/index.json) · [其他声明 / additional notices](android/app/src/main/assets/licenses).
- 街道索引包含 © OpenStreetMap contributors 的数据。Derived street indexes use [OpenStreetMap](https://www.openstreetmap.org/copyright) under [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/). See [data selection](android/app/src/main/assets/licenses/roads456.txt), [encoding](android/app/src/main/assets/licenses/roads469.txt) and the [readable lookup tables](android/app/src/main/assets/rime/lua).
- [品牌和地名 / names and places](android/app/src/main/assets/licenses/world-names/README.md) include data © GeoNames contributors under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), Natural Earth, OurAirports, Wikidata and other sources. Changes include filtering, merging aliases, transliteration and ranking.
- 中文简拼搭配统计来源包括 [Tatoeba](https://tatoeba.org/) 贡献者。Mandarin conversation statistics use filtered, normalized Tatoeba contributions under [CC BY 2.0 FR](https://creativecommons.org/licenses/by/2.0/fr/). [处理方式 / changes](android/app/src/main/assets/licenses/conversation-465.txt) · [作者和原句 / author credits](android/app/src/main/assets/licenses/conversation-credits.tsv).

## 语音与模型 · Speech and models

- [语音运行库与模型声明 / speech notices](android/app/src/main/assets/licenses/speech) include Sherpa-ONNX, ONNX Runtime, Silero and the [FunASR model terms](voice/licenses/FunASR-Model.txt) for [SenseVoice](voice/licenses/SenseVoice-model.txt) from the FunAudioLLM team. Preserve model names, sources, authors and license files.
- [各增强包](downloads/packs.md)和完整安装包内的模型各有自己的条款。打开 ZIP 中的 `notices/` 可查看来源、作者、修改说明和适用许可。Each [offline pack](downloads/packs.en.md), including those in the full installer, carries separate notices and applicable terms. [File and notice index](downloads/packs-v1.json).
