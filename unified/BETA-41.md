# beta.41 隔离测试版

简体中文 · [English](#english)

1. 用同签名的 ARM64 测试 APK 覆盖更新。在「高级 → 部署词库」等到部署成功。
2. 开启「打字 → 更多整句候选」。回到「试打」，用雾凇全拼输入 `tmzgw`，按空格应输入「他们在国外」。可点候选「天麻壮骨丸」，用完整全拼 `tianmazhuangguwan` 或小鹤双拼 `tmmavlguwj` 也可查到。
3. 用全拼输入 `dahuangzhechongjiaonang`，在候选中选「大黄䗪虫胶囊」或「大黄蛰虫胶囊」。两种字形都有对应目录记录。 [药名来源](dictionaries/SOURCES.md)

用同一份语法模型、空白词频和固定题序对比新旧两版。除目标词命中外，还比对旧首选是否被挤出首屏。简拼、中英混输、独立英文和旧词库继续用同一套回归题。 [构建与测试方法](BUILD.md) · [本轮测试题](tests/keyboard-b41-initials-collisions.json)

## English

1. Update with a same-signed ARM64 preview APK. Open **Advanced**, deploy the dictionary, and wait for the success message.
2. Enable **More sentence candidates** in **Typing**. In **Practice**, use Full Pinyin and enter `tmzgw`. Space should commit 他们在国外. You can choose 天麻壮骨丸 from the candidates or find it with the full spelling `tianmazhuangguwan` and the Xiaohe spelling `tmmavlguwj`.
3. Enter `dahuangzhechongjiaonang` in Full Pinyin. Choose 大黄䗪虫胶囊 or 大黄蛰虫胶囊 as needed. Both spellings appear in official listings. [Dictionary sources](dictionaries/SOURCES.md)

Compare versions using the same grammar model, blank learning data, and fixed tests. Review whether a previous first candidate drops off the first page, alongside target hit rates. Replay the existing checks for Pinyin initials, mixed-language typing, English, and dictionary coverage. [Build and testing guide](BUILD.md) · [Test cases](tests/keyboard-b41-initials-collisions.json)
