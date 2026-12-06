# 随身输入 beta.140

[English](#english) · [Android 安装包](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.140/suishen-input-test-beta140-arm64.apk) · [SHA-256 校验](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.140/SHA256SUMS.txt)

已有隔离版时，打开 APK 后点「更新」。首次安装可在首页点「启用随身输入」，再点「选择随身输入」。

在「工具 → 输入模式 → 英文联想」里，可以省略下列缩写的撇号。按空格采用首选，点原拼写可按原样输入。在设置中关闭「英文拼写纠错」可关闭这些新增建议。

| 按键 | 首选 |
| --- | --- |
| `im`、`ive` | `I'm`、`I've` |
| `couldve`、`shouldve` | `could've`、`should've` |
| `whove`、`wholl` | `who've`、`who'll` |

跟 beta.139 对照，打包词库的 33 条缩写用例首选命中从 3 条增到 33 条，20 条常规输入的候选通过回归。在同一台 12 GB 隔离测试机上，两版都从空白词频开始，6 条原来漏掉的缩写现在都排首位，13 条常见输入的候选一致。`Ive` 等 4 种大小写写法也只显示一条修正候选。 [缩写测试用例](tests/keyboard-b140-contractions.tsv)

用桌面 Rime 加载两份 APK 的词库回放时，4,286 条全拼、小鹤双拼和英文旧用例的前七个候选一致。

中文模式里，输入数字 `2` 后打 `depingfang`，按空格得到 `2²`。小鹤双拼用 `depkfh`。Windows 听写使用 `Ctrl+Alt+R` 开始和结束录音，再点「整理」。手机和电脑通过专用 Drive 文件夹交换中英文词频。 [更多数学公式](BETA-139.md) · [Windows 口述与 Drive 设置](../desktop/DICTATION.md)

离线语音另外用同一模型和 174 段固定录音，在 Windows 回放比较了四个设置。两种扩大搜索的设置各从 273 处错误降到 267 处，但分别在快速中英混说和有噪声的中英混说中多错一处。两种留白惩罚设置也各有一组退步，正式配置使用原设置。全程静音。 [解码参数](https://github.com/k2-fsa/sherpa-onnx/blob/master/sherpa-onnx/python/sherpa_onnx/offline_recognizer.py)

## English

[简体中文](#随身输入-beta140) · [Android installer](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.140/suishen-input-test-beta140-arm64.apk) · [SHA-256 checksums](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.140/SHA256SUMS.txt)

For an existing test installation, open the APK and tap **Update**. On first install, enable Suishen Input from the home screen, then select it in the keyboard list.

In **Tools → Input mode → English suggestions**, type `im`, `ive`, `couldve`, or `shouldve` and press Space for `I'm`, `I've`, `could've`, or `should've`. Tap the typed spelling to keep it. Turn off **English spelling correction** in Settings to hide these new suggestions.

Against beta.139, the packaged dictionaries improved first-choice results from 3 to 33 out of 33 contraction cases and passed 20 ordinary-input checks. On the same isolated 12 GB phone, both versions started with empty learning data. All six previously missing contractions ranked first and the 13 ordinary inputs kept their candidates. Four case variants such as `Ive` showed the correction once. [Contraction test cases](tests/keyboard-b140-contractions.tsv)

Desktop Rime replayed the dictionaries from both APKs. The top seven candidates matched on 4,286 existing Full Pinyin, Xiaohe, and English cases.

To type `2²` in Chinese mode, enter `2`, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe and press Space. In the Windows dictation window, use `Ctrl+Alt+R` to start and stop a recording, then choose **Format**. A dedicated Drive folder can exchange Chinese and English learning snapshots. [More formula examples](BETA-139.md#english) · [Windows dictation and Drive setup](../desktop/DICTATION.md#english)

A silent Windows replay used the same offline model and 174 fixed clips to compare four decoder settings. The two wider searches each reduced the overall errors from 273 to 267. One added an error on fast mixed-language speech and the other added an error on noisy mixed-language speech. Each blank-penalty trial also regressed in at least one group. The preview uses the previous decoder settings. [Decoder parameters](https://github.com/k2-fsa/sherpa-onnx/blob/master/sherpa-onnx/python/sherpa_onnx/offline_recognizer.py)
