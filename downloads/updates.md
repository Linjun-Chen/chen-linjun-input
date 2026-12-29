# 让手机帮你检查更新

[返回首页](../README.md) · [English](updates.en.md) · [电脑下载助手](assistant.md)

**这次就更新**　用有权限的 GitHub 账号打开 [日用更新](https://github.com/example.invalid/archived-input/releases/latest/download/suishen-input-arm64.apk) 或 [测试机更新](https://github.com/example.invalid/archived-input/releases/latest/download/suishen-input-test-arm64.apk)。打开下载的 APK，确认更新原应用。签名冲突、降级或突然要安装第二个键盘时请取消，核对版本类型。

## 以后自动检查

想省去每次找文件的步骤，可以让独立的开源应用 Obtainium 帮忙。随身输入本身没有联网权限。如果只想用浏览器登录，不需要设置下面这些。

1. 从 [Obtainium 官方发布页](https://github.com/ImranR98/Obtainium/releases/latest) 安装。仓库为私有，手机浏览器的登录状态无法直接给更新工具使用。
2. 仅在愿意授权时，按照 [GitHub 的细粒度令牌指引](https://docs.github.com/en/authentication/keeping-your-account-and-data-secure/managing-your-personal-access-tokens#creating-a-fine-grained-personal-access-token) 选本人账号，只勾选 `suishen-input`，把 **Contents 设为只读**，保留默认元数据权限，设置有效期。只在 Obtainium 的 GitHub 来源设置中填写。不要把令牌发给他人，或放进键盘、链接、截图和导出的配置。[下载所需权限](https://docs.github.com/en/rest/releases/assets#get-a-release-asset)
3. 打开随身输入，点 **高级 → 自动检查新版本 → 添加到 Obtainium**，检查名称和版本类型再确认。只添加自己在用的一种。打不开时可以用 Obtainium 的导入功能，选择下载好的 [日用配置](obtainium-daily.json) 或 [测试配置](obtainium-test.json)。在 GitHub 文件页点下载原始文件。配置里没有账号信息。
4. 先手动检查一次。每次更新应只匹配下表中的一个文件。想减少流量，在 Obtainium 里设置检查间隔，让 Wi-Fi 下执行「检查并更新」，移动网络只检查。希望每次自己确认，可以保留通知方式。

| 手机用途 | 应用标识 | 更新文件 |
| --- | --- | --- |
| 日用，含首次用大包安装的手机 | `local.rime.unified` | `suishen-input-arm64.apk` |
| 独立测试机 | `local.rime.unified.qa` | `suishen-input-test-arm64.apk` |

**自动检查、下载和安装有区别。** 首次从安装包转到 Obtainium 时，安卓可能要求手动确认。之后能否后台安装，取决于系统版本、上一次安装来源、应用权限和后台设置。保留原应用，按系统提示操作。电池限制可能让检查延后。[后台更新条件](https://wiki.obtainium.imranr.dev/app_tracking/#background-updates) · [如何导入配置](https://wiki.obtainium.imranr.dev/deep_links/)

## 遇到问题

- **404 / 403**　先确认当前账号能在浏览器打开[仓库](https://github.com/example.invalid/archived-input/)。检查权限范围和有效期。只想下载时可直接用本页上方的链接。
- **更新里列出三个 APK**　先取消，重新导入对应的配置。普通更新不需要新机大包或增强包。
- **不再需要自动检查**　在 Obtainium 停止跟踪这项应用，再到 GitHub 撤销专用令牌。无需卸载键盘。
- **只想确认版本**　打开 [日用清单](https://github.com/example.invalid/archived-input/releases/latest/download/version.json) 或 [测试清单](https://github.com/example.invalid/archived-input/releases/latest/download/test-version.json)，与「高级」里的版本对照。已安装的[增强包](packs.md)单独管理。
