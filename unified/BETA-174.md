# 随身输入 beta.174

[English](#english) · [Windows 听写](../desktop/DICTATION.md)

安卓长按空格，Windows 可用听写窗口或 **Ctrl+Alt+R** 开始录音。说「得平方」，点「整理」得到 `²`，再把它插入底数后面。

口述「八大写字母 U 减九等于七」时，识别稿可能写成「八、大写字母优减九等于七」。点「整理」可以核对 `8U−9=7`。也可以说「小写字母艾克斯的平方」，核对 `x²`。英文听写里的数字残字和括号拼写问题可以在同一次整理里修复。确认算式后点「采用公式」，也可恢复原稿。

### 静音复测

用同一批 16 kHz 单声道 PCM 对 beta.173 和 beta.174 分别测试，保存原稿、整理稿和确认稿。测试集包含新旧算式、普通句子和原录音。新增样本可用 Windows 的合成语音生成 WAV 文件，再分别送入两版。Windows 听写窗口可用「打开 WAV」读取文件。 [测试题目和预期](tests/dictation-b174-pcm.tsv) · [生成 WAV 的脚本](tests/Write-DictationPcm.ps1) · [文字回归命令](BUILD.md)

## English

Hold the Android space bar or start recording in the Windows dictation window. Say “two squared equals four” and select **Format** to get `2²=4`. In Mandarin, say 「得平方」 to add `²` after a number already in the editor.

If the transcript reads 「八、大写字母优减九等于七」, select **Format** and check `8U−9=7` before applying it. If the draft contains both a partial English number and a misspelled parenthesis, a single suggestion can repair the equation. For example, “8ight divided by open parenthsesis 2 y closed parenthesis equals 2” can become `8÷(2y)=2`. You can keep or restore the original draft.

For silent comparison, open the same 16 kHz mono PCM files in each Windows preview or use the Android QA runner. Record the raw draft, the formatted draft, and the result after confirming a suggestion. The fixture table includes negative controls. [Fixture table](tests/dictation-b174-pcm.tsv) · [WAV generator](tests/Write-DictationPcm.ps1) · [Text regression commands](BUILD.md)
