# 随身输入

面向 Android 的 Rime 键盘。一个 APK 即可使用雾凇拼音、小鹤双拼、英文联想、编辑工具和电脑词频交换。离线听写、万象长句排序、中文英文互译按需导入。

从当前测试记录的「安装」段落下载 **随身输入-arm64.apk**。 [安装和更新](unified/BETA-21.md)

当前 ARM64 测试版以 12 GB 物理内存作为最低验证规格。安装需要 Android 8 或更新版本，离线翻译需要 Android 9，「换回原文」需要 Android 14 和输入框支持。导入全部增强包建议预留约 3 GB 空间。

## 第一次使用

1. 用手机文件管理打开下载的 APK，按系统提示安装。也可以用 USB 把这个 APK 复制到手机「下载」。
2. 打开「随身输入」，点「启用随身输入」，按系统提示开启并选中它。词库准备好后，点首页试打框，输入 `nihao`。

已经装过本项目同签名版本时，打开新 APK 点「更新」即可保留学习词频和设置。

要用离线听写，在「语音」点「导入离线语音包」，选择 `suishen-speech-v1.zip`。经常在一句话里说中文和英文，可以加装 `suishen-mixed-speech-v1.zip`。万象长句排序和翻译在「高级 → 离线增强包」导入。没有 Google 账号时，可以把 APK 和需要的 ZIP 通过 USB 复制到手机的「下载」。 [各增强包和校验值](unified/BETA-21.md#安装)

## 常用操作

| 想做什么 | 在哪里点 |
| --- | --- |
| 打数字和标点 | 点「123」，一页就能找到数字、小数点、百分号和常用标点。低频符号在「更多」 |
| 改已经输入的字 | 点键盘上方「编辑」。箭头移动光标，长按左右箭头按词移动。点「选字」后用箭头选一段，也可全选、剪切、粘贴和撤销 |
| 粘贴或置顶常用文字 | 点键盘上方「剪贴板」。点「粘贴当前内容」，或从置顶和最近复制里选一条 |
| 查更多候选 | 输入拼音后点候选栏右侧「更多」，用「上一页」和「下一页」切换 |
| 切换中英文、打开英文联想 | 键盘上的「中/英」或「工具 → 输入模式 → 英文联想」 |
| 说一句短语 | 按住空格，说完松手。「语音 → 长按空格」可改手势、触发时间和录音时长 |
| 同一句里说普通话和英文 | 在「语音 → 识别 → 识别语言」选「中英自动」，或导入对应 ZIP 后选「中英混说增强」 |
| 设置界面用中文或英文 | 「高级 → 界面语言与隐私」可选择跟随手机、简体中文或英语 |
| 修正常听错的人名或术语 | 打开随身输入，点「语音 → 术语与上下文 → 添加术语」 |
| 搜索或调整已经学会的词 | 点「词频 → 词典与短语 → 用户词典」，选中文或英文 |
| 和电脑交换选词记录 | [Windows 双向自动同步](desktop/WINDOWS.md)，手机在「词频」授权一次 USB 文件夹 |

键盘配色跟随手机系统。「搜索设置」支持直接跳到对应分组。 [完整使用说明](unified/README.md)

在「高级 → 维护与诊断 → 诊断与自检」可看 20 条独立拼音样本的首选、前七候选和首键耗时，以及 30 条固定回归。装上语音包后，自检还会无声回放普通话、英语和中英混说录音。 [最新真机复测](unified/BETA-21.md) · [数字、剪贴板与语音模型对照](unified/BETA-18.md)

## Quick start in English

Install the ARM64 APK, open Suishen Input, and follow the setup button to enable and select the keyboard. Tap **Edit** to move the cursor or select text. Tap **123** for digits and punctuation or **Clipboard** to paste and pin clips. For short dictation, import the speech ZIP from **Voice** and then hold the spacebar. In **Voice → Recognition → Speech language**, choose Mandarin, English, or Chinese and English (auto). Import the enhanced dictation ZIP to add **Enhanced Chinese and English**. Set **Advanced → App language** to **English** or **Device language**. [Installation and test results](unified/BETA-21.md)

[从源码构建与测试](unified/BUILD.md) · [第三方组件与许可](unified/THIRD_PARTY.md)
