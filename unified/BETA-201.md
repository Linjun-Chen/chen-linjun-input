# 随身输入 beta.201

[English](#english)

## 安装

1. 下载 `suishen-input-test-beta201-arm64.apk`，用手机文件管理器打开并安装。也可以用 USB 把 APK 复制到手机「下载」目录。建议在隔离测试机上试用。
2. 初次安装时，打开随身输入，按首页提示启用并选中键盘。想试打公式，在「试打」输入 `2`，再用全拼输入 `depingfang` 或小鹤输入 `depkfh`，按空格得到 `2²`。

手机可在「键盘 → 离线增强包」导入语音包。Windows 试用包解压后运行 `desktop/Start-Dictation.ps1` 并选择离线语音模型目录。Windows 包带语音活动检测，普通话、英语和混说的识别模型按需另装。 [语音包与安装](../README.md#按需下载增强包) · [Windows 模型、快捷键和词频同步](../desktop/DICTATION.md)

## 口述带单位的算式

1. 手机长按空格，或在 Windows 听写窗口录入「四乘六等于二十四平方米」。两边都会先显示逐字原稿。
2. 点「整理」，核对 `4×6=24 m²`。手机点「采用这条建议」，Windows 点「采用公式」。需要撤销时，手机点「换回原文」，Windows 点「换回原稿」。

算式两边的数值可以精确验算且右边的单位明确时才会提供这类建议。给它一个近似结果，或直接说「这个房间二十平方米」，会保留原始表达。 [更多数学输入示例](MATH-INPUT.md)

## 本轮对照

| 范围 | 旧版 | beta.201 |
| --- | ---: | ---: |
| Redmi Note 12 Turbo 带单位的算式 | 0/17 | 15/17 |
| Windows 隔离窗口带单位的算式 | 0/17 | 14/17 |
| 固定文本对照中的新增正确建议 | 0/17 | 17/17 |

每个平台回放同一批 28 条 PCM，每个版本用相同模型和空的测试状态。两边的原稿逐条一致，9 条防误改和 2 条既有平方样本都通过。另有 739 条固定文本的输出一致。Windows 还验证了把公式插入独立编辑框、撤销插入及换回原稿。

剩余错例涉及英文的 `joules`、`kilometers per hour`，以及 Windows 把一句话开头的 `four` 听成 `F`。本轮未测实际麦克风和 Google Drive 帐号同步。用 `SHA256SUMS.txt` 可核对下载文件。

## English

### Install

1. Download `suishen-input-test-beta201-arm64.apk` and open it in your phone’s file manager. You can also copy it to Downloads over USB. Use an isolated test phone.
2. On first install, use the app’s home screen to enable and select the keyboard. In **Practice**, type `2`, then `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space to get `2²`.

On Android, import a voice pack from **Keyboard → Offline packs**. On Windows, extract the preview ZIP, run `desktop/Start-Dictation.ps1`, and choose a local speech model folder. The Windows ZIP includes voice activity detection. Install the speech recognition models separately as needed. [Voice pack setup](../README.en.md#add-offline-packs) · [Windows models, shortcuts, and learning sync](../desktop/DICTATION.md#english)

### Dictate a calculation with a unit

1. Hold Space on Android or start dictation in the Windows window. For example, say “four times six equals twenty-four square metres.” Both apps show the raw draft first.
2. Tap **Format** and check the suggested `4×6=24 m²`. Choose **Apply this suggestion** on Android or **Apply formula** on Windows. To undo the change, choose **Restore original** on Android or **Restore draft** on Windows.

These suggestions require an exact numerical equality and a clear unit on the result. A standalone quantity such as “the room is twenty square metres” keeps its original wording. [More maths examples](MATH-INPUT.md#english)

### Comparison

| Test | Previous | beta.201 |
| --- | ---: | ---: |
| Redmi Note 12 Turbo equations with units | 0/17 | 15/17 |
| Isolated Windows editor equations with units | 0/17 | 14/17 |
| New correct suggestions on frozen text | 0/17 | 17/17 |

Each platform replayed the same 28 PCM clips with identical models and clean test state. Raw transcripts matched across versions. Nine no-change controls and two existing square cases passed. Another 739 frozen text cases had identical output. Windows also passed native insertion, Undo, and raw-draft restoration in a separate editor.

The remaining errors involved `joules`, `kilometers per hour`, and a leading `four` heard as `F` on Windows. Physical microphones and Google Drive account sync were outside this round. Verify downloads against `SHA256SUMS.txt`.
