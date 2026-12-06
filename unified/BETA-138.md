# beta.138 英文上下文联想

[English](#english) · [两步安装 APK](../README.md#两步开始打字) · [增强包下载](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.138)

1. 下载约 52 MB 的英文上下文联想包。在「键盘 → 离线增强包 → 下载与管理」点「导入 ZIP」。小米或红米如果在「下载内容」找不到 USB 复制的文件，从侧边栏点手机名称，再开 `Download`。
2. 在键盘「工具 → 输入模式」选择「英文联想」。在空白试打框输入 `why is that more desirable` 并按空格，候选里可看到 `than`。点击候选上屏。在「键盘 → 输入与候选」可关闭「用本地模型补充英文下一词」，保留基础联想。

模型在本地运行。英文词表没有匹配到至少三个词的前文时，模型可补充下一词候选。已有首选优先保留。密码和禁用建议的输入框不会提供联想。 [模型和许可](ENGLISH-NEXT-NOTICE.md)

## 与 beta.137 对照

| 样本 | 首选命中 | 前三命中 |
| --- | --- | --- |
| 固定正文样本 | 99 → 102 / 526 | 146 → 200 / 526 |
| 固定聊天样本 | 223 → 224 / 722 | 340 → 350 / 722 |
| Redmi Note 12 Turbo 断网试打 | 9 → 9 / 32 | 13 → 15 / 32 |

手机两轮从相同的空白词频开始。另选这 32 条里的 4 条逐键输入，前三命中从 2 条增至 3 条。也有一条旧版能命中的聊天样本掉出前三，已保留作回归。手机上本地模型预热后推理中位数约 29 ms，P95 约 37 ms。首次加载约 474 ms，来不及时先显示词表候选。推理测量不含候选渲染时间。

数学公式、Windows 听写和 Drive 设置沿用 beta.137 的试用指引。 [公式与 Windows 指引](BETA-137.md) · [听写和 Drive 词频同步](../desktop/DICTATION.md)

## English

[Install the APK in two steps](../README.en.md#start-typing-in-two-steps) · [Download the optional pack](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.138)

1. Download the 52 MB English context suggestions pack. Open **Keyboard → Offline packs → Downloads and installed packs**, then tap **Import ZIP**. If a ZIP copied over USB is missing on Xiaomi or Redmi, open the picker sidebar, choose the phone’s name, and open `Download`.
2. In the keyboard, select **Tools → Input mode → English suggestions**. Type `why is that more desirable` into an empty practice field and press Space to see `than` among the suggestions. Tap the word to insert it. To return to the built-in suggestions, switch off **Use a local model for English suggestions** under **Keyboard → Typing and candidates**.

When the dictionary has no matching context of three or more words, the model can suggest additional words on the phone. It keeps the existing first choice when available. Password fields and fields that disable suggestions receive none. [Model and licenses](ENGLISH-NEXT-NOTICE.md)

Compared with beta.137, top-three hits rose from 146 to 200 of 526 held-out prose prompts and from 340 to 350 of 722 chat prompts. On a Redmi Note 12 Turbo with the network disconnected and identical empty learning data, top-three hits rose from 13 to 15 of 32. Four of those prompts were also typed key by key, with two top-three hits before and three after. One prior chat hit fell out of the top three. Warm model inference on the phone took about 29 ms at the median and 37 ms at P95, excluding keyboard rendering.

See the previous preview for formulas, Windows dictation and Drive learning sync. [Maths and Windows preview](BETA-137.md#english) · [Windows dictation and Drive setup](../desktop/DICTATION.md#english)
