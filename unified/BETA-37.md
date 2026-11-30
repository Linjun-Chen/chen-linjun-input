# beta.37 隔离测试版

简体中文 · [English](#english)

全拼现在能用首字母更快找到一部分长词。打 `zhxs` 试「章回小说」，打 `bjzch` 试「邦交正常化」。候选栏宽度不足时，点「更多」展开，点「收起」回到键盘。

## 安装和复测

1. 打开 beta.37 的 ARM64 隔离测试 APK。在版本、包名和签名相符的情况下，用系统提示覆盖更新。 [签名核验](BUILD.md#生成-apk)
2. 在首页等「键盘已就绪」，选择「雾凇全拼」。复测对照数据时，两版使用相同的万象组句模型。每题从空白输入框、空白词频和相同设置开始。
3. 在「试打」分别输入上面的两个编码。查看候选原先顺序和目标排名，展开面板后点选目标并核对上屏。再输入 `sxwck` 确认「上下文窗口」仍可直接选择。

## 测试词库

本轮冻结 560 道以往题集未使用的测试。240 道来自 Tatoeba 的日常普通话，120 道打全拼、120 道打简拼。剩余 320 道从随包的雾凇词表取样，测词条能否通过首字母找到。按 `scheme` 选方案，输入 `keys`，与 `target` 对照。清单保留作者、句子编号、来源版本和快照 SHA-256。Tatoeba 片段采用原语料的 CC BY 2.0 FR，改动包括去掉句末标点和转成按键。雾凇词条来源采用 GPL-3.0，改动包括筛选和转成按键。 [题集](tests/keyboard-b37-initials.json) · [Tatoeba 来源与许可](https://tatoeba.org/en/downloads) · [雾凇词表许可](https://github.com/iDvel/rime-ice/blob/927e1cf1d3eeb9bf4be85e3f684dba4dd485b6f6/LICENSE)

构建从现有词表生成 28,227 个简拼入口，覆盖 28,225 个已有词。遇到有多条相近权重的编码时沿用原有候选。在可验证完整读音的情况下，词条最早补到第 5 位。现有前四项保留，短列表在末尾补充。 [索引生成规则](build_initials.py)

Windows 上的 Rime 回放以 beta.36 为对照。560 道新题的前七命中从 412 增至 414，变化来自词表检索。120 道日常简拼保持 9 道命中。2,312 道固定回归题和上一轮的 400 道专名与其他打字题，前四候选一致，前七命中均无减少。实际候选栏受手机宽度影响，复跑时另记可见项和上屏结果。

应用语言设为英文时，beta.37 的「More」和「Close」正常显示，页码和翻页键仍随手机系统语言。

## English

The Full Pinyin keyboard can find some longer words from their initials. Try `zhxs` for 章回小说 and `bjzch` for 邦交正常化. Tap **More** to show the full candidate panel or **Close** to return to the keyboard.

1. Open the isolated beta.37 ARM64 APK. Android can update a preview with a matching package name and signing key. [Verify the build and signature](BUILD.md)
2. Wait for **Your keyboard is ready**, then select **Full Pinyin**. Use the same Wanxiang sentence model, settings, blank editor, and empty learning data in each trial.
3. In **Practice**, enter the two codes above. Record the target ranks, open the panel as needed, and tap each target to check the committed text. Enter `sxwck` to check that 上下文窗口 is still easy to select.

The 560 frozen cases include 240 everyday Mandarin sentences from Tatoeba, split evenly into full Pinyin and initials, plus 320 retrieval cases from the bundled Rime Ice dictionary. Select the scheme from `scheme`, enter `keys`, and compare the result with `target`. The fixture records authors, sentence IDs, revisions, and snapshot hashes. Tatoeba excerpts are under CC BY 2.0 FR and were adapted by stripping final punctuation and converting to keystrokes. Rime Ice entries are under GPL-3.0 and were sampled and converted to keystrokes. [Fixture](tests/keyboard-b37-initials.json) · [Tatoeba source and license](https://tatoeba.org/en/downloads) · [Rime Ice license](https://github.com/iDvel/rime-ice/blob/927e1cf1d3eeb9bf4be85e3f684dba4dd485b6f6/LICENSE)

The build generates 28,227 initials entries for 28,225 existing dictionary words. A code with similarly weighted matches retains its original candidates. A verified match can appear from fifth place, after the original first four, or at the end of a shorter list. [Index rules](build_initials.py)

Windows Rime replay against beta.36 improved from 412 to 414 top-seven hits across 560 new cases, with gains in dictionary retrieval. Everyday initials held at 9 out of 120. Across 2,312 fixed regression cases and the previous round's 400 names and other typing cases, the first four candidates remained the same and no top-seven hits were lost. Record visible results and committed text separately on the phone because the candidate strip adapts to screen width.

In beta.37, the **More** and **Close** labels follow the app language. Page numbers and navigation buttons still follow the device language.
