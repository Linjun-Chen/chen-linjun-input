# 随身输入 1.0.0-beta.77

[English](#english) · [私人 GitHub 测试版](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.77)

## 手机打平方

1. 打开一个 ARM64 APK，按提示更新同签名测试版。已装好的语音和词库增强包可继续用。
2. 先打 `2`，切回拼音。全拼打 `depingfang`，小鹤双拼打 `depkfh`，按空格上屏 `2²`。也可以打开「123」直接点 `²`、`³` 或 `√`。
3. 长按空格口述「二的平方等于四」。先看原稿，再点「整理」得到 `2²=4`。短段普通话出现「核对数字」时，先比对两个读数，再选择采用或保留。可以换回原稿。

## Windows 离线听写

解压试用包，运行 `desktop/Start-Dictation.ps1`，选择离线语音模型目录。支持的编辑框用 **Ctrl+Alt+R** 开始和停止录音，核对整理稿后用 **Ctrl+Alt+D** 插入。浏览器可用「复制」再粘贴。 [Windows 安装和快捷键](../desktop/DICTATION.md)

例如，「两百分之一乘四等于五十分之一」可能先写成 `21%乘4等于50分之1。`。点「整理」后，复听发现读数有歧义时会提示 `21% → 1/200`。确认后得到 `1/200×4=1/50`。

## 手机和电脑同步

语音在各自设备上识别。两端通过 Drive 专用目录交换中英文选词快照。Windows 已用四份合成快照验证文件校验和、收件与去重。没有 Google 账号的测试手机可通过 USB 交换词频。手机登录 Drive 后的息屏同步与实际麦克风仍待验收。 [Drive 设置](README.md#有-google-账号时试用-drive-自动同步) · [USB 设置](../desktop/WINDOWS.md)

## 静音对照

在 12 GB Redmi Note 12 Turbo 和隔离 Windows 桌面上，用同一批合成语音和相同的模型文件对照 beta.76。新冻结的 44 条公式收录分数、小数、百分数、括号和中英混说。

| 平台 | beta.76 完整公式 | beta.77 整理后 | beta.77 确认建议后 |
| --- | ---: | ---: | ---: |
| Android | 24/44 | 33/44 | 37/44 |
| Windows | 23/44 | 31/44 | 35/44 |

各端此前已正确的公式均保留，26 条普通语句整理结果逐条一致。两端分别提出 4 条新题数字建议，核对后全部正确。Android 另通过 38 段离线语音回归，并实际用全拼、小鹤和符号页输入 `2²`、`2³` 和 `x²+y³`。Windows 另验证插入、撤销、换回原稿和词频收件去重。

构建提交 `bb64afa41b6288b223d3702d22f7bae34939b31f`。下载校验见发行页的 `SHA256SUMS.txt`。

## English

Open one ARM64 APK to update the Android test app signed with the same key. Type `2`, then `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space for `2²`. Open **123** for superscripts and square roots.

With an offline speech pack installed, hold Space to dictate. Review the original draft, then choose **Format**. For a short Mandarin formula, Format may replay the utterance locally and suggest a number correction. Compare the readings and choose whether to apply the suggestion. You can restore the original draft.

On Windows, extract the preview, run `desktop/Start-Dictation.ps1`, and choose the local model folder. Use **Ctrl+Alt+R** to start or stop in a supported editor. After reviewing the draft, use **Ctrl+Alt+D** to insert it, or choose **Copy** for a browser editor. [Windows setup](../desktop/DICTATION.md#english)

Each device recognizes its own audio locally. A dedicated Drive folder exchanges Chinese and English learning snapshots. Windows verified four synthetic snapshots and skipped duplicate downloads. USB works without a Google account on the phone. Physical microphones and signed-in Android screen-off sync still need testing. [Drive setup](../desktop/DICTATION.md#english)

On 44 frozen synthetic formulas, exact matches after confirmation rose from 24 to 37 on the 12 GB Redmi Note 12 Turbo and from 23 to 35 on Windows, compared with beta.76. The two platforms kept all previously correct answers and matched the previous release on 26 ordinary dictation controls. Android also passed 38 replay regressions and on-device formula typing checks. Windows passed formula insertion, undo, and original draft restoration on a separate desktop.
