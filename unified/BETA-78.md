# 随身输入 1.0.0-beta.78

[English](#english) · [私人 GitHub 下载](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.78)

## 手机输入平方和公式

1. 打开 ARM64 APK，更新同签名的测试版。已安装的语音模型和词库增强包可以继续用。
2. 先输 `2`。全拼打 `depingfang`，小鹤双拼打 `depkfh`，然后按空格得到 `2²`。也可以打开「123」，点平方、立方、根号或上标、下标。
3. 长按空格口述「二的平方等于四」，先看原稿，再点「整理」得到 `2²=4`。

「五百分之二加五百分之三等于百分之一」可能先整理成 `52%+53%=1%`。出现「核对数字」时，对照建议 `2/500+3/500` 后再采用。确认后得到 `2/500+3/500=1%`。可以保留原读数，也可以恢复原稿。千位或万位中带「零十」的表达也支持，例如「三千零十二」是 `3012`。

## Windows 离线听写

解压试用包，运行 `desktop/Start-Dictation.ps1`，选择现有离线模型目录。在支持的编辑框按 **Ctrl+Alt+R** 开始或结束听写。核对稿件后用 **Ctrl+Alt+D** 插入，或复制到任意编辑框。 [Windows 设置](../desktop/DICTATION.md)

手机与电脑各自离线识别语音。Drive 的专用目录用于同步中英文词频。新包在隔离环境从 Drive 收到两份合成快照，重复运行收到零份。无 Google 账号时可以用 USB 交换词频。实际麦克风和手机登录 Drive 后的息屏同步仍待验收。 [Drive 设置](README.md#有-google-账号时试用-drive-自动同步) · [USB 设置](../desktop/WINDOWS.md)

## 静音对照

先固定 26 段新公式文本和 10 段普通口述文本，各生成两种录音。两版使用同一批 PCM 和同一模型，在隔离 Windows 桌面和 12 GB Redmi Note 12 Turbo 静音测试。下表以确认公式建议后的完整文本计分。

| 平台 | beta.77 新公式 | beta.78 新公式 | 旧公式对照 |
| --- | ---: | ---: | ---: |
| Android | 25/52 | 48/52 | 64/74 → 71/74 |
| Windows | 22/52 | 46/52 | 61/74 → 68/74 |

两端各 46 段普通口述的输出逐条一致，保持了原先正确的公式。Android 另验证 38 段离线语音回归、全拼和双拼快捷输入以及符号页。Windows 验证建议确认、插入、撤销、还原和离线启动。

Android 的 87 段配对复听耗时中位数为 1.84 秒和 1.85 秒。仍有错例，例如「八千零十一乘一」中的 1 被漏听。

USB 调试时，测试机点开 APK 后仍停在文件列表。用 `adb install --no-streaming -r` 安装已校验的测试包，在手机上核对应用名称并确认。安装后读回包的校验值，确保测试的是同一份安装包。

构建提交 `a4b16d766cfa617af34320eb4bc1874f55d96f86`。安装包校验见发行页的 `SHA256SUMS.txt`。

## English

Open one ARM64 APK to update the Android test app signed with the same key. Reuse the installed offline voice model and dictionaries.

Type `2`, then `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space for `2²`. Open **123** for formula symbols, superscripts, and subscripts.

Hold Space to dictate, review the raw transcript, then choose **Format**. If a short Mandarin formula contains several uncertain numbers, review the combined suggestion before applying it. You can keep either reading and restore the raw draft at any time.

On Windows, extract the preview, run `desktop/Start-Dictation.ps1`, and choose your offline model folder. Press **Ctrl+Alt+R** to start or stop dictation. After reviewing the draft, press **Ctrl+Alt+D** to insert into a supported editor or use **Copy**. [Windows setup](../desktop/DICTATION.md#english)

Drive exchanges Chinese and English learning snapshots. Speech recognition runs locally on each device. Windows received two synthetic snapshots and skipped both on a second run. USB is available on phones without a Google account. Physical microphones and signed-in Android screen-off sync still need testing.

The silent comparison used 52 frozen synthetic formula clips. Exact matches after confirmation improved from 25/52 to 48/52 on the 12 GB Redmi Note 12 Turbo and from 22/52 to 46/52 on Windows. In each comparison, 46 ordinary control clips matched the previous output and all previously correct formulas stayed correct. Android passed 38 other speech regressions and on-device math typing checks. Windows passed insert, undo, raw draft restoration and offline launch on a separate desktop.

The median review time across the 87 paired Android clips was 1.84 s before and 1.85 s after. One remaining error was a missing `1` in “8011 times one”.
