# 随身输入 beta.110

简体中文 · [English](#english)

## 安装与试用

1. 下载 ARM64 测试 APK，在手机文件管理中打开。已经装过同签名测试版时，按系统提示点「更新」。首次安装时，打开 App，点「启用随身输入」并从系统键盘列表选中它。 [下载 APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.110/suishen-input-test-beta110-arm64.apk)
2. 打开「试打」，在键盘点「工具 → 输入模式 → 英文联想」。从空白输入框输入 What 再按空格，新版给出 do、is、are。点一个词才会插入，继续打字可照常补全。 [输入和设置说明](README.md#拼音英文和符号)

本次新增 182,834 种英文接续语境。词表共覆盖 388,958 种前文，其中 17,946 种用于输入框开头。最多取前面四个词。新搭配须有多条独立训练句支持，低频搭配参考较短的前文。联想随 APK 离线使用。在「键盘 → 输入与候选」可以关闭英文下一词联想。 [词表来源与生成方法](ENGLISH-CONTINUATION.md)

## 对照结果

两版使用相同的 3,000 条独立英文测试句。首选由 891 条升至 951 条，前三项由 1,422 条升至 1,471 条。输入框开头刚打完两个词的 600 条样本中，前三项由 338 条降至 335 条。400 条书面语对照里，前三项由 65 条升至 66 条。六组已经校对的常用搭配继续通过。

在断网的 Redmi Note 12 Turbo 上，两版从空白学习状态跑相同的 60 条键盘样本。首选由 13 条升至 18 条，前三项都是 25 条。10 条全程使用触屏键盘的样本，首选由 3 条升至 4 条。两版都在一个样本里把 `coax` 补成了 `coaxial`。 [测试清单与包校验](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.110)

数学符号和 Windows 听写的操作见对应指引。手机和电脑使用的 Drive 目录交换中英文学习词频。 [公式输入](BETA-109.md) · [Windows 听写和 Drive](../desktop/DICTATION.md)

## English

[简体中文](#随身输入-beta110)

1. Open the ARM64 test APK in your phone’s file manager. For an existing test installation with the same signature, tap **Update**. For a first installation, open the app, tap **Enable Suishen Input**, and choose it in Android’s keyboard picker. [Download the APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.110/suishen-input-test-beta110-arm64.apk)
2. Open **Practice**, then **Tools → Input mode → English suggestions** on the keyboard. Type What in an empty field and press Space to see do, is, and are. Tap a word to insert it, or keep typing for regular completion.

This build adds 182,834 English continuation contexts for 388,958 in total, including 17,946 for the start of an input field. It uses up to four preceding words. New contexts need support from multiple training sentences, and rarer matches draw on shorter phrases. Predictions run offline and can be switched off under **Keyboard → Typing and candidates**. [Corpus, license, and build instructions](ENGLISH-CONTINUATION.md#english)

On the same 3,000 held-out English cases, top-one hits rose from 891 to 951 and top-three hits from 1,422 to 1,471. In 600 cases with exactly two words entered at the start of a field, top-three hits fell from 338 to 335. On the 400-case written-text check, top-three hits rose from 65 to 66. All six reviewed common phrases passed their checks.

On the offline Redmi Note 12 Turbo, both versions started with blank learning data and ran the same 60 keyboard cases. Top-one hits rose from 13 to 18. Both versions had 25 top-three hits. In 10 cases using only the touchscreen keyboard, top-one hits rose from 3 to 4. Both versions completed `coax` as `coaxial` in one case. [Test evidence and checksums](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.110)

The maths keys, Windows dictation and Drive setup are documented separately. [Maths input](BETA-109.md#english) · [Windows dictation and Drive](../desktop/DICTATION.md#english)
