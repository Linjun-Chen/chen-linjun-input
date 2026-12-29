# 从电脑自动下载

[返回首页](../README.md) · [English](assistant.en.md) · **[下载助手 ZIP](https://github.com/example.invalid/archived-input/releases/latest/download/suishen-download.zip)**

只想在手机上装一次，直接用[大包](https://github.com/example.invalid/archived-input/releases/latest/download/suishen-input-starter-arm64.apk)或[日用更新](https://github.com/example.invalid/archived-input/releases/latest/download/suishen-input-arm64.apk)。这个助手适合在电脑上一次下载多个文件，或者下载到一半经常断线的情况。

**不想装 Python**　解开下载助手 ZIP，直接双击 `Start.html`。浏览器里即可选最新安装包和增强包。想要自动续传、校验和批量下载，再按下面的方式设置。

## 第一次

1. 安装 [Python 3.9 或更高版本](https://www.python.org/downloads/) 和 [GitHub CLI](https://cli.github.com/)。在终端运行 `gh auth login --hostname github.com --web`，用能访问这个私有仓库的账号在浏览器登录。已经登录可以跳过。工具使用 GitHub CLI 自己的凭据，不需要把密码或令牌写入脚本。
2. 解开上面的**下载助手 ZIP**，保留整个文件夹。Windows 双击 `Suishen.cmd`，macOS 在终端运行 `sh Suishen.command`，Linux 也可在解开目录运行同一条命令。
3. 输入数字并按回车。下载完成看最后一行的文件夹路径。默认保存在用户目录下的 `Downloads/Suishen`。

| 选项 | 适合谁 | 拿到什么 |
| --- | --- | --- |
| **1** 或直接回车 | 已经装好 | 小的日用更新包 |
| **2** | 新手机 | 一个带听写和长句的 APK |
| **3** | 只想加功能 | 选一组 ZIP 或自选号，可用空格或逗号隔开 |
| **4** | 独立测试机 | 测试 APK，可加 ZIP |
| **5** | 想把键盘和增强包分开存 | 日用 APK 和自选 ZIP |

把所需文件复制到手机。打开 APK 确认安装或更新。用大包就点「一键准备听写和长句」。单独的[增强包 ZIP](packs.md)保持原样，在「本机增强 → 导入 ZIP」中多选。助手不会连接手机、安装键盘或读取词频。

## 下次更新

保留助手，下次再运行即可。助手每次读取当前版本和下载列表，对照 GitHub 附件的大小与 SHA-256，跳过已校验的文件。中途断线时，用同一目录、同一选项重试，可复用已校验的分段。下载期间建议预留最大单个文件约两倍的空间。电脑上已有更新版本时会停止，避免降级。

## 可选命令

在助手目录打开终端，Windows 用 `py -3` 代替下方的 `python3`。

```sh
python3 -I -B -X utf8 get_suishen.py --check
python3 -I -B -X utf8 get_suishen.py --starter
python3 -I -B -X utf8 get_suishen.py --channel test --bundle recommended
python3 -I -B -X utf8 get_suishen.py --packs-only --pack grammar --pack english-next
python3 -I -B -X utf8 get_suishen.py --packs-only --bundle all
```

`--check` 只检查文件。退出码 0 表示已齐，2 表示有待下载项，1 表示检查失败。`--output` 更改保存目录。网络不支持分段时可用 `--jobs 1` 重新下载整份。遇到登录或权限问题，先核实当前账号能打开[仓库](https://github.com/example.invalid/archived-input/)。请保留任何 `.previous-` 备份，确认新文件可用再决定怎么处理。

[查看脚本](../tools/get_suishen.py) · [发布附件校验值](https://github.com/example.invalid/archived-input/releases/latest/download/SHA256SUMS.txt) · [手机自动检查更新](updates.md)
