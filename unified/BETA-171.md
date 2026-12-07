# 随身输入 beta.171

[English](#english) · [Android APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.171/suishen-input-test-beta171-arm64.apk) · [Windows 听写试用包](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.171/suishen-input-windows-beta171-dictation-preview.zip)

## 手机打公式

输入底数后，用全拼打 `depingfang` 或小鹤打 `depkfh`，按空格追加 `²`。键盘「123」页也能直接点 `²`。

| 想输入 | 雾凇全拼 | 小鹤双拼 |
| --- | --- | --- |
| `2²` | 先打 `2`，再打 `depingfang` | 先打 `2`，再打 `depkfh` |
| `3x²+2x=9` | `sanxdepingfangjiaerxdengyujiu` | `sjxdepkfhjxerxdgyujq` |
| `5y²−2y=6` | `wuydepingfangjianerydengyuliu` | `wuydepkfhjmerydgyulq` |

全拼和小鹤的 24 条新增系数算式测试均为首选，旧版是 0 条。另有 4,617 条原有输入和边界样本的候选通过对照。输出是可复制的 Unicode 文本。 [根号、幂和键码](BETA-168.md) · [分式与上下标](BETA-152.md)

## 手机和电脑口述

手机长按空格。Windows 在支持的编辑框按 **Ctrl+Alt+R** 开始录音，再按一次出原稿。两端都在本地处理音频，先看到原稿，再点「整理」。整理保留识别到的字母大小写，可以编辑或换回原稿。

| 原稿 | 整理结果 |
| --- | --- |
| 得平方 | `²` |
| 三 x 的平方加二 x 等于九 | `3x²+2x=9` |
| 根号下左括号二 x 加五右括号等于三 | `√(2x+5)=3` |
| 六除以左括号二 x 右括号等于一 | `6÷(2x)=1` |

根式或除法的范围需要表达清楚时，读出「左括号」和「右括号」。Windows 可按 **Ctrl+Alt+D** 插入到支持的原生编辑框，其他编辑框可复制粘贴。 [模型、安装和快捷键](../desktop/DICTATION.md)

## 通过 Drive 交换词频

电脑先用 Rime 生成两份词频快照，再用 Windows 试用包内的 `desktop/exchange.py init` 在专用 Drive 目录建好四个文件。手机登录 Drive，在「词频 → Google Drive → 连接四份 Drive 快照」授权四个文件。之后手机安排后台同步，Windows 可用计划任务调用 `sync` 并让 Rime 合并收到的词频。使用隔离测试的 Rime 同步目录和设备身份。当前测试机可走 USB。 [Drive 设置](README.md#有-google-账号时试用-drive-自动同步) · [Windows 命令](../desktop/DICTATION.md#手机和电脑交换词频) · [USB 设置](../desktop/WINDOWS.md)

## English

[简体中文](#随身输入-beta171) · [Android APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.171/suishen-input-test-beta171-arm64.apk) · [Windows dictation preview](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.171/suishen-input-windows-beta171-dictation-preview.zip)

To append `²`, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe after the base, then press Space. The Android **123** panel also has a `²` key.

| Equation | Full Pinyin | Xiaohe |
| --- | --- | --- |
| `3x²+2x=9` | `sanxdepingfangjiaerxdengyujiu` | `sjxdepkfhjxerxdgyujq` |
| `5y²−2y=6` | `wuydepingfangjianerydengyuliu` | `wuydepkfhjmerydgyulq` |

The equation was the first candidate in all 24 new coefficient cases across both layouts, up from zero. A further 4,617 existing and boundary cases passed the candidate comparison. [Keystrokes for roots and powers](BETA-168.md#english) · [Fractions and scripts](BETA-152.md#english)

Hold Space on Android to dictate. In a supported Windows editor, press **Ctrl+Alt+R** to record and press it again for the raw draft. Choose **Format** when the draft reads “three x squared plus two x equals nine” for `3x²+2x=9`. Say both parentheses to group the denominator or the expression under a root. Both devices process speech locally. Formatting preserves the letters’ case in the draft. You can edit or restore the draft. On Windows, press **Ctrl+Alt+D** to insert the text in a supported native field, or copy and paste. [Windows setup and voice models](../desktop/DICTATION.md#english)

Google Drive exchanges Chinese and English learning snapshots. Generate both Rime snapshots on Windows and run `desktop/exchange.py init` to set up the four files in a dedicated folder. On Android, sign in to Drive and link the four files to schedule background sync. Windows can schedule the `sync` command after Rime exports its snapshots. Use a separate Rime sync directory and installation ID for testing. USB works without a Google account. [Drive commands](../desktop/DICTATION.md#phone-and-computer-learning-sync) · [USB setup](../desktop/WINDOWS.en.md)
