# beta.35 隔离测试版

简体中文 · [English](#english)

打开「打字 → 更多整句候选」，万象组句可补充最多两个与首选覆盖同样拼音的整句。可随时关闭。独立英文联想保留字面输入，同时把明确的纠错词放到前面，例如 `idneed` → `indeed`、`perhas` → `perhaps`。

## 安装与试打

1. 将 ARM64 隔离测试 APK 复制到手机，核对 SHA-256 后打开安装。同一测试包的升级沿用原签名。 [构建与签名核验](BUILD.md)
2. 打开 App，启用并选中测试键盘，等首页显示「键盘已就绪」。在「键盘 → 输入方案」选择雾凇全拼，试打 `nihao`。
3. 要体验整句候选，导入万象组句并完成部署。键盘工具里的「输入模式」可切换中文拼音和英文联想。 [增强包与输入方案](README.md)

## 自测

- 以随身输入的上一个已验证版本为基线。每批新题先固定来源、散列、输入方案和预期结果。冻结的回归题有单独记录。
- 固定设备、词库、输入框和网络条件。每次配对试验从空的学习词库和输入框起步，关闭学习，等待方案就绪并核对实际方案。试验结束后读回原配置。
- 打字记录首选、前三、首屏、空格上屏和选词次数。出现错位、重复或退步时保存按键、候选顺序、实际提交和触发状态，用同一条样本复现。
- 离线听写把同一段 PCM 直接交给解码器，保持静音。分别记录原稿的中文字符错误率、英文词错误率、混说错误率和关键信息。整理建议的确认和撤销单独验收。

## 本轮记录

12 GB Redmi Note 12 Turbo 的 60 道新题上，开启更多整句候选后，目标出现在可见候选栏的题目从 33 道增到 38 道，60 道题的空格提交逐条一致。普通全拼、小鹤、直输及英文联想的六项切换实测通过。

用同一套 Windows librime、同一组句模型和每题新会话测了 2,312 条新题。首选变化集中在两条英文纠错，两条都改成预期单词。长句前三命中在 200 条日常题中从 111 道增到 136 道，在 100 条百科题中从 29 道增到 42 道。简拼和低频专名仍有缺口。 [百科语料来源](https://universaldependencies.org/treebanks/zh_gsdsimp/)

已记录一个小鹤候选重复问题。输入 `ujmduinjjivzde` 可见两个山峰表情，空格仍会提交目标文字。切换方案时请等首页显示「键盘已就绪」。

语音对 34 段固定 PCM 的原稿与上一版逐条一致。360 段新普通话录音的字符错误率为 5.88%，后续版本可在这批素材上做固定回归。 [AISHELL-1](https://www.openslr.org/33/)

## English

Enable **Typing → More sentence choices** to show up to two extra whole-sentence candidates when the Wanxiang sentence model is active. The first candidate stays in place. English suggestions keep literal input available while correcting verified spellings such as `idneed` → `indeed` and `perhas` → `perhaps`.

1. Copy the isolated ARM64 APK to the phone. Verify its SHA-256 and install it. Updating the installed preview requires the same signing key. [Build and signature checks](BUILD.md)
2. Enable and select the preview. Wait for **Your keyboard is ready**. Select **Rime Ice Full Pinyin** under **Keyboard → Input schemes** and type `nihao` in Practice.
3. Import and deploy the Wanxiang enhancement for additional sentence choices. Use **Keyboard tools → Input mode** to switch between Chinese Pinyin and English suggestions. [Enhancements and keyboard settings](README.md)

Compare against the previous verified Suishen Input build using the same device, dictionary, editor and network state. Give each paired test a clean learning state and a blank field, verify the active scheme, and restore the original profile after testing. Record first, top-three and visible candidates separately from the committed text. Save the exact input, settings, candidates and commit for duplicates, regressions and mode errors. Feed identical PCM bytes directly into the offline speech engine, and score raw drafts and confirmed edits separately.

On 60 fresh inputs on a 12 GB Redmi Note 12 Turbo, the sentence option increased visible target hits from 33 to 38. All 60 space-bar commits matched across the two settings. Six input-mode checks also passed. The clean Windows engine runs covered 2,312 new cases. Top-three sentence hits increased from 111 to 136 of 200 everyday inputs and from 29 to 42 of 100 encyclopedic inputs. Initials and rare proper names still have gaps. [Encyclopedic corpus](https://universaldependencies.org/treebanks/zh_gsdsimp/)

The Xiaohe input `ujmduinjjivzde` can show two identical mountain emoji candidates. Space still commits the intended text. Wait for the ready status before changing the input scheme after launch.

All 34 fixed offline PCM replays returned the same drafts as the previous build. A fresh baseline of 360 Mandarin clips measured 5.88% character error rate. [AISHELL-1](https://www.openslr.org/33/)
