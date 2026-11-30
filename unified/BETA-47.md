# beta.47 隔离测试版

简体中文 · [English](#english)

beta.47 补充 1,018 个地点、动植物、医学、化学词和经复核的短语与术语。全拼和小鹤双拼均可查找这些词。完整编码命中时，系统保持当前首选。少见词可能排在第三个自动组句、半截词或第七个长词补全之前。

1. 用 ARM64 测试 APK 更新同签名的「随身输入（测试版）」，打开应用后等待词库就绪。
2. 在「试打」输入 `xiangshansenlingongyuan` 或 `xlujsflbgsyr`，查找「象山森林公园」。点候选即可上屏，横栏显示不全时可展开「更多」。
3. 输入 `zhongshangongyuan` 或 `vsujgsyr`，展开「更多」查找「钟山公园」。「中山公园」和「忠山公园」仍在前面。
4. 输入 `jingshenyulan` 找「景深预览」，或输入 `gongnengcigongzhenchengxiang` 找「功能磁共振成像」。

### 对照与复算

以 beta.46 为基线。两版使用同一套按键、空白词频和语法模型。每题从空白输入开始。分别记录引擎前七、手机候选条是否可见、点选是否正确。控制用例涵盖截短拼写、显式音节分隔、复姓、多音字、数字同音和中英缩写。 [候选回归](tests/keyboard-b47-focus.json) · [边界回归](tests/keyboard-b47-unusual.json)

普通构建使用仓库中的词表。复算时准备 beta.46 的 ARM64 测试 APK、固定的万象输入文件，并把清单的 `exclusions` 对象保存为独立 JSON。话题文件包括 `diming.dict.yaml`、`yixue.dict.yaml`、`huaxue.dict.yaml` 和 `wuzhong.dict.yaml`。 [来源和校验](dictionaries/exact-words.json)

```sh
python unified/build_exact_dictionary.py --extend-existing --batch beta47 --prior-apk PATH_TO_BETA46_APK --wanxiang-base PATH_TO_JICHU --topics PATH_TO_TOPICS --reviewed unified/dictionaries/reviewed_exact_words_b47.txt --exclusions PATH_TO_EXCLUSIONS_JSON --output OUTPUT_DIR
```

## English

Beta.47 adds 1,018 landmarks, species, medical and chemical terms, and reviewed phrases and terms. Type the full code in Full Pinyin or Xiaohe. The first candidate stays in place. A rare exact match can appear before a third generated sentence, a partial candidate, or the seventh long completion.

1. Update the ARM64 QA app with an APK signed by the same key. Open the app and wait for the dictionary.
2. In **Practice**, type `xiangshansenlingongyuan` or `xlujsflbgsyr` and tap 象山森林公园. If it is outside the visible strip, open **More**.
3. Type `zhongshangongyuan` or `vsujgsyr` and open **More** to find 钟山公园. 中山公园 and 忠山公园 stay ahead of it.
4. Type `jingshenyulan` for 景深预览 or `gongnengcigongzhenchengxiang` for 功能磁共振成像.

Compare with beta.46 using the same inputs, empty learning, and the same grammar model. Start each case with an empty composition. Measure top-seven engine ranks, visible suggestions and successful taps separately. Use the checked-in tables for a normal build. The command above regenerates them from the verified beta.46 APK, the pinned Wanxiang snapshots, and an exclusions JSON copied from the manifest. [Candidate cases](tests/keyboard-b47-focus.json) · [Boundary cases](tests/keyboard-b47-unusual.json) · [Source checksums](dictionaries/exact-words.json)
