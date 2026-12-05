# 随身输入 1.0.0-beta.72

[English](#english) · [私人 GitHub 下载](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.72)

用一个 ARM64 APK 更新同签名的测试版。打开「试打」就可以输入。之前装好的离线语音包可继续使用。

## 手机输入数学公式

- 先打 `2`，再用全拼打「的平方」的拼音 `depingfang`，按空格就得到 `2²`。用小鹤双拼时打 `depkfh`。立方可用全拼 `delifang` 或小鹤 `delifh`。
- 在「123」顶行可以直接点平方、立方、根号和运算符。用英文模式输入变量，再点运算符和指数，可以拼成 `x²+y³`。
- 长按空格口述公式，松开后先显示原稿。点「整理」生成公式。涉及猜测的改词先由你确认，也可以恢复原稿。 [更多公式示例](BETA-67.md#手机输入公式)

## Windows 听写与词频同步

打开 Windows 离线听写窗口，录音或打开已有的 WAV。点「整理」后可复制，或用 **Ctrl+Alt+D** 插入支持的原生编辑框。用相同的 16 段 WAV 在隔离桌面复测，已核对公式建议、确认、恢复和编辑框撤销。 [Windows 听写用法](../desktop/DICTATION.md) · [编辑框插入接口](https://learn.microsoft.com/en-us/windows/win32/controls/em-replacesel)

手机和电脑在各自设备上识别语音。专用 Drive 目录交换中英文词频快照。复核了四份测试文件的原有 ID 和 SHA-256，电脑重新导入了两份模拟手机快照，重复同步没有重复写入。手机在系统文件选择器中授权后，联网时会约每小时安排一次同步。登录后的息屏同步和物理麦克风仍待实测。 [Drive 设置](../desktop/DICTATION.md#手机和电脑交换词频) · [Android 文件授权](https://developer.android.com/training/data-storage/shared/documents-files#persist-permissions)

## 断网回放

在同一台 12 GB Redmi Note 12 Turbo 上，用 beta.71 与 beta.72 回放了相同的 735 个场景。621 个是语音场景，包含原始音频和弱化、加噪变体。其余是 60 个合成噪声及取消等对照、24 段环境录音和 30 个自动停录对照。两版使用同样的识别模型。新加入的小模型在轻声片段低于原录音门槛时复查是否有语音。

| 指标 | beta.71 | beta.72 |
| --- | ---: | ---: |
| 621 个语音场景中无原稿 | 458 | 3 |
| 此前已定位的 10 个原始录音无原稿 | 10 | 0 |
| 175 个语音原样回放无原稿 | 12 | 0 |

193 个已经通过原录音门槛或属于自动停录的场景，送给识别器的音频和原稿逐条相同。60 个合成对照和 24 段环境录音均未新增识别结果。455 个恢复的场景中，录音检测阶段的中位数从约 1.4 毫秒升至 27.9 毫秒。三条极轻声短句仍为空。回放全程静音。

数学键盘另用空白学习配置复测 18 条按键序列和 3 条触屏输入。

构建提交 `52391fccb9bca47a2d039eaa52236128c5d3727d`

APK SHA-256 `c67f21ac16fda6bf352b09e411197565a4585a576c6e6ed91a56780ad3a7bbb0`

## English

Update a test build signed with the same key using the single ARM64 APK. Open **Practice** to try it. Previously installed offline speech packs can be reused.

- Enter `2`, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, then press space to enter `2²`. For a cube use `delifang` or `delifh`.
- The top row of **123** includes squares, cubes, roots and operators. Enter variables in English mode to build expressions like `x²+y³`.
- Dictation opens the raw draft first. Choose **Format** to preview formulas. Confirm any suggested word changes or restore the raw draft. [More examples](BETA-67.md#english)

The Windows offline dictation window records or opens a WAV file. Format the draft, then copy it or press **Ctrl+Alt+D** to insert it in supported native editors. A fresh replay of the same 16 WAV files covered formula suggestions, confirmation, restoration and undo on a separate Windows desktop. [Windows dictation and sync](../desktop/DICTATION.md#english)

Each device transcribes speech locally. The dedicated Drive directory exchanges Chinese and English learning snapshots. The four synthetic files retained their IDs and SHA-256 hashes. Windows reimported the two simulated phone snapshots, and a repeat made no writes. Android schedules sync about hourly when connected after the user grants file access. Signed-in background delivery on a physical phone and physical microphone input remain untested. [Android file access](https://developer.android.com/training/data-storage/shared/documents-files#persist-permissions)

The paired silent offline replay ran 735 scenarios on one 12 GB Redmi Note 12 Turbo. Out of 621 speech scenarios, blank drafts fell from 458 to 3. All ten previously diagnosed blank originals recovered. The recognizer received identical PCM and produced identical drafts in 193 previously admitted or automatic-stop cases. No new results appeared in the 60 synthetic controls or 24 room-recording cases. Across the 455 recovered cases, median capture processing rose from about 1.4 ms to 27.9 ms. Three extremely quiet clips still returned blank. The formula keyboard also passed 18 key sequences using empty learning profiles and three on-screen entry cases.
