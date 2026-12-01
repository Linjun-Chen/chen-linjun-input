# beta.58 键盘稳定性 / Keyboard stability

[English](#english) · [构建与回归](BUILD.md) · [两字词及编码示例](BETA-57.md)

## 中文

在隔离测试手机打开 `suishen-input-test-beta58-arm64.apk`，按系统提示完成覆盖安装。首次安装时打开随身输入，点「启用随身输入」，再从系统键盘列表选中它。覆盖更新会保留同一应用的离线增强包。收录的两字人名和古地名可直接在「试打」输入完整编码查看。 [编码示例](BETA-57.md)

旧版的中英文切换提示消失时会读取 Rime 会话。这次读取曾与启动、方案切换并发，导致两次原生崩溃。现在提示刷新也在 Rime 引擎线程执行。引擎停止、会话重启或候选更新时，过期的提示刷新会跳过。

自测时固定设备、词库、万象模型和设置。逐题从空白学习状态开始，输入后核对原隔离状态恢复。对照自己的旧版。遇到同词在全拼和小鹤表现不同，保留两种键序、候选位置和模糊音设置，逐项改动再回放。

新增的 2,000 个独立测试词提供 4,000 条输入。测试清单记录冻结的键序、类别、快照来源和 SHA-256。这批词仅用于回归。 [完整拼音和小鹤题库](tests/keyboard-b58-holdout.json) · [读音、编码和来源明细](tests/keyboard-b58-holdout.tsv) · [两字词和少键对照](tests/keyboard-b58-short-codes.json)

签名包在 Windows 上回放这批题库，4,000 条全拼和小鹤编码里，3,686 条命中首选，3,988 条进前七，全部进前二十。剩下 12 条的目标均已收录，可以用同一键序继续检查同音、模糊音和候选排序。另有 13 个通过审校的人名和古地名已加入安装包，共 26 条完整编码进入前七。 [新增词编码](BETA-57.md)

测试数据从 CC-CEDICT 提取简体词目和去调拼音，与雾凇字表和万象基础表校对。清华词表提供类别和选样频次。JSON 和 TSV 改编数据采用 CC BY-SA 4.0，原始许可随清单的来源字段列出。 [词库来源](dictionaries/SOURCES.md) · [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/)

1. 打开「键盘 → 输入方案」。从冷启动切小鹤，再切回全拼，然后再切小鹤。核对弹窗关闭、设置已保存、试打采用刚选的方案。
2. 两种方案都在「试打」点一次中英文切换，马上打 `teh`，检查直输结果。切回中文，分别试全拼 `nihao` 和小鹤 `nihc`，点空格确认「你好」。再等切换提示消失后重做一遍。
3. 在小鹤输入 `grlu` 和在全拼输入 `guanlu`。从候选栏或展开的第一页点选「管辂」，核对上屏。同样用 `yuji` 检查「虞集」和原首选「预计」。
4. 语音回归使用隔离应用里的离线 PCM 自检，对照原稿、整理结果和数字等事实字段。实麦和扬声器路线有各自的验收范围。

## English

Open `suishen-input-test-beta58-arm64.apk` on the isolated test phone and follow Android’s update prompt. For a first install, open Suishen Input, tap **Enable Suishen Input**, and select it in Android’s keyboard list. An in-place update keeps the offline packs for the same app. Enter a complete code in **Practice** to find the reviewed two-character names and historical places. [Code examples](BETA-57.md#english)

The older keyboard read the Rime session when the language hint expired. That read could overlap startup or a scheme change and caused two native crashes. The update refreshes the hint on the Rime engine thread. Shutdown, a restarted session, or updated candidates can invalidate a pending refresh.

Use the same device, dictionary, Wanxiang model, and settings when comparing builds. Start each trial with empty learning data and verify that the original QA state was restored. If a word ranks differently across the two schemes, keep both input codes, candidate ranks, and fuzzy Pinyin settings. Change one setting per replay.

The 2,000 held-out words provide 4,000 input cases. The fixture records keystrokes, categories, pinned sources, and SHA-256 checksums. These test words are used for regression runs. [Full Pinyin and Xiaohe cases](tests/keyboard-b58-holdout.json) · [Readings, codes, and sources](tests/keyboard-b58-holdout.tsv) · [Short and partial code checks](tests/keyboard-b58-short-codes.json)

In the Windows replay of the signed profile, 3,686 of the 4,000 cases ranked first, 3,988 reached the first seven, and all reached the first twenty. The targets of the remaining 12 cases are already in the dictionary. Their inputs can be used to investigate homophones, fuzzy spellings, and ranking. The APK also adds 13 reviewed personal and historical place names. All 26 of their complete input codes reach the first seven. [Codes for the new entries](BETA-57.md#english)

The test data adapts Simplified Chinese forms and untoned readings from CC-CEDICT, checked against Rime Ice and Wanxiang. THUOCL supplies categories and selection frequencies. The JSON and TSV adaptations use CC BY-SA 4.0. The fixture's source entries identify each upstream license. [Dictionary sources](dictionaries/SOURCES.md) · [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/)

1. Under **Keyboard → Input schemes**, open the keyboard from a cold start, switch to Xiaohe, return to Full Pinyin, then switch to Xiaohe again. Check that the picker closes, the scheme is saved, and **Practice** uses it.
2. For each scheme, toggle the language key and immediately type `teh` in **Practice**. Verify the literal output. Switch back and type `nihao` in Full Pinyin or `nihc` in Xiaohe, then press space to commit 你好. Repeat after waiting for the switch hint to disappear.
3. Type `grlu` in Xiaohe or `guanlu` in Full Pinyin. Tap 管辂 in the candidate bar or on the first expanded page. Also check 虞集 and the original first choice 预计 with `yuji`.
4. Use the isolated app’s offline PCM self-test to compare raw transcripts, formatting, and retained details such as numbers. Check the microphone and speaker paths in their own trials.

## 安装包校验 / APK checksum

- `suishen-input-test-beta58-arm64.apk`
- SHA-256 `e56f5eb102848ab66dcfbd488e144683d0ba8fe0de855252cb37fa0eca73782e`
