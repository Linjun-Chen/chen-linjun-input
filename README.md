# 随身输入

简体中文 · [English](README.en.md)

随身输入是 Android 上的 Rime 键盘。一个 APK 就能打雾凇全拼、小鹤双拼和英文，也带数字、符号、剪贴板和编辑工具。

**[下载 beta.177 隔离测试 APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.177/suishen-input-test-beta177-arm64.apk)** · [Windows beta.177 离线听写与词频同步试用包](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.177/suishen-input-windows-beta177-dictation-preview.zip)

**手机打公式**　先输入 `2`，再用全拼打 `depingfang` 或小鹤打 `depkfh`，按空格上屏 `2²`。也可以在键盘「123」页点 `²`。全拼连打 `sanxdepingfangjiaerxdengyujiu`，按空格可上屏 `3x²+2x=9`。手机长按空格可口述算式，出原稿后点「整理」。 [手机和电脑数学输入](unified/MATH-INPUT.md) · [根号键码](unified/BETA-168.md) · [函数和阶乘](unified/BETA-156.md) · [分式与上下标](unified/BETA-152.md)

**全拼短句**　连续输入 `tangmumaileliangche`，展开「更多」可选「汤姆买了辆车」。240 条独立短句的前七命中从 193 条增加到 204 条。 [beta.162 用法与自测](unified/BETA-162.md)

**专名和专业词库**　全拼少打最后一键也能找到词，例如输入 `weinisiwa` 后点候选「威尼斯湾」。全拼和小鹤内置 48,645 个统计术语、新闻传播术语和外国地名译名。 [补全示例与测试](unified/BETA-166.md) · [词库来源](unified/BETA-165.md)

