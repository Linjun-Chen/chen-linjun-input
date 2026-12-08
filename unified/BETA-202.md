# 随身输入 beta.202

[English](#english)

## 安装

手机用文件管理器打开 `suishen-input-test-beta202-arm64.apk`，选择安装或更新。首次使用时，按首页提示启用并选中键盘。Windows 用户解压预览包后运行 `desktop/Start-Dictation.ps1`，按提示选择离线语音模型目录。 [Android 增强包](../README.md#按需下载增强包) · [Windows 安装与快捷键](../desktop/DICTATION.md)

## 整理带单位的英文算式

1. 手机长按空格录入，Windows 从听写窗口录入。试一句 “ninety divided by two equals forty-five kilometers per hour”。
2. 原稿出来后点「整理」。有中英混说增强包时，软件可以复听听错的速度单位。两次识别必须支持同一条算式、同一个结果和同一个单位才会给出建议。
3. 核对 `90÷2=45 km/h`，点「采用这条建议」或「采用公式」。要撤销，点「换回原文」或「换回原稿」。

明确连写的平方、立方长度单位也能出现在公式建议里。例如 `squaremm` 会显示为 `mm²`。键盘直接打平方可输入 `2`，再用全拼打 `depingfang` 或小鹤打 `depkfh`，按空格得到 `2²`。 [数学输入示例](MATH-INPUT.md)

## 版本对照

| 平台 | beta.201 | beta.202 |
| --- | ---: | ---: |
| Redmi Note 12 Turbo | 28/56 | 39/56 |
| Windows 隔离窗口 | 30/56 | 42/56 |

两端分别回放同样的 96 条合成语音，使用相同的模型、PCM 输入和干净的测试状态。40 条对照样本的输出一致。3,615 项文本检查通过。两端通过原稿、整理、确认和恢复测试。Windows 也通过了在独立编辑框插入和撤销的测试。测试机上，复听带来新建议的样本耗时中位数约为 2.9 秒，计时从点「整理」后的复听开始。

`joules` 仍有漏识别，旧版已有的 `jewels` 误听也在样本里复现。本轮的语音数据来自静音 PCM 回放。下载文件的 SHA-256 可查阅 `SHA256SUMS.txt`。

## English

### Install

Open `suishen-input-test-beta202-arm64.apk` in your phone’s file manager and choose **Install** or **Update**. On your first launch, follow the prompts to enable and select the keyboard. On Windows, extract the preview, run `desktop/Start-Dictation.ps1`, and select a local speech model directory. [Android packs](../README.en.md#add-offline-packs) · [Windows setup and shortcuts](../desktop/DICTATION.md#english)

### Format an English equation with units

1. Hold Space on Android or record from the Windows dictation window. Try “ninety divided by two equals forty-five kilometers per hour.”
2. Once the raw draft appears, choose **Format**. With the enhanced Chinese and English model installed, the app can check a garbled speed unit. It offers a correction when both readings support the same calculation, result, and unit.
3. Check `90÷2=45 km/h` and choose **Apply this suggestion** or **Apply formula**. Choose **Restore original** or **Restore draft** to undo the change.

Explicit joined forms of squared and cubed length units can appear in formula suggestions. For example, `squaremm` appears as `mm²`. To type a square on the keyboard, type `2`, then `depingfang` in Full Pinyin or `depkfh` in Xiaohe and press Space to get `2²`. [More maths examples](MATH-INPUT.md#english)

### Paired comparison

| Platform | beta.201 | beta.202 |
| --- | ---: | ---: |
| Redmi Note 12 Turbo | 28/56 | 39/56 |
| Isolated Windows window | 30/56 | 42/56 |

Each platform replayed the same 96 synthesized speech clips with identical models, PCM inputs, and clean test state. Output matched across versions on 40 controls. All 3,615 text checks passed. Both platforms passed raw draft, formatting, confirmation, and restoration checks. Windows also passed insertion and Undo in an isolated editor. On the test phone, the second pass took a median of about 2.9 seconds on samples where it produced a new suggestion. It runs after you choose **Format**.

Recognition errors on `joules` and `jewels` still occurred. This round used silent PCM replay. Verify downloads against `SHA256SUMS.txt`.
