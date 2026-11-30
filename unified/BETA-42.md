# beta.42 隔离测试版

简体中文 · [English](#english)

1. 打开同签名的 ARM64 测试 APK，点「更新」。打开随身输入，进入「高级 → 部署词库」，等到部署成功。简拼示例需要开启万象组句，已导入的语法包可以继续用。初次设置见[万象组句安装说明](../README.md#按需下载增强包)。
2. 开启「打字 → 更多整句候选」。在「试打」选雾凇全拼，输入 `hdjjs`，按空格提交「回到家就是」。也可展开候选，点选同码术语「环丁基甲酸」。用全拼 `huandingjijiasuan` 或小鹤 `hrdkjijxsr` 可按完整读音查到术语。
3. 输入 `zgqqs`，试选「这个恰恰是」或「子宫全切术」。在「更多整句候选」关闭时可复验原优先级。试打「合规达标」或「在词库里」，确认新短语已经部署。

本轮词频对照使用两个自有版本和相同的空白初始状态。加入词库的 112 条日常短语来自已固定的开放词表。简拼恢复表只处理已核实的同码。 [词库来源](dictionaries/SOURCES.md) · [构建和验证](BUILD.md) · [56 条简拼回归题](tests/keyboard-b42-reviewed-initials.json)

新词导入时补测了没打完的拼音。发现「由始而终」可能挤掉「有十二种」，因此暂缓导入前者。在全拼输入 `youshierzhong` 或小鹤输入 `yzuiervs`，「有十二种」仍可以按空格上屏。 [完整读音回归题](tests/keyboard-b42-homophone-guards.json)

全拼输入 `meiyigen`，或小鹤输入 `mwyigf`，可以在前两位选到「没一根」和「每一根」。同样可试打全拼 `yimianshi` 或小鹤 `yimmui`，查看「一面是」和「一面世」两个候选。 [同音和整句回归题](tests/keyboard-b42-shared-homophones.json)

## English

1. Open the same-signed ARM64 preview APK and tap **Update**. In Suishen Input, open **Advanced**, deploy the dictionary, and wait for confirmation. Enable the Wanxiang sentence model for the initials examples. You can use the pack you already imported or follow the [offline pack instructions](../README.en.md#add-offline-packs).
2. Turn on **More sentence choices** under **Typing**. Select Full Pinyin in **Practice**, type `hdjjs`, and press Space to commit 回到家就是. You can open the candidate list and select the technical term 环丁基甲酸, or type its full reading with `huandingjijiasuan` in Full Pinyin or `hrdkjijxsr` in Xiaohe.
3. Type `zgqqs` to try 这个恰恰是 and 子宫全切术. Turn off **More sentence choices** to check the previous priority. Try typing 合规达标 or 在词库里 to confirm the expanded dictionary is ready.

This round compares two versions of Suishen Input starting from the same blank learning state. The 112 everyday phrases come from pinned open dictionaries. The initials table covers reviewed collisions. [Dictionary sources](dictionaries/SOURCES.md) · [Build and validation](BUILD.md) · [56 initials regression cases](tests/keyboard-b42-reviewed-initials.json)

The prefix audit found that adding 由始而终 displaced 有十二种 even with complete input, so this release holds that addition. With `youshierzhong` in Full Pinyin or `yzuiervs` in Xiaohe, Space still commits 有十二种. [Regression cases for complete spellings](tests/keyboard-b42-homophone-guards.json)

Type `meiyigen` in Full Pinyin or `mwyigf` in Xiaohe to select either 没一根 or 每一根 among the first two candidates. With `yimianshi` or `yimmui`, both 一面是 and 一面世 are available. [Homophone and sentence regression cases](tests/keyboard-b42-shared-homophones.json)
