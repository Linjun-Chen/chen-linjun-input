# 随身输入 beta.49

[English](#english) · [构建与验收](BUILD.md) · [词库来源](dictionaries/SOURCES.md)

beta.49 给雾凇全拼和小鹤双拼补充常在句中出现的短语，以及地名、动植物名和临床词。开启「打字 → 更多整句候选」后，万象组句能使用新增短语。用完整拼音和截短拼音都可以试打。带语法模型的试打需要已经导入万象语法包，并完成部署。

## 试打

- 选全拼，输入 `womenzaishiyici`，选「我们再试一次」。试打「从西安到新安需要换车」时，可以用音节分隔键输入 `cong'xi'an'dao'xin'an'xu'yao'huan'che`。
- 切到小鹤双拼，按整句题中的按键试打「我们再试一次」和「我听说新安的老街快修好了」。候选栏放不下时，点「更多候选」再点目标句。
- 用完整拼音试打「丛蚬蝶」`congxiandie`、「上饶横峰」`shangraohengfeng` 和「下泌尿道结石」`xiaminiaodaojieshi`。截短试打可以查看旧候选有无改动。

[86 条本轮分词和同音题](tests/keyboard-b49-holdout.json) · [词库和截短题](tests/keyboard-b49-catalog.json)

## 复现

1. 按 [构建说明](BUILD.md) 生成隔离测试 APK，用 USB 覆盖安装同签名的隔离包。每次测试核对包名 `local.rime.unified.qa`、版本 `1.0.0-beta.49` 与 APK 的 SHA-256。若系统安装器需要一次性授权，核对安装页后再确认。
2. 用 beta.48 与 beta.49 的隔离包回放同一题集。固定万象模型和方案设置。每个会话以空白学习库开始，全拼和小鹤分别记录首选和前七。点选测试同时记录实际进入编辑器的文字。原测试词频以校验过的备份恢复。
3. 离线语音回归从诊断页运行。自检创建临时输入目录，将固定 PCM 直接交给识别器。手机保持离线，麦克风权限关闭。
4. 发布构建直接读取已生成词表。重新生成时，准备上一版 APK、固定版本的万象 `jichu.dict.yaml`、三份万象话题表和本批筛选记录，在源码根目录运行下列命令。

```sh
python unified/build_exact_dictionary.py --extend-existing --batch beta49 --prior-apk BETA48_APK --wanxiang-base WANXIANG_BASE --topics WANXIANG_TOPICS --reviewed unified/dictionaries/reviewed_exact_words_b49.txt --exclusions unified/dictionaries/exact-exclusions-b49.json --output build/beta49-exact
```

话题目录保存 `diming.dict.yaml`、`yixue.dict.yaml`、`wuzhong.dict.yaml`。来源版本和哈希见 [词库清单](dictionaries/exact-words.json)。

## English

Beta.49 adds reusable sentence fragments, place names, plant and animal names, and clinical terms to Rime Ice Full Pinyin and Xiaohe Double Pinyin. Enable **Keyboard → More sentence candidates** and deploy the Wanxiang grammar pack to try the new sentence choices.

Try `womenzaishiyici` in Full Pinyin for 我们再试一次. Use the Full Pinyin or Xiaohe keys in the fixtures to check each candidate, then tap it to confirm the committed text. The paired replay fixes the grammar model and other settings and starts each case with empty learning data. Offline speech diagnostics feed the PCM samples directly to the recognizer.

[Build and install](BUILD.md) · [New sentence cases](tests/keyboard-b49-holdout.json) · [Dictionary and prefix cases](tests/keyboard-b49-catalog.json) · [Sources](dictionaries/SOURCES.md)
