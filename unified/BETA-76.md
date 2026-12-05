# 随身输入 1.0.0-beta.76

[English](#english) · [私人 GitHub 下载](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.76)

## 手机输入平方和公式

1. 打开一个 ARM64 APK，按系统提示更新同签名测试版。此前装好的语音和词库增强包可以继续用。Redmi 离线更新若索取授权，先核对应用名和版本，再在安装页选择「单次安装授权」。
2. 在「试打」先点数字 `2`。切回拼音后，全拼打 `depingfang`，或小鹤打 `depkfh`，按空格即可得到 `2²`。「123」也可直接点 `²`、`³`、`√`，或选择上标、下标后连续打数字。
3. 已安装离线语音包时，长按空格可以口述「二的平方等于四」。先看原稿，再点「整理」得到 `2²=4`。如果「右括号」听成「又括号」，完整算式会给出一条公式建议。核对后再采用，也可换回原稿。

## Windows 听写和词频交换

解压 Windows 试用包，运行 `desktop/Start-Dictation.ps1`，选语音模型目录。模型和初次依赖准备好后可以离线用。在支持的 Windows 编辑框按 **Ctrl+Alt+R** 开始和结束听写。整理核对后按 **Ctrl+Alt+D** 插入，或复制到浏览器编辑框。本包可配合现有小狼毫使用。 [Windows 启动和支持的编辑框](../desktop/DICTATION.md)

手机和电脑在各自设备上识别语音，通过 Drive 的专用目录交换中英文选词快照。测试目录中四份快照的文件 ID 和 SHA-256 已回读核对，Windows 从空的测试收件目录重复同步，第一次收两份，第二次无重复。手机无 Google 账号时可通过 USB 交换。手机登录 Drive 后的息屏同步和本轮实际麦克风仍待验收。 [Drive 设置](README.md#有-google-账号时试用-drive-自动同步) · [USB 设置](../desktop/WINDOWS.md)

## 静音对照结果

测试设备为 12 GB Redmi Note 12 Turbo，参照为同机 beta.75。原有 16 条合成口述公式，确认建议后 Android 和 Windows 都从 11 条增至 13 条。另备 14 条新公式，Android 从 9 条增至 11 条，Windows 从 9 条增至 10 条。每端 40 段回放的识别原稿和 10 条普通语句的整理结果逐条一致。Android 另测了 192 条公式文本和 38 段语音回归。

构建提交 `12cb966d8b517614ca2cf3534b4b30a8f454a8d5`

APK SHA-256 `b1807eda465ab1919e63060bdba07ff95a8722c68295b82cfa2bc888c8617fdf`

Windows 试用包 SHA-256 `c1f613fb41c685fb2d2201e52b07af216e17731fcacd61fbfff1af69b437b356`

## English

Open one ARM64 APK to update the beta signed with the same key. Type `2`, then `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space for `2²`. Find more symbols and multi-digit superscripts and subscripts under **123**. With an offline speech pack installed, hold Space to dictate. Review the raw draft, then choose **Format**. A possible correction to a closing parenthesis is offered for confirmation. You can restore the raw draft.

On Windows, extract the preview, run `desktop/Start-Dictation.ps1`, and choose your model folder. Use **Ctrl+Alt+R** to start or stop in a supported editor. After reviewing the text, use **Ctrl+Alt+D** to insert it, or use **Copy** for browser editors. The Windows window works alongside Weasel. [Windows setup](../desktop/DICTATION.md#english)

Recognition runs locally on each device. A dedicated Drive folder exchanges Chinese and English learning snapshots. Four synthetic snapshots passed file ID and SHA-256 readback, and the Windows inbox received two files and skipped a second copy. USB can exchange snapshots with a phone without a Google sign-in. Physical microphones and signed-in Android screen-off sync remain to be checked. [Sync setup](../desktop/DICTATION.md#english)

Against beta.75, exact formatted matches after confirmation improved from 11 to 13 of 16 previously recorded synthetic formula clips on both platforms. In a second set of 14 formulas, Android went from 9 to 11 and Windows from 9 to 10. All 40 raw drafts and all ten ordinary-text results were unchanged on each platform. Android also passed 192 text fixtures and 38 replay regressions.
