# 随身输入 beta.53

[English](#english) · [安装与构建](BUILD.md) · [词库来源](dictionaries/SOURCES.md)

在隔离测试版中，全拼和小鹤双拼的扩展词少打最后一键时，可以出现补全候选。至少打六键，且扩展表里只有一个匹配词时才补全。补全保留原有前三候选，让已能覆盖全部按键的候选优先。

完整编码扩展表新增 1,362 个词，累计 12,245 个词。加入了 720 个物种与分类名、500 个化学和试剂名、14 个解剖术语、128 个药品剂型名。来源和 SHA-256 记录在[词库校验清单](dictionaries/exact-words.json)。

用相同条件回放 248 条少一键的地名，前七命中从 beta.52 的 15 条增加到 238 条，逐条核对首选均保留。仍缺失的 10 条里，有 9 条按键不足六个，另有 1 条存在多个补全词。

## 试打

打开隔离测试版的「试打」，切换雾凇全拼或小鹤双拼，输入下表的按键，再点选目标。候选栏空间不足时点「更多」。进行前后对照时，两版使用相同设置和语法模型，每条从空白学习状态开始。

| 目标 | 全拼少一键 | 小鹤双拼少一键 |
| --- | --- | --- |
| 清河街道 | `qinghejieda` | `qkhejpd` |
| 东棘坨镇 | `dongjituozhe` | `dsjitov` |

## 复算词库

从校验清单中链接的固定版本下载 `wuzhong.dict.yaml`、`huaxue.dict.yaml`、`yixue.dict.yaml` 和 `yaopin.dict.yaml`，放入同一目录。使用 beta.52 隔离 APK 运行下列命令。脚本校验分类词表，只把新词加入旧表。构建 APK 时直接使用已提交的完整编码表，并生成补全码。

```sh
python unified/build_exact_dictionary.py --extend-existing --batch beta53 --prior-apk BETA52_APK --topics TOPIC_DIR --output build/beta53-exact
```

## English

The isolated beta.53 build offers one-key completion for the controlled extension in Full Pinyin and Xiaohe Double Pinyin. Completion starts after six keys and requires a unique match in the extension. The original top three candidates and candidates that already cover all typed keys keep priority.

The complete-code extension adds 1,362 terms, bringing it to 12,245. This batch covers species and taxonomy, chemistry and reagents, anatomy, and drug formulations. [Sources and SHA-256 checksums](dictionaries/exact-words.json)

In a replay of 248 place names with the final key omitted, top-seven hits rose from 15 on beta.52 to 238. All original first choices stayed first. Nine of the remaining misses had fewer than six keys, and one had more than one possible expansion.

In **Practice**, type the keys from the table, then tap the target. Open **More** for candidates beyond the visible strip. To replay both builds, keep settings and the grammar model fixed and start each case with empty learning data. To regenerate the dictionaries, save the four pinned topic files named above in one folder and run the command with the isolated beta.52 APK. The app build uses the committed tables and derives the completion codes from them. [Build and install](BUILD.md)
