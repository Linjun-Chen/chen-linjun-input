# 随身输入 beta.203

[English](#english)

## 安装和试用

1. 安卓直接打开 `suishen-input-test-beta203-arm64.apk` 安装或覆盖更新。首次打开时按首页提示启用随身输入。 [安卓增强包](../README.md#按需下载增强包)
2. Windows 解压预览包，运行 `desktop/Start-Dictation.ps1`，选择本地模型。 [Windows 安装与快捷键](../desktop/DICTATION.md)
3. 试着说 “Energy in J. Nine times thirteen equals one hundred seventeen.” 原稿出来后点「整理」。核对 `9×13=117 J` 再采用，点「换回原文」或「换回原稿」可撤销。

说能源算式时，可以先说清楚 `Energy in J` 或 `Energy in kilojoules`。如果同一句里说了不同单位或算式对不上，软件会保留原稿。上下文不足且原稿听成 `joules` 时，可以切换查看两种建议，再选焦耳或宝石。带「Jewelry inventory」或「Gem count」标题时，整理优先保留计数词。 [数学输入示例](MATH-INPUT.md)

## 静音对照

| 测试项 | Redmi Note 12 Turbo | Windows 隔离编辑器 |
| --- | ---: | ---: |
| 能源算式有正确建议 | 0/54 → 11/54 | 0/54 → 13/54 |
| 明确的宝石计数保留正确词 | 5/10 → 7/10 | 3/10 → 5/10 |
| 缺少上下文时能选到预期写法 | 0/12 → 6/12 | 0/12 → 6/12 |
| 宝石错例只提供焦耳一种建议 | 6 → 0 | 6 → 0 |

从 beta.202 对照 beta.203。每端都用 63 段文本生成的 126 份 16 kHz 单声道 PCM 录音，两版共用采样、模型和初始状态。36 条边界对照结果一致，14 条旧单位样本的命中数在各自平台保持一致。3,688 项文字检查和 39 项 Windows 单元测试通过。

安卓在隔离测试键盘上检查了 19 次原稿、切换建议、采用和换回原文。Windows 用独立编辑框验证了能源算式、宝石建议和同音备选的插入及撤销。测试从原稿调用「整理」，在选定建议前保留待确认状态。任何手动改动稿件后，需要重新点「整理」以获取新的建议。

普通话和英文原稿的输出模式沿用直出。对照集中一些 `joules` 仍被听成 `gels` 或 `jars`，这批错例留作识别模型测试。实体麦克风听写链路留待实测。下载文件可用 `SHA256SUMS.txt` 校验。

## English

### Install and try it

1. On Android, open `suishen-input-test-beta203-arm64.apk` to install or update. Follow the prompts to enable Suishen Input on your first launch. [Android packs](../README.en.md#add-offline-packs)
2. On Windows, extract the preview, run `desktop/Start-Dictation.ps1`, and select a local model. [Windows setup and shortcuts](../desktop/DICTATION.md#english)
3. Try saying “Energy in J. Nine times thirteen equals one hundred seventeen.” When the raw draft appears, choose **Format**. Review `9×13=117 J` before applying it. Select **Restore original** or **Restore draft** to undo.

Start an energy calculation with `Energy in J` or `Energy in kilojoules` to make the unit explicit. The draft stays available when the units conflict or the numbers disagree. If the draft says `joules` and the equation gives no context, review the two possible spellings. **Jewelry inventory** and **Gem count** headings provide context for count wording. [More maths examples](MATH-INPUT.md#english)

### Paired silent replay

| Outcome | Redmi Note 12 Turbo | Isolated Windows editor |
| --- | ---: | ---: |
| Correct energy equation suggestion | 0/54 → 11/54 | 0/54 → 13/54 |
| Correct word available for a labeled jewel count | 5/10 → 7/10 | 3/10 → 5/10 |
| Intended choice available in ambiguous clips | 0/12 → 6/12 | 0/12 → 6/12 |
| Jewel counts shown a single joule suggestion | 6 → 0 | 6 → 0 |

The comparison replayed the same 126 silent clips from 63 synthesized prompts on beta.202 and beta.203. Models and initial test state were matched per platform. The 36 controls matched across versions. Scores for the 14 existing unit samples held on each platform. All 3,688 text checks and 39 Windows unit tests passed.

The Android test keyboard passed 19 checks of draft display, choice selection, application, and restoration. Windows passed insertion and Undo for the energy, jewel-count, and alternate-spelling examples in an isolated editor. Select a suggestion before editing the draft. If you edit it, choose **Format** again to review suggestions for the new text.

Some occurrences of `joules` still transcribed as `gels` or `jars`. Physical microphone input remains to be tested. Verify downloads against `SHA256SUMS.txt`.
