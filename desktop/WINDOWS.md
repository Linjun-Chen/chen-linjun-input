# Windows USB 词频同步

[English](WINDOWS.en.md) · [手机安装指引](../README.md)

随身输入可以独立在手机上使用。接上这台 Windows 电脑时，手机和小狼毫会交换雾凇中文、独立英文的选词记录。手机无需登录 Google。电脑端沿用小狼毫的同步目录。如果目录在 Google Drive 上，电脑需要先挂载该目录。

## 首次连接

1. 电脑准备好小狼毫、Python 3.11 或更新版本、Android Platform-Tools。先在小狼毫用雾凇拼音和独立英文各选一次词，让两个词库可以生成快照。
2. 用数据线连接手机，开启 USB 调试并确认这台电脑的授权。用 `adb devices` 查看序列号，在包含下列文件的目录中运行 PowerShell 命令。

   ```powershell
   .\Install-WindowsUsbSync.ps1 -Serial YOUR_DEVICE_SERIAL
   ```

3. 等 Windows 生成两份快照后，手机打开「词频 → 选择交换文件夹」，选「下载/SuishenInputExchange」并点「使用此文件夹」。之后保持「自动检查 USB 交换目录」开启。

如果命令找不到 Python 或 ADB，可用 `-PythonPath` 和 `-AdbPath` 指定可执行文件。可用 `-ShortcutDirectory` 在已有文件夹内放一个手动同步快捷方式。 [Android Platform-Tools](https://developer.android.com/tools/releases/platform-tools)

如果 Windows 禁止运行来自下载的脚本，在资源管理器中打开 `Install-WindowsUsbSync.ps1` 的属性，确认文件来自下载包后解除锁定，再用 `powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File .\Install-WindowsUsbSync.ps1 -Serial YOUR_DEVICE_SERIAL` 执行。这个执行策略只用于该窗口。

## 日常使用

- 电脑登录后，每 5 分钟检查已配对的 USB 手机。电脑近期有输入时会等下一轮；连续有变化时，待两边任务先后运行即可完成来回交换。
- 手机约每 15 分钟安排一次扫描，正在输入时会推迟。系统的省电、息屏策略也会影响实际时间。
- 想马上更新，先在电脑双击同步快捷方式，再在手机首页点「合并 USB 词频」。手动运行电脑同步前，先完成当前拼音组字。
- 插头松动、目录未授权或快照校验失败时，查看电脑 `Documents/RimeTools/SuishenInput/status.json` 和手机「词频」的最近结果。`status.json` 记录时间、校验和与计数。
- 拔线后继续正常打字。下次连接同一部手机时会继续同步。更换手机时，先留存当前状态，再准备独立的交换目录。

Windows 通过小狼毫原生同步合并，保留输入次数绝对值更强的记录。手机端可以在「合并规则」查看或调整自身规则。 [小狼毫同步源码](https://github.com/rime/weasel/blob/0.17.4/WeaselDeployer/Configurator.cpp) · [Android 周期任务](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work)

## 暂停

在 Windows 任务计划程序中禁用 `SuishenInput-WindowsUsbSync`，或在手机关闭「自动检查 USB 交换目录」。已学词频、原有的小狼毫任务和备份都可继续使用。
