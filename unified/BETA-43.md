# beta.43 隔离测试版

简体中文 · [English](#english)

1. 打开同签名的 ARM64 测试 APK，点「更新」。打开随身输入，在「高级 → 部署词库」部署。首次安装见[启用键盘的两步说明](../README.md#两步开始打字)。
2. 启用万象组句，在「打字」打开「更多整句候选」。已导入的模型可继续用。 [万象组句安装说明](../README.md#按需下载增强包)
3. 打开「试打」。用下表输入拼音，再点选所需的整句。若候选栏空间有限，点「更多」。

| 想输入 | 雾凇全拼 | 小鹤双拼 |
| --- | --- | --- |
| 一面世就 | `yimianshijiu` | `yimmuijq` |
| 产品一面世就 | `chanpinyimianshijiu` | `ijpbyimmuijq` |
| 每一根都 | `meiyigendou` | `mwyigfdz` |
| 每一批货 | `meiyipihuo` | `mwyipiho` |

beta.43 和 beta.42 对比时，两边都从空白词频和相同设置开始。以上四组在每种拼音方案中都应进入前两位。关闭「更多整句候选」可复验该开关。遇到「一面试就紧张」这类同音整句时，按空格查是否仍提交原首选。 [64 条整句题](tests/keyboard-b43-contexts.json) · [48 条扩词碰撞题](tests/keyboard-b43-collisions.json)

扩展词库净增 275 条。可以试打「搞个鬼」「煲剧」或「恐音症」。如果某个同音写法仍找不到，请记录完整输入、所用方案和期望的候选。测试时使用公开或虚构的句子。 [词库来源与许可](dictionaries/SOURCES.md) · [构建与验收](BUILD.md) · [上一版说明](BETA-42.md)

## English

1. Open the same-signed ARM64 preview APK and tap **Update**. In Suishen Input, open **Advanced** and deploy the dictionary. For a first install, follow the [two setup steps](../README.en.md#start-typing-in-two-steps).
2. Enable the Wanxiang sentence model and turn on **More sentence choices** under **Typing**. You can keep using a model you already imported. [Offline pack instructions](../README.en.md#add-offline-packs)
3. Open **Practice**, type one of the Pinyin inputs in the table, and select the sentence you want. Open **More** if the candidate strip runs out of room.

Start beta.42 and beta.43 with identical settings and blank learning data. Each sentence in the table should appear among the first two candidates in both schemes on beta.43. Turn off **More sentence choices** to check the switch. Type 一面试就紧张 to check that Space still commits the same top choice. [64 sentence cases](tests/keyboard-b43-contexts.json) · [48 spelling collision cases](tests/keyboard-b43-collisions.json)

The dictionary includes 275 additional words and phrases. Try 搞个鬼, 煲剧 or 恐音症. For a missing candidate, record the exact keys, input scheme and intended text. Use public or fictional sentences when testing. [Sources and licenses](dictionaries/SOURCES.md) · [Build and test instructions](BUILD.md) · [Previous preview](BETA-42.md#english)
