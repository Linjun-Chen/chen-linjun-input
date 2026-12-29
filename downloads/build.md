# 重新构建手机版

[返回首页](../README.md) · [English](build.en.md) · [下载 Android 构建材料](https://github.com/example.invalid/archived-input/releases/latest/download/suishen-android-source.zip) · [SHA-256](https://github.com/example.invalid/archived-input/releases/latest/download/SHA256SUMS.txt)

请在对应版本的发布附件里选 **suishen-android-source.zip**。GitHub 自动生成的 Source code 是指引仓库的快照。手机工程包内有 `SOURCE.json` 和 `android` 目录，含预编译的原生库和 AAR。下面的步骤用这些依赖重新构建应用。各上游二进制依赖的源码构建另需对应工程。

## 准备

- 对照校验值检查压缩包后解到空文件夹。Windows 建议用短路径。
- 在指引仓库中切到配套标签，例如 `mobile-v1.0.0-beta.535`，运行 `python tools/verify_inputs.py 解压目录` 来核对清单中的文件。包内不含账号、签名密钥、个人学习数据和另行下载的增强包。
- 使用 JDK 21、Android SDK Platform 37 和 Build Tools 36.1.0。设置 `JAVA_HOME` 和 `ANDROID_HOME`。工程自带 Gradle 9.8.1 启动脚本，首次构建可能需要联网准备依赖。目标 Android 36，最低 26，仅 ARM64。请在无签名配置的干净环境下构建。

## 进入解压后的 android 目录

下面以 PowerShell 为例。macOS 和 Linux 请用 `export 名称=值` 设置环境变量，把 `.\gradlew.bat` 换成 `./gradlew`。

```powershell
$env:CI_NAME='Suishen Input'
$env:BUILD_VERSION_NAME='1.0.0-beta.535'
$env:BUILD_GIT_REPO='https://github.com/example.invalid/archived-input'
$env:BUILD_COMMIT_HASH='N/A'
$env:BUILD_TIMESTAMP='1798574519062'
.\gradlew.bat --max-workers=3 --no-build-cache -Pkotlin.incremental=false -PbuildABI=arm64-v8a -PisolatedPreview=true :app:testDebugUnitTest :app:assembleDebug
.\gradlew.bat --max-workers=3 --no-build-cache -Pkotlin.incremental=false -PbuildABI=arm64-v8a :app:assembleRelease
```

时间戳请用当前版本 SOURCE.json 中的 buildTimestamp，确保诊断页显示相同构建日期。工具链或签名不同，APK 的校验值也会不同。

第一条命令做单元测试并生成 `local.rime.unified.qa`。测试包请保留 `isolatedPreview=true` 参数。第二条生成未签名日用包，产物在 `app/build/outputs/apk/`。自己签名的 APK 与原包签名不同时无法覆盖更新，保留原应用和数据。

## 可选的离线测试

1. 用[下载助手](assistant.md)备齐 8 个 ZIP。在指引仓库运行 `python tools/verify_inputs.py 解压目录 --packs ZIP目录 --fixture 新的本地TSV路径`。请指定两个工程目录以外、尚不存在的绝对路径。TSV 含本机路径，请勿上传。
2. 将环境变量 `SUISHEN_RELEASE_FIXTURE` 设为该 TSV 的绝对路径。还可以把 `SUISHEN_STARTER_FIXTURE` 设为新机大包的绝对路径。回到解压后的 Android 工程，运行 `.\gradlew.bat --max-workers=3 --no-build-cache -Pkotlin.incremental=false -PbuildABI=arm64-v8a -PisolatedPreview=true :app:testDebugUnitTest --rerun`。应用会用真实的导入逻辑核对 8 个包，以及大包中内置的三个 ZIP。此过程无需手机和麦克风。
3. 构建未签名新机包时，在指引仓库运行 `python tools/bundle_starter.py 未签名日用包 ZIP目录 新输出.apk --zipalign 工具路径`。脚本核对三个基础包后原样写入，再做 APK 对齐。遵循 Android 的[先对齐再签名](https://developer.android.com/tools/zipalign)顺序。可用 `apksigner verify --verbose --print-certs 应用.apk` 查看签名。核实发布包时，证书指纹和文件 SHA-256 分别与[同版本清单](catalog-v1.json)对照。

## 范围和许可

应用包含 GPL-3.0-or-later 组件，请查看 `android/LICENSE`、`android/app/licenses`、`android/app/src/main/assets/licenses` 及各模型 ZIP 内的许可说明。再次分发时须逐项核对。构建时间、签名及本地工具可能改变 APK 字节。测试版使用独立存储。离线文件测试无法判断具体手机的真实收音和系统安装提示。
