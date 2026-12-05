# 随身输入 1.0.0-beta.83

[English](#english) · [私人下载与校验](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.83)

1. 手机打开 APK，已有同签名试用版就点「更新」。
2. 首次安装时，在首页点「启用随身输入」，打开系统开关，再选择随身输入。

## 现在打平方

先输入 `2`，回到拼音键面。全拼打「得平方」的拼音 `depingfang`，小鹤打 `depkfh`，按空格得到 `2²`。「123」页也可以直接点 `²`、`³` 和 `√`。负次方和下标有各自的拼音捷径。装好离线语音包后，长按空格口述「二的平方等于四」，先看原稿，再点「整理」。数字有歧义时会给出建议，确认后再替换。 [次方、下标和口述示例](BETA-81.md)

## Windows 听写和 Drive

在独立的 Windows 听写窗口就绪后，支持的编辑框里按 **Ctrl+Alt+R** 开始或停止录音。核对原稿，点「整理」，再按 **Ctrl+Alt+D** 插入。其他编辑框可以用「复制」。本轮用固定的静音 PCM 验证了恢复原稿、插入 `2²`、跨进程插入及撤销。实体麦克风仍待实测。 [Windows 下载与设置](../desktop/DICTATION.md)

手机和电脑各自运行本地听写。Drive 用专用目录交换中英文词频快照。Windows 从测试目录回读四份文件，导入两份模拟手机词频，再运行时跳过相同内容。无 Google 账号的测试机继续使用 USB。手机登录后的息屏自动同步仍待实测。 [词频交换设置](README.md#有-google-账号时试用-drive-自动同步)

## 英文输入对照

补进 36,839 对英文纠错，重排了 66 个较长前缀。在「工具 → 输入模式 → 英文联想」打 `seperate`，按空格提交 `separate`。打 `analys`，首选是 `analysis`。省略撇号输入 `youre` 时，保留 `you're` 的首选。在同一台 Redmi Note 12 Turbo 上，两轮均从空白词频开始。固定 33 条触屏输入由 27 条正确增至 32 条。两轮都通过 `2²` 和 `2⁻¹²` 的拼音回归。`definately` 仍是旧词库里的完整词，需要手动纠正。 [生成规则、来源和许可](ENGLISH-CONTINUATION.md)

固定 12,829 条输入用同一 Rime 引擎和语法模型回放，每条使用新会话。沿用上轮的 4,667 条都复现了上一版的候选与排名。封包时剔除了与原有无撇号编码冲突的两条纠错，最终签名包复测了受影响的固定输入和 13 条额外用例。从新规则抽取的 1,600 条输入，首选从 4 增至 1,600，其中 1,600 条仍可从前三选择原拼写。1,400 条完整词控制组的首选由 1,393 到 1,393。

| 错拼测试组 | beta.82 首选 | beta.83 首选 | 前三命中 |
| --- | ---: | ---: | ---: |
| Birkbeck，错拼见于导入来源 | 226/1,600 | 1,256/1,600 | 240 → 1,261 |
| Birkbeck，错拼未见于导入来源 | 48/1,600 | 48/1,600 | 56 → 56 |
| Aspell，错拼见于导入来源 | 14/131 | 101/131 | 15 → 101 |
| Aspell，错拼未见于导入来源 | 4/153 | 4/153 | 5 → 5 |

前缀留出组按句中实际出现的前缀和目标词计数。受调整的前缀从 386/2,529 到 1,586/2,529 个配对命中首选。其他前缀的首选由 327/1,400 到 327/1,400。整批回放中，原有目标移出首选、前三、前七的样本分别有 61、0、0 条。 [独立错拼样本来源](https://titan.dcs.bbk.ac.uk/~roger/corpora.html)

## English

Open the APK and choose **Update** if you are using the matching test build. On a first install, tap **Enable Suishen Input**, turn it on in Android settings, and select it as your keyboard.

Enter `2`, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space for `2²`. You can also tap powers and roots under **123**. Hold Space to dictate, review the original draft, then choose **Format**. Review uncertain formula suggestions before applying them. [More math shortcuts](BETA-81.md#english)

The Windows preview can record with **Ctrl+Alt+R** and insert the reviewed draft into supported native editors with **Ctrl+Alt+D**. It can also copy text. This round verified the recording path with silent PCM, restored the original, inserted formulas and checked undo. Drive readback imported two synthetic mobile learning snapshots once. A physical Windows microphone and screen-off sync on an Android phone signed in to Drive still need testing. [Windows and Drive setup](../desktop/DICTATION.md#english)

Beta.83 adds 36,839 spelling pairs and reorders 66 prefixes. In **Tools → Input mode → English suggestions**, `seperate` commits as `separate`, and `analys` offers `analysis` first. The existing `youre` shortcut still offers `you're` first. The same handset improved from 27 to 32 of 33 fixed text inputs with empty learning data at the start of each run. Both math shortcuts passed. In 12,829 fresh Rime lookups, 4,667 repeated beta.82 inputs reproduced their baseline options and ranks. The spelling score improved chiefly for keys present in the source list. Across all groups, 61 previously first-ranked targets moved down, and 0 previously top-three and 0 previously top-seven targets moved outside those ranks. `definately` is still an inherited exact spelling in the dictionary. [Word sources and reproduction](ENGLISH-CONTINUATION.md#english)
