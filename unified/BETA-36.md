# beta.36 隔离测试版

简体中文 · [English](#english)

小鹤双拼现在会在候选的文本转换结束后再去重。同一条输入遇到两个相同的表情，只占一个位置。已有的组句和英文输入方式可继续使用。 [beta.35 功能说明](BETA-35.md)

## 安装和复测

1. 打开 ARM64 隔离测试 APK，在系统提示里点「更新」或「安装」。覆盖更新需要相同的包名和签名。 [构建与签名核验](BUILD.md)
2. 在 App 首页等待「键盘已就绪」，在「键盘 → 输入方案」选小鹤双拼。在「试打」键入 `ujmduinjjivzde`，候选栏应只出现一个 `⛰️`。点空格应提交「山脉是南极洲的」。复现时使用万象组句。 [增强包与输入方案](README.md)

## 打字测试词库

本轮新增 400 条有拼音标注的专名和百科片段。用 `scheme` 选择全拼或小鹤，用 `keys` 输入，与 `target` 比较。按专名 60、长片段 90、全拼 80、简拼 80 和小鹤 90 分组。清单固定上游版本、选题种子及前几轮清单哈希，供后续版本复跑。数据按 CC BY-SA 4.0 提供，作者为 UD Chinese GSDSimp 贡献者，改动包括选取片段和转换拼音编码。 [测试清单](tests/keyboard-b36-gsdsimp.json) · [语料来源](https://universaldependencies.org/treebanks/zh_gsdsimp/) · [许可](https://creativecommons.org/licenses/by-sa/4.0/)

复跑时，从空白输入框、空白词频开始，对照随身输入 beta.35。两版使用同一套方案、万象模型和输入。记录首选、前三、前七及实际提交。真机另外记录候选栏实际可见的位置。测英文下一词时，先固定前文，按空格后再读取可见候选。语音测试把固定 PCM 文件直接送入识别器，全程静音。

比对短语读音并核对原句后，修正了 15 道题的拼音，包括「甘地」「厦门」「星宿」。题集记录原按键、修订按键及复核依据。用修订题集在 Windows 引擎复跑，400 道题中有 176 道首选命中、218 道进入前七，两版逐题首选和目标排名一致。百科简拼前七命中 7/80。另有 2,312 道固定回归题，首选逐条一致，前七命中保持 1,551 道。用修订前题集缩小组句搜索范围的两个试验分别少命中 5 道和 14 道，本版沿用 beta.35 的搜索范围。

12 GB Redmi Note 12 Turbo 的配对实测中，重复表情从两个减为一个，表情和随后可见的「闪」都可以点选提交。固定的 103 道打字题首选逐条一致。400 条英文下一词题的候选逐条相同。26 条整理与 8 条关键事实回归通过，34 段离线 PCM 的原稿逐条一致。麦克风拾音留待实测。

## English

Xiaohe Double Pinyin now deduplicates candidate text after candidate transformations. Identical emoji use one position in the candidate strip. [Sentence choices and English suggestions from beta.35](BETA-35.md#english)

1. Open the isolated ARM64 APK and follow the system prompts. Updating an existing preview requires the same package and signing key. [Build and signature checks](BUILD.md)
2. Wait for **Your keyboard is ready**. Select **Xiaohe Double Pinyin** under **Keyboard → Input schemes** and use the Wanxiang sentence model. In **Practice**, type `ujmduinjjivzde`. The candidate strip should show one `⛰️`, and Space should commit 山脉是南极洲的.

The [test lexicon](tests/keyboard-b36-gsdsimp.json) contains 400 new inputs. Select the input method from `scheme`, enter `keys`, and compare candidates to `target`. Groups cover proper names, longer phrases, full Pinyin, initials, and Xiaohe. The fixtures are derived from UD Chinese GSDSimp. The changes include extracting spans and converting Pinyin to input keys. [Source and authors](https://universaldependencies.org/treebanks/zh_gsdsimp/) · [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/)

Compare against beta.35 with the same editor, sentence model and input scheme. Start with a blank field and empty learning data. Record first, top-three and top-seven engine ranks alongside visible device candidates and committed text. For English continuation, enter the same context, tap Space, and read the suggestions. Feed fixed PCM files directly to the recognizer to test speech silently.

The pronunciation review corrected 15 cases, including 甘地, 厦门, and 星宿. The test file records the original and revised keystrokes and review notes. Replaying all 400 revised inputs on Windows returned identical first choices and target ranks, with 176 first-choice hits and 218 top-seven hits. Encyclopedic initials had 7 top-seven hits in 80 cases. Across 2,312 fixed regression cases, all first choices matched and the number of top-seven hits stayed at 1,551. Two experiments on the original inputs with a narrower sentence search removed 5 and 14 targets from the first seven. Beta.36 retains the beta.35 search range.

On the 12 GB Redmi Note 12 Turbo, the duplicate emoji count dropped from two to one. The remaining emoji and the newly visible 闪 both committed when selected. All 103 fixed typing cases kept their first choices, and all 400 English continuation cases kept their suggestions. All 26 formatting and eight fact checks passed, and raw drafts matched for 34 offline PCM inputs. The microphone path still needs a live test.
