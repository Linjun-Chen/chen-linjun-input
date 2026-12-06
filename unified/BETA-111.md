# 随身输入 beta.111

[English](#english) · [测试 APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.111/suishen-input-test-beta111-arm64.apk) · [校验清单](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.111/SHA256SUMS.txt)

## 安装与试打

1. 在手机的文件管理器打开 ARM64 APK。已经安装同签名测试版时，按系统提示点「更新」。
2. 首次安装时，打开随身输入，点「启用随身输入」并在系统键盘列表中选中它。词库就绪后，在首页「试打」用中文模式输入下表的编码，按空格上屏。

| 想输入 | 雾凇全拼 | 小鹤双拼 |
| --- | --- | --- |
| `x²` | `xdepingfang` | `xdepkfh` |
| `y³` | `ydelifang` | `ydelifh` |
| `b⁷` | `bdeqicifang` | `bdeqicifh` |
| `t₃` | `txiabiaosan` | `txxbnsj` |
| `2²` | 先输入 `2`，再输入 `depingfang` | 先输入 `2`，再输入 `depkfh` |

普通的「平方」「平方米」「平方根」可照常拼写。在数字页也能直接点选 ²、³、√、π。公式上屏后是普通 Unicode 文本，可以复制到笔记和聊天框。

断网红米 Redmi Note 12 Turbo 从相同的空白学习状态试打。变量公式上屏从 0/20 提升到 20/20，其中 12 条全程用触屏，另外 8 条用键盘事件输入大写或分隔符。28 条常用输入的手机候选栏一致，桌面离线 Rime 的 1,351 条对照候选也一致。 [公式与对照题](tests/keyboard-b111-math.tsv)

## 电脑离线口述与词频

用 [Windows 听写试用包](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.109/suishen-input-windows-beta109-preview.zip) 打开听写窗口，录一段「二得平方等于四」，看到原稿后点「整理」即可得到 2²=4。若出现数字修正建议，核对后再采用。在支持的文本框用 **Ctrl+Alt+D** 插入，其他编辑框可复制粘贴。 [Windows 启动和快捷键](../desktop/DICTATION.md)

Drive 专用目录只交换中英文学习快照。两端各自运行离线听写，也各自保留原稿。已用合成快照和真实 Drive 目录验证 Windows 脚本的收发、重复同步和云端 SHA-256。手机需登录 Drive 并授权四份文件后才能验证自动同步。 [Drive 配对步骤](README.md#有-google-账号时试用-drive-自动同步) · [USB 词频交换](../desktop/WINDOWS.md)

## English

[简体中文](#随身输入-beta111) · [Test APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.111/suishen-input-test-beta111-arm64.apk) · [Checksums](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.111/SHA256SUMS.txt)

1. Open the ARM64 APK in your phone’s file manager. For an existing test installation with the same signature, tap **Update**.
2. For a first installation, open the app, tap **Enable Suishen Input**, and select it from Android’s keyboard picker. Open **Practice**, switch to Chinese, type a code from the table, and press Space.

| To enter | Full Pinyin | Xiaohe Double Pinyin |
| --- | --- | --- |
| `x²` | `xdepingfang` | `xdepkfh` |
| `y³` | `ydelifang` | `ydelifh` |
| `b⁷` | `bdeqicifang` | `bdeqicifh` |
| `t₃` | `txiabiaosan` | `txxbnsj` |
| `2²` | Type `2`, then `depingfang` | Type `2`, then `depkfh` |

Chinese words such as 平方, 平方米, and 平方根 are still available through their usual spelling. The number layout also offers ², ³, √, and π. Formulas are plain Unicode text you can paste into a note or a chat.

On an offline Redmi Note 12 Turbo with blank learning data, exact formula commits rose from 0/20 to 20/20. Twelve cases used only the touchscreen. Eight used key events for uppercase letters or a separator. The 28 phone control strips and 1,351 desktop Rime control lists matched.

In the [Windows dictation preview](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.109/suishen-input-windows-beta109-preview.zip), read out “二得平方等于四”, then choose **Format** for 2²=4. Review any number change before accepting it. Press **Ctrl+Alt+D** to insert into a supported editor, or copy and paste. [Windows setup and keyboard shortcuts](../desktop/DICTATION.md#english)

Both devices process speech offline. Their dedicated Drive folder exchanges Chinese and English learning snapshots. The Windows script sent and received synthetic snapshots through Drive and passed retry and cloud checksum checks. Phone background sync still needs a signed-in Drive account and access to the four files. [Drive and USB setup](../desktop/DICTATION.md#english)

For a clean test, use an isolated installation with blank learning data. Enter the full key sequence in the specified scheme and compare the first candidate with the expected text. Use the guard rows to compare common candidate order with the previous version. [Formula and control cases](tests/keyboard-b111-math.tsv)
