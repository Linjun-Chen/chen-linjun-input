# beta.48 隔离测试版

简体中文 · [English](#english)

用全拼或小鹤双拼输入以大写字母开头、含数字的型号时，可以继续打后面的拼音，再选整条候选。数字键也可以照常用于普通拼音选词。完整编码词表净增 833 个词，涵盖地名和交通地点、物种名、化学和医学词及技术短语，如「乙状结肠淋巴结」「三角叶酢浆草」「平滑曲线」。

### 更新和试打

1. 用同签名的 ARM64 测试 APK 更新「随身输入（测试版）」，打开应用并等词库就绪。
2. 在「试打」输入全拼 `heduiSHA256jiaoyanzhi`，选择「核对 SHA256 校验值」。触屏上长按字母区左下的 Shift 锁定大写，输入 `SHA` 后再长按一次退出大写。组字时这颗键标为音节分隔符。点「123」输入数字，点「ABC」返回继续打拼音。用小鹤输入 `jmiaIPv6divi`，选择「检查 IPv6 地址」。
3. 试打 `nihao`，打开「123」输入 `2`。普通拼音会先提交，再输入数字。使用实体键盘输入 `shi` 加 `2` 仍可选第二个候选。
4. 以数字开头或字母全小写的型号可以分段输入。先选「打开」，再输入 `3D`，最后打「模型」。

### 对照和复算

以 beta.47 APK 为基线。两版使用相同题目、空白的用户词库和相同的语法模型。每题从空白输入开始。回归覆盖全拼、双拼、纯英文、数字选词、公式、快捷输入、逐字退格和未完成的拼音。新增词逐条核对两套完整编码的前七候选，同时检查旧首选和简拼。手机测试分别检查是否提前上屏、候选是否可见和点选结果。横栏没找到时，继续查阅「更多」中实际可打开的前两页。 [数字混输题](tests/keyboard-b48-numeric.json) · [词库题和截短输入](tests/keyboard-b48-catalog.json) · [词库清单](dictionaries/exact-words.json)

普通构建直接使用已生成的词表。复算时准备 beta.47 测试 APK 和清单指定的万象快照。话题目录提供 `diming.dict.yaml`、`yixue.dict.yaml`、`huaxue.dict.yaml`、`wuzhong.dict.yaml`。把清单中的 `exclusions` 对象保存到独立 JSON。

```sh
python unified/build_exact_dictionary.py --extend-existing --batch beta48 --prior-apk PATH_TO_BETA47_APK --wanxiang-base PATH_TO_JICHU --topics PATH_TO_TOPICS --reviewed unified/dictionaries/reviewed_exact_words_b48.txt --exclusions PATH_TO_EXCLUSIONS_JSON --output OUTPUT_DIR
```

## English

In Full Pinyin and Xiaohe, finish the Pinyin after an alphanumeric model name that starts with a capital letter, then choose the combined suggestion. Ordinary Pinyin still uses hardware number keys to select candidates. The exact-code dictionary adds 833 forms, including places and transit, species, chemistry and medicine, and reviewed technical phrases such as 平滑曲线.

1. Update **Suishen Input (Test)** with the ARM64 APK signed by the same key. Open the app and wait for the dictionary.
2. In **Practice**, type `heduiSHA256jiaoyanzhi` in Full Pinyin for 核对 SHA256 校验值. On the touch keyboard, hold the lower-left Shift key to lock uppercase, enter `SHA`, then hold it again to return to lowercase. During composition the key shows the syllable separator. Enter the digits in **123**, tap **ABC**, and finish the Pinyin. In Xiaohe, type `jmiaIPv6divi` for 检查 IPv6 地址.
3. Type `nihao`, open **123** and tap `2` to commit 你好 followed by the digit. Hardware `shi` plus `2` still selects the second suggestion.
4. For terms that start with a digit or use only lowercase letters, enter the parts separately. Select 打开, enter `3D`, then type 模型.

Replay both APKs with identical keystrokes, empty user dictionaries, and the same grammar file. Start every case with empty composition. Check Full Pinyin and Xiaohe exact matches, previous first choices, abbreviations, digit selection and partial inputs. Verify early commits, visibility, and selected text on the phone. Use the checked-in tables to build normally. The command above regenerates them from the beta.47 test APK, pinned Wanxiang dictionaries and the exclusions object in the manifest. [Numeric cases](tests/keyboard-b48-numeric.json) · [Dictionary cases and prefixes](tests/keyboard-b48-catalog.json) · [Dictionary and checksums](dictionaries/exact-words.json)
