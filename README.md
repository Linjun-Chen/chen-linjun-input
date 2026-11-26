# 随身输入

面向 Android 的 Rime 键盘，提供雾凇拼音、小鹤双拼、英文联想、离线听写和电脑词频交换。同一个 APK 包含键盘、设置、词库和离线语音。

从当前测试记录的「安装」段落下载 **随身输入-arm64.apk**。 [测试记录与下载入口](https://github.com/example.invalid/archived-input/pull/1)

当前 ARM64 测试版以 12 GB 物理内存作为最低验证规格。安装需要 Android 8 或更新版本，离线翻译需要 Android 9，「换回原文」需要 Android 14 和输入框支持。首次安装预留约 3 GB 空间。

## 第一次使用

1. 用手机文件管理打开下载的 APK，按系统提示安装。也可以用 USB 把这个 APK 复制到手机「下载」。
2. 打开「随身输入」，点「启用随身输入」，按系统提示开启并选中它。词库准备好后，点首页试打框，输入 `nihao`。

已经装过本项目同签名版本时，打开新 APK 点「更新」即可保留学习词频和设置。

## 常用操作

| 想做什么 | 在哪里点 |
| --- | --- |
| 打数字和标点 | 点「123」，一页就能找到数字、小数点、百分号和常用标点。低频符号在「更多」 |
| 粘贴或置顶常用文字 | 点键盘上方「剪贴板」。点「粘贴当前内容」，或从置顶和最近复制里选一条 |
| 查更多候选 | 输入拼音后点候选栏右侧「更多」，用「上一页」和「下一页」切换 |
| 切换中英文、打开英文联想 | 键盘上的「中/英」或「工具 → 输入模式 → 英文联想」 |
| 说一句短语 | 按住空格，说完松手。「语音 → 长按空格」可改手势、触发时间和录音时长 |
| 同一句里说普通话和英文 | 在「语音 → 识别语言」选「中英混说」，再用空格或麦克风听写。纯普通话和纯英语也有独立模式 |
| 设置界面用中文或英文 | 「高级 → 界面语言」默认跟随手机，也可手动切换 |
| 修正常听错的人名或术语 | 打开随身输入，点「语音 → 常用术语 → 添加术语」 |
| 搜索或调整已经学会的词 | 点「高级 → 用户词典」，选中文或英文 |
| 和电脑交换选词记录 | [Windows 双向自动同步](desktop/WINDOWS.md)，手机在「词频」授权一次 USB 文件夹 |

键盘配色跟随手机系统。[完整使用说明](unified/README.md)包含 HyperOS 安装路径、USB 词频交换和 Drive 设置。

在「高级 → 诊断与自检」可跑 50 条拼音样本、26 条听写整理文本和事实校验，查看首选、前七候选和首键耗时。 [最新真机复测](unified/BETA-18.md) · [长按空格验收](unified/BETA-17.md) · [万象模型和同步验收](unified/BETA-16.md)

## Quick start in English

Install the ARM64 APK, open Suishen Input, and tap the setup button to enable and select the keyboard. Tap **123** for digits and punctuation or **Clipboard** to paste and pin clips. Hold the spacebar for short dictation. Choose **Voice → Speech language → Mixed Chinese and English** if you use both in the same sentence. Set **Advanced → App language** to **English** or **Device language**. [Installation and test results](unified/BETA-18.md)

[从源码构建与测试](unified/BUILD.md) · [第三方组件与许可](unified/THIRD_PARTY.md)
