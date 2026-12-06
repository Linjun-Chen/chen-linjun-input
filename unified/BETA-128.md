# 随身输入 beta.128

[English](#english) · [下载 Android APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.128/suishen-input-test-beta128-arm64.apk) · [SHA-256 校验](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.128/SHA256SUMS.txt)

1. 在手机的文件管理器打开 APK，点「安装」或「更新」。这份 APK 是隔离测试版。
2. 首次安装时打开随身输入测试版，点「启用随身输入」，在系统键盘列表选中它。词库就绪后点「试打」。

## 中英混输

在「键盘 → 输入与候选 → 输入方案」选雾凇全拼或小鹤双拼。打到缩写时长按左下角的「分词」切入大写，再长按一次回小写，把整句连续打完。

| 全拼 | 小鹤双拼 | 想输入的句子 |
| --- | --- | --- |
| `chonglianVPNhouzaishi` | `islmVPNhzzdui` | 重连 VPN 后再试 |
| `VPNlianjieyihuifu` | `VPNlmjpyihvfu` | VPN 连接已恢复 |
| `dakaiWordhouzaidaoruPDFbaogao` | `dakdWordhzzddcruPDFbcgc` | 打开 Word 后再导入 PDF 报告 |

这版改进了中英文交界处的语序和同音词排序。比如在完整输入「重连 VPN 后再试」时，「后再试」会排在同音候选前。原来的读法仍可从候选中选择。 [248 条试打键序](tests/keyboard-b128-mixed-clauses.tsv) · [验收附件](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.128)

## 数学、电脑听写和词频

要打 `2²`，先输入 `2`，再打「的平方」并按空格。全拼用 `depingfang`，小鹤用 `depkfh`。变量和拼音也可一起打，例如 `xdepingfang` 会输入 `x²`。键盘的「123」页也有 `²`。 [立方、上下标和其他符号](BETA-111.md#安装与试打)

装好离线语音包后，手机长按空格听写。Windows 试用窗口用 **Ctrl+Alt+R** 开始或结束听写。以「三的平方等于九」为例，先看原稿，再点「整理」和核对 `3²=9`。在支持的 Windows 编辑框使用 **Ctrl+Alt+D** 插入，也可复制后粘贴。 [Windows 听写试用下载](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.124/suishen-input-windows-beta124-preview.zip) · [Windows 听写指引](../desktop/DICTATION.md)

手机和电脑可用专用的 Google Drive 目录交换中英文学习词频。录音和稿件由各设备本地处理。没有 Google 账号的手机可通过 USB 交换词频。 [Drive 配对与后台同步](README.md#有-google-账号时试用-drive-自动同步) · [USB 交换](../desktop/WINDOWS.md)

## English

[简体中文](#随身输入-beta128) · [Download the Android APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.128/suishen-input-test-beta128-arm64.apk) · [SHA-256 checksums](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.128/SHA256SUMS.txt)

1. Open the APK in the phone's file manager and choose **Install** or **Update**. This is the isolated test build.
2. On a first install, open the app, select **Enable Suishen Input**, then choose it in Android's keyboard picker. Open **Practice** once the dictionary is ready.

### Mixed input

Choose Full Pinyin or Xiaohe Double Pinyin under **Keyboard → Input and candidates → Input scheme**. Hold the split key at the lower left to enter capitals for an abbreviation. Hold it again to return to lowercase and continue typing.

| Full Pinyin | Xiaohe | Expected text |
| --- | --- | --- |
| `chonglianVPNhouzaishi` | `islmVPNhzzdui` | 重连 VPN 后再试 |
| `VPNlianjieyihuifu` | `VPNlmjpyihvfu` | VPN 连接已恢复 |
| `dakaiWordhouzaidaoruPDFbaogao` | `dakdWordhzzddcruPDFbcgc` | 打开 Word 后再导入 PDF 报告 |

The release improves homophone ranking around English terms. For example, in 重连 VPN 后再试, 后再试 can rank ahead of other readings for those keys. You can still choose the engine's original reading from the candidates. [248 practice inputs](tests/keyboard-b128-mixed-clauses.tsv) · [Verification files](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.128)

### Maths, Windows dictation and learned words

Enter `2`, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, then press Space for `2²`. For `x²`, type `xdepingfang` or `xdepkfh`. The **123** layout also has a `²` key. [Cubes, subscripts and other symbols](BETA-111.md#english)

With an offline speech pack installed, hold Space on Android to dictate. In the Windows preview, use **Ctrl+Alt+R** to start or stop dictation. Review the raw draft before choosing **Format** and checking the resulting equation such as `3²=9`. Use **Ctrl+Alt+D** to insert it into a supported Windows editor, or copy and paste. [Windows dictation download](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.124/suishen-input-windows-beta124-preview.zip) · [Windows guide](../desktop/DICTATION.md#english)

Android and Windows can exchange learned Chinese and English words through a dedicated Google Drive folder. Recordings and transcripts stay on their respective devices. Use USB to exchange learned words with a phone without a Google account. [Drive setup and background sync](README.md#有-google-账号时试用-drive-自动同步) · [USB setup](../desktop/WINDOWS.en.md)
