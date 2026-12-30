<img src="downloads/mark.svg" width="76" alt="">

# 陈林君输入法

[English](README.en.md) · [安装和更新](https://chenlinjun.com/input/?lang=zh) · [增强包](downloads/packs.md) · [隐私](downloads/privacy.md) · [从源码构建](downloads/build.md)

安卓手机上的中英文键盘。支持全拼、小鹤双拼、英语补全和离线听写。打字和听写在手机上完成，无需注册。

**[第一次安装，下载完整 APK](https://github.com/Linjun-Chen/chen-linjun-input/releases/latest/download/chen-linjun-input-starter-arm64.apk)**　·　[已经装过，只下载更新包](https://github.com/Linjun-Chen/chen-linjun-input/releases/latest/download/chen-linjun-input-arm64.apk)

适用 Android 8.0 及以上的 ARM64 手机。完整包约 789 MB，已带离线语音、中英混说和万象长句排序。更新包约 142 MB，适合已经装过的人，也可以先用它体验纯打字。两个包是同一款日用键盘，选一个就好。

下载经常中断？[在电脑上续传，校验后复制到手机](downloads/resume.md)。

## 装好后试一次

1. 打开下载的 APK，确认安装。首次打开完整包时，等它准备好离线功能。
2. 跟着引导在系统里启用「陈林君输入法」，再将它选成当前键盘。
3. 在「键盘 → 试打」输入 `nihao`，点「你好」。先在这里试，不会把消息发出去。

| 想做什么 | 怎么用 |
| --- | --- |
| 练习改字 | 进入「试打 → 选练习 → 听写改字」，打开例稿。点「编辑」，再点「他」，选「她」。练习不用录音。 |
| 说一句话 | 长按空格，看到正在听再说，松开结束。首次使用才需要麦克风权限。 |
| 边看边说 | 点麦克风开始长段听写。停顿时可以继续想，点停止后核对草稿，再插入。 |
| 固定人名或品牌写法 | 在「键盘 → 常用语」保存内容和简写，点「应用简写」。也能直接在键盘上点选。 |
| 调整键盘 | 选「简洁」或「完整」。拼音显示在「键盘」里开关，深浅色在「外观」里选。 |
| 自动检查更新 | [按步骤添加到 Obtainium](downloads/updates.md)。保留现有键盘，系统提示时确认安装。 |

从旧版「随身输入」升级时，请**直接覆盖安装同一版本类型**。遇到签名冲突先停下，保留已有的词频。[打不开键盘或升级失败](downloads/daily.md) · [独立测试版](downloads/test.md)

## 给开发者

- [当前发布记录](https://github.com/Linjun-Chen/chen-linjun-input/releases/latest) 提供签名 APK、文件校验值、安卓源码和原生依赖源码。普通用户无需下载 GitHub 的 Source code。
- [编译和测试](downloads/build.md) 包括不连手机的单元测试、真实增强包导入检查和本地下载页检查。[反馈问题](CONTRIBUTING.md) 前请去掉个人文字、账号和设备信息。
- Android 客户端基于 [同文](https://github.com/osfans/trime) 和 [Rime](https://rime.im/)，沿用 GPL-3.0 协议。脚本、词库、模型和图标各有授权，详见 [来源与许可](NOTICE.md)。
- 旧版本的历史记录供追溯改动，早期文档中的下载地址可能已停用。安装和编译请使用当前发布页或对应版本标签。
