# Windows 离线听写

[English](#english) · [Windows 试用包下载入口](../README.md) · [手机和电脑的 Drive 词频同步](../unified/README.md#有-google-账号时试用-drive-自动同步)

## 试用听写窗口

1. 准备 `uv` 和 JDK 21，在 PATH 上确认 `uv`、`java` 和 `javac` 可用。
2. 下载离线语音包 ZIP。解压后找到同时包含 `model.int8.onnx` 和 `tokens.txt` 的目录。 [语音包下载](../README.md#按需下载增强包)
3. 右键 `desktop/Start-Dictation.ps1`，选「使用 PowerShell 运行」，再选第 2 步的模型目录。也可以在仓库根目录运行下面的命令。等窗口显示「离线模型已就绪」。首次运行由 `uv` 准备 Python 3.12 和依赖。依赖准备好后，加 `-Offline` 可以跳过联网检查。

```powershell
.\desktop\Start-Dictation.ps1 -ModelDirectory 'D:\RimeLab\sensevoice' -Language zh
```

在支持的编辑框按 **Ctrl+Alt+R** 开始录音，说完再按一次出原稿。也可以点听写窗口里的「开始录音」和「停止并识别」。每段录音最多三分钟。点「整理」可把「的平方」变成 `²`。在笔记里可以说「公式是三的平方等于九」，整理成「公式是 3²=9」。不超过 18 秒的普通话算式可在本地复听。出现数字复核建议时，核对后点「采用公式」。点「换回原稿」可恢复原稿。音频和识别都在电脑本地处理。「打开 WAV」支持 16 kHz、单声道、16 位 PCM 录音。空录音或读取失败时，窗口保留已有稿件和待确认的建议。 [Windows 音频输入接口](https://python-sounddevice.readthedocs.io/en/0.5.5/api/raw-streams.html) · [数学输入示例](../unified/BETA-109.md)

普通话、英语和自动模式会先在本机检查录音。很轻的短语音会再检查一次，识别仍使用原录音。如果没有听到清晰的语音，窗口会保留上一份稿件。被拦下时，可以点「仍然识别」重试刚才这一段。开始新录音、打开另一段 WAV 或切换语言后，按钮会收起。Windows 试用包已带语音检测模型。 [Silero 许可](../voice/licenses/Silero-MIT.txt)

函数的参数要读出「左括号」和「右括号」。例如说「余弦左括号零右括号等于一」，点「整理」得到 `cos(0)=1`。也可以说「自然对数左括号一右括号等于零」。 [手机和 Windows 口述函数](../unified/BETA-158.md)

如果底数已经写好，可以单独口述「得平方」。点「整理」得到 `²`，插入到数字或字母后面即可。整条算式可以直接说「二的平方等于四」，整理成 `2²=4`。

口述「十六与四的商的平方」，点「整理」得到 `(16÷4)²`。「二十四除以三与四的积」会给出 `24÷(3×4)` 的建议。核对括号范围后点「采用公式」。

在 Word 中需要可编辑的分式时，按 `Alt+=` 打开公式框，选择 UnicodeMath，再填入如 `a/(b+c)` 的线性公式并转换为专业格式。 [Word 的线性公式用法](https://support.microsoft.com/en-us/word/linear-format-equations-using-unicodemath-and-latex-in-word)

「九的平方根等于三」可以整理成 `√9=3`，「八的立方根等于二」可以整理成 `∛8=2`。根号里有分数或加减时，读出「左括号」和「右括号」。在英语模式也可以说 “the cube root of eight equals two”。 [手机和电脑的数学输入](../unified/BETA-170.md)

带系数也可以一起说。「四小写字母 A 加一等于五」点「整理」得到 `4a+1=5`。没说大小写时，整理沿用原稿的字母，若出现小写建议可以核对后点「采用公式」。根号包括整个 `2x+5` 时，说「根号下左括号，二 x 加五，右括号」。 [算式示例和手机键码](../unified/BETA-172.md)

如果原稿把系数和「大写字母」拆开，例如「八、大写字母优减九等于七」，点「整理」后可以核对 `8U−9=7`，再点「采用公式」。说「小写字母艾克斯的平方」也可以核对 `x²`。 [安卓和 Windows 用法](../unified/BETA-174.md)

有时英语系数 four 会听成 F，分子 nine 会听成 N。点「整理」可以复听短算式，核对后点「采用公式」。经常说带字母的算式时，可以从「添加语音包」导入中英混说包，再切回常用的普通话或英语模式。 [口述算式示例](../unified/BETA-175.md)

说英语算式时可以读出字母的大小写。比如说 “seven divided by opening parenthesis two capital R closing parenthesis equals three”，如果原稿把 “capital R” 听成 “capital are”，点「整理」后可核对 `7÷(2R)=3` 并选「采用公式」。 [安卓键盘和英语口述](../unified/MATH-INPUT.md)

在英语模式导入中英混说语音包后，点「整理」也可复听误写的大小写提示。说 “lowercase K squared plus ten equals fifty-nine”，看到 `k²+10=59` 建议后可核对并采用。

点「整理」后，如果看到术语建议，可从下拉框选中一条，再点「采用此术语」。例如核对 `gle drive → Google Drive` 后再采用。每点一次采用一条，可继续核对剩下的建议。「换回原稿」可恢复听写原文。

口述「小写 X 的小写 N 次方」或「大写 A 下标小写 I」，点「整理」可得到 `xⁿ` 或 `Aᵢ`。如果原稿里的大小写有歧义，整理可能给出小写写法，核对后再点「采用公式」。 [字母上下标和手机按键](../unified/BETA-143.md)

普通话也可以完整说「小写的字母 A 的下标是二」或「小写字母 X 的上标为负四」。先看到听写原稿，再点「整理」，得到 `a₂` 或 `x⁻⁴`。也可以把上下标连着说，例如「大写字母 M 的下标为二，上标为四」整理为 `M₂⁴`。 [口述示例和 Android 用法](../unified/BETA-145.md)

从 beta.163 起，可以说「x 的一百次方」或「a 下标一百零一」，点「整理」得到 `x¹⁰⁰` 或 `a₁₀₁`。带符号的数字上下标最多保留四位数字。

在笔记里说「定义 X，下标是一百零一」，再点「整理」，会得到「定义 X₁₀₁」。也可以说「先记初值。设 b，上标负三。然后代入」，整理后保留公式两边的文字。点「换回原稿」可恢复原文。

有些短英文口述会漏掉下标字母。先用「添加语音包」导入混说增强包，再选「英语」，说 “capital A subscript lowercase I”。点「整理」时可以本地复听。出现 `Aᵢ` 建议后，核对文字并点「采用公式」。首次复听需要加载另一份模型。 [下标复核与手机操作](../unified/BETA-144.md)

英语里可以直接说 “two plus two is four”，整理后得到 `2+2=4`。公式里也能读 million 和 billion。短英语算式里有数字或运算词黏在一起时，「整理」可用同一段录音复听整条等式。例如原稿里的 `OnePlus 7 equals 8` 可出现 `1+7=8` 的建议。核对后点「采用公式」，需要时可「换回原稿」。

「一又三分之一」整理为 `(1+1/3)`。说「二加三的和分之七」时，可以核对建议里的 `7/(2+3)`，再点「采用公式」。也可以说「六加二的和加四加五的和等于十七」，再核对建议里的 `(6+2)+(4+5)=17`。可以说出「左括号」和「右括号」来明确范围。 两组分数各自说出「的和」，可以保留外层相除的括号。 [口述公式示例](../unified/BETA-122.md)

核对稿件后，在目标编辑框把光标放到要插入的位置，按 **Ctrl+Alt+D**。录音和插入快捷键分别由 `--record-shortcut` 和 `--insert-shortcut` 开启，听写窗口需保持运行。支持滚动且能容纳稿件的原生 Edit 和 RichEdit 可在光标处接收 Unicode 公式文本，并支持编辑框自己的撤销。浏览器、窄输入框或稿件超出字数限制时，可点「复制」再粘贴。 [Windows 编辑框插入接口](https://learn.microsoft.com/en-us/windows/win32/controls/em-replacesel) · [编辑框截断机制](https://learn.microsoft.com/en-us/windows/win32/controls/en-maxtext)

如果快捷键当前不可用，关闭听写窗口，用下方命令启动。这里把录音改成 **Ctrl+Alt+F9**，插入仍用 **Ctrl+Alt+D**。也可以加 `-InsertKey F10` 改插入键。两项分别选一个字母或 F1 至 F11，窗口会显示实际使用的组合。 [Windows 快捷键注册](https://learn.microsoft.com/en-us/windows/win32/api/winuser/nf-winuser-registerhotkey)

```powershell
.\desktop\Start-Dictation.ps1 -ModelDirectory 'D:\RimeLab\sensevoice' -Language zh -RecordKey F9
```

在窗口顶部的「识别语言」切换自动、普通话或英语。点「添加语音包」，选择已解压的混说增强包，即可选「中英混说」。当前原稿和待确认的建议会保留，切换后的模式从下一段录音或 WAV 生效。重新启动时可用下面的双模型命令一次载入两个语音包的选项。窗口界面默认跟随系统语言，也可用 `-UiLanguage zh` 或 `-UiLanguage en`。

用 `-Language zh` 启动普通话听写时，超过 24 秒的录音会优先在停顿处分段，每段最长 24 秒。混说增强包在录音超过 40 秒时启用分段。「打开 WAV」和「停止并识别」都在本地识别，给出一份完整原稿。点「整理」后可核对公式和建议，再选择是否采用。

如果经常口述算式，可以解压「公式数字复核」包，启动时加 `-NumberReviewDirectory 'D:\RimeLab\number-review'`。仍用 `-ModelDirectory` 选原来的普通话听写模型。点「整理」后，符合条件的短段会复听可能漏掉的乘数。确认前保留原稿。 [模型与许可](../unified/NUMBER-REVIEW-NOTICE.md)

下面的命令从中英混说开始，普通话和英语也可在窗口内切换。普通话英语语音包还可帮助复听短算式。点「整理」，核对数字建议后点「采用公式」。 [语音包下载](../README.md#按需下载增强包)

```powershell
.\desktop\Start-Dictation.ps1 -ModelDirectory 'D:\RimeLab\x-asr' -ReviewSpeechModelDirectory 'D:\RimeLab\sensevoice'
```

### 英语精准模式

下载 Parakeet v2 INT8 的 `encoder.int8.onnx`、`decoder.int8.onnx`、`joiner.int8.onnx` 和 `tokens.txt` 到同一个文件夹，约占 631 MiB。在听写窗口点「添加语音包」选这个文件夹，然后在「识别语言」选「英语（精准）」。说中英混合内容时，选「中英混说」。 [固定版本的四个文件](https://huggingface.co/csukuangfj/sherpa-onnx-nemo-parakeet-tdt-0.6b-v2-int8/tree/84b478d541cdbf0c296a7ab5f1e20a6f8f998114) · [模型与许可](https://huggingface.co/nvidia/parakeet-tdt-0.6b-v2)

可以用下方命令同时提供常规语音包和精准英语选项。窗口先加载普通话模型，之后可切到「英语（精准）」。听写先出一份原稿，点「整理」后再核对公式或术语。切换语言时，当前原稿和建议会保留。

```powershell
.\desktop\Start-Dictation.ps1 -ModelDirectory 'D:\RimeLab\sensevoice' -Language zh -EnglishAccuracyDirectory 'D:\RimeLab\parakeet-v2'
```

日常只用精准英语时，可以直接把 `-ModelDirectory` 指向 Parakeet 文件夹。加 `-ReviewSpeechModelDirectory` 选常规 SenseVoice 文件夹，窗口也能切回普通话或常规英语。

安装精准英语包后，也可以用常规英语说 “energy calculation, eight times seven equals fifty-six joules”。在某些不超过八秒的算式里，点「整理」会用同一份录音复听。如果两次识别的算式一致，可核对 `8×7=56 J` 后点「采用公式」。同音词建议可以在下拉框里切换，点「换回原稿」可恢复刚识别的文本。

### 可选的普通话复听

把固定版本的 Fun-ASR-Nano INT8 模型文件放到 D 盘，保留 `Qwen3-0.6B` 子目录。另需约 1.01 GB 空间。启动时加 `-MandarinReviewDirectory`。Windows 先用平时的模型出原稿，点「整理」后才复听普通话录音。出现「采用所选改词」时，核对前后文字再逐条确认。点「换回原稿」可撤销这些修改。 [固定版本的模型文件](https://huggingface.co/csukuangfj/sherpa-onnx-funasr-nano-int8-2025-12-30/tree/6f16bd378457e13f36ccf3910df9017f96c346fb) · [模型来源与许可](https://huggingface.co/FunAudioLLM/Fun-ASR-Nano-2512)

第一次复听会加载模型。之后整理新录音时复用这份模型，每段单独识别。切换听写语言或关闭窗口时会释放它。相同原稿再次整理时会复用上次的识别结果。

```powershell
.\desktop\Start-Dictation.ps1 -ModelDirectory 'D:\RimeLab\sensevoice' -Language zh -MandarinReviewDirectory 'D:\RimeLab\fun-asr-nano'
```

## 静音验证

第 75 版在独立 Windows 桌面验证了快捷键启动和停止、模拟录音出原稿、整理、插入 `²` 和撤销。另测了向其他原生编辑器进程插入、密码框和只读框保护、录音时拦截插入。物理麦克风和第三方编辑器仍待验收。

第 79 版把整理程序放到后台预编译。同一窗口第一次复听后会复用解码器。用离线 WAV 验证了启动和停止、公式建议、插入、撤销及恢复原稿。 [第 79 轮测试结果](../unified/BETA-79.md#静音对照)

命令行可单独核验原稿和整理稿。另需 JDK 21。 [SenseVoice 接口](https://k2-fsa.github.io/sherpa/onnx/sense-voice/python-api.html) · [X-ASR 接口](https://k2-fsa.github.io/sherpa/onnx/x-asr/python-api.html)

```powershell
uv run --python 3.12 --with sherpa-onnx==2.0.3 python -X utf8 desktop/dictation_probe.py input.wav --model-dir 'D:\RimeLab\sensevoice' --language zh --format
```

## 手机和电脑交换词频

Drive 通道交换中英文选词快照，两端语音在各自设备上处理。Windows 先让 Rime 生成本机快照，再运行下方命令接收手机快照、发布电脑快照。随后用 Rime 的同步功能合并收到的词频。`--exchange` 指向 Drive for desktop 挂载的专用目录，`--local-sync` 指向独立的 Rime 同步目录。`--desktop-id` 使用该 Rime 实例的 `installation_id`，第一次先用 `init` 建立四份快照。可在独立环境中把 `sync` 放到 Windows 计划任务。手机需要登录 Drive 才能授权四份快照并安排后台同步。 [Drive 设置](../unified/README.md#有-google-账号时试用-drive-自动同步) · [USB 设置](WINDOWS.md)

```powershell
python desktop/exchange.py sync --exchange 'D:\RimeLab\exchange' --local-sync 'D:\RimeLab\sync' --desktop-id 'your-lab-rime-id' --recovery-dir 'D:\RimeLab\drive-recovery'
```

电脑写词频时如果 Drive 中断，恢复连接后用同一条命令重试。程序会核对读到的内容是否与本地待写记录吻合，再补完原文件。手机已经授权的文件链接可以继续使用。把 `--recovery-dir` 留在本机，并给定时任务和手动同步使用同一路径。省略它时，Windows 使用 `%LOCALAPPDATA%\SuishenInput\DriveRecovery`。

## English

[Windows preview download](../README.en.md) · [Phone and computer Drive sync](#phone-and-computer-learning-sync)

1. Install `uv` and JDK 21. Make sure `uv`, `java`, and `javac` are on PATH.
2. Extract the offline speech pack and locate the folder containing `model.int8.onnx` and `tokens.txt`. [Download the speech packs](../README.en.md#add-offline-packs)
3. Right-click `desktop/Start-Dictation.ps1`, choose **Run with PowerShell**, and select the extracted model folder. You can also run the first command above with your model path. The first run uses `uv` to prepare Python 3.12 and its dependencies. Use `-Offline` once those are cached. Wait until **Offline model ready** appears.

In a supported editor, press **Ctrl+Alt+R** to record and press it again for a raw draft. You can also use **Record** and **Stop and transcribe** in the dictation window. Each recording can run for up to three minutes. Choose **Format** to turn “two to the third power equals eight” into `2³=8`. In Mandarin notes, use “公式是” to mark a formula such as `3²=9`. Mandarin recordings of up to 18 seconds are eligible for an offline recheck. Compare any proposed number change before choosing **Apply formula**. **Restore draft** brings back the original. Audio and recognition stay on the computer. **Open WAV** accepts 16 kHz mono 16-bit PCM files. An empty take or a read failure keeps your current draft and pending suggestions. [Audio input API](https://python-sounddevice.readthedocs.io/en/0.5.5/api/raw-streams.html) · [Math examples](../unified/BETA-109.md#english)

Mandarin, English and Automatic use a local speech check before decoding. The window keeps the previous draft if it detects no clear speech. For a quiet or very short recording, choose **Transcribe anyway** to retry the same take. A new recording, another WAV file or a successful mode change clears this option. The Windows preview includes the speech detector. [Silero license](../voice/licenses/Silero-MIT.txt)

Speak both parentheses around a function’s argument. Say “cosine open parenthesis zero close parenthesis equals one” and choose **Format** for `cos(0)=1`. You can also say “natural log open parenthesis one close parenthesis equals zero”. [Dictate functions on Android and Windows](../unified/BETA-158.md#english)

In Mandarin mode, say 「得平方」 to add an exponent after a number already in the editor. Choose **Format** for `²` and insert it at the caret. For a whole equation in English, “two squared equals four” formats as `2²=4`.

The Mandarin phrase 「十六与四的商的平方」 formats as `(16÷4)²`. For 「二十四除以三与四的积」, check the suggested grouping `24÷(3×4)` before choosing **Apply formula**.

For an editable fraction in Word, press `Alt+=`, select UnicodeMath, enter a linear equation such as `a/(b+c)`, and convert it to Professional format. [Linear equations in Word](https://support.microsoft.com/en-us/word/linear-format-equations-using-unicodemath-and-latex-in-word)

If the draft shows F for “four” or N for “nine” in a short equation, choose **Format** to check the recording again. Review the proposed equation before choosing **Apply formula**. For algebra with letter names, add the Chinese + English speech pack and switch back to your usual recognition mode. [More dictation examples](../unified/BETA-175.md#english)

Say “capital R” or “lowercase R” to specify the case. If the draft spells the letter as a word, such as “capital are”, choose **Format**, check the suggested equation, and choose **Apply formula**. [Android typing and dictation examples](../unified/MATH-INPUT.md#english)

“The cube root of eight equals two” formats as `∛8=2`. In Mandarin mode, say 「九的平方根等于三」 for `√9=3` or 「八的立方根等于二」 for `∛8=2`. Speak both parentheses to group a fraction or arithmetic under the root. [Math input on Android and Windows](../unified/BETA-170.md#english)

Say “four lowercase A minus two equals six”, then choose **Format** for `4a−2=6`. If you leave the case unspecified, the formatter keeps the case shown in the draft. Review a lowercase suggestion before choosing **Apply formula**. For a radical covering all of `2x+5`, say “square root of opening parenthesis two x plus five closing parenthesis”. [Equation examples and Android keystrokes](../unified/BETA-172.md#english)

Choose **Format** to review formulas after dictation. For example, “8ight divided by open parenthsesis 2 y closed parenthesis equals 2” can produce a suggestion for `8÷(2y)=2`. Check the formula before choosing **Apply formula**. [Android and Windows instructions](../unified/BETA-174.md#english)

Say “lowercase X to the power of lowercase N” or “capital A subscript lowercase I”, then choose **Format** for `xⁿ` or `Aᵢ`. If the draft leaves the case ambiguous, check the suggested formula before choosing **Apply formula**. [Letter scripts and Android keystrokes](../unified/BETA-143.md#english)

In Mandarin, you can say “小写的字母 A 的下标是二” or “小写字母 X 的上标为负四”. Read the draft first, then choose **Format** for `a₂` or `x⁻⁴`. Dictate both scripts together with “大写字母 M 的下标为二，上标为四” for `M₂⁴`. [Examples and Android instructions](../unified/BETA-145.md#english)

In beta.163, say “x to the power of one hundred” or “a subscript one hundred and one”. Choose **Format** for `x¹⁰⁰` or `a₁₀₁`. A signed numeric script can contain up to four digits.

In a note, dictate “Define z subscript seventeen. Keep this value.” Choose **Format** to get `Define z₁₇. Keep this value.` “Define y superscript three” gives `Define y³`. Choose **Restore draft** to return to the original transcription.

To recheck a short English subscript, use **Add speech pack** to add the mixed speech pack, then switch to **English**. Say “capital A subscript lowercase I” and choose **Format**. If it suggests `Aᵢ`, check it before choosing **Apply formula**. The first recheck loads the second offline model. [Subscript review and Android instructions](../unified/BETA-144.md#english)

After choosing **Format**, pick a term from the dropdown and select **Apply term**. For example, check `gle drive → Google Drive` before accepting it. Apply suggestions one at a time. **Restore draft** brings back the original transcription.

Say “two plus two is four” and choose **Format** to get `2+2=4`. You can also say million and billion in an equation. When a number runs into an operator in a short English equation, **Format** can check the complete equation against a second reading of the same recording. For example, `OnePlus 7 equals 8` can get a `1+7=8` suggestion. After checking it, choose **Apply formula**. **Restore draft** brings the original back.

In Mandarin, “一又三分之一” formats as `(1+1/3)`. Review the proposed `7/(2+3)` for “二加三的和分之七”, then select **Apply formula**. “六加二的和加四加五的和等于十七” can give `(6+2)+(4+5)=17`. Speak both parentheses when the grouping needs to be explicit. Name both sums with “的和” to keep their grouping when dividing one by the other. [Formula examples](../unified/BETA-122.md#english)

Review the draft, place the caret in the receiving editor, and press **Ctrl+Alt+D**. Keep the dictation window running. The `--record-shortcut` and `--insert-shortcut` flags enable their respective shortcuts. Native Windows Edit and RichEdit controls that can scroll and fit the draft receive Unicode formulas and support their own undo command. Use **Copy** for browser editors or fields that cannot fit the draft. [Windows Edit control insertion](https://learn.microsoft.com/en-us/windows/win32/controls/em-replacesel) · [Windows text limits](https://learn.microsoft.com/en-us/windows/win32/controls/en-maxtext)

If a shortcut is unavailable, close the dictation window and run the launch command with `-RecordKey F9` to record with **Ctrl+Alt+F9**. Add `-InsertKey F10` if you also want to change the insertion shortcut. Choose a different letter or F1 through F11 for each action. The window displays the active combinations. [Windows hotkey registration](https://learn.microsoft.com/en-us/windows/win32/api/winuser/nf-winuser-registerhotkey)

Choose **Automatic**, **Mandarin**, or **English** from **Speech language**. Select **Add speech pack** and point it at the extracted mixed speech pack to enable **Chinese + English**. Switching modes preserves the draft and pending suggestions and applies to the next recording or WAV. The two-pack command below makes all modes available at launch. The interface follows the system language. Use `-UiLanguage en` or `-UiLanguage zh` to override it.

Start with `-Language zh` for Mandarin. For recordings longer than 24 seconds, Windows looks for pauses and decodes in segments of up to 24 seconds. The mixed speech pack segments recordings longer than 40 seconds. **Open WAV** and **Stop and transcribe** both produce one raw draft locally. Choose **Format** to review any formula suggestions.

For frequent Mandarin equations, extract the optional formula number review pack. Add `-NumberReviewDirectory 'D:\RimeLab\number-review'` to the launch command and keep your Mandarin dictation model in `-ModelDirectory`. **Format** can then recheck a possible missing multiplier in short dictation. The raw draft remains available. [Model and license](../unified/NUMBER-REVIEW-NOTICE.md)

The command below starts in mixed mode and also makes Mandarin and English available. SenseVoice from the offline speech pack can check numbers in short equations. Choose **Format** to review a proposed change and **Apply formula** to accept it. [Download the speech packs](../README.en.md#add-offline-packs)

```powershell
.\desktop\Start-Dictation.ps1 -ModelDirectory 'D:\RimeLab\x-asr' -ReviewSpeechModelDirectory 'D:\RimeLab\sensevoice'
```

### Precision English

Save the Parakeet v2 INT8 files `encoder.int8.onnx`, `decoder.int8.onnx`, `joiner.int8.onnx`, and `tokens.txt` in one folder. They take about 631 MiB. In the dictation window, select **Add speech pack**, choose that folder, and select **Precision English** under **Speech language**. Use **Chinese + English** for mixed dictation. [Pinned model files](https://huggingface.co/csukuangfj/sherpa-onnx-nemo-parakeet-tdt-0.6b-v2-int8/tree/84b478d541cdbf0c296a7ab5f1e20a6f8f998114) · [Model and license](https://huggingface.co/nvidia/parakeet-tdt-0.6b-v2)

This command starts with Mandarin and adds the English option. You can then switch to **Precision English**. Dictation starts with a raw draft. Choose **Format** to review possible formulas or terms. Switching modes preserves your current draft and suggestions.

```powershell
.\desktop\Start-Dictation.ps1 -ModelDirectory 'D:\RimeLab\sensevoice' -Language zh -EnglishAccuracyDirectory 'D:\RimeLab\parakeet-v2'
```

For an English-first launch, point `-ModelDirectory` directly at the Parakeet folder. Use `-ReviewSpeechModelDirectory` for a SenseVoice pack if you also want Mandarin and standard English available.

With the precision pack installed, try “energy calculation, eight times seven equals fifty-six joules” in standard English mode. For some equations up to eight seconds, **Format** rechecks the same recording. If the equation agrees in both readings, review a suggestion such as `8×7=56 J` and select **Apply formula**. The list shows any alternate homophone spelling. **Restore draft** recovers the initial transcript.

### Optional Mandarin review

Keep the pinned Fun-ASR-Nano INT8 files together, including the `Qwen3-0.6B` subfolder. They take about 1.01 GB. Add `-MandarinReviewDirectory 'D:\RimeLab\fun-asr-nano'` to the Mandarin launch command. The window first shows the original transcript. **Format** can then listen again on your computer. Check the surrounding words and choose **Apply selected change** to accept one suggestion at a time. **Restore draft** undoes these changes. [Pinned files](https://huggingface.co/csukuangfj/sherpa-onnx-funasr-nano-int8-2025-12-30/tree/6f16bd378457e13f36ccf3910df9017f96c346fb) · [Model and license](https://huggingface.co/FunAudioLLM/Fun-ASR-Nano-2512)

The first review loads the model. Each new recording is decoded independently with that model until you switch the dictation language or close the window. Formatting the same draft again reuses its recognition result.

Beta.75 verified the start and stop shortcuts, simulated audio capture, raw draft, formula formatting, insertion of `²`, and undo on a separate Windows desktop. It also verified insertion into a separate native editor process and guarded password and read-only fields and insertion during capture. Physical microphones and third-party editors still need testing. The second command above verifies the raw and formatted drafts in the terminal.

Beta.79 prepares the formatter in the background and reuses the alternate decoder after the first recheck in a window. Silent WAV tests covered start and stop, formula suggestions, insertion, undo, and raw draft restoration. [Silent comparison results](../unified/BETA-79.md#english)

### Phone and computer learning sync

Drive exchanges Chinese and English learning snapshots. Audio is processed on each device. Have Rime generate its local snapshots, run the `sync` command above to receive and publish, then run Rime sync again to merge the received snapshots. Use a device-specific folder mounted by Drive for desktop, a separate Rime sync directory, and your test Rime `installation_id`. Run `init` the first time with the same arguments. Windows Task Scheduler can run the command after local snapshot generation. The phone needs a Drive sign-in and access to the four files for its background sync. [Drive setup](../unified/README.md#有-google-账号时试用-drive-自动同步) · [USB setup](WINDOWS.en.md)

If Drive disconnects during an upload, restore the connection and rerun the same command. The script checks the partial file against its local recovery copy, then completes the existing file in place so the phone can use its original access grant. Keep `--recovery-dir` on your computer and use the same path for scheduled and manual runs. On Windows it defaults to `%LOCALAPPDATA%\SuishenInput\DriveRecovery`.
