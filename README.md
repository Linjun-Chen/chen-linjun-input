# 随身输入

简体中文 · [English](README.en.md)

随身输入是 Android 上的 Rime 键盘。一个 APK 就能打雾凇全拼、小鹤双拼和英文，也带数字、符号、剪贴板和编辑工具。

**[下载 beta.79 隔离测试 APK](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.79/suishen-input-test-beta79-arm64.apk)** · [安装和自测](unified/BETA-79.md) · [Windows 离线听写试用包](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.79/suishen-input-windows-beta79-preview.zip)

切到英文联想模式，输入 `is happy and` 后按空格，可以点选 `healthy`。设置路径为「打字 → 英文下一词联想」。

全拼打 `depingfang`，或小鹤双拼打 `depkfh`，按空格直接上屏 `²`。「123」可直接点平方、立方和根号。顶部的上标、下标可连续输入 `2⁻¹²` 和 `a₁₂`。长按空格口述后点「整理」，可生成分数、下标和负次方。出现「核对数字」时，可一起看清涉及的分数和数字，确认后应用。 [数学输入](unified/BETA-79.md) · [Windows 离线听写](desktop/DICTATION.md)

[beta.27 普通版](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.27/suishen-input-arm64.apk) · [按需增强包](https://github.com/example.invalid/archived-input/releases/tag/v1.0.0-beta.27)

含数字的中英混输可连续输入，例如「核对 SHA256 校验值」。 [按键示例](unified/BETA-48.md)

beta.40 隔离测试版新增了 23,500 个地名、医学词、药名、化学词和物种名。 [词库和测试记录](unified/BETA-40.md)

beta.28 源码已加入公共扩词和单条补词入口。成语、俗语、通用短语、人名地名和专业术语随 APK 部署。 [扩展词库来源](unified/dictionaries/SOURCES.md) · [添加短语与自检](unified/README.md#管理已经学会的词)

beta.29 隔离测试版支持用全拼输入整句中英混输。在「试打」输入 `jidelianjieusbtiaoshi`，可以直接选「记得连接 USB 调试」。两字母缩写建议直接输入大写，例如 `woxuyaotijiaoPR`。 [测试结果](unified/BETA-29.md)

beta.39 隔离测试版改进 5–8 字整句简拼，原本容易漏掉的句子可以在「更多」候选里找到。本轮新增 650 条测试句。 [新版说明和自测方法](unified/BETA-39.md)

适用于 ARM64 手机和 Android 8 或更新版本。这版以 12 GB 内存设备为测试基准。下载时请登录有仓库访问权限的 GitHub 账号。手机也可以接 USB，从电脑复制 APK 和所需 ZIP 到「下载」。

## 两步开始打字

1. 用手机文件管理打开 `suishen-input-test-beta76-arm64.apk`，按系统提示安装。
2. 打开随身输入，点**启用随身输入**。在系统设置打开开关，返回后从键盘列表选中随身输入。词库就绪后，在首页**试打**输入 `nihao`，试着选「你好」。

## 按需下载增强包

在 App 的**键盘 → 离线增强包 → 下载与管理**打开增强包页。点**导入 ZIP**，选中下载的文件。直接导入 ZIP 即可，每次选一个。

| 想加什么 | 下载 | 导入后的操作 |
| --- | --- | --- |
| 普通话与英语离线听写 | [语音包 · 156 MB](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.27/suishen-speech-v1.zip) | 在「语音」允许麦克风，按住键盘空格说话 |
| 一句话里混说中文和英文 | [混说增强 · 131 MB](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.27/suishen-mixed-speech-v1.zip) | 在「语音 → 识别 → 识别语言」选「中英混说增强」。这个包可以单独使用 |
| 全拼和小鹤的长句排序 | [万象组句 · 360 MB](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.27/suishen-grammar-v1.zip) | 点包下的「语法模型」，启用万象组句并点「保存并部署」 |
| 简体中文和英文互译 | [离线翻译 · 75 MB](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.27/suishen-translate-v1.zip) | 点包下的「打开离线翻译」。需要 Android 9 或更新版本 |

导入全部增强包建议预留约 3 GB 空间。小米或 Redmi 文件选择器里找不到 USB 复制的 ZIP 时，打开侧边栏，点手机名称，再进 `Download`。

## 常用设置和升级

- **中英文与深色模式**　在「高级 → 界面语言与隐私 → 界面语言」选简体中文、English 或跟随系统。App 默认跟随手机深浅色。点「中/英」切换直输，或从键盘的「工具 → 输入模式」开启英文联想。
- **换回原来的键盘**　打开 App 首页点「切换键盘」，或从安卓的键盘选择器切换。
- **覆盖更新**　包名和签名一致时，打开新版 APK 后点「更新」即可保留应用数据。更新前可到「词频」备份词频、短语和术语。签名冲突时，先核对 APK 来源和签名，再决定怎么迁移。beta.27 是基于公开词库构建的调试签名测试版。
- **检查下载文件**　对照发布页的 SHA-256 清单。Windows 用 `Get-FileHash .\suishen-input-test-beta76-arm64.apk -Algorithm SHA256`，macOS 用 `shasum -a 256 suishen-input-test-beta76-arm64.apk`，Linux 用 `sha256sum suishen-input-test-beta76-arm64.apk`。 [beta.76 校验清单](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.76/SHA256SUMS.txt) · [增强包校验清单](https://github.com/example.invalid/archived-input/releases/download/v1.0.0-beta.27/SHA256SUMS.txt)
- **和电脑同步学习词频**　Windows 支持 USB 词频交换，也可试用 Drive。其他桌面平台可用 Rime 快照手动交换。 [Windows USB 设置](desktop/WINDOWS.md) · [Drive 设置](unified/README.md#有-google-账号时试用-drive-自动同步)

[完整使用说明](https://github.com/example.invalid/archived-input/blob/v1.0.0-beta.27/unified/README.md) · [源码构建](https://github.com/example.invalid/archived-input/blob/v1.0.0-beta.27/unified/BUILD.md) · [组件与许可](https://github.com/example.invalid/archived-input/blob/v1.0.0-beta.27/unified/THIRD_PARTY.md)
