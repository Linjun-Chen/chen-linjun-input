# 随身输入 beta.54

[English](#english) · [安装与构建](BUILD.md) · [词库来源](dictionaries/SOURCES.md)

雾凇全拼增加 1,574 个街道、镇和乡的简拼。每个简拼用 4 至 8 键。简拼在已核实读音的乡级地名中唯一，避开常用词已有的索引编码。仍保留原来的前三项，已覆盖完整输入的候选优先。

全拼和小鹤双拼共新增 506 个完整编码词，累计 12,751 个。新增词包括 487 个动植物和作物名、18 个交通和公共设施名称、1 个康复测验术语。两张表的来源及 SHA-256 可在 [完整编码清单](dictionaries/exact-words.json) 和 [地名简拼清单](dictionaries/township-initials.json) 查到。

新增词和旧词同前缀时，保留已经可用的补全。例如，输入 `huangguanj` 仍能选「黄冠菊」，输入 `huangguanjianduwa` 能查到新词「皇冠箭毒蛙」。

修复键盘刚唤起时偶发退出。输入法收到上次未完成的拼音时，候选触控浮窗会等键盘窗口就绪后显示。可以先输入拼音，再切走并重新打开编辑框来复测。

## 试打

打开测试版的「试打」，选择雾凇全拼，键入下表中的简拼并点选地名。横栏显示的候选数量随屏宽和文字长度变化。横栏放不下时，点「更多」查看候选。

| 输入 | 目标 |
| --- | --- |
| `dxfjd` | 东辛房街道 |
| `cwmwjd` | 崇文门外街道 |
| `ybpz` | 右北平镇 |
| `wlcbdljd` | 乌兰察布东路街道 |

用同一个万象模型和相同设置比较 beta.53 与 beta.54。每题开始前把测试词频恢复为空白，分别记录首选、前七和实际点选上屏。

## 复算词库

从校验清单中链接的固定版本取得 `diming.dict.yaml`、`wuzhong.dict.yaml`、`yixue.dict.yaml` 与 `streets.csv`。将三个万象分类词表放在同一目录。用 beta.53 隔离 APK 从源码根目录执行下列命令，并将生成文件的 SHA-256 与清单对照。构建 APK 直接使用已提交的词表。

```sh
python unified/build_exact_dictionary.py --extend-existing --batch beta54 --prior-apk BETA53_APK --topics TOPIC_DIR --output build/beta54-exact
python unified/build_township_initials.py --prior-apk BETA53_APK --townships PATH_TO_STREETS_CSV --output build/beta54-initials
```

## English

Full Pinyin adds 1,574 abbreviations for subdistricts, towns and townships. Each uses four to eight initials and represents a unique name among verified township readings. The generator reserves codes already used by common words. The original top three and candidates that cover every typed key keep priority.

Both Full Pinyin and Xiaohe get 506 more full-code terms. This brings the controlled extension to 12,751 terms. The additions cover 487 plant, animal and crop names, 18 transit and public facility names, and one rehabilitation assessment.

Existing completions remain available when a new, longer code shares their prefix. For example, `huangguanj` still brings up `黄冠菊`, and the full code `huangguanjianduwa` brings up the new term `皇冠箭毒蛙`.

The keyboard waits for its Android window before showing the touch overlay for unfinished input. To check the startup fix, enter Pinyin, leave the editor, and reopen it before choosing a candidate.

Open **Practice**, select **Full Pinyin**, then type the keys shown in the table. Tap the target, or open **More** when it does not fit in the strip. Compare builds with the same grammar model and settings and with empty learning data at the start of each case. Record the first choice, top-seven coverage, and text committed on tap.

To regenerate the tables, use the pinned dictionaries and the beta.53 QA APK as shown above. Match the outputs against the checked-in manifests. [Complete-code manifest](dictionaries/exact-words.json) · [Township abbreviation manifest](dictionaries/township-initials.json)
