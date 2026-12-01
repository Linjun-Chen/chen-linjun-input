# 随身输入 beta.52

[English](#english) · [安装与构建](BUILD.md) · [词库来源](dictionaries/SOURCES.md)

新增 4,992 个街道、镇和乡的完整编码，完整编码扩展表累计 10,883 个词面。地名来自 2023 年行政区划快照。新增条目按完整拼写查找，整句和简拼仍使用原有引擎。 [快照校验与许可](dictionaries/SOURCES.md)

「津河镇」用全拼排第八，暂留待后续同音地名测试。 [暂缓名单](dictionaries/exact-exclusions-b52.json)

## 试打

在隔离测试包的「试打」输入下表的按键。分别切换雾凇全拼与小鹤双拼，点选目标词并核对上屏文字。复现对照时，两版使用同样的设置、语法模型和空白学习库。

| 目标 | 全拼 | 小鹤双拼 |
| --- | --- | --- |
| 安定门街道 | `andingmenjiedao` | `andkmfjpdc` |
| 春熙路街道 | `chunxilujiedao` | `iyxilujpdc` |
| 宝库乡 | `baokuxiang` | `bckuxl` |

## 复算词库

下载固定版本的 `streets.csv`，用 beta.51 隔离 APK 复算。脚本会校验快照 SHA-256。构建 APK 时直接使用仓库内已生成的表。

```sh
python unified/build_exact_dictionary.py --extend-existing --batch beta52 --prior-apk BETA51_APK --townships streets.csv --exclusions unified/dictionaries/exact-exclusions-b52.json --output build/beta52-exact
```

[固定 streets.csv 下载](https://raw.githubusercontent.com/modood/Administrative-divisions-of-China/c49d495b40ac73eb1a66f6eeae5f8fd10696f035/dist/streets.csv) · [校验清单](dictionaries/exact-words.json)

## English

Beta.52 adds complete Full Pinyin and Xiaohe codes for 4,992 subdistricts, towns, and townships, bringing the complete-code extension to 10,883 entries. The names come from the 2023 snapshot. Type the keys in the table above in **Practice**, then tap the target and check the committed text. For an A/B replay, use the same settings and grammar model on both builds and start each case with empty learning data.

To regenerate the dictionaries, download the pinned `streets.csv` above and run the command with the isolated beta.51 APK. The generator verifies the source checksum. The standard build uses the checked-in tables. Jinhezhen (津河镇) was held because it was eighth in Full Pinyin. [Build and install](BUILD.md) · [Dictionary sources](dictionaries/SOURCES.md)
