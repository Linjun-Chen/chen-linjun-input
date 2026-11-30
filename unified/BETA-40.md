# beta.40 隔离测试版

简体中文 · [English](#english)

安装包净增 23,500 个中文词。地名 7,800 个、医学词 3,500 个、药名 3,000 个、化学词 4,200 个、物种名 5,000 个。全拼和小鹤双拼共用词表。 [来源、净增量和许可](dictionaries/SOURCES.md)

1. 用同签名的 ARM64 测试 APK 覆盖更新。进入「高级 → 部署词库」，等到显示部署成功。 [构建和校验](BUILD.md)
2. 在「试打」选择雾凇全拼，输入 `jiaweixiaoyaokoufuye`，找「加味逍遥口服液」。
3. 切换到小鹤双拼，输入 `aouapuqbffsjpm`，找「奥沙普秦分散片」。横条放不下时，点「更多候选」。
4. 切回雾凇全拼，输入 `nmsts`，在「更多候选」里选「你们是同事」。

药名表中完全同音、只差一个汉字的词面先筛出来。可核对的用字及出处记录在词库清单，未核实的先留待复核。 [词库清单](dictionaries/topics.json)

测试固定 Rime 引擎和语法模型，使用空白词频比较 beta.39 与 beta.40。400 条检索题来自本批候选表，前七命中从 74 题升至 375 题。上一轮独立冻结的 312 条词库题，前七命中从 219 题升至 260 题。 [400 条样例](tests/keyboard-b40-topic-lookup.json)

## English

This APK adds 23,500 Chinese entries. It includes 7,800 places, 3,500 medical terms, 3,000 drug names, 4,200 chemistry terms, and 5,000 species names. Full Pinyin and Xiaohe Double Pinyin use the same entries. [Dictionary sources, counts, and licenses](dictionaries/SOURCES.md)

1. Update with the ARM64 preview APK signed by the same key. Open **Advanced**, deploy the dictionary, and wait for the success message. [Build and verification steps](BUILD.md)
2. Open **Practice** and choose **Full Pinyin**. Type `jiaweixiaoyaokoufuye` and look for 加味逍遥口服液.
3. Switch to **Xiaohe Double Pinyin**. Type `aouapuqbffsjpm` and look for 奥沙普秦分散片. Tap **More candidates** if the candidate strip is full.
4. Switch back to **Full Pinyin**, type `nmsts`, and choose 你们是同事 under **More candidates**.

The medicine table flags entries that share the same full Pinyin and differ by one character. The manifest records verified spellings and their sources. Entries awaiting review stay out of this batch. [Dictionary manifest](dictionaries/topics.json)

The test compares beta.39 and beta.40 with the same Rime engine, grammar model, and empty learning data. Top-seven matches rose from 74 to 375 among the 400 cases from the proposed vocabulary tables. On a separate, previously frozen 312-case vocabulary suite, top-seven matches rose from 219 to 260. [400 lookup samples](tests/keyboard-b40-topic-lookup.json)
