# 从源码构建和验证

[English](build.en.md) · [只想安装键盘](daily.md) · [授权与来源](../NOTICE.md)

在仓库根目录执行以下命令。推荐使用短路径。当前发布面向 Android 8 及以上的 ARM64 手机。先用独立测试包，避免改动日用键盘。

## 1. 准备工具和源码

- Git、Python 3.11、JDK 21、Android SDK Platform 37、Build Tools 36.1.0。设置 `JAVA_HOME` 和 `ANDROID_HOME`。首次构建要下载 Gradle 和依赖。网页测试另需 Node.js 22 或更新版本。
- 使用[对应发布](https://github.com/Linjun-Chen/chen-linjun-input/releases/latest)的标签。要核对发布附件，请下载 `SHA256SUMS.txt`。在 PowerShell 用 `Get-FileHash 文件名 -Algorithm SHA256`，在 Linux 用 `sha256sum 文件名`，在 macOS 用 `shasum -a 256 文件名`，对照整行摘要。

```sh
git clone --branch mobile-v1.0.0-beta.537 --single-branch --depth 1 https://github.com/Linjun-Chen/chen-linjun-input.git
cd chen-linjun-input
python -B tools/verify_inputs.py .
python -B tools/test_get_input.py
python -B tools/build.py
```

没有 `python` 命令时，Windows 可以改成 `py -3.11`，其他系统可以用 `python3`。构建脚本先核对 [SOURCE.json](../SOURCE.json) 中的构建输入，运行单元测试，再生成独立测试 APK。它不会安装或上传。输出在 `android/app/build/outputs/apk/` 下。

发布页中的 `chen-linjun-input-android-source.zip` 也可以用。校验后解压，保留仓库中的工具和目录结构，使用 `python -B tools/build.py --source ../解压目录`。解压目录下应当直接有 `SOURCE.json` 和 `android/`。

## 2. 选构建方式

| 参数 | 用途 |
| --- | --- |
| `--target test` | 只运行本地单元测试 |
| `--offline` | 使用已经下载好的 Gradle 依赖 |
| `--workers 2` | 减少并行工作，适合内存紧张的电脑 |
| `--target preview` | 编译优化后的测试版，使用本机测试签名 |
| `--target daily` | 生成未签名的日用 APK |

本机编译的签名可能与下载的版本不同。使用独立模拟器或测试机，保留原签名和数据。发布密钥不在仓库里。

编译脚本用于核对已发布的快照。修改源码后，改在 `android/` 下直接执行 `sh ./gradlew -PisolatedPreview=true -PbuildABI=arm64-v8a :app:testDebugUnitTest :app:assembleDebug`，Windows 用 `.\gradlew.bat` 替代 `sh ./gradlew`。不要为通过校验而修改发布摘要。

## 3. 用真实增强包复测

从[增强包列表](packs.md)下载全部八个 ZIP，按原名放到仓库外的 `../packs/`。对应的完整 APK 放到上级目录。生成的临时清单含本机路径，请保留在仓库外。每次使用新的清单文件名。

```sh
python -B tools/verify_inputs.py . --packs ../packs --fixture ../packs.tsv
python -B tools/build.py --fixture ../packs.tsv --starter ../chen-linjun-input-starter-arm64.apk
```

若要自行制作完整包，用上一步的未签名日用包、三个核心 ZIP 和 SDK 的 `zipalign`。例子中需要把工具路径和文件名换成本机的值。

```sh
python -B tools/bundle_starter.py ../unsigned.apk ../packs ../unsigned-starter.apk --zipalign /path/to/zipalign
```

输出仍需用自己的 Android 密钥签名。语音、词典和模型有各自的授权，请先看[来源与许可](../NOTICE.md)。[原生源码清单](native-sources.json)对应发布附件 `chen-linjun-input-native-sources.tar.gz`，含固定版本的上游与子模块。一般编译使用已核对的预编译库。

## 4. 测试下载页

```sh
node web/prepare.mjs --check
node web/test.mjs
```

这些检查只在本地执行。网页源码在 [web](../web)。发布清单在 [catalog-v1.json](catalog-v1.json)，包含文件大小和 SHA-256。
