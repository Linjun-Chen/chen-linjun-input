# 随身输入 beta.141

[English](#english) · [Android 安装包](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.141/suishen-input-test-beta141-arm64.apk) · [SHA-256 校验](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.141/SHA256SUMS.txt)

打开 APK 后点「更新」。首次安装时，打开 App，点「启用随身输入」，再从系统的键盘列表选择「随身输入（测试版）」。

在中文键盘连续输入拼音，再按空格。底数已上屏时，单独打 `depingfang`（小鹤 `depkfh`）再按空格，可以在底数后加上 `²`。也可在「数字与符号」直接点 `²`。

| 输入内容 | 雾凇全拼 | 小鹤双拼 |
| --- | --- | --- |
| `x²` | `xdepingfang` | `xdepkfh` |
| `√x` | `genhaox` | `gfhcx` |
| `π²` | `yuanzhoulvdepingfang` | `yrvzlvdepkfh` |
| `x=±2` | `xdengyuzhengfuer` | `xdgyuvgfuer` |
| `±12.5` | `zhengfuhaoshierdianwu` | `vgfuhcuierdmwu` |
| `α` | `aerfafuhao` | `aaerfafuhc` |

可以把 α、β、γ、δ、θ、λ、π、σ、ω 和 ∞ 放进公式。单独输入一个字母时，可在名称后加「符号」，例如「阿尔法符号」。单独打「正负十二点五」可在候选栏点选 `±12.5`。「正负」与「政府」同音，所以空格仍选择原来的首选。 [括号、百分比与千分比示例](BETA-139.md)

Windows 听写试用包可在电脑上本地口述。在支持的编辑框按两次 `Ctrl+Alt+R` 开始和结束。说「三的平方等于九」，核对原稿，点「整理」得到 `3²=9`，再按 `Ctrl+Alt+D` 插入。 [Windows 试用包](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.137/suishen-input-windows-beta137-preview.zip) · [Windows 设置与离线语音包](../desktop/DICTATION.md)

两端通过 Google Drive 的专用目录交换中英文词频快照。Windows 用 Drive for desktop 挂载目录，安卓在「词频」里授权四份快照并启用自动同步。语音与公式整理在各自设备上运行。 [手机和电脑的 Drive 设置](README.md#有-google-账号时试用-drive-自动同步)

在同一台 Redmi Note 12 Turbo 上清空测试词频后对照了 26 项键盘输入。新增的 12 项都能按空格直接提交。电脑上的 Rime 回放覆盖 4,389 条输入，54 条新增公式样例都排在首位，4,327 条回归样例的前七候选与上版一致。

Windows 用离线 PCM 验证了普通话和英语的听写、整理、插入与撤销。Drive 挂载回读和电脑端导入已通过。Windows 的实体麦克风和安卓登录后的息屏同步仍待真机验证。

## English

[简体中文](#随身输入-beta141) · [Android installer](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.141/suishen-input-test-beta141-arm64.apk) · [SHA-256 checksums](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.141/SHA256SUMS.txt)

Open the APK and tap **Update**. For a first install, open the app, tap **Enable Suishen Input**, then select **Suishen Input (Test)** from Android’s keyboard picker.

Enter the Pinyin below in Chinese mode, then press Space. If the base is already in the editor, type `depingfang` in Full Pinyin or `depkfh` in Xiaohe, then press Space to append `²`. You can also tap `²` in **Symbols**.

| To enter | Full Pinyin | Xiaohe |
| --- | --- | --- |
| `x²` | `xdepingfang` | `xdepkfh` |
| `√x` | `genhaox` | `gfhcx` |
| `π²` | `yuanzhoulvdepingfang` | `yrvzlvdepkfh` |
| `x=±2` | `xdengyuzhengfuer` | `xdgyuvgfuer` |
| `±12.5` | `zhengfuhaoshierdianwu` | `vgfuhcuierdmwu` |
| `α` | `aerfafuhao` | `aaerfafuhc` |

Use α, β, γ, δ, θ, λ, π, σ, ω and ∞ inside formulas. Add 符号 to a name to enter it by itself. If you spell 正负十二点五, tap `±12.5` in the candidate bar. Space keeps the original first candidate for this spelling because 正负 and 政府 are homophones. [More examples](BETA-139.md#english)

The Windows preview runs dictation on the computer. In a supported editor, press `Ctrl+Alt+R` to start recording and press it again to stop. Say “three squared equals nine” in English mode, then choose **Format** for `3²=9`. Press `Ctrl+Alt+D` to insert it. [Windows preview](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.137/suishen-input-windows-beta137-preview.zip) · [Windows setup and offline speech packs](../desktop/DICTATION.md#english)

A dedicated Google Drive folder exchanges Chinese and English learning snapshots. Windows uses the mounted Drive for desktop folder. On Android, grant access to the four snapshots in **Learning** and enable automatic sync. Dictation and formula formatting run locally on each device. [Drive setup](../desktop/DICTATION.md#phone-and-computer-learning-sync)

The paired test covered 26 inputs on the same Redmi Note 12 Turbo, with empty learning data for each version. All 12 new cases committed with Space. Windows Rime replay covered 4,389 inputs. All 54 new formula samples ranked first, and the first seven candidates matched the previous version in 4,327 regression cases.

Offline PCM verified Mandarin and English dictation, formatting, insertion and undo on Windows. The Windows Drive readback and import passed. The Windows microphone and Android background sync with a signed-in Drive account still need device tests.
