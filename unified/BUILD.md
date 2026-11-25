# 构建与测试随身输入

[安装和日常使用](README.md) · [第三方组件、源码和许可](THIRD_PARTY.md)

## 准备

需要 Python 3.11 或更新版本、JDK 21、Android SDK Platform 37.0、Build Tools 36.1.0 和 Platform-Tools。设置 `ANDROID_HOME` 指向 SDK，`JAVA_HOME` 指向 JDK。构建使用 Trime v3.3.13 的 ARM64 原生库。 [Android 17 SDK 设置](https://developer.android.com/about/versions/17/setup-sdk)

在源码根目录运行 `python unified/fetch_inputs.py`。Windows 也可用 `py -3 unified/fetch_inputs.py`。脚本从公开上游拉取固定版本的 Trime 源码和 APK、雾凇、sherpa-onnx 静态 AAR 与 SenseVoice INT8，校验六个输入文件后生成 `build/trime-3.3.13`。

有下载缓存时可用 `--cache` 指定目录。如果中断或更换词库后看到 `Use a new build directory`，用 `--build-dir` 指向新目录，继续复用下载缓存。

## 生成 APK

macOS 或 Linux 在源码根目录运行以下命令。

```sh
cd build/trime-3.3.13
bash ./gradlew :app:assembleDebug -PbuildABI=arm64-v8a -PbuildVersionName=1.0.0-beta.7
```

Windows PowerShell 给完整的 `-P` 参数加引号，确保版本号按一个参数传给 Gradle。

```powershell
Set-Location build/trime-3.3.13
.\gradlew.bat ':app:assembleDebug' '-PbuildABI=arm64-v8a' '-PbuildVersionName=1.0.0-beta.7'
```

APK 位于 `app/build/outputs/apk/debug/`。用 `apksigner verify --print-certs APK_PATH` 核对签名。测试包使用包名 `local.rime.unified` 和调试签名。后续版本必须用首次安装的签名才能覆盖更新。

如果 Wrapper 下载卡住，可从官方发行页取得 Gradle 9.8.1，核对发行页的 SHA-256，再用本机的 `gradle` 或 `gradle.bat` 运行同一条构建命令。已有完整依赖缓存时可以加 `--offline`。 [Gradle 发行页](https://gradle.org/releases/) · [Gradle 校验值](https://gradle.org/release-checksums/)

默认词库来自雾凇的固定提交，包括雾凇拼音和独立英文。持有扩展词库 ZIP 时，可用 `python unified/prepare.py --help` 查看 `--profile` 所需的参数。个人词频和账号配置由各设备持有。

## 验证改动

在已有随身输入的手机上回归时，构建命令加 `-PisolatedPreview=true`，以独立的包名安装测试版。给该版本单独准备 USB 交换文件夹和合成快照。检查首次授权、再次打开应用后的一键交换、更换成缺文件的目录时的提示，再核对中英文两份输出。

通过 USB 调试安装时，用 `adb -s SERIAL install -r "APK_PATH"` 指定设备和 APK。有些 HyperOS 版本会弹出带倒计时的确认框。如果出现 `INSTALL_FAILED_USER_RESTRICTED`，可把已核对签名的 APK 传到手机「下载」，从该目录直接点对应文件名并确认安装。

准备生成工程后，从源码根目录运行文字整理测试。以下命令适用于 Windows、macOS 和 Linux 的 JDK 21。

```sh
javac -encoding UTF-8 -d text-tests build/trime-3.3.13/app/src/main/java/com/osfans/trime/unified/VoicePhraseHints.java unified/src/unified/DictationEditor.java unified/tests/DictationEditorTest.java
java -cp text-tests com.osfans.trime.unified.DictationEditorTest unified/tests/dictation.tsv
```
