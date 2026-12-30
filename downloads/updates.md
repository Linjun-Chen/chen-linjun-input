# 让手机自动检查更新

[English](updates.en.md) · [第一次安装](daily.md) · [不用其他应用，手动更新](https://chenlinjun.com/input/?lang=zh)

如果只想偶尔更新，直接用「高级 → 检查更新」。想让手机定期检查，可以交给开源应用 [Obtainium](https://obtainium.imranr.dev/)。两种方式都不需要 GitHub 账号、令牌或数据线。

## 只设置一次

1. 先安装想用的键盘，再从 [Obtainium 官网](https://obtainium.imranr.dev/)安装 Obtainium。打开一次。
2. 回到输入法，打开「高级 → 自动检查新版本 → 添加到 Obtainium」。检查来源是 **Linjun-Chen/chen-linjun-input**，确认添加。入口会按当前键盘选对版本。
3. 在 Obtainium 里手动刷新一次，确认列表中显示正确的名称和版本。按需开启后台检查、通知和自动更新。系统要求时，确认下载或安装。

**为什么更新包小很多？** 以后仅更新键盘，已经装好的增强包留在手机上。既不用再下完整包，也不用重新学习。

| 使用中的键盘 | Obtainium 中的名称 | 更新文件 |
| --- | --- | --- |
| 日用版 | Chen Linjun Input | `chen-linjun-input-arm64.apk` |
| 测试版 | Chen Linjun Input Test | `chen-linjun-input-test-arm64.apk` |

## 没有按预期更新

- **找不到添加按钮**　先从[日用页](daily.md)或[测试页](test.md)覆盖升级旧版本。也可以下载对应的 [日用配置](https://github.com/Linjun-Chen/chen-linjun-input/releases/latest/download/obtainium-daily.json) 或 [测试配置](https://github.com/Linjun-Chen/chen-linjun-input/releases/latest/download/obtainium-test.json)，在 Obtainium 里导入 JSON。
- **以前添加过旧地址**　在 Obtainium 中把来源换成本页的新仓库。若需移除旧跟踪项，只移除跟踪，别卸载键盘。不要为同一个键盘保留两条来源。
- **只看到通知**　后台检查、下载和安装是三个步骤。系统省电设置可能推迟检查，能否自动完成安装取决于安卓和应用设置。看到系统确认框时请核对名称。
- **提示签名不同**　取消安装，保留应用及数据。确认自己装的是日用、测试还是自行编译的版本，版本之间不能互相覆盖。

[Obtainium 的添加链接说明](https://wiki.obtainium.imranr.dev/deep_links/) · [增强包按需下载](packs.md) · [隐私](privacy.md)
