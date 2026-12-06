# 随身输入 1.0.0-beta.100

[English](#english) · [私人下载与 SHA-256](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.100)

## 手机安装和数学输入

1. 打开 ARM64 APK，点「更新」或「安装」。首次安装时，在随身输入首页点「启用随身输入」，然后在系统键盘列表选中它。等首页显示「键盘已就绪」。
2. 先输入 `2`，再打 `depingfang`（全拼）或 `depkfh`（小鹤双拼）。按空格便得到 `2²`。「123」里也可以直接点 `²`、`³`、`√` 和括号。

| 要输入 | 全拼 | 小鹤双拼 | 怎么上屏 |
| --- | --- | --- | --- |
| `²` | `depingfang` | `depkfh` | 按空格 |
| `⁻¹²` | `shangbiaofushier` | `uhbnfuuier` | 按空格 |
| `₋₃` | `xiabiaofusan` | `xxbnfusj` | 按空格 |
| `π` | `yuanzhoulv` | `yrvzlv` | 点符号候选 |
| `≠` | `budengyu` | `budgyu` | 点符号候选 |
| `∫` | `jifenfuhao` | `jifffuhc` | 点符号候选 |

也可打「上标十二」「下标负三」等完整拼音，数字范围为 0 到 99（含负号）。命名符号里还有 `∑`、`≈`、`≥`、`≤` 和 `∞`。这些是可直接写入聊天、笔记和普通文本框的字符。19,721 个数学和物理词继续随 APK 安装。 [命名符号词表](tests/keyboard-b100-math.tsv) · [数学和物理词库](BETA-98.md)

## Windows 口述与 Google Drive

安装离线语音包后，手机长按空格，Windows beta.99 试用包用 **Ctrl+Alt+R** 开始和结束。先看原稿，再点「整理」。例如口述「二的平方等于四」，整理后可得到 `2²=4`。有疑问的数字可查看建议、确认或恢复。Windows 按 **Ctrl+Alt+D** 可把结果插入支持的编辑框。 [Windows 启动和口述说明](../desktop/DICTATION.md) · [公式例子](BETA-81.md)

手机和电脑通过私人 Drive 目录交换中英文选词快照，音频和识别稿留在各自的设备上。手机登录 Drive 并授权四份文件后，系统按后台调度条件同步。没有 Google 账号的手机可以通过 USB 交换。本轮从私人测试目录读回四份快照，校验值全部匹配，并在 D 盘的隔离 Windows Rime 实例中完成合并和重新导出。手机登录后的息屏自动同步和 Windows 实体麦克风待验证。 [Drive 授权步骤](README.md#有-google-账号时试用-drive-自动同步) · [Windows 同步说明](../desktop/DICTATION.md#手机和电脑交换词频) · [USB 同步](../desktop/WINDOWS.md)

## 与 beta.98 同题复测

| 测试 | beta.98 | beta.100 |
| --- | ---: | ---: |
| 18 个命名符号 × 2 套方案，前二命中 | 8/36 | 36/36 |
| 新增数字上标和负下标键序，首选命中 | 0/600 | 600/600 |
| Redmi 真机触屏，可见候选命中 | 10/18 | 18/18 |
| Redmi 真机触屏，首选命中 | 4/18 | 8/18 |

桌面隔离 Rime 两版各测 2,681 个键序。单题新建会话，词频为空，测试期间没有提交词条。冻结的 715 条输入对照和 272 条近似编码对照保持同样的前七结果。既有次方、次幂和下标共 1,000 条在候选前七保持可选。

12 GB Redmi Note 12 Turbo 两版均断网、从空白词频开测，全程静音。全拼与小鹤各实际提交了六项，包括 `2²`、`平方米`、`2⁻¹²`、`2₋₃`、`π` 和 `∫`。

## English

[Private download and SHA-256](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.100) · [中文](#随身输入-100-beta100)

### Install and type maths

1. Open the ARM64 APK and tap **Install** or **Update**. For a first install, enable Suishen Input and choose it in Android's keyboard list. Wait for the keyboard to report that it is ready.
2. Enter `2`, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space for `2²`. The **123** panel also offers powers, roots and brackets.

Use the table above for negative superscripts, negative subscripts and named symbols. The number shortcuts accept 0 through 99, including negative forms. Tap the symbol candidate for `π`, `≠`, `∫` and other named symbols. The APK still includes the 19,721 mathematics and physics terms. [Named symbol input cases](tests/keyboard-b100-math.tsv) · [Mathematics and physics dictionary](BETA-98.md#english)

### Windows dictation and Drive

Install the offline speech pack. Hold Space on Android or press **Ctrl+Alt+R** to start and stop in the Windows beta.99 preview. Review the raw draft, then choose **Format** to render a formula such as `2²=4`. Check any suggested number change before applying it. **Ctrl+Alt+D** inserts the result in supported Windows editors. [Windows setup and Drive](../desktop/DICTATION.md#english) · [Spoken formula examples](BETA-81.md#english)

The private Drive folder exchanges Chinese and English learning snapshots. Audio and drafts stay on each device. Android schedules sync after you sign into Drive and authorize the four files. A phone without a Google account can exchange via USB. All four fixture checksums matched and the isolated Windows Rime profile merged and exported both test dictionaries. The signed-in Android background sync and physical Windows microphone still need device tests. [USB setup](../desktop/WINDOWS.en.md)

### Paired checks against beta.98

Each native Rime build processed 2,681 sequences. Named symbol top-two hits rose from 8/36 to 36/36. New number shortcuts went from 0/600 to 600/600 as the first candidate. The 715 frozen regression cases and 272 near-code checks kept identical top-seven lists. All 1,000 existing power and subscript sequences remained in the top seven.

The offline 12 GB Redmi Note 12 Turbo went from 10/18 to 18/18 visible hits and from 4/18 to 8/18 first choices. Full Pinyin and Xiaohe each inserted six actual outputs, including `2²`, `2⁻¹²`, `2₋₃`, `π` and `∫`. Tests ran silently, with empty learning data for each build.
