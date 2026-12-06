# 随身输入 beta.139

[English](#english) · [Android 安装包](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.139/suishen-input-test-beta139-arm64.apk) · [SHA-256 校验](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.139/SHA256SUMS.txt)

已有隔离版时，打开新版 APK，点「更新」。首次安装可按首页的「启用随身输入」和「选择随身输入」完成设置。

在中文模式连着打下面的拼音，再按空格。输入 `2²` 时先打数字 `2`，回到拼音键盘，再输入「的平方」的编码。数字页也有 `²` 键。

| 想输入 | 雾凇全拼 | 小鹤双拼 |
| --- | --- | --- |
| `²` | `depingfang` | `depkfh` |
| `3²=9` | `sandepingfangdengyujiu` | `sjdepkfhdgyujq` |
| `12.5%` | `baifenzhishierdianwu` | `bdffviuierdmwu` |
| `5.2‰` | `qianfenzhiwudianer` | `qmffviwudmer` |
| `−3%` | `baifenzhifusan` | `bdffvifusj` |

百分比和千分比可与加减乘除、等号及括号连打。例如「左括号百分之十加百分之五右括号的平方」可输出 `(10%+5%)²`。打「百分之百」仍可选日常写法，打「百分之一百」可得到 `100%`。 [更多括号公式](BETA-132.md#用拼音输入带括号的公式)

从空白词频对照 beta.138，桌面 Rime 回放的 58 条公式全部排到首选，4,231 条回归样本的前七个候选保持一致。在 Redmi Note 12 Turbo 隔离测试机上，16 条比例公式的首选和空格上屏从 0/16 提升到 16/16，10 条普通输入的可见候选保持一致。另用五条固定录音静音回放，核对中文、英语、中英混说的原稿和整理结果。 [比例测试用例](tests/keyboard-b139-ratios.tsv)

Windows beta.137 试用包支持在电脑上本地听写。配置好以后，按两次 `Ctrl+Alt+R` 分别开始、结束录音。说「三的平方等于九」，先出原稿，点「整理」得到 `3²=9`。有待确认的改词时，核对后再采用。用 `Ctrl+Alt+D` 插入支持的编辑框。静音回放已验证这条路径和编辑框的撤销。 [Windows 听写设置](../desktop/DICTATION.md)

手机和电脑可通过专用 Google Drive 文件夹交换中英文词频，听写音频留在本机。Windows 已从 G 盘核对四份测试快照，导入两份模拟手机快照，重复运行导入零份。实际麦克风和手机登录 Drive 后息屏自动同步仍待验证。手机没有 Google 账号时可以走 USB。 [Drive 设置](README.md#有-google-账号时试用-drive-自动同步) · [USB 词频同步](../desktop/WINDOWS.md)

## English

[简体中文](#随身输入-beta139) · [Android installer](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.139/suishen-input-test-beta139-arm64.apk) · [SHA-256 checksums](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.139/SHA256SUMS.txt)

For an existing test installation, open the new APK and tap **Update**. On first install, open the app, enable Suishen Input and select it from the Android keyboard list.

Type the Pinyin below in Chinese mode and press Space. For `2²`, enter `2`, return to the Pinyin keyboard and type the superscript shortcut. The number layout also has a `²` key.

| To enter | Full Pinyin | Xiaohe |
| --- | --- | --- |
| `²` | `depingfang` | `depkfh` |
| `3²=9` | `sandepingfangdengyujiu` | `sjdepkfhdgyujq` |
| `12.5%` | `baifenzhishierdianwu` | `bdffviuierdmwu` |
| `5.2‰` | `qianfenzhiwudianer` | `qmffviwudmer` |
| `−3%` | `baifenzhifusan` | `bdffvifusj` |

Percent and per-mille operands work inside longer expressions, including `(10%+5%)²`. The phrase 百分之百 keeps its ordinary candidates. Spell out 百分之一百 for `100%`. [More examples with parentheses](BETA-132.md#type-formulas-with-parentheses)

Against beta.138 with empty learning data, desktop Rime replay ranked all 58 formula inputs first and preserved the first seven candidates for 4,231 regression inputs. On the isolated Redmi Note 12 Turbo, first-candidate Space commits improved from 0/16 to 16/16. Visible candidates for 10 ordinary inputs stayed the same. Five silent PCM replays checked the raw and formatted drafts for Mandarin, English and mixed speech. [Ratio test cases](tests/keyboard-b139-ratios.tsv)

The Windows beta.137 preview runs dictation locally. Use `Ctrl+Alt+R` to start and stop recording. Say “three squared equals nine”, review the raw draft and choose **Format** for `3²=9`. Review any suggested word changes before applying them. Press `Ctrl+Alt+D` to insert into a supported editor. Silent PCM replay verified this workflow and undo. [Windows dictation setup](../desktop/DICTATION.md#english)

A dedicated Google Drive folder exchanges learned words in both languages. Audio stays on its device. Windows verified all four test files on the mounted Drive, imported two simulated phone snapshots, and imported zero on repeat. Microphone capture and background sync on a signed-in phone still need a device test. Use USB on a phone without a Google account. [Drive setup](../desktop/DICTATION.md#phone-and-computer-learning-sync) · [USB learning sync](../desktop/WINDOWS.en.md)
