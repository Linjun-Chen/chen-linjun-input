# beta.46 隔离测试版

简体中文 · [English](#english)

beta.46 改善长句里的同音分词，新增 948 个完整编码词条和 21 条可复用的组句短语。完整编码扩词适用于雾凇全拼和小鹤双拼。

1. 用 ARM64 测试 APK 覆盖同签名的「随身输入（测试版）」。打开应用并等待词库就绪。
2. 在「试打」输入 `huoyidaojiutongzhicangkuderen`，找「货一到就通知仓库的人」。再试 `tashuohuaxianglaiyizhenjianxie`，找「他说话向来一针见血」。
3. 输入新增词的完整拼音，例如 `tongbujiekou` 查找「同步接口」。如果前面已有简拼、空格或手动音节分隔，清空后重新输入完整编码。

### 自测与复算

比较 beta.45 和 beta.46 时，两边使用相同按键、空白词频、同一语法模型，每题开始前重置输入。长句题包括「每一批货」和「没一批货」等多种合理读法。词库题分别核对完整编码、截短编码和手动音节分隔的结果。 [长句题](tests/keyboard-b46-holdout.json) · [词库题](tests/keyboard-b46-catalog.json)

普通构建读取仓库中的词表。复算词表使用 beta.45 的已验证 APK、来源清单指定的万象快照和 `exclusions` 对象。将该对象保存成独立 JSON，再运行以下命令。 [校验值和来源](dictionaries/exact-words.json)

```sh
python unified/build_exact_dictionary.py --extend-existing --prior-apk PATH_TO_BETA45_APK --wanxiang-base PATH_TO_JICHU --topics PATH_TO_TOPICS --reviewed unified/dictionaries/reviewed_exact_words_b46.txt --exclusions PATH_TO_EXCLUSIONS_JSON --output OUTPUT_DIR
```

「钟山公园」与「中山公园」同音。扩词草案在两种编码下都将它放在第八位，本版暂缓收录，保留现有首屏的顺序。

Git 在 Windows 开启 `core.autocrlf=true` 时也会保留词库、英文候选表、内置测试素材和打包许可证的原始字节。不同系统可直接按构建指南准备同一份输入数据。

## English

The isolated beta.46 preview adds 948 exact-code word forms and 21 reusable phrases for sentence composition in Full Pinyin and Xiaohe.

1. Install the ARM64 QA APK over the previous QA build signed with the same key. Open the app and wait until the keyboard is ready.
2. In the practice box, type `huoyidaojiutongzhicangkuderen` and look for 货一到就通知仓库的人. Type `tashuohuaxianglaiyizhenjianxie` and look for 他说话向来一针见血.
3. Type the complete code for a new word. Try `tongbujiekou` for 同步接口. Clear the composition first if it includes a space or a manually entered syllable separator.

Compare beta.45 and beta.46 with the same keystrokes, empty learning data and the same grammar file. Reset the composition before every item. The fixtures cover alternate readings, new words, prefixes and explicit syllable boundaries. Use the command above with the beta.45 APK and the pinned source files to regenerate the tables. [Sentence cases](tests/keyboard-b46-holdout.json) · [Vocabulary cases](tests/keyboard-b46-catalog.json) · [Source checksums](dictionaries/exact-words.json)

Git preserves the checked-in bytes of dictionaries, English candidate tables, bundled test data and packaged notices, including Windows checkouts with `core.autocrlf=true`. Use the build guide to prepare the same inputs on each system.
