# beta.199 数学输入、Windows 听写与专业词库

[English](#english) · [更多数学键码与口述示例](MATH-INPUT.md)

## 手机

安装 `suishen-input-test-beta199-arm64.apk`。它已包含键盘、数学输入和本轮专业词库。已有同签名测试版可直接更新。首次安装，在 Android 输入法设置启用「随身输入（测试版）」，然后在键盘选择器切换。

| 要输入 | 全拼 | 小鹤双拼 |
| --- | --- | --- |
| `2²` | 先打 `2`，再打 `depingfang`，按空格 | 先打 `2`，再打 `depkfh`，按空格 |
| `3x²+2x=9` | `sanxdepingfangjiaerxdengyujiu` | `sjxdepkfhjxerxdgyujq` |
| `(2/5)x` | `wufenzhierx` | `wuffvierx` |

整条公式可点候选上屏。在「123」页也可直接点 `²`。听写首次使用需从「语音 → 获取离线语音包」导入模型并允许麦克风。之后可长按空格听写。显示原稿后点「整理」，核对公式或术语建议后采用。

## 词库与回归

本版加入 5,614 个土木工程词和 1,685 个社会学词。初始权重为 1，保留由选词积累的个人排序。在相同的空白学习状态下，两种方案共 14,598 条新增词全码的前七命中从 6,555 条增至 14,598 条。230 条公式候选页和 2,497 条日常前缀样本的首选与命中结果保持一致。45 个会影响旧词首选的词留在筛选清单中。 [词库来源和授权](dictionaries/SOURCES.md)

## Windows 和同步

运行 Windows 听写试用包中的 `desktop/Start-Dictation.ps1`，选本地语音模型。启用快捷键后，按 `Ctrl+Alt+R` 开始录音，说「得平方」，结束后点「整理」。把光标放在 `2` 后，按 `Ctrl+Alt+D` 可在支持的编辑框插入 `²`，也可复制给其他应用。 [Windows 试用步骤](../desktop/DICTATION.md)

Google Drive 交换中文和英文选词记录。语音在手机和 Windows 各自离线识别。没有 Google 账号的手机可用 USB 和电脑交换词频。手机直接后台同步需要联网、登录 Drive、授权交换文件并完成真机验证。 [USB 设置](../desktop/WINDOWS.md) · [Drive 设置](README.md#有-google-账号时试用-drive-自动同步)

## English

Install `suishen-input-test-beta199-arm64.apk` for the keyboard, maths input, and the glossary additions. The APK updates an existing test build signed with the same certificate. On a fresh installation, enable the test keyboard in Android settings and select it in the keyboard picker.

| Result | Full Pinyin | Xiaohe |
| --- | --- | --- |
| `2²` | Type `2`, then `depingfang` and Space | Type `2`, then `depkfh` and Space |
| `3x²+2x=9` | `sanxdepingfangjiaerxdengyujiu` | `sjxdepkfhjxerxdgyujq` |
| `(2/5)x` | `wufenzhierx` | `wuffvierx` |

Tap a candidate to insert the equation. The **123** panel includes `²`. For first-time dictation, import the offline speech pack from **Voice → Get offline speech pack** and grant microphone access. Hold Space to dictate. After the raw draft appears, choose **Format** and review any formula or term suggestions.

The update adds 5,614 civil engineering terms and 1,685 sociology terms at initial weight 1. In a matched replay with empty learning data, full-code hits in the first seven candidates increased from 6,555 to 14,598 across the two layouts. The comparison covered 230 maths cases and 2,497 everyday prefixes. The manifest records 45 terms held back to preserve existing first choices. [Sources and license](dictionaries/SOURCES.md)

On Windows, run `desktop/Start-Dictation.ps1` from the preview kit and choose a local speech model. With shortcuts enabled, use `Ctrl+Alt+R` to record. Say “squared”, stop, and choose **Format**. Place the caret after `2` and use `Ctrl+Alt+D` in a supported editor, or copy the formula. [Windows dictation](../desktop/DICTATION.md#english)

Drive exchanges Chinese and English learning snapshots. Each device processes audio locally. Use USB when the phone has no Google account. Android background Drive sync needs a connection, a Drive sign-in, permission for the exchange files, and an on-device check. [USB setup](../desktop/WINDOWS.en.md) · [Drive setup](../desktop/DICTATION.md#phone-and-computer-learning-sync)
