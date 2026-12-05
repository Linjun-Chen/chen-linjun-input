# 随身输入 1.0.0-beta.75

[English](#english) · [私人 GitHub 下载](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.75)

下载一个 ARM64 APK，打开后点「更新」即可覆盖同签名的测试版。之前导入的语音和词库增强包可以继续使用。Redmi 若出现系统更新提示，请先核对应用名和新版本，按「继续更新」完成。离线更新如需授权，在系统安装页点右上角「更多」，选择「单次安装授权」，再继续更新。

## 手机输入数学公式

- **平方**　先输入 `2`，全拼打 `depingfang`，小鹤双拼打 `depkfh`，再按空格得到 `2²`。也可以从「123」直接点 `²`、`³` 或 `√`。
- **多位上标、下标**　点「123」顶部的「上标」或「下标」，再输入数字和正负号。可以打出 `2⁻¹²`、`a₁₂`。再点一次选中的按钮回到普通数字。
- **口述**　长按空格说话，先看原稿，再点「整理」。例如「根号下的一百四十四等于十二」可整理为 `√(144)=12`。英文 “two to the third power equals eight” 可整理为 `2³=8`。英文数词支持零到九十九，例如 “two squared plus three squared equals thirteen” 可整理为 `2²+3²=13`。出现推测改词时，核对后再采用。公式以 Unicode 文本上屏，可换回原稿。

## Windows 和 Google Drive

在支持的 Windows 编辑框按两次 **Ctrl+Alt+R** 开始、停止听写，整理并核对后按 **Ctrl+Alt+D** 插入。也可从听写窗口复制到浏览器。语音和公式原稿在本机处理。 [Windows 安装和快捷键](../desktop/DICTATION.md)

Drive 专用目录交换中英文选词快照。已用合成词频验证四份文件的双向交换、SHA-256 回读和文件 ID 保留。登录 Drive 后可在手机授权四份文件并开启后台同步。本轮待验收物理麦克风与手机登录后的息屏同步。 [手机 Drive 步骤](README.md#有-google-账号时试用-drive-自动同步) · [USB 交换词频](README.md#用-usb-和电脑交换词频)

## 本轮对照

相同的 16 条合成口述公式，手机完整命中从 4 条提高到 11 条，Windows 从 4 条提高到 11 条。四条普通语句整理结果逐条一致。两端各通过 192 条文字公式和边界用例，Android 上另有 38 条固定音频的原稿与 beta.74 一致。静音样本用于对照公式整理，口误和识别错听仍需核对。

构建提交 `b1c804b2bbb4e58a062dee29fc148a07191e183d`

APK SHA-256 `aa4aa747ebbeaa42f3e54cd94fb68d2f0111509688d61d3e8eaba3f9dab3aca5`

## English

Download one ARM64 APK and choose **Update** on a test build with the same signature. Previously imported speech and dictionary packs remain available. On Redmi, check the app name and the new version in the system installer before continuing the update. If the offline installer asks for authorization, approve only this file for a single installation.

- **Square**　Type `2`, then `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space for `2²`. The **123** panel also offers `²`, `³` and `√`.
- **Multiple digits**　Choose **Superscript** or **Subscript** above the **123** keypad. Digits and signs switch to the selected form for expressions such as `2⁻¹²` and `a₁₂`. Tap the same button to return to ordinary numbers.
- **Dictate**　Hold Space, speak, review the original and choose **Format**. “Two to the third power equals eight” can become `2³=8`. English number words from zero through ninety-nine are supported. Confirm any suggested correction. You can restore the raw draft. The editor receives Unicode text.

On Windows, press **Ctrl+Alt+R** to start and again to stop recording in a supported editor. Review the text, then press **Ctrl+Alt+D** to insert it or use **Copy**. Speech and drafts are processed locally. The Drive exchange uses four Chinese and English learning snapshots. A synthetic exchange verified the file IDs and SHA-256 readback. Physical microphones and signed-in Android screen-off sync still need acceptance testing. [Windows setup](../desktop/DICTATION.md#english)

On 16 identical synthetic formula recordings, exact matches rose from 4 to 11 on the phone and from 4 to 11 on Windows. Four ordinary speech controls matched their previous formatting, 192 text fixtures passed on each platform, and 38 archived PCM drafts on Android matched beta.74.
