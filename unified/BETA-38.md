# beta.38 隔离测试版

简体中文 · [English](#english)

候选面板的「更多」「收起」、页码和翻页按钮都跟随 App 的界面语言。「跟随系统」时使用手机语言。

1. 用同签名的 ARM64 隔离测试 APK 覆盖更新。打开 App，等首页显示「键盘已就绪」。 [构建与签名核验](BUILD.md)
2. 在「高级 → 界面语言与隐私 → 界面语言」选 English。切到「雾凇全拼」试打 `shi`。点 **More**，核对 **Page 1**、**Previous page**、**Next page**。向后翻一页，再翻回第一页。
3. 点 **Close** 收起候选。清空编辑器后打 `zhxs`，展开并选「章回小说」，核对上屏。换回简体中文，重复展开、翻页和选词。

每轮用随身输入的上一版作对照。复跑固定题，并在改动前冻结新词句。固化新问题时，记录应用语言、手机语言、输入编码、页码、候选位置和实际提交。 [560 条词句与自测方法](BETA-37.md)

## English

The candidate panel follows the app language for **More**, **Close**, page numbers, and navigation buttons. Choose **Device language** to follow the phone.

1. Update with the isolated ARM64 APK signed by the same key. Wait for **Your keyboard is ready** in the app. [Build and signature checks](BUILD.md)
2. Under **Advanced → App language and privacy → App language**, choose **English**. Select **Full Pinyin**, enter `shi`, and tap **More**. Check **Page 1** and both navigation buttons. Go to the second page and back to the first.
3. Tap **Close**, clear the practice field, and enter `zhxs`. Open the panel, select 章回小说, and check the committed text. Repeat in Simplified Chinese.

Compare each round with the previous Suishen Input build. Rerun the fixed cases and freeze fresh ones before changing behavior. When saving a new reproduction, record the app and device languages, keys, page number, candidate position, and committed text. [The 560 cases and replay instructions](BETA-37.md#english)
