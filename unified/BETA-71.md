# 随身输入 1.0.0-beta.71

[English](#english) · [私人 GitHub 下载](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.71)

用一个 ARM64 APK 更新同签名的 beta.69。安装后打开「试打」。已经安装的离线语音包可以继续使用。

## 语音和数学

长按空格说完松手，或点「停止」，录到的轻声结尾会一起进入识别。短语音和长段先显示原稿。点「整理」后可核对并采用公式和术语建议，也可以恢复原稿。

全拼打 `depingfang`，或小鹤双拼打 `depkfh`，按空格插入 `²`。先输入 `2` 就得到 `2²`。用英文模式打变量，再点「123」顶行的平方、立方和运算符，可以组合 `x²+y³`。 [更多公式示例](BETA-67.md#手机输入公式)

Windows 有独立的离线听写窗口，可录音或打开 WAV，整理后复制或插入支持的原生编辑框。长段中英混说按停顿分段处理。手机和电脑可用专用 Google Drive 目录交换中英文词频快照。 [Windows 听写和同步](../desktop/DICTATION.md)

## 断网回放

12 GB 的 Redmi Note 12 Turbo 通过 USB 回放了 1,006 条配对场景。两版使用相同的 PCM 和离线模型。场景包含原始录音及其弱化结尾、留两秒静音等变体。下表统计原稿的增、删、替换错误。中文按字，英文按词。英语样本使用中英混说模型。

| 场景 / Scenario | 条数 / Clips | beta.69 | beta.71 |
| --- | ---: | ---: | ---: |
| 普通话原样 / Mandarin, original | 150 | 581 / 3,765 | 288 / 3,765 |
| 普通话轻声结尾 / Mandarin, quiet ending | 150 | 807 / 3,765 | 295 / 3,765 |
| 普通话晚两秒停止 / Mandarin, two seconds of trailing silence | 150 | 583 / 3,765 | 294 / 3,765 |
| 中英混说轻声结尾 / Mixed speech, quiet ending | 82 | 381 / 2,177 | 201 / 2,177 |
| 英语原样 / English, original | 80 | 99 / 1,578 | 104 / 1,578 |
| 英语轻声结尾 / English, quiet ending | 80 | 125 / 1,578 | 98 / 1,578 |
| 普通话长段轻声结尾 / Long Mandarin, quiet ending | 30 | 398 / 4,191 | 289 / 4,191 |

30 条自动停录的 PCM 与原稿均一致，3 条静音和 1 条取消用例都没有出稿。普通话原样仍有 6 条因为有效语音未过录音检测门槛而返回空结果。普通话轻声结尾这组的解码中位数从 163 增至 206 毫秒。测试全程静音。物理麦克风以及手机登录 Drive 后的后台同步仍待验收。

使用空白学习数据重跑了 18 条数学按键对照，其中 4 条完整的平方和立方编码都能按空格上屏。真机键盘也输入了 `2²`、`2³` 和 `x²+y³`。

构建提交 `9576607e653a26d42ee3427b8f7596b4147c4678`

APK SHA-256 `751eea110ab744aeca9f8b71e10386bd3cec9b6abed59c8256f178f963766561`

## English

Install one ARM64 APK over a beta.69 build signed with the same key, then open **Practice**. Installed offline speech packs can be reused.

Release the space bar or tap **Stop** to include the quiet end of a recording. Short and long dictation show the raw draft first. Choose **Format** to review and apply math or term suggestions. You can restore the original draft.

Type `depingfang` in Full Pinyin or `depkfh` in Xiaohe and press space to insert `²`. Enter `2` before the suffix to make `2²`. In English mode, enter variables and use the powers and operators in **123** to build `x²+y³`. [More math examples](BETA-67.md#type-or-dictate-formulas)

The Windows offline dictation window records or opens WAV files, splits long mixed-language recordings near pauses, and can insert formatted text into supported native editors. A dedicated Google Drive folder exchanges Chinese and English learning snapshots between Android and Windows. [Windows dictation and sync](../desktop/DICTATION.md#english)

The table above summarizes 1,006 paired scenarios replayed silently on the same offline 12 GB Redmi Note 12 Turbo. Both versions used identical PCM and model files. Errors count insertions, deletions and substitutions per Chinese character or English word. The English samples ran through the mixed-language model.

The 30 automatic-stop cases gave identical PCM and text. The three silence controls and one cancellation produced empty drafts. Six original Mandarin clips still came back empty at the speech-detection threshold. Median decode time for quiet-end Mandarin went from 163 to 206 ms. Physical microphone input and background sync on a phone signed into Drive are pending.

The 18 math key sequences matched beta.69 with empty learning profiles. All four complete square and cube shortcuts committed on space. With the handset’s on-screen keys, we also entered `2²`, `2³`, and `x²+y³`.
