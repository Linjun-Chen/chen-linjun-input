# 随身输入 beta.157

[English](#english) · [Android APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.157/suishen-input-test-beta157-arm64.apk)

已有测试版的手机打开 APK，按系统提示更新。词库随安装包部署。

## 试打力学和数学

| 要输入 | 雾凇全拼 | 小鹤双拼 |
| --- | --- | --- |
| 一次矩 | `yiciju` | `yiciju` |
| 惯性加速度 | `guanxingjiasudu` | `grxkjxsudu` |
| 裂缝尖端奇异性 | `liefengjianduanqiyixing` | `lpfgjmdrqiyixk` |
| `x²` | `xdepingfang` | `xdepkfh` |
| `sin(x)` | `sin'x` | `sin'x` |

已输入数字时，接着键入 `depingfang` 或 `depkfh`，按空格上屏 `²`。也可以长按空格，说「三的平方等于九」，出原稿后点「整理」查看 `3²=9`。 [函数和阶乘](BETA-156.md) · [分式与上下标](BETA-152.md)

## 空白词频对照

签名包新增 3,971 个力学术语。用 beta.156 去重后，将 41 个发生同码首选冲突的词暂缓。测试在临时 Rime 配置中重放同一批按键，每条清空组字，两个版本都从空白词频开始。 [术语来源与清单](dictionaries/mechanics-terms.json) · [发布校验](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.157/beta157-verification.json)

| 编码 | beta.156 首选 | beta.157 首选 | beta.156 前七 | beta.157 前七 |
| --- | ---: | ---: | ---: | ---: |
| 完整全拼 | 1,276 / 3,971 | 3,858 / 3,971 | 1,498 / 3,971 | 3,971 / 3,971 |
| 完整小鹤 | 1,421 / 3,971 | 3,889 / 3,971 | 1,650 / 3,971 | 3,971 / 3,971 |
| 抽样全拼简拼 | 0 / 298 | 105 / 298 | 0 / 298 | 167 / 298 |

4,780 个已有输入对照保留了首选，4,778 个保留了前七项的完整顺序。两条旧简拼的后排新增了术语候选。

12 GB Redmi Note 12 Turbo 上的 12 项术语输入，首选由 1 项增至 12 项。两套拼音都点选并上屏了「惯性加速度」，「你好」「谢谢」保持首选，平方上屏为 `2²`。第一次打开工具栏超过了原测试的 12 秒等待。两版从空白词频重跑后，新版首次等待约 19 秒，后续等待约 1 秒。断网静音回放 5 段普通话、英语和混说录音，原稿与旧版逐字一致。

Windows 可用 `Ctrl+Alt+R` 离线口述。出原稿后点「整理」，核对公式，再用 `Ctrl+Alt+D` 插入支持的编辑框。Google Drive 交换手机和电脑的中英文词频。手机后台同步需要登录和文件授权。Windows 已用固定录音验证口述结果整理、公式插入和撤销。 [Windows 试用和同步步骤](../desktop/DICTATION.md)

## English

Open the APK and follow the Android update prompt. The dictionary deploys with the app.

### Try mechanics terms and formulas

| Desired text | Full Pinyin | Xiaohe |
| --- | --- | --- |
| 一次矩 | `yiciju` | `yiciju` |
| 惯性加速度 | `guanxingjiasudu` | `grxkjxsudu` |
| 裂缝尖端奇异性 | `liefengjianduanqiyixing` | `lpfgjmdrqiyixk` |
| `x²` | `xdepingfang` | `xdepkfh` |
| `sin(x)` | `sin'x` | `sin'x` |

After entering a number, type `depingfang` or `depkfh` and press Space to append `²`. To dictate, hold Space and say “three squared equals nine.” Choose **Format** to review `3²=9`. [Functions and factorials](BETA-156.md#english) · [Fractions and scripts](BETA-152.md#english)

### Empty-learning comparison

The signed APK adds 3,971 mechanics terms. The generator removes duplicates against beta.156 and holds back 41 forms that displaced existing first candidates on the same complete codes. Both temporary Rime profiles start with empty learning and clear the composition before each replay. [Sources and manifest](dictionaries/mechanics-terms.json) · [Release verification](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.157/beta157-verification.json)

| Input | Beta.156 first | Beta.157 first | Beta.156 top seven | Beta.157 top seven |
| --- | ---: | ---: | ---: | ---: |
| Full Pinyin | 1,276 / 3,971 | 3,858 / 3,971 | 1,498 / 3,971 | 3,971 / 3,971 |
| Xiaohe | 1,421 / 3,971 | 3,889 / 3,971 | 1,650 / 3,971 | 3,971 / 3,971 |
| Sampled initials | 0 / 298 | 105 / 298 | 0 / 298 | 167 / 298 |

All 4,780 controls kept the same first candidate. The full top seven matched for 4,778 controls. Two older initials queries gained terms below the first candidate.

On a 12 GB Redmi Note 12 Turbo, first-candidate matches rose from 1 to 12 across 12 term entries. Tapping 惯性加速度 committed it in both Pinyin schemes. 你好 and 谢谢 stayed first, and the square was entered as `2²`. The first toolbar check exceeded the original 12-second timeout. In the paired rerun from empty learning, the first toolbar wait for the update took about 19 seconds and later checks took roughly one second each. All five silent offline Mandarin, English, and mixed-language recordings yielded the same raw drafts as the older release.

On Windows, use `Ctrl+Alt+R` for offline dictation. Choose **Format** to review the formula and use `Ctrl+Alt+D` to insert it into a supported editor. Google Drive exchanges Chinese and English learning snapshots. Background phone sync requires a signed-in Drive client and file grants. On Windows, frozen recordings verified formula formatting, insertion, and undo. [Windows preview and sync setup](../desktop/DICTATION.md#english)
