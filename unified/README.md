# 随身输入

一份 Android 安装包提供雾凇拼音、独立英文、离线语音和中英文词频交换。首页有「键盘」「语音」「词频」三个入口。键盘沿用同文标准 26 键，竖屏底排抬高 18 dp，外观跟随系统浅色或深色。语音面板按键盘高度展开，确认后把文字插入当前光标处。

## 安装

1. 在 Android 8.0 或更新版本的 ARM64 手机上点开 APK 并安装。用 USB 复制 APK 时，手机选择文件传输模式，再用系统文件管理器打开 APK。
2. 打开「随身输入」，点「启用随身输入」。按安卓提示打开开关，返回后在系统键盘列表选择随身输入。如果列表没有弹出，点「选择随身输入」。
3. 等待内置词库准备好，然后在首页试打。需要听写时给麦克风权限。点键盘工具栏的麦克风，说完停顿或点停止，核对后点「插入并返回」。

首次安装请为安装包解压、词库部署和系统临时文件预留约 3 GB 可用空间。试打框在词库部署后会自动解锁，旧机首次部署可能需要一两分钟。测试版使用独立应用身份 `local.rime.unified` 和调试签名，可在安卓的键盘选择器切回原来的输入法。后续覆盖安装需使用同一应用签名。

在 Redmi Note 12 Turbo 的 HyperOS 上，「启用随身输入」会打开「语言与输入法」。点「输入法管理」，开启「随身输入」并确认系统提示。返回应用后点「选择随身输入」，在「其他输入法」里向下滑到随身输入，选中并点「确定」。

## 键盘怎么用

- 点「中/英」在中文拼音和英文直输之间切换。需要英文单词补全时，点「工具 → 英文联想」。点「中/英」或「工具 → 中文拼音」回到拼音。
- 打拼音时点候选栏右侧「更多」，可向上滑看后面的候选。点候选直接输入，或点「收起」接着打。
- 点「123」进入数字区。点「符号」找常见标点、数学符号或单位，点「分类」可查看其他分组。用「返回」逐层回到字母键盘。
- 「工具」里有编辑文字和键盘设置。按键振动和按键音在设置首页就能开关。方案和布局的详细选项在「高级」。

## 离线听写

- 在「语音 → 录音」选择结束方式。快速适合短句，停顿 0.9 秒识别。标准保留 1.7 秒停顿。长段允许 3 秒停顿，也可手动停止。每段最多 60 秒。「听写后自动插入」可以省一次点击，遇到术语建议时会先打开预览供你核对。
- 整理稿支持句首语气词、部分重复起头、连续更正同一时间或同一单位的数值、按序口述的列表。依次说「首先、其次、最后」的完整段落会换行，保留原来的段落内容。结果页可查看原文。把「词频快照」听成「磁频快照」时，只有同步语境足够明确才会自动更正。其他术语可先用「使用术语建议」预览，再确认插入。
- 在「语音 → 文字整理」打开「记住我采用的术语建议」。采用单条建议并成功插入后，同一规则有足够上下文时会直接使用。可以在原地清除这项记录。自定义术语和已采用的规则都保存在本机。
- 自定义语音术语支持在本机保存最多 50 条，格式为一行一组 `识别写法=正确写法`。例如系统总把某个姓名转写为同音字，可以填入自己的正确写法。引用或代码里的字样优先保留。
- 「参考输入框里的前文」可用于术语建议。应用限制个性化时，语音停用读取前文、自定义术语和已记住的建议。密码框关闭语音。录音、转写和整理在手机上完成。词频交换由「词频」页控制。

## 通过 USB 交换词频

电脑用 Rime 自带的「同步用户数据」生成词频，再用下列命令从实际 `sync_dir` 制作两份带 SHA-256 的输入文件。手机点「词频 → 选择交换文件夹」，选择带这两份文件的 `Download/RimeExchange`，等待界面确认合并和回读。

```sh
python desktop/exchange.py publish --exchange PATH_TO_EXCHANGE --local-sync PATH_TO_RIME_SYNC --desktop-id YOUR_RIME_ID
python desktop/usb_transfer.py send PATH_TO_EXCHANGE
python desktop/usb_transfer.py receive PATH_TO_NEW_INBOX
python desktop/exchange.py receive --exchange PATH_TO_NEW_INBOX --local-sync PATH_TO_RIME_SYNC --desktop-id YOUR_RIME_ID
```

也可用文件管理器复制两份 `.rimesnap` 和两份 `.userdb.txt`。用电脑工具接收后，在电脑再次执行 Rime 自带的「同步用户数据」。每台手机一个交换目录，首次选词前该语种使用空白占位快照。USB 交换由手机点选文件夹触发。