**英文联想、纠错和补全**　在「工具 → 输入模式 → 英文联想」中，从空白输入框输入 `What` 后按空格，候选是 `do`、`is`、`are`。输入 `seperate` 后按空格得到 `separate`，输入 `analys` 可补全 `analysis`。输入 `shouldve` 后按空格可得到 `should've`。 [英文缩写](unified/BETA-140.md) · [联想对照结果](unified/BETA-110.md#对照结果)

**电脑听写和词频**　Windows 可在本地口述、整理和插入公式，录音与插入快捷键可以调整。隔离测试 APK 用 USB 和 Windows 交换中英文词频。Windows 也可用私人 Google Drive 交换目录。 [Windows 安装、快捷键与 Drive 设置](desktop/DICTATION.md)

[按需增强包](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.27)

安卓 beta.200 为 5,849 个专业术语补了全拼首字母索引。 [安装与用法](unified/BETA-200.md) · [beta.199 土木工程和社会学词库](unified/BETA-199.md) · [可选的精准英语听写包](unified/BETA-198.md)

全拼和小鹤都可连续输入中文和大写缩写，例如「重连 VPN 后再试」。含数字的缩写如 `SHA256` 也可以连续输入。 [全拼和小鹤混输按键](unified/BETA-128.md#中英混输) · [含数字的缩写](unified/BETA-48.md)

英文联想模式可纠正部分邻键误触，例如 `docunent` 可选 `document`，也可点候选保留原拼写。 [试打邻键纠错](unified/BETA-129.md#试打邻键纠错)

beta.40 隔离测试版新增了 23,500 个地名、医学词、药名、化学词和物种名。 [词库和测试记录](unified/BETA-40.md)

beta.28 源码已加入公共扩词和单条补词入口。成语、俗语、通用短语、人名地名和专业术语随 APK 部署。 [扩展词库来源](unified/dictionaries/SOURCES.md) · [添加短语与自检](unified/README.md#管理已经学会的词)

beta.29 隔离测试版支持用全拼输入整句中英混输。在「试打」输入 `jidelianjieusbtiaoshi`，可以直接选「记得连接 USB 调试」。两字母缩写建议直接输入大写，例如 `woxuyaotijiaoPR`。 [测试结果](unified/BETA-29.md)

beta.39 隔离测试版改进 5–8 字整句简拼，原本容易漏掉的句子可以在「更多」候选里找到。本轮新增 650 条测试句。 [新版说明和自测方法](unified/BETA-39.md)

适用于 ARM64 手机和 Android 8 或更新版本。这版以 12 GB 内存设备为测试基准。下载时请登录有仓库访问权限的 GitHub 账号。手机也可以接 USB，从电脑复制 APK 和所需 ZIP 到「下载」。

## 两步开始打字

1. 用手机文件管理打开 `suishen-input-test-beta177-arm64.apk`，按系统提示安装或更新。
2. 打开随身输入，点**启用随身输入**。在系统设置打开开关，返回后从键盘列表选中随身输入。词库就绪后，在首页**试打**输入 `nihao`，试着选「你好」。

## 按需下载增强包

在 App 的**键盘 → 离线增强包 → 下载与管理**打开增强包页。点**导入 ZIP**，选中下载的文件。直接导入 ZIP 即可，每次选一个。

| 想加什么 | 下载 | 导入后的操作 |
| --- | --- | --- |
| 普通话与英语离线听写 | [语音包 · 156 MB](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.27/suishen-speech-v1.zip) | 在「语音」允许麦克风，按住键盘空格说话 |
| 一句话里混说中文和英文 | [混说增强 · 131 MB](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.27/suishen-mixed-speech-v1.zip) | 在「语音 → 识别 → 识别语言」选「中英混说增强」。这个包可以单独使用 |
| 复听疑似漏掉乘数的普通话算式 | [公式数字复核 · 289 MB](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.88/suishen-number-review-v1.zip) | 先装语音包，口述算式后点「整理」，核对并选择是否采用建议 |
| 按前文补充英文下一词候选 | [英文上下文联想 · 52 MB](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.138/suishen-english-next-v1.zip) | 从键盘「工具 → 输入模式」选择「英文联想」。模型开关在「键盘 → 输入与候选」 |
| 全拼和小鹤的长句排序 | [万象组句 · 360 MB](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.27/suishen-grammar-v1.zip) | 点包下的「语法模型」，启用万象组句并点「保存并部署」 |
| 简体中文和英文互译 | [离线翻译 · 75 MB](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.27/suishen-translate-v1.zip) | 点包下的「打开离线翻译」。需要 Android 9 或更新版本 |

导入全部增强包建议预留约 3 GB 空间。小米或 Redmi 文件选择器里找不到 USB 复制的 ZIP 时，打开侧边栏，点手机名称，再进 `Download`。

## 常用设置和升级

- **中英文与深色模式**　在「高级 → 界面语言与隐私 → 界面语言」选简体中文、English 或跟随系统。App 默认跟随手机深浅色。点「中/英」切换直输，或从键盘的「工具 → 输入模式」开启英文联想。
- **换回原来的键盘**　打开 App 首页点「切换键盘」，或从安卓的键盘选择器切换。
- **覆盖更新**　包名和签名一致时，打开新版 APK 后点「更新」即可保留应用数据。更新前可到「词频」备份词频、短语和术语。签名冲突时，先核对 APK 来源和签名，再决定怎么迁移。
- **检查下载文件**　对照发布页的 SHA-256 清单。Windows 用 `Get-FileHash .\suishen-input-test-beta177-arm64.apk -Algorithm SHA256`，macOS 用 `shasum -a 256 suishen-input-test-beta177-arm64.apk`，Linux 用 `sha256sum suishen-input-test-beta177-arm64.apk`。 [beta.177 校验清单](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.177/SHA256SUMS.txt) · [其他增强包校验清单](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.27/SHA256SUMS.txt)
- **和电脑同步学习词频**　用 USB 连接手机与 Windows 可交换词频，手机无需 Google 账号。手机直接使用 Drive 自动同步需联网、登录 Drive 并授权四份交换文件，仍待真机验收。其他桌面平台可手动交换 Rime 快照。 [Windows USB 设置](desktop/WINDOWS.md) · [Drive 设置](unified/README.md#有-google-账号时试用-drive-自动同步)

[完整使用说明](unified/README.md) · [源码构建](unified/BUILD.md) · [组件与许可](unified/THIRD_PARTY.md)
