# 随身输入 beta.66

[English](#english)

从私人 GitHub 发布页下载一个 ARM64 APK。测试机上已有同签名的 beta.65 时，打开 APK 并点「更新」。手机和电脑的设备设置可分别管理。 [下载与 SHA-256](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.66)

## 手机上输入公式

| 想输入 | 雾凇全拼 | 小鹤双拼 |
| --- | --- | --- |
| `²` | `depingfang` 后按空格 | `depkfh` 后按空格 |
| `³` | `delifang` 后按空格 | `delifh` 后按空格 |

例如，在数字 `2` 后输入「的平方」并按空格，得到 `2²`。在键盘上点「123」可直接打出 `2²+3³`，同一页也有 `√`、`×`、`÷`、`±` 和 `π`。

装好离线语音包后，长按空格说「x 下标十二的平方」或「a subscript one plus b subscript two」，等原稿出现后点「整理」。识别到相应词时，可得到 `x₁₂²` 或 `a₁+b₂`。点「换回原文」可恢复这一段的原稿。 [离线语音包](../README.md#按需下载增强包)

## Windows 和 Drive

电脑听写支持可编辑原稿、整理和恢复。启动时带上 `--insert-shortcut`，核对后在支持的 Windows 原生编辑框按 **Ctrl+Alt+D** 插入，其他编辑器可使用「复制」。公式使用 Unicode 文本。Drive 用每部手机的专用目录交换中英文词频，两边分别处理语音。 `desktop/exchange.py sync` 一次接收手机快照、发布电脑快照。 [Windows 听写和 Drive 指引](../desktop/DICTATION.md)

## 验收

- Redmi Note 12 Turbo 的同一空白学习配置上，四种平方和立方编码从 0/4 到 4/4 按空格直接上屏。14 条常用词与前缀对照一致，数字页触控可输入 `2²+3³`。
- Android 复播 64 条固定音频，48 条公式和 16 条普通语句均与上一版一致，158 条文字整理样例全部匹配。
- Windows 已验证把整理后的稿件插到另一个原生编辑器进程。固定音频补测中，10 条公式的严格匹配从 0 条增至 6 条。另有两条生成正确的下标和平方，保留了转写中的大写 `X`。两条英文录音仍把 `B` 识别成 `be`，保留原稿。6 条日常语句与上一版一致。
- 私人 Drive 演练回读了两份电脑和两份模拟手机快照，四份 SHA-256 一致，更新保留文件 ID。物理麦克风和手机登录 Drive 后的后台同步属于后续真机验收。
- 同轮英文测试中，`its` 的 7 条独立和上下文用例均修正，15 条扩展词用例全部命中。`were` 仍可能被首选提交成 `we're`，`it's` 在 `its` 的候选里从第二移到第三。英文全项验收仍有未通过项。

Android 构建源码 `c9d663310542a02d133e8a9912d3cea4dbbcd060`。APK SHA-256 `d1c6b470c743b5b54da7df3f6f897b1a40b66f096fb41ffd81652250bb891416`。

## English

Download the ARM64 APK from the private GitHub release. Open it and choose **Update** if the test phone already runs beta.65 with the same signing certificate. [Download and SHA-256](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.66)

### Type a formula

| Insert | Full Pinyin | Xiaohe |
| --- | --- | --- |
| `²` | Type `depingfang` and press space | Type `depkfh` and press space |
| `³` | Type `delifang` and press space | Type `delifh` and press space |

Type the suffix after a number to get a result such as `2²`. Open **123** to tap `2²+3³` or use `√`, `×`, `÷`, `±` and `π` directly.

With an offline speech pack installed, hold space, say “a subscript one plus b subscript two,” and wait for the original transcript. Choose **Format** to turn the recognized words into `a₁+b₂`. Use **Restore original** to undo formatting. [Offline speech packs](../README.en.md#add-offline-packs)

### Use Windows and Drive

On Windows, record offline and review the raw or formatted draft. Start the window with `--insert-shortcut`, then press **Ctrl+Alt+D** at the caret in a supported native editor. Use **Copy** for other editors. Formulas are Unicode text. Drive exchanges Chinese and English learning snapshots in a folder dedicated to one phone. The `sync` command receives and publishes snapshots in one run. [Windows dictation and Drive guide](../desktop/DICTATION.md#english)

### Tests

- With empty learning data on a Redmi Note 12 Turbo, direct power suffixes on space improved from 0/4 to 4/4. All 14 adjacent words and prefixes matched the previous build. Touch input produced `2²+3³` on the number panel.
- Android replayed 64 fixed audio clips. All 48 formulas and 16 ordinary-text controls matched the preceding build. All 158 formatter fixtures passed.
- A Windows test sent the formatted text to a separate native editor process. On 10 fixed audio clips, exact formula matches improved from zero to six. Two more had the correct formula with the uppercase `X` from the transcript. In two English clips, the model transcribed `B` as `be` and the draft was retained. All six ordinary-text controls matched the previous build.
- Four private Drive fixtures passed SHA-256 verification and kept their file IDs after updates. Physical microphone input and background sync on a phone signed in to Drive still need acceptance testing.
- Seven standalone and in-context `its` cases improved, and all 15 vocabulary checks passed. The first candidate can still commit `we're` for `were`. Typing `its` now offers `it's` as the third candidate, previously the second. English acceptance remains open.
