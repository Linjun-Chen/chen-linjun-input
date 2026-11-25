# 随身输入使用说明

[返回项目首页和安装包](../README.md) · [从源码构建](BUILD.md)

## 安装和选择键盘

1. 从发布页下载 `suishen-input-arm64.apk`，适用于 Android 8 或更新版本的 ARM64 手机。USB 传输时，在手机的 USB 选项里点「文件传输」，并把 APK 放到「下载」。用手机的文件管理打开 APK。
2. 打开「随身输入」，点「启用随身输入」。按提示开启系统开关后返回，从键盘列表选中随身输入。如果列表没有弹出，点「选择随身输入」。
3. 等待词库部署完成，再点首页试打框。旧机首次部署可能需要一两分钟，试打框会自动解锁。

**小米和 Redmi 的 HyperOS**　用文件管理打开 APK。遇到「继续安装」或「仍然安装」提示时，核对安装包来自本仓库的发布页，再按提示确认。安装后在「语言与输入法 → 输入法管理」开启随身输入。回到随身输入，点「选择随身输入」，在「其他输入法」中选中随身输入并点「确定」。这一路径已在 Redmi Note 12 Turbo 上验证。

**升级和切回**　打开同签名新版 APK，点「更新」即可保留设置与学习词频。若系统提示安装包签名冲突，先确认下载来源和已有版本签名，保留已有应用及词频。想切回之前的键盘，点「随身输入 → 键盘 → 切换键盘」。

## 拼音、英文和符号

- **多找几个候选**　打拼音后点候选栏右侧「更多」，向上滑查看，点中要输入的词。点「收起」可回到字母键盘。
- **用首字母打长词**　扩展词库支持用多个音节的首字母输入长词。比如打 `sxwck`，在候选栏前排选「上下文窗口」。
- **英文联想**　点「中/英」切换中文拼音和英文直输。要补全英文单词，点「工具 → 英文联想」。用「中/英」或「工具 → 中文拼音」切回。
- **数字和标点**　点「123」打数字。点「符号」找标点、数学符号和单位，点「分类」换分组，点「返回」逐层回到字母键盘。
- **手感和外观**　「键盘」页可开关按键振动和按键音。键盘配色跟随手机系统，竖屏底排抬高 18 dp。详细方案和布局在「高级 → 键盘布局与方案」。

## 离线听写

1. 首次使用时，在「随身输入 → 语音」允许麦克风。
2. 点键盘上的麦克风开始。说完停顿，或点停止。
3. 核对预览，点「插入并返回」。可查看原文，也可先预览「使用术语建议」的结果。

**常听错的术语**　在「语音 → 常用术语 → 添加术语」分别填「识别成了」和「应该写成」。例如把「小狼嚎」改成「小狼毫」。「管理术语」可修改或删除，最多保留 50 条。引用或代码里的字样优先保留。

**录音长短**　在「语音 → 录音」选择结束方式。快速停顿 0.9 秒开始识别，标准 1.7 秒，长段 3 秒，也可以选手动停止。每段最多 60 秒。「听写后自动插入」开启后，普通结果直接插入，出现术语建议时会先打开预览。

**文字整理**　默认整理部分语气词、重复起头、明确的改口和口述列表。连续说「首先、其次、最后」可整理成分行段落。听写遇到明确的上下文时会直接修正常见术语，其余术语修正在预览里供你确认。打开「参考输入框里的前文」后，术语建议可参考光标前最多 96 个字符。打开「记住我采用的术语建议」后，选用单条建议并成功插入，同一规则会在上下文足够时使用，可在设置里清除。

录音、转写、自定义术语和整理都在本机。密码框关闭语音。应用限制个性化时，会停用参考前文、自定义术语和已记住的建议。

## 用 USB 和电脑交换词频

1. **在电脑生成**　在 Rime 执行「同步用户数据」，用下方的 `publish` 命令把本机中英文词频做成两份带校验的快照。
2. **在手机合并**　把 `电脑-中文.rimesnap`、`电脑-英文.rimesnap` 复制到手机「下载」里的同一个子文件夹，例如「下载/RimeExchange」。在「词频」里点「选择交换文件夹」，授予该子文件夹的访问权限。交换成功后，文件夹里会有两份手机导出的 `.userdb.txt`。
3. **在电脑接收**　把两份 `.userdb.txt` 一起复制到一个新目录，运行 `receive`，然后再执行一次 Rime 的「同步用户数据」。

下次把电脑的新快照复制到同一文件夹后，在手机点「再次交换」。如果文件夹移动或权限失效，重新选择。每台手机使用独立交换文件夹。首次选词前，相应语种的手机快照是空白占位。 [Android 文件夹访问授权](https://developer.android.com/training/data-storage/shared/documents-files#persist-permissions)

### 电脑命令

从源码根目录运行，用实际目录和 Rime 设备 ID 替换大写占位符。`PATH_TO_RIME_SYNC` 是 Rime 设置的 `sync_dir`，`YOUR_RIME_ID` 是 Rime 的 `installation_id`。

```sh
python desktop/exchange.py publish --exchange "PATH_TO_EXCHANGE" --local-sync "PATH_TO_RIME_SYNC" --desktop-id "YOUR_RIME_ID"
python desktop/exchange.py receive --exchange "PATH_TO_INBOX" --local-sync "PATH_TO_RIME_SYNC" --desktop-id "YOUR_RIME_ID"
```

已配置 ADB 的电脑，可以用下面两条命令替代手动复制。脚本使用手机上的「下载/RimeExchange」，并校验传输。接收命令需要指定一个尚未创建的目录。Windows、macOS 和 Linux 均需把 `adb` 加入 PATH，并在手机授权当前电脑的 USB 调试。 [Android Platform-Tools](https://developer.android.com/tools/releases/platform-tools)

```sh
python desktop/usb_transfer.py send "PATH_TO_EXCHANGE"
python desktop/usb_transfer.py receive "PATH_TO_NEW_INBOX"
```

## 有 Google 账号时试用 Drive 自动同步

1. 在电脑用 `desktop/exchange.py init` 为该手机建立专用交换目录，参数与 `publish` 相同。再用 `publish` 写入电脑快照。
2. 手机登录 Drive。在「词频 → Google Drive → 连接四份 Drive 快照」一次选中同一目录的两份电脑输入和两份手机输出。
3. 连接后会先交换一次，联网时约每小时安排同步。可以点「立即同步」查看状态。

系统需要保留四个文件的访问授权，并能写入手机导出文件。息屏、省电策略和 Drive 客户端的上传会影响到达时间，是否已传到云端以另一台设备能读到快照为准。 [Android 文件访问框架](https://developer.android.com/training/data-storage/shared/documents-files) · [WorkManager 周期任务](https://developer.android.com/reference/androidx/work/PeriodicWorkRequest)

[第三方组件与许可](THIRD_PARTY.md)
