# 手机与 Windows 的数学输入

[English](#english) · [Windows 离线听写](../desktop/DICTATION.md) · [手机与电脑同步词频](README.md#有-google-账号时试用-drive-自动同步)

## 安卓键盘

- 先输入底数 `2`。用雾凇全拼输入 `depingfang`，或用小鹤双拼输入 `depkfh`，按空格上屏 `²`。结果是 `2²`。
- 要整条打出 `3x²+2x=9`，在全拼中连打 `sanxdepingfangjiaerxdengyujiu`，按空格上屏。
- 在「123」页也能直接点 `²`。公式按 Unicode 文本上屏，适用于支持这些字符的输入框。
- 可把分数和变量一次打完。「五分之二 x」全拼打 `wufenzhierx`，小鹤打 `wuffvierx`，选 `(2/5)x`。支持 `x`、`y`、`z` 的大小写，也可以在字母后接「的平方」或上下标。分数系数项整体作乘数或除数时，用「左括号」「右括号」把它括起来。

## 手机和 Windows 口述

手机上长按空格。Windows 在听写窗口点「开始录音」，启用录音快捷键后，也可以用 `Ctrl+Alt+R`。先显示原稿，再点「整理」。

| 说法 | 公式 |
| --- | --- |
| 得平方 | ² |
| 三 x 的平方加二 x 等于九 | 3x²+2x=9 |
| 十六与四的商的平方 | (16÷4)² |
| 二十四除以三与四的积 | 24÷(3×4)（核对后采用） |
| 四乘六等于二十四平方米 | 4×6=24 m²（核对后采用） |
| 五分之二小写字母 X | (2/5)x |
| 小写字母 B 分之小写字母 A | a/b |
| Seven divided by opening parenthesis two capital R closing parenthesis equals three | 7÷(2R)=3 |
| Uppercase H squared | H² |

若原稿把 “capital R” 写成 “capital are”，完整算式能解析时会显示公式建议。核对后点「采用这条建议」或 Windows 的「采用公式」。可随时换回原稿。需要括住多项时读出「左括号」「右括号」。

结果带单位时，整理会检查报出的数值是否与左边算式精确吻合。核对公式建议中的数值和单位后再采用。说「十五除以三等于五升每秒」可以得到 `15÷3=5 L/s`。约等的结果和普通数量描述会保留原有写法。

说「六除以二乘三的积」时，整理会建议 6÷(2×3)。说「七分之五乘一除以二十一分之十的商」时，建议 5/7×(1÷(10/21))。核对括号范围后再采用。根号和幂次同时出现时，读出括号来标明先算哪一步。

如果把「六十分之一」听成「610 分之 1」，点「整理」后会复听短算式。听清数位且其余部分一致时，才建议改成 1/60。说「三乘五加三乘五加三乘三的和乘二等于七十八」时，两边算值一致才建议把和括起来。确认后应用。

如果把「七分之一」听成「几分之一」，一条含多个分数的短算式可以在整理时复听。只有其余数字和运算全部吻合，才会建议明确分母。有多条公式建议时，手机点「下一条公式」，Windows 用「公式」下拉框。核对整条公式后再采用。字母可以读出「小写」或「大写」，除数包含多个因子时可以读出「左括号」「右括号」指定范围。

短算式含分数和明确的字母大小写时，安装中英混说语音包后，「整理」可用第二个模型核对字母。两次听到不同字母、其余算式一致时，会保留两个选项。安卓还可以给复听的录音末尾补一小段静音，再核对一次。普通话算式中的「十一分之」反复被听成「101 分之」时，复听须明确听到分母，而且改写后的等式须算得通，才会给出数字建议。

如果同一句还把分子 “nine” 听成 “N”，整理会先复听。分子、括号内字母的大小写和其余算式一致时，再显示一条完整建议。若分子就是字母 N，请说 “capital N”。

在英语模式导入中英混说语音包后，整理也能复听把 “lowercase” 写成 “lower K” 的短算式。比如说 “lowercase K squared plus ten equals fifty-nine”，核对 `k²+10=59` 后再采用。

如果把 “seventeen equals two lowercase r plus eleven” 听成 “17 equals to lowercase r plus 11”，整理会复听整句。两次识别能对应到同一条公式，并且第二次明确听到系数 2，才会建议 `17=2r+11`。两端也能在复听后为完整等式中的 “square” 和 “cube” 建议 `²` 和 `³`。

手机和 Windows 都在本机离线识别。隔离测试 APK 用 USB 交换雾凇中文和独立英文的选词记录，手机无需 Google 账号。Windows 已用私人 Google Drive 目录测试两种词频快照的收发。手机直接在后台同步 Drive 需联网、登录 Drive 并授权四份交换文件，仍待真机验收。 [Windows 和 USB 设置](../desktop/WINDOWS.md)

## English

- On Android, type `2` followed by `depingfang` in Rime Full Pinyin or `depkfh` in Xiaohe. Press Space to get `2²`. You can also tap the symbol on **123**. Formulas are inserted as Unicode text.
- For the complete equation `3x²+2x=9`, type `sanxdepingfangjiaerxdengyujiu` in Full Pinyin and press Space.
- To type `(2/5)x`, enter `wufenzhierx` in full Pinyin or `wuffvierx` in Xiaohe and select the formula. This supports `x`, `y`, and `z` in either case, with optional powers and subscripts. Use 左括号 and 右括号 around the term when the whole term is a factor or divisor.
- Hold Space to dictate on Android. On Windows, use the dictation window or enable the `Ctrl+Alt+R` recording shortcut. Choose **Format** once the raw draft appears.
- In Mandarin, 「十六与四的商的平方」 formats as `(16÷4)²`. For 「二十四除以三与四的积」, review the suggested `24÷(3×4)` before applying it.
- When the result includes a unit, **Format** checks whether the stated value exactly matches the calculation. Say “three times six equals eighteen joules” to get the suggestion `3×6=18 J`. Check the value and unit before applying it. Approximate results and ordinary descriptions keep their original wording.
- Say 五分之二小写字母 X for `(2/5)x` or 小写字母 B 分之小写字母 A for `a/b`. Review the suggested formula. If two options appear, use **Next formula** on Android or the **Formula** dropdown on Windows.
- Say “squared” to get `²`, or “uppercase H squared” for `H²`. For `7÷(2R)=3`, say “seven divided by opening parenthesis two capital R closing parenthesis equals three”.
- If “capital R” appears as “capital are”, check the formula after choosing **Format** and choose **Apply this suggestion** or **Apply formula**. **Restore original** brings back the raw draft.
- Use Chinese mode for a named product or quotient. Saying 六除以二乘三的积 can suggest 6÷(2×3). Check which operands belong inside the parentheses before applying the suggestion. Say the brackets aloud when using a power and a square root together.
- In a short Chinese expression, **Format** can recheck a fraction such as 六十分之一 when the draft shows 610 分之 1. Review the number before applying it. For a spoken sum of products followed by multiplication, the proposed parentheses must satisfy the full equality.
- If 七分之一 comes out as 几分之一 in a short calculation with several fractions, Format can recheck the denominator. The other numbers and operators must agree. When two groupings fit, use **Next grouping** on Android or **Grouping** on Windows, then apply the one you want. Say the parentheses aloud to specify the scope directly.
- With the mixed speech pack installed, **Format** can recheck a named uppercase or lowercase variable in a short fraction expression. If only the letter differs between the readings, both interpretations are available for review. Android can retry the check with a brief silent tail. For repeated teen denominators such as 十一分之, the number check requires the spoken place value and an exact equality before offering a change.
- If the draft also writes the numerator “nine” as “N”, a short replay can check the whole formula before offering a suggestion. Say “capital N” if the numerator is the letter N.
- With the mixed speech pack installed, **Format** can recheck a short English equation when “lowercase” appears as “lower K”. Say “lowercase K squared plus ten equals fifty-nine” and review `k²+10=59` before applying it.
- If “equals two” appears as “equals to”, the recheck needs to hear the coefficient and verify the rest of the equation before it offers a suggestion. Try “seventeen equals two lowercase r plus eleven” for `17=2r+11`. You can also review superscript suggestions for “square” and “cube” in complete equations.

Each device processes audio offline. The isolated APK exchanges Chinese and English learning snapshots with Windows over USB. Windows has also been tested sending and receiving both snapshots in a private Google Drive folder. Direct Drive sync on the phone requires an internet connection, a Drive sign-in, and permission for the four exchange files. Background sync still needs a device test. [Windows and USB setup](../desktop/WINDOWS.en.md) · [Windows dictation and Drive settings](../desktop/DICTATION.md#phone-and-computer-learning-sync)
