# beta.39 隔离测试版

简体中文 · [English](#english)

用雾凇全拼只打 5–8 个拼音首字母时，已启用的万象语法模型会补出最多两个整句。保留原前四项和前七里的完整匹配。横向候选条能容纳的文字取决于屏宽，点「更多」可看展开候选。

1. 用同签名的 ARM64 测试 APK 覆盖更新。打开 App，在「高级 → 部署词库」执行一次部署，等部署成功。 [构建与签名核验](BUILD.md)
2. 选择雾凇全拼，启用万象语法模型和「更多整句候选」。在试打框输入 `qxxwdh`。点「更多」，找到「请相信我的话」并点选，核对上屏文字。
3. 用 `nmddxznl` 试打「你们的东西在哪里」。在设置关闭「更多整句候选」后重复，再把开关恢复到测试前的设置。

每轮与随身输入上一版比较。用相同的语法模型和空白学习数据重复同一组输入，并在修改前冻结新题。此次使用 200 条开发题和 450 条独立验收题，覆盖简拼、全拼和小鹤双拼。记录引擎前七项、手机可见候选、展开页码和实际提交。验收语料取自 Tatoeba，逐条保留来源 ID 和作者，使用 CC BY 2.0 FR。 [独立验收题](tests/keyboard-b39-initials-sentences.json) · [Tatoeba 数据下载](https://tatoeba.org/en/downloads)

## English

In Full Pinyin, type five to eight initials with the Wanxiang grammar model enabled to get up to two extra sentence candidates. The first four candidates and existing whole-input matches in the first seven keep their priority. Tap **More** to see the expanded list.

1. Update with the isolated ARM64 APK signed by the same key. Open the app, go to **Advanced**, and deploy the dictionary. Wait for deployment to finish. [Build and signature checks](BUILD.md)
2. Choose **Full Pinyin**, enable the Wanxiang grammar model and **More sentence choices**, and type `qxxwdh` in the practice field. Tap **More**, select 请相信我的话, and check the committed text.
3. Try `nmddxznl` for 你们的东西在哪里. Turn **More sentence choices** off, repeat the test, and restore the previous setting.

Compare each build with the prior Suishen Input build. Use the same grammar model and empty learning data. Freeze new cases before changing candidate behavior. This round uses 200 development sentences and 450 held-out sentences across initials, full Pinyin, and Xiaohe. Record the first seven engine candidates, what the phone displays, the expanded page, and the committed text. The Tatoeba cases include their sentence IDs and author credits and are available under CC BY 2.0 FR. [Held-out cases](tests/keyboard-b39-initials-sentences.json) · [Tatoeba downloads](https://tatoeba.org/en/downloads)
