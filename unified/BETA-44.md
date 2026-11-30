# beta.44 隔离测试版

简体中文 · [English](#english)

1. 打开同签名的 ARM64 测试 APK 并点「更新」。打开随身输入，在「高级」点「部署词库」。首次安装见[启用键盘的两步说明](../README.md#两步开始打字)。
2. 开启万象组句和「打字 → 更多整句候选」。已导入的模型可以继续用。 [万象组句安装说明](../README.md#按需下载增强包)
3. 打开「试打」，选择雾凇全拼或小鹤双拼。输入下表的编码，再按空格提交首选，或点选想要的整句。

| 想输入 | 雾凇全拼 | 小鹤双拼 |
| --- | --- | --- |
| 每一批药都留样 | `meiyipiyaodouliuyang` | `mwyipiycdzlqyh` |
| 每一根线都贴标签 | `meiyigenxiandoutiebiaoqian` | `mwyigfxmdztpbnqm` |
| 每一批货都称重 | `meiyipihuodouchengzhong` | `mwyipihodzigvs` |

「药都留样」原来容易被切成「要／逗留／养」。新增「都留样」「每批药」等 22 个可复用短语，帮助组句保留词的边界。「每一批货都称重」在小鹤双拼中可以从候选点选。

另补入 49 个日常短语、技术术语和地名，例如「别忘了拿」「数据解密」「南安普顿」。每条都检查完整的全拼和小鹤编码，也检查截短输入下原首选能否继续找到。 [词库来源、许可和校验值](dictionaries/SOURCES.md) · [新增词和前缀题](tests/keyboard-b44-reviewed-vocabulary.json)

对比 beta.43 时，在两个版本都使用相同的万象模型、设置和空白词频。回归题也覆盖「逗留」「城中」的正常用法。 [224 条分词和整句题](tests/keyboard-b44-sentence-segmentation.json) · [构建说明](BUILD.md) · [上一版](BETA-43.md)

## English

1. Open the ARM64 preview APK signed with the same key and tap **Update**. Open **Advanced** in Suishen Input and deploy the dictionary. For a first install, follow the [two setup steps](../README.en.md#start-typing-in-two-steps).
2. Enable the Wanxiang sentence model and **More sentence choices** under **Typing**. You can use a model you already imported. [Offline pack instructions](../README.en.md#add-offline-packs)
3. Open **Practice** and select Rime Ice (Full Pinyin) or Xiaohe. Type the keys from the table, press Space to commit the first choice, or tap the sentence you want.

The old build could split 药都留样 into 要／逗留／养. The 22 new phrases include 都留样 and 每批药 to help the sentence model find the intended word boundaries. In Xiaohe, tap the candidate to enter 每一批货都称重.

The dictionary also adds 49 everyday phrases, technical terms and place names, including 别忘了拿, 数据解密 and 南安普顿. Checks cover complete spellings in both input schemes and confirm that the previous first choice stays available when entering shorter prefixes. [Dictionary sources, licenses and checksums](dictionaries/SOURCES.md) · [New words and prefix cases](tests/keyboard-b44-reviewed-vocabulary.json)

Use the same Wanxiang model and settings and start with empty learning data in each build. The suite also checks ordinary uses of 逗留 and 城中. [224 segmentation and sentence cases](tests/keyboard-b44-sentence-segmentation.json) · [Build instructions](BUILD.md) · [Previous preview](BETA-43.md#english)
