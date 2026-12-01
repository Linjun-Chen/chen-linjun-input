# 随身输入 beta.67

[English](#english)

下载一个 ARM64 APK。已有同签名的 beta.66 时，打开 APK 点「更新」。 [私有下载页及校验清单](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.67)

## 手机输入公式

| 想输入 | 雾凇全拼 | 小鹤双拼 |
| --- | --- | --- |
| ² | 打 depingfang 再按空格 | 打 depkfh 再按空格 |
| ³ | 打 delifang 再按空格 | 打 delifh 再按空格 |

先打 2，再打「得平方」，按空格得到 2²。键盘「123」页面也可以直接点选 ²、³、√、×、÷、±、π。

安装离线语音包后，长按空格说「x 下标十二的平方」，等原稿出现，再点「整理」得到 x₁₂²。分数、根号和负次方也可用同一流程。完整下标公式里如果有听成 be 或 bee 的字母，整理面板会显示公式预览。核对后点「采用这条建议」，点「换回原文」可撤销。 [离线语音包](../README.md#按需下载增强包)

## Windows 听写和词频同步

Windows 可在小窗口录音或读入 WAV，原稿可编辑。点「整理」核对公式，确认后可复制，或在支持的 Windows 原生编辑框按 Ctrl+Alt+D 插入。公式以 Unicode 文本插入。 [Windows 安装和使用](../desktop/DICTATION.md)

手机和电脑通过 Drive 专用目录交换中英文选词快照。语音和识别均在设备上处理。私人 Drive 已用隔离快照做过双向上传和回读。手机登录后的后台同步与物理麦克风仍待实测。 [同步设置](../desktop/DICTATION.md#手机和电脑交换词频) · [USB 设置](../desktop/WINDOWS.md)

## 这一版测到了什么

- 真机复测了全拼和小鹤的 4 个平方、立方快捷输入，14 条邻近词与前缀保持一致。同一批 64 段离线 PCM 中，48 条公式按预期输出，16 条普通文本保持一致。另有 158 条文字公式样例全部通过。
- 用同一部 Redmi Note 12 Turbo、同样的空白学习数据和同一套 67 条英文样本，自上一版的 45 条命中升至 63 条。7 条触控选择和接续联想用例全部通过。还剩撇号、拼写纠错、大小写和前缀各 1 条。
- 相同的 264 条文字样本保留原有整理结果。新增 10 条公式建议可供核对，其中两条来自同一批 Windows 音频里把 B 转写成 be 的实际错例。16 段 Windows 固定 PCM 的原始转写与上一版一致。
- Windows 中英文界面都验证了预览、确认、编辑后拒绝旧建议和恢复原稿。测试使用固定文件，无扬声器输出。

Android 构建源码为 1627cc294b79e6c4c439012313dead208e4e06b7。APK 的 SHA-256 为 a1628e189e972973fdd012dec7e13282d7a0b5c8a504f4633e54fd8d114ee01d。

## English

Download the single ARM64 APK. If the test phone runs beta.66 with the same signature, open the APK and choose **Update**. [Private download and SHA-256](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.67)

### Type or dictate formulas

Type depingfang in Full Pinyin or depkfh in Xiaohe, then press space for ². Use delifang or delifh for ³. The **123** panel has these symbols and keys for √, ×, ÷, ± and π.

With an offline speech pack, hold space and say “a subscript one plus b subscript two.” Wait for the raw draft, then choose **Format** to turn recognized terms into a₁+b₂. When the draft contains a possible letter error in a complete subscript expression, review the formula before selecting **Apply this suggestion**. Choose **Restore original** to recover the raw draft. [Offline speech packs](../README.en.md#add-offline-packs)

### Windows and Drive

The offline dictation window can record or open a WAV file, edit the draft, and review and apply a formula. Use **Copy** or press **Ctrl+Alt+D** in a supported native Windows editor. Formulas insert as Unicode text. Drive exchanges Chinese and English learning snapshots in a folder dedicated to one phone. Audio is processed on each device. Private Drive was verified with isolated fixtures. Background sync with a signed-in phone and physical microphone input still need hands-on testing. [Windows and Drive instructions](../desktop/DICTATION.md#english)

### Results

- The handset passed four direct power shortcuts in Full Pinyin and Xiaohe. All 14 adjacent words and prefixes matched the previous build. On the same 64 offline PCM clips, 48 formulas matched their targets and 16 ordinary-text controls were unchanged. All 158 text formula fixtures passed.
- With the same empty learning profile on a Redmi Note 12 Turbo, the 67-case targeted English suite improved from 45 to 63 matches. All seven tap and next-word cases passed. Four cases still need work, covering apostrophes, spelling, capitalization, and a prefix.
- The same 264 text fixtures kept their existing base formatting. Ten examples now offer a formula suggestion, including two Windows clips in which the model transcribed B as be. The raw output of all 16 fixed Windows PCM clips matched the previous build.
- The Windows app was tested in both UI languages for preview, confirmation, rejecting stale suggestions after edits, and restoring the raw draft. The tests used fixed files and no speaker playback.