ADB 是可选的传输方式。使用 Windows、macOS 或 Linux 时，将 Platform-Tools 的 `adb` 加入 PATH，开启手机的 USB 调试并允许当前电脑。Windows 上直接调用 `adb push` 传中文文件名时可能丢失字符。上面的 `send` 会先用临时文件名传输，核对 SHA-256 后在手机上恢复中文文件名。用文件管理器传输时，只需开启文件传输。 [Android Platform-Tools](https://developer.android.com/tools/releases/platform-tools)

## Google Drive

有 Google 账号的手机可以试用 Drive 同步。先用 `desktop/exchange.py init` 为该手机创建交换目录，再用 `publish` 填入电脑词频。在「词频 → 连接四份 Drive 快照」中通过系统文件选择器选中电脑和手机的中英文各两份文件。系统需保存这四份文件的授权，手机导出文件须可写。连接后会先执行一次交换，并在联网时约每小时安排同步。息屏、Doze 和 Drive 客户端的上传会影响到达时间。服务端状态以另一台设备能读取的快照为准。 [Android 文件访问框架](https://developer.android.com/training/data-storage/shared/documents-files) · [WorkManager 周期任务](https://developer.android.com/reference/androidx/work/PeriodicWorkRequest)

## 从源码构建

需要 Python 3.11 或更新版本、JDK 21、Android SDK Platform 37.0 和 Build Tools 36.1.0、Android SDK Platform-Tools。设置 `ANDROID_HOME` 指向 SDK，`JAVA_HOME` 指向 JDK。构建使用 Trime v3.3.13 的 ARM64 原生库。 [Android 17 SDK 设置](https://developer.android.com/about/versions/17/setup-sdk)

在源码根目录运行第一条命令，从公开上游获取固定版本的 Trime 源码和 APK、雾凇、sherpa-onnx 静态链接 AAR 和 SenseVoice INT8。准备器先检查六个文件的 SHA-256，再生成 Gradle 工程。可用 `--cache` 指定已有下载目录，输入文件名见脚本顶部。 Windows 可用 `py -3` 运行同一个脚本。

```sh
python unified/fetch_inputs.py
cd build/trime-3.3.13
bash ./gradlew :app:assembleDebug -PbuildABI=arm64-v8a -PbuildVersionName=1.0.0-beta.5
```

Windows 在 PowerShell 中运行下列命令。为整个 `-P` 参数加引号，避免 PowerShell 拆开带点的版本号。

```powershell
.\gradlew.bat ':app:assembleDebug' '-PbuildABI=arm64-v8a' '-PbuildVersionName=1.0.0-beta.5'
```

APK 在 `app/build/outputs/apk/debug/`。可以用 `apksigner verify --print-certs APK_PATH` 检查签名。若 Wrapper 下载卡住，可从官方发行页取得 Gradle 9.8.1，核对发行页的 SHA-256，再用本机的 `gradle` 或 `gradle.bat` 运行同一条构建命令。已有完整依赖缓存时可加 `--offline`。后续版本如需覆盖安装，应使用首装时的签名。 [Gradle 发行页](https://gradle.org/releases/) · [Gradle 校验值](https://gradle.org/release-checksums/)

此流程构建的词库来自官方雾凇的固定提交，包括雾凇拼音和独立英文。首次部署会建立手机本机的学习数据。构建时可加 `-PisolatedPreview=true`，把调试包安装到单独的应用位置，适合已有安装的真机回归。如果准备脚本因中断或更换词库而提示 `Use a new build directory`，用 `--build-dir` 指定一个新目录，原下载缓存仍可复用。已持有扩展词库输入 ZIP 的用户可运行 `python unified/prepare.py --help` 查看 `--profile` 所需的构建参数。私用扩展包、账号配置和个人词频由各自设备持有。

## 运行文字整理测试

先执行上面的 `prepare.py`，从源码包根目录运行下面两条命令。它们可用于 Windows、macOS 和 Linux 上的 JDK 21。

```sh
javac -encoding UTF-8 -d text-tests build/trime-3.3.13/app/src/main/java/com/osfans/trime/unified/VoicePhraseHints.java unified/src/unified/DictationEditor.java unified/tests/DictationEditorTest.java
java -cp text-tests com.osfans.trime.unified.DictationEditorTest unified/tests/dictation.tsv
```

## 许可

修改后的同文应用部分依照 GPL-3.0-or-later，复用的安装桥和语音代码保留原 MIT 声明。词库、模型文件及原生库分别适用其上游条款。构建输入、版权声明与对应源码索引见 [第三方组件](THIRD_PARTY.md)。
