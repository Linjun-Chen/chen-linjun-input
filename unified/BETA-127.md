# 随身输入 beta.127

[English](#english) · [下载一个 Android APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.127/suishen-input-test-beta127-arm64.apk) · [SHA-256 校验](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.127/SHA256SUMS.txt)

1. 在手机文件管理里打开 APK，点「安装」或「更新」。
2. 首次安装时，打开 App，点「启用随身输入」，然后在系统键盘列表选中它。回到首页点「试打」。

## 小鹤混输

在「键盘 → 输入与候选 → 输入方案」选小鹤双拼。打到英文时长按左下角的「分词」切大写，再长按一次回到小写。常见缩写也可在两端各点一次「分词」。

| 试打 | 候选 |
| --- | --- |
| `xqliUARTjpkz` | 修理 UART 接口 |
| `duquIIRxiuu` | 读取 IIR 系数 |
| `dciuPDFbcgc` | 导出 PDF 报告 |
| `vcdcDisplayPortjpkz` | 找到 DisplayPort 接口 |
| `uiysLaTeXgsui` | 使用 LaTeX 公式 |
| `ceui'uart'jpkz` | 测试 UART 接口 |

这一版补充了 66 个缩写和工具名的识别写法。缩写能为相邻中文提供线索。例如，`UART` 后的「接口」优先，「借口」也可选。带小写的英文名称可保留实际输入的大小写。 [新增试打题](tests/keyboard-b127-xiaohe-context.tsv) · [完整验收附件](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.127)

## 公式、电脑听写和词频

要打 `2²`，先输入 `2`，再打全拼 `depingfang` 或小鹤 `depkfh`，按空格。直接输入 `xdepingfang` 或 `xdepkfh` 可以打出 `x²`。 [更多数学用法](BETA-111.md#安装与试打)

手机长按空格后口述算式。电脑打开 Windows 听写预览，用 **Ctrl+Alt+R** 开始或结束听写。看到原稿后点「整理」，再核对并采用建议。 [Windows 听写下载](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.124/suishen-input-windows-beta124-preview.zip) · [Windows 操作指引](../desktop/DICTATION.md)

电脑和手机可通过专用 Drive 目录交换中英文词频。没有 Google 账号的手机可接 USB。 [Drive 配对](README.md#有-google-账号时试用-drive-自动同步) · [USB 配对](../desktop/WINDOWS.md)

## English

[简体中文](#随身输入-beta127) · [Download one Android APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.127/suishen-input-test-beta127-arm64.apk) · [SHA-256 checksums](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.127/SHA256SUMS.txt)

1. Open the APK in the phone's file manager and tap **Install** or **Update**.
2. On first install, open the app, tap **Enable Suishen Input** and select it in Android's keyboard picker. Return to **Practice**.

### Mixed input in Xiaohe

Choose Xiaohe Double Pinyin in **Keyboard → Input and candidates → Input scheme**. Hold the split key at the bottom left to enter capitals. Hold it again to switch back. Tap the split key to place an apostrophe on each side of a recognized abbreviation.

| Try these keys | Candidate |
| --- | --- |
| `xqliUARTjpkz` | 修理 UART 接口 |
| `duquIIRxiuu` | 读取 IIR 系数 |
| `dciuPDFbcgc` | 导出 PDF 报告 |
| `vcdcDisplayPortjpkz` | 找到 DisplayPort 接口 |
| `uiysLaTeXgsui` | 使用 LaTeX 公式 |
| `ceui'uart'jpkz` | 测试 UART 接口 |

This release recognizes 66 additional abbreviation and name forms. A nearby recognized term can help rank Chinese homophones. After UART, 接口 appears first and 借口 remains available. Mixed-case names can keep the casing you type. [New practice inputs](tests/keyboard-b127-xiaohe-context.tsv) · [Verification files](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.127)

### Maths, Windows dictation and learned words

Enter `2`, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, then press Space for `2²`. Type `xdepingfang` or `xdepkfh` for `x²`. [More ways to type maths](BETA-111.md#english)

Hold Space on Android to dictate. In the Windows preview, use **Ctrl+Alt+R** to start or stop. Review the original transcript and choose **Format** to see the proposed equation. [Windows dictation download](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.124/suishen-input-windows-beta124-preview.zip) · [Windows guide](../desktop/DICTATION.md#english)

A dedicated Google Drive folder can exchange learned Chinese and English words with a phone. A phone without a Google account can use USB pairing. [Drive setup](README.md#有-google-账号时试用-drive-自动同步) · [USB setup](../desktop/WINDOWS.en.md)
