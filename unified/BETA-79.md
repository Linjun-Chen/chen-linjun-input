# 随身输入 1.0.0-beta.79

[English](#english) · [私人 GitHub 下载](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.79)

## 手机输入平方

1. 打开本版 ARM64 APK 即可更新同签名测试版。已装好的词库和离线模型可以继续用。
2. 先输 `2`。全拼输入 `depingfang`，小鹤双拼输入 `depkfh`，按空格上屏 `2²`。「123」里也能点平方、立方、根号或连续使用上标、下标。
3. 长按空格，说「二的平方等于四」，先看原稿。点「整理」得到 `2²=4`。看到「核对数字」时，可以先检查再采用，也可以换回原稿。

短公式里，第一次识别可能把「三千零十」压成 300。这一版也会复听此类三位数，从音频找到有依据的读数，再给出供确认的建议。

## 电脑离线听写和词频同步

解压 Windows 试用包，运行 `desktop/Start-Dictation.ps1` 并选择离线模型。支持的编辑框里，**Ctrl+Alt+R** 开始或结束录音。看完原稿可以点「整理」，核对后用 **Ctrl+Alt+D** 插入，或复制到编辑器。窗口会预编译整理程序，首次复听后在同一窗口复用解码器。 [Windows 设置](../desktop/DICTATION.md)

Windows 从专用 Google Drive 目录读到了两份合成词频快照，再运行时跳过重复内容。Drive 用于同步中英文选词记录，语音由两台设备各自在本地处理。手机没有 Google 账号时可通过 USB 交换。登录后的息屏自动同步及新版的实际麦克风链路待验收。 [Drive 设置](README.md#有-google-账号时试用-drive-自动同步) · [USB 设置](../desktop/WINDOWS.md)

## 静音对照

固定 26 段新公式文本和 10 段新普通口述，每段两种合成录音。两版用相同的 PCM 和离线模型，另对照此前固定的 172 段录音。公式以确认建议后的完整文本计分。

| 平台 | 新公式 beta.78 → beta.79 | 旧公式 beta.78 → beta.79 |
| --- | ---: | ---: |
| 12 GB Redmi Note 12 Turbo | 38/52 → 43/52 | 119/126 → 120/126 |
| Windows | 41/52 → 45/52 | 114/126 → 115/126 |

各平台的 244 段原稿都逐条一致，66 段普通口述的整理结果一致，原先正确的公式继续通过。Android 另通过 38 段语音回归和平方、立方、上标键的真机操作检查。三个离线模型仍可能将「乘一」听成「乘以」。

Windows 在独立桌面用同一组 8 段 WAV 测两遍，第二遍交换版本顺序。下列为点「整理」到显示结果的中位时间，单位为秒。

| 场景 | beta.78 → beta.79 |
| --- | ---: |
| 同一窗口首次复听公式 | 4.10 → 2.31 |
| 同一窗口后续复听公式 | 4.04 → 0.71 |
| 整理普通口述 | 1.88 → 0.25 |

安装包来自 `60915dc1640dbebfd1f4c7e593556bc7f895aba9`。在 Windows 解压或手机安装前，可以用发行页的 `SHA256SUMS.txt` 核对 APK 和 ZIP。构建隔离包时，用 `-PisolatedPreview=true` 并在安装前核对包名是 `local.rime.unified.qa`。

## English

Open the ARM64 APK to update the test app signed with the same key. Reuse the dictionaries and offline speech models you already installed. Type `2`, then `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space to enter `2²`. Open **123** for math keys, superscripts and subscripts.

Hold Space to dictate. Review the raw draft, choose **Format**, and confirm any uncertain number before applying it. In short Mandarin formulas, the recheck can now suggest a missing place value when the alternate audio reading supports it. The original draft remains available.

On Windows, extract the preview, run `desktop/Start-Dictation.ps1`, and select the offline speech model. Press **Ctrl+Alt+R** to start or stop recording in a supported editor. After reviewing the draft, press **Ctrl+Alt+D** to insert it or use **Copy**. A session prepares the formatter in the background and reuses its alternate decoder after the first recheck. [Windows setup](../desktop/DICTATION.md#english)

Drive exchanges Chinese and English learning snapshots. Windows received two synthetic snapshots and skipped both on the second run. Speech recognition runs locally on each device. Phones without a Google account can use USB. A signed-in Android screen-off sync test and physical microphone checks for this version remain pending. [USB setup](../desktop/WINDOWS.en.md)

The silent comparison reused the same 244 clips per platform, including 52 new formula clips. Exact formula matches after confirmation went from 38/52 → 43/52 on the 12 GB Redmi Note 12 Turbo and 41/52 → 45/52 on Windows. All 66 ordinary controls matched on each platform. Review can still miss the operand in “times one”.

The Windows Format button was timed twice on eight WAV clips, with version order reversed on the second run. Median seconds from click to result were 4.10 → 2.31 for the first formula recheck, 4.04 → 0.71 for later rechecks in the same window, and 1.88 → 0.25 for ordinary dictation.
