# beta.200 专业术语简拼

[English](#english) · [数学输入示例](MATH-INPUT.md)

## 手机怎么用

安装 `suishen-input-test-beta200-arm64.apk`。已安装同签名测试版时直接更新。初次安装时，在系统输入法设置启用「随身输入（测试版）」，再从键盘选择器切换。

- **打公式**　先打 `2`，用全拼输入 `depingfang` 或小鹤双拼输入 `depkfh`，按空格得到 `2²`。「123」页也有 `²`。全拼打 `sanxdepingfangjiaerxdengyujiu` 可得到 `3x²+2x=9`。
- **打术语**　全拼方案中打 `ggshx` 查「公共社会学」，打 `jkshx` 查「健康社会学」。第七项可从「更多」展开查看。全码照常可用。
- **听写公式**　导入离线语音包后长按空格。看到原稿后点「整理」，有推测的改词时先核对建议。Windows 也能在本地听写、整理公式和插入文字。 [Windows 听写](../desktop/DICTATION.md)

## 词库和验证

为土木工程、社会学、经济学、电工术语增加 5,849 条全拼首字母索引。读音唯一时可补到第七项。点选会按原拼音学习。在同一批 26,478 条样本和空白词频下，索引目标的前七命中从 5,734 增至 5,849。另有 200 条已有术语简拼从 115 增至 124。样本中的首选和 230 条数学回归结果一致。

Redmi Note 12 Turbo 断网静音对照中，7 条术语简拼的首屏命中从 6 条增至 7 条。全拼和小鹤双拼都输入了 `2²`、`3x²+2x=9` 和 `(2/5)x`。

干净构建复核了安装包中的 202 个 Rime 方案和词库文件，保留旧版 47 条全拼补全。 [词库来源](dictionaries/SOURCES.md) · [上一版新增词库](BETA-199.md)

手机和 Windows 各自离线听写。两端可用 USB 交换中英文词频，也可配置私人 Google Drive。手机直接使用 Drive 后台同步需要登录并授权交换文件，息屏同步仍待真机验收。 [同步设置](../desktop/WINDOWS.md)

## English

Install `suishen-input-test-beta200-arm64.apk` to update an existing test build signed with the same certificate. On a fresh install, enable the test keyboard in Android settings and select it from the keyboard picker.

- **Type maths.** Type `2`, then `depingfang` in Full Pinyin or `depkfh` in Xiaohe, and press Space for `2²`. The **123** panel also includes `²`. Enter `sanxdepingfangjiaerxdengyujiu` in Full Pinyin for `3x²+2x=9`.
- **Find terms.** In Full Pinyin, enter `ggshx` for 公共社会学 or `jkshx` for 健康社会学. Open the candidate panel to see the seventh item. Full spellings still work.
- **Dictate maths.** Import the offline speech pack, then hold Space. Choose **Format** once the raw draft appears. Review inferred changes before applying them. Windows also supports local dictation, formula formatting and text insertion. [Windows dictation](../desktop/DICTATION.md#english)

The release indexes 5,849 Full Pinyin initials for terms in civil engineering, sociology, economics and electrical engineering. A uniquely spelled term can appear in slot seven. Selecting it learns the canonical spelling. Using 26,478 paired cases with empty learning data in both versions, first-seven hits for the indexed terms rose from 5,734 to 5,849. Hits in 200 existing terminology cases rose from 115 to 124. First choices and 230 maths checks matched the baseline.

In the offline Redmi Note 12 Turbo comparison, hits on the first candidate page rose from six to seven across seven terminology cases. Full Pinyin and Xiaohe both inserted `2²`, `3x²+2x=9`, and `(2/5)x`.

A clean build matched 202 packaged Rime profile and dictionary files and retained 47 existing one-key completions. [Dictionary sources](dictionaries/SOURCES.md) · [Previous glossary additions](BETA-199.md#english)

Each device processes dictation locally. The phone and Windows can exchange Chinese and English learning snapshots over USB or through a configured private Google Drive folder. Android background Drive sync needs a sign-in and access to the exchange files. Screen-off sync still needs an on-device check. [Sync setup](../desktop/DICTATION.md#phone-and-computer-learning-sync)
