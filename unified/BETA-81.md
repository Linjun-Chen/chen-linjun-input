# 随身输入 1.0.0-beta.81

[English](#english) · [私人下载](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.81)

## 手机打公式

先输入底数，例如在「123」键面点 `2`。回到拼音键面，用下表的拼音，再按空格上屏。全拼和小鹤双拼都支持。

| 输入 | 全拼 | 小鹤双拼 | 结果 |
| --- | --- | --- | --- |
| 的平方 | `depingfang` | `depkfh` | `2²` |
| 的立方 | `delifang` | `delifh` | `2³` |
| 的四次方 | `desicifang` | `desicifh` | `2⁴` |
| 的负十二次方 | `defushiercifang` | `defuuiercifh` | `2⁻¹²` |
| 下标十二 | `xiabiaoshier` | `xxbnuier` | `2₁₂` |

支持零到九十九次方、对应负次方和数字下标。「123」里仍可直接点平方、立方和根号。切到上标或下标可连续输入多个数字。日常输入「平方米」「平方根」时照常选词。

## 口述和同步

手机长按空格口述，先出原稿。点「整理」，可把「得平方」变成 `²`，或把「公式是三的平方等于九」转换为「公式是 3²=9」。可以把公式夹在笔记里，说「公式是」「算式是」或「方程为」，在算式结束后停一下再说后文。数字有疑问时先看建议，确认后再采用，随时可恢复原稿。

Windows 用独立听写窗口。在支持的输入框按 **Ctrl+Alt+R** 开始或结束，核对稿件后按 **Ctrl+Alt+D** 插入。浏览器、窄输入框和限制字数的输入框可用窗口中的「复制」。两端都用本机模型处理语音。 [Windows 听写](../desktop/DICTATION.md)

Drive 用四份独立快照交换中文和英文的选词记录。Windows 已从测试目录收到两份模拟手机快照，重复运行未重复导入。手机登录 Drive 并授权四份文件后可启用后台同步。测试机当前通过 USB 传输。 [Google Drive 设置](README.md#有-google-账号时试用-drive-自动同步)

## 试用验证

- 与 beta.80 用相同的空词频起始条件对比。测试机两套拼音的 6 项新快捷输入由 0 项升为 6 项成功。6 项平方和普通词回归通过。独立 Rime 回放检查了 1,000 种次方和下标编码，全部排在首选。
- 两端用相同的静音合成录音，留出 16 段公式笔记。点「整理」后，算式完整写对的从 0 段增加到 12 段。两端各 24 段普通句的整理输出和旧版一致。真实麦克风和更多说话人仍需实测。

## English

### Type math on Android

Enter the base first, for example `2` from the **123** layout. Return to Pinyin, type the shortcut above, then press Space. The shortcuts cover powers from 0 to 99, their negative equivalents, and numeric subscripts. The **123** layout also includes square, cube, and radical keys. Use its superscript and subscript modes to enter multiple digits.

### Dictate and sync

Hold Space to dictate on Android. The original appears first. Choose **Format** to turn a short request like “的平方” into `²`. In Mandarin notes, say “公式是”, “算式是”, or “方程为” and pause after the expression. For example, “公式是三的平方等于九” becomes “公式是 3²=9”. Review any number suggestion before applying it. The original stays available.

In the Windows preview, use **Ctrl+Alt+R** to start and stop recording in a supported editor. Review the draft and use **Ctrl+Alt+D** to insert it. Use **Copy** for browser editors or fields that cannot fit the draft. Both devices recognize speech locally. [Windows dictation setup](../desktop/DICTATION.md#english)

Drive exchanges four Chinese and English learning snapshots. Windows imported two simulated phone snapshots and skipped them on a repeat run. Android background sync requires a signed-in Drive provider and access to the four files. The test phone uses USB. [Drive sync setup](README.md#有-google-账号时试用-drive-自动同步)

With fresh learning data in both runs, the wired device test passed all six new shortcuts across Full Pinyin and Xiaohe. Six existing square and prose checks passed. In a separate Rime replay, all 1,000 power and subscript spellings ranked first. On both platforms, correct formula spans went from 0 of 16 to 12 of 16 on held-out synthetic recordings. Format output stayed the same for 24 ordinary samples. Physical microphones and additional speakers remain to be tested.
