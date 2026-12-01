# beta.57 两字词与方案切换 / Short names and scheme switching

[English](#english) · [安装和构建](BUILD.md) · [上一版](BETA-56.md)

## 中文

在隔离测试手机打开 `suishen-input-test-beta57-arm64.apk`，按系统提示更新。首次使用时，打开随身输入，点「启用随身输入」，再从系统键盘列表选中它。覆盖更新沿用已有的离线增强包。文件校验值见本页末尾。

在「键盘 → 输入方案」选择雾凇全拼或小鹤双拼。键盘确认新方案后，弹窗会自动关闭。切换失败时可在原弹窗查看原因并重试。

完整编码词表新增 13 个核对过出处和拼音的两字人名、古地名，累计 12,786 个词面。这一批按完整编码查找。小鹤双拼每字两键，所以两个字只要四键。可在「试打」输入下表的按键，点「更多候选」找目标词。 [审校清单](dictionaries/editorial-beta57.tsv) · [词表校验](dictionaries/exact-words.json)

| 目标 | 雾凇全拼 | 小鹤双拼 |
| --- | --- | --- |
| 管辂 | `guanlu` | `grlu` |
| 虞集 | `yuji` | `yuji` |
| 邴原 | `bingyuan` | `bkyr` |
| 临沮 | `linju` | `lbju` |

同音词较多时，新词可能占用前七的最后一个位置。例如 `yuji` 的首选仍是「预计」，「虞集」排第七，「郁积」顺延一位。

测试词库新收 2,000 个词、4,000 条完整编码，覆盖历史、IT、财经、法律、饮食、汽车、成语和短语。这批词用于查漏。与 beta.56 对照时，桌面回放使用相同的 librime、万象模型和键序，每题从空白会话开始。手机对照使用同一设备，每题从空白学习和短语设置开始，结束后按哈希验还原。

新题库有 12 条键序的目标落在第八位或更后。以「梨子」为例，全拼输入 `lizi` 时，「理智」和「荔枝」等模糊音候选排在它前面。单独关闭平翘舌模糊映射的桌面回放中，「梨子」从第十升到第六。用「键盘 → 模糊音」查看这组开关，保存后点「部署词库」使改动生效。

维持旧的前缀补全规则。核对较短输入、显式音节分隔和同码首选，同时检查完整编码的候选位置。测试输入方案时，同时回读应用设置与引擎选中值。

普通构建直接用仓库里的词表。维护者可用签名的 beta.56 APK 复算。

```sh
python unified/build_exact_dictionary.py --extend-existing --prior-apk PATH_TO_BETA56_APK --editorial unified/dictionaries/editorial-beta57.tsv --output build/beta57-dictionary
```

## English

Open `suishen-input-test-beta57-arm64.apk` on the isolated test phone and follow Android’s update prompt. On a first install, open Suishen Input, tap **Enable Suishen Input**, then select it in Android’s keyboard list. An in-place update keeps the installed offline packs. The file checksum is at the end of this page.

Under **Keyboard → Input schemes**, pick Rime Ice Full Pinyin or Xiaohe Double Pinyin. The picker closes after the keyboard confirms the new scheme. If switching fails, the picker gives a reason and remains available for a retry.

This round adds thirteen reviewed two-character personal names and historical places, bringing the exact-code catalog to 12,786 forms. Enter their complete codes in **Practice** and open **More candidates**. In Xiaohe a two-character word uses four keys. The table above gives examples in both schemes. [Reviewed entries and sources](dictionaries/editorial-beta57.tsv) · [Catalog checksums](dictionaries/exact-words.json)

On a crowded spelling the new word can use the seventh slot. With `yuji`, 预计 remains first, 虞集 appears seventh, and 郁积 moves down one place.

The test vocabulary adds 2,000 forms and 4,000 complete codes across history, IT, finance, law, food, cars, idioms and phrases. These fixtures help identify missing words and ranking issues. Desktop replays compare against beta.56 with the same librime, Wanxiang grammar model and keystrokes, starting a fresh session for every case. Phone trials start with empty learned dictionaries and personal phrases. The original QA files are restored and verified by checksum after each case.

Twelve inputs in the new test set placed the expected word eighth or lower. In Full Pinyin, `lizi` can show fuzzy matches such as 理智 and 荔枝 ahead of 梨子. In a desktop replay that disabled only the retroflex fuzzy rules, 梨子 moved from tenth to sixth. To see the toggles, open **Keyboard → Fuzzy Pinyin**. Save and tap **Deploy dictionary** to apply changes.

Checks cover shorter input, explicit syllable boundaries, the first choice for homophones and the rank of each complete code. The scheme tests read both the app setting and the engine's selection.

Normal builds use the checked-in tables. Maintainers can regenerate the catalog from the signed beta.56 APK with the command above.

## 安装包校验 / APK checksum

- `suishen-input-test-beta57-arm64.apk`
- SHA-256 `425edcc77c118e1ba53e63941997cda039451cb17f05999afbbc186d0cea0c48`
