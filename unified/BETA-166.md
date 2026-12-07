# 随身输入 beta.166

[English](#english) · [Android 测试 APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.166/suishen-input-test-beta166-arm64.apk) · [Windows 离线听写](../desktop/DICTATION.md)

在雾凇全拼的「试打」里输入 `weinisiwa`，少打最后一个 `n`，点候选「威尼斯湾」。也可以用 `neibuxingnen` 找「内部性能」。候选栏空间有限时点「更多」。随 APK 提供 39,249 条末键补全。生成时保留已有补全，筛掉与其他词完整拼音或更长拼音冲突的项。

## 空词频对照

Rime 1.17.0 两次使用相同的万象组句模型。每组从新的空词频目录开始，每题复位输入状态，观察候选时不点选。按调参集确定生成规则后，再用独立取样复查。

| 少打最后一键 | 样本数 | beta.165 前七 | beta.166 前七 |
| --- | ---: | ---: | ---: |
| 全拼选规则用例 | 500 | 301 | 468 |
| 全拼独立术语 | 900 | 548 | 852 |
| 小鹤双拼独立术语 | 900 | 899 | 899 |

两组共 8,147 次按键回放，首选变化 0 条，既有目标掉出前七 0 条。463 条与新词撞码的旧词简拼和 110 条数学输入样本的前七顺序一致。独立对照包含 240 条 Tatoeba 普通话句子，每条分别输入全码和少一键。 [术语来源](BETA-165.md) · [Tatoeba 数据](https://tatoeba.org/en/downloads)

在 12 GB Redmi Note 12 Turbo 上断网静音复查。4 个此前未进首屏的补全词在新版都能找到，其中 3 个直接显示在候选栏，「回推计算」点「更多」后可见。点选「威尼斯湾」和「贝萨卡尔」均能正确上屏。用全拼先打数字 `2`，再输入 `depingfang`、按空格，两版均得到 `2²`。

beta.165 扩充地名后，输入 `klksh` 时「卡利克斯河」和「喀拉喀什河」同码，「喀拉喀什河」掉出前七。该词的完整拼音是 `kalakashihe`。

## English

In **Practice**, choose Full Pinyin and type `weinisiwa`, one key short of `weinisiwan`. Tap 威尼斯湾. Try `neibuxingnen` for 内部性能. Open **More** to view the full first page. The APK includes 39,249 one-key completions drawn from the bundled statistics, media and place-name glossaries. The build keeps existing completion codes and skips conflicts with other bundled full spellings.

With the same Rime engine and sentence model, 852 of 900 held-out terms reached the top seven with one Full Pinyin key left, up from 548 in beta.165. Xiaohe reached 899 of 900 in each build. Across 8,147 paired input cases, the first candidate differed in zero cases and every previous target hit stayed in the top seven. The top-seven order matched on 463 existing initials and 110 maths cases. Each replay started with empty learning data and checked candidates without selecting them. [Glossary sources](BETA-165.md#english) · [Tatoeba test corpus](https://tatoeba.org/en/downloads)

On a 12 GB Redmi Note 12 Turbo, all four selected completions appeared on the first page in silent offline testing, including three on the compact strip. Tapping 威尼斯湾 and 贝萨卡尔 inserted the expected text. Both builds produced `2²`. A place-name collision from beta.165 persists at `klksh`. The complete spelling of 喀拉喀什河 is `kalakashihe`.

Type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, then press Space to add `²` to a previously entered number. [Windows dictation and learning sync](../desktop/DICTATION.md#english)
