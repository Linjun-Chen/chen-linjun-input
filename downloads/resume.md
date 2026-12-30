# 大文件下载中断了

[English](resume.en.md) · [手机下载](https://chenlinjun.com/input/?lang=zh) · [增强包](packs.md)

先试手机浏览器下载列表里的「继续」。如果经常要从头下载，可以用电脑先下好，再通过 USB 把文件复制到手机。**这个工具不会安装软件，也不会访问手机。**

## 只下载需要的文件

1. 在电脑上新建空文件夹，保存[这一版的下载工具](https://github.com/Linjun-Chen/chen-linjun-input/releases/latest/download/get_input.py)。需要 Python 3.9 或更高版本，无需安装其他库。也可以[先看源码](../tools/get_input.py)。
2. 在这个文件夹中打开终端。第一次安装用下面的命令。macOS 和 Linux 常用 `python3` 替换 `python`。

   ```sh
   python get_input.py starter
   ```

3. 看到「下载并校验完成」后，把得到的 APK 复制到手机，点它安装。已有日用版时用 `daily` 下载小包，直接覆盖，保留原应用和学习记录。

| 想下载什么 | 把 `starter` 换成 |
| --- | --- |
| 第一次使用，带三个离线包 | `starter` |
| 日用版更新，或先体验打字 | `daily` |
| 学习记录独立、关闭同步的测试版 | `test` |
| 单个增强包 | 例如 `speech`、`grammar`、`mixed-speech`。完整列表见 `python get_input.py --help`。保留 ZIP 原样，在「本机增强」导入。 |

## 怎样续传

- 断网会自动重试。手动暂停用 `Ctrl+C`。下次用**同一份脚本，在同一文件夹运行同一条命令**，工具会检查已下载的分段再继续。请保留 `.part` 文件。切换版本或更换脚本前先完成这次下载。
- 只有该工具创建的分段可以续传。浏览器的临时文件不能直接接着用。若服务器忽略续传请求，可能需要重新传输已校验的部分。
- 如果已有同名文件但校验失败，工具会停下并保留它。请换一个空文件夹。不要把 `.part` 改名安装。
- 工具只访问 GitHub 的公开下载地址，检查每段及完整文件的 SHA-256。每份脚本只下载与它配套的版本。需要新版本时换用新发布的脚本和空文件夹。

[查看更新方式](updates.md) · [安装遇到问题](daily.md) · [隐私](privacy.md)
