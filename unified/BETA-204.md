# 随身输入 beta.204

[English](#english)

## 安装和试用

1. 安卓打开 `suishen-input-test-beta204-arm64.apk` 安装或覆盖更新。首次使用时，按首页提示启用随身输入。打字和数学符号已经在 APK 里。
2. 英语听写可在**键盘 → 离线增强包 → 下载与管理**导入已有的精准英语 ZIP。Windows 解压预览包，运行 `desktop/Start-Dictation.ps1`，在窗口里点「添加语音包」选择解压后的模型文件夹。 [安卓语音包](BETA-198.md) · [Windows 设置和快捷键](../desktop/DICTATION.md)
3. 用常规英语说 “Energy calculation, eight times seven equals fifty-six joules”。先看到原稿，点「整理」后核对 `8×7=56 J`，再采用。点「换回原文」或「换回原稿」可撤销。

装好精准英语包后，某些不超过八秒的英文能源算式可以复听。两次识别的算式和结果必须一致，且第二次听到焦耳才给出单位建议。如果原稿已经听成 `joules`，标题又没报出单位，页面可同时显示 `J` 与 `jewels` 写法。要把单位说清楚，可以用 “Energy in J”。 [更多数学输入示例](MATH-INPUT.md)

## 同样本静音测试

| 测试项 | Redmi Note 12 Turbo | Windows 隔离编辑器 |
| --- | ---: | ---: |
| 正确能源算式建议，beta.203 → beta.204 | 0/40 → 7/40 | 0/40 → 7/40 |
| 宝石计数出现正确备选 | 2 | 2 |
| 边界样本新增的误建议 | 0/36 | 0/36 |
| 独立真人英文错词，常规 → 精准 | 142/2475 (5.74%) → 52/2475 (2.10%) | 143/2475 (5.78%) → 54/2475 (2.18%) |

公式对照采用两种合成声音的 76 份同一批 PCM。安卓核验了 11 次采用并恢复，28 次复听的耗时中位数约 2.7 秒。Windows 验证了公式和同音备选的选取、插入和撤销。两版在 76 段上的初次识别文本逐字相同。两条宝石计数仍会先听成 `joules`，整理后可选回 `jewels`。新增的正确公式建议在这批样本里都来自同一种合成声音。

独立英文测试用 LibriSpeech 的 146 段真人录音，覆盖 73 名说话者，常规与精准是同一套软件里的两种模式。键盘和听写预览另通过 3,709 项文字检查和 41 项 Windows 单元测试。实体麦克风链路待验收。下载文件可用 `SHA256SUMS.txt` 核对。 [LibriSpeech 数据集](https://www.openslr.org/12/) · [Parakeet v2 模型与许可](https://huggingface.co/nvidia/parakeet-tdt-0.6b-v2)

## English

### Install and try it

1. On Android, open `suishen-input-test-beta204-arm64.apk` to install or update. Follow the prompts to enable the keyboard on first launch. The APK includes typing and maths symbols.
2. To add precision English on Android, import the existing ZIP in **Keyboard → Offline packs → Downloads and installed packs**. On Windows, extract the preview, run `desktop/Start-Dictation.ps1`, and use **Add speech pack** to select the extracted model folder. [Android speech pack](BETA-198.md#english) · [Windows setup and shortcuts](../desktop/DICTATION.md#english)
3. In standard English, try saying “Energy calculation, eight times seven equals fifty-six joules.” Wait for the raw draft, select **Format**, and check `8×7=56 J` before applying it. **Restore original** or **Restore draft** recovers the initial transcript.

With the precision pack installed, Format can recheck some English energy equations of up to eight seconds. A unit suggestion requires the same operands, operation, and result in both transcripts and an explicit reading of joules in the second transcript. An energy heading without a stated unit can show `J` and `jewels` as separate choices. Say “Energy in J” to state the unit. [Maths input examples](MATH-INPUT.md#english)

### Paired silent replay

| Outcome | Redmi Note 12 Turbo | Isolated Windows editor |
| --- | ---: | ---: |
| Correct energy formula suggestion, beta.203 → beta.204 | 0/40 → 7/40 | 0/40 → 7/40 |
| Jewel counts with correct spelling available | 2 | 2 |
| New incorrect suggestions among controls | 0/36 | 0/36 |
| Independent human English word errors, standard → precision | 142/2475 (5.74%) → 52/2475 (2.10%) | 143/2475 (5.78%) → 54/2475 (2.18%) |

Both versions received the same 76 PCM files from two synthetic voices, and their initial drafts matched exactly. Android verified 11 apply-and-restore actions. The median time across 28 Android rechecks was 2.7 seconds. Windows verified selecting, inserting, and undoing formulas and alternate spellings. Two gem counts still produced `joules` in the draft and now offer `jewels` as a choice. The added correct equation suggestions on this set all came from one synthetic voice.

The separate English comparison used 146 LibriSpeech recordings from 73 speakers to compare two existing modes. The build also passed 3,709 text checks and 41 Windows unit tests. A live microphone session is still pending. Use `SHA256SUMS.txt` to verify the files. [LibriSpeech corpus](https://www.openslr.org/12/) · [Parakeet v2 model and license](https://huggingface.co/nvidia/parakeet-tdt-0.6b-v2)
