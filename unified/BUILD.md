# 构建与测试随身输入

[安装和日常使用](README.md) · [第三方组件、源码和许可](THIRD_PARTY.md)

## 准备

需要 Python 3.11 或更新版本、JDK 21、Android SDK Platform 37.0、Build Tools 36.1.0 和 Platform-Tools。设置 `ANDROID_HOME` 指向 SDK，`JAVA_HOME` 指向 JDK。构建使用 Trime v3.3.13 的 ARM64 原生库。 [Android 17 SDK 设置](https://developer.android.com/about/versions/17/setup-sdk)

在源码根目录运行 `python unified/fetch_inputs.py`。Windows 也可用 `py -3 unified/fetch_inputs.py`。脚本从上游取得固定版本的 Trime、雾凇、sherpa-onnx、Silero 语音检测模型、SenseVoice、Foxlet 和 Mozilla 中英翻译模型。校验 SHA-256 后生成 `build/trime-3.3.13`。加 `--enhancement-dir build/packs` 会同时生成可供安卓导入的语音和翻译 ZIP。再加 `--mixed-speech` 可下载并打包 X-ASR。APK 内留存增强包成员的文件名、字节数和 SHA-256，识别与翻译模型文件放在对应 ZIP 中。用于轻声补录检查的 Silero 语音检测模型随 APK 安装。

万象包可直接使用同一发布页提供的 `suishen-grammar-v1.zip`。需要重新打包时，取其中 `grammar/wanxiang-lts-zh-hans.gram`，把 `--grammar-model PATH_TO_GRAM` 和 `--enhancement-dir build/packs` 一起传入。脚本核对固定的 407,160,876 字节和 SHA-256。上游 LTS 可能会发布不同的权重文件。 [万象包来源与许可](ENHANCEMENT-NOTICE.md)

有下载缓存时可用 `--cache` 指定目录。如果中断或更换词库后看到 `Use a new build directory`，用 `--build-dir` 指向新目录，继续复用下载缓存。

构建公式数字复核包时，解压上游 Zipformer CTC 归档，把含 `model.int8.onnx` 和 `tokens.txt` 的目录作为 `prepare.py --number-review-model-dir` 的参数，同时传入 `--enhancement-dir build/packs`。脚本核对两份文件后生成 `suishen-number-review-v1.zip`。 [模型下载与许可](NUMBER-REVIEW-NOTICE.md)

用 `python unified/fetch_inputs.py --enhancement-dir build/packs --precision-english` 可生成 `suishen-precision-english-v1.zip`。已有四份固定版本文件时，用 `prepare.py --precision-english-dir MODEL_DIRECTORY` 代替下载，同时传入 `--enhancement-dir`。测试时导入 ZIP，选「英语（精准）」后运行语音自检。自检只回放英文和静音样本。 [模型来源及许可](PRECISION-ENGLISH-NOTICE.md)

如果 Android 构建提示 AAR 在解压时意外结束，先检查源下载的 SHA-256。sherpa-onnx 2.0.3 的静态链接 AAR 应为 39,999,115 字节。下载中断时按发布方校验值核对完整文件，再重跑准备步骤。[运行库发行页](https://github.com/k2-fsa/sherpa-onnx/releases/tag/v2.0.3)

英文上下文联想包可通过 `python unified/fetch_inputs.py --english-next --enhancement-dir build/packs` 生成。脚本核对量化模型和分词器的 SHA-256，在本地生成候选索引，打包为 `suishen-english-next-v1.zip`。对应 Android 运行库随 APK 构建。 [模型来源与安装](ENGLISH-NEXT-NOTICE.md)

## 生成 APK

准备完成后，构建当前隔离测试包。

```sh
cd build/trime-3.3.13
bash ./gradlew :app:assembleDebug -PbuildABI=arm64-v8a -PisolatedPreview=true
```

Windows PowerShell 给完整的 `-P` 参数加引号，确保版本号按一个参数传给 Gradle。

```powershell
Set-Location build/trime-3.3.13
.\gradlew.bat ':app:assembleDebug' '-PbuildABI=arm64-v8a' '-PisolatedPreview=true'
```

APK 位于 `app/build/outputs/apk/debug/`。版本名和编号由 `unified/prepare.py` 写入生成的 Gradle 项目。用 `aapt dump badging APK_PATH` 核对应用包名、版本名、版本编号和 ARM64，再用 `apksigner verify --print-certs APK_PATH` 核对签名。默认包名为 `local.rime.unified`，加 `-PisolatedPreview=true` 后包名为 `local.rime.unified.qa`。两种构建默认使用调试签名。后续版本必须用首次安装的签名才能覆盖更新。

如果 Wrapper 下载卡住，可从官方发行页取得 Gradle 9.8.1，核对发行页的 SHA-256，再用本机的 `gradle` 或 `gradle.bat` 运行同一条构建命令。已有完整依赖缓存时可以加 `--offline`。 [Gradle 发行页](https://gradle.org/releases/) · [Gradle 校验值](https://gradle.org/release-checksums/)

默认构建包括雾凇拼音、小鹤双拼、独立英文，以及已经生成并校验的公共扩展词库。自定义构建可通过 `prepare.py --profile` 指定另行持有的已校验底包，使用底包提供的扩展词。个人词频和账号配置由各设备保存。 [扩词规则、来源及复现说明](dictionaries/SOURCES.md)

开启万象组句后，「打字 → 更多整句候选」会为长句补充最多两个选项，放在原首选之后并覆盖相同拼音。已审核的简拼同码优先显示日常短语。关闭开关后，下一次打开键盘时恢复原候选列表。

英文补全、拼写纠错和下一词表已生成，正常构建直接使用。补全表把仍匹配输入前缀的常见变形合并到词库已有的词根，给首屏留出更多选择。纠错表覆盖相邻字母颠倒和常见单词中间漏字母，用 ENABLE2K 核验可能被误改的有效拼写。复现时准备 `unified/keyboard/english_model.json` 指定哈希的 Tatoeba 英文 CC0 快照、ENABLE2K 压缩包和下载缓存中的 `rime-ice.zip`。在源码根目录运行 `python unified/build_english_model.py --corpus PATH_TO_CORPUS --rime-ice PATH_TO_RIME_ICE --enable2k PATH_TO_ENABLE2K_ZIP --output build/english-rebuilt`。输出的三份 TSV 用清单里的 SHA-256 核对。Tatoeba 会更新下载文件，复现旧版需要保留对应快照。 [Tatoeba 下载和授权](https://tatoeba.org/en/downloads)

复现 beta.83 的英文纠错和补全顺序时，从 beta.82 源码取出旧版 `unified/keyboard/english_model.json`，保存为 `beta82-english-model.json`。准备 beta.82 签名 APK、固定版本的 ENABLE2K、Tatoeba 英文导出和 crate-ci/typos 的 `words.csv`。该英文导出使用 `keyboard/english_model.json` 中 `refinements.frequency_corpus` 对应的快照。

```sh
python unified/refine_english_model.py BETA82.apk enable2k.zip eng_sentences.tsv.bz2 words.csv beta82-english-model.json build/english-refined
```

输出目录须尚未存在。把生成的 `english_prefix.tsv` 和 `english_spelling.tsv` 与新版清单的 SHA-256 核对。 [固定来源与许可](ENGLISH-CONTINUATION.md)

安装包使用最多四词前文的扩展联想表。联想表和英文补词都可以用固定版本的英文导出重新生成，构建时直接使用已生成的词表。 [英文词表的复现和许可](ENGLISH-CONTINUATION.md)

发布前对照实际 APK 的 `enhancements-v1.json` 核对各增强包 ZIP 的成员大小与 SHA-256。将签名后的 APK、ZIP、`version.json` 和 `SHA256SUMS.txt` 放在同一版本的 Release。版本清单用 `versionName`、`versionCode` 和 `sha256` 记录 APK 清单版本与文件散列。

## 验证改动

在已有随身输入的手机上回归时，构建命令加 `-PisolatedPreview=true`，以独立的包名安装测试版。给该版本单独准备 USB 交换文件夹和合成快照。检查首次授权、再次打开应用后的一键交换、更换成缺文件的目录时的提示，再核对中英文两份输出。

通过 USB 调试安装时，用 `adb -s SERIAL install -r "APK_PATH"` 指定设备和 APK。有些 HyperOS 版本会弹出带倒计时的确认框。如果返回 `INSTALL_FAILED_USER_RESTRICTED`，把已核对签名的 APK 传到手机「下载」，从系统「文件」打开并确认安装。编写自动化时应点名称对应的可点击文件卡片或按钮。安装界面需显示预期的应用名和版本，安装后回读包名、版本和 APK 校验值。

离线安装时，如果 HyperOS 因无法连接验证服务而只显示返回选项，可在已核对来源、签名和版本的安装页打开「更多」，选「单次安装授权」。授权仅用于当前安装。

USB 传输较大的文件后，用 `adb -s SERIAL shell sha256sum DEVICE_PATH` 核对手机上的副本。若与电脑端的 SHA-256 不一致，可用 `adb -s SERIAL push -Z LOCAL_PATH DEVICE_PATH` 关闭传输压缩重试，再核对校验值。

复跑真机对照时，每次给临时状态目录和测试按键文件加同一个唯一标记。移出学习文件后校验备份，确认测试状态为空。跑完后还原原测试设置并核对文件哈希，再开始下一组。用 `uiautomator dump` 切换方案前先结束候选观察器，再重新开启观察器做点击测试。

复核「输入方案」时，依次测冷启动选小鹤、从小鹤切回全拼、从全拼再切小鹤。确认设置页、引擎当前方案和下次打开键盘的方案一致。成功时方案弹窗会关闭。失败时检查弹窗里的提示和重试入口。 [两字全码和人名对照](BETA-57.md)

复核中英文提示时，在两种拼音方案下分别测切换后立刻连续打字，以及提示消失后继续打字。保持同一输入框、按键和模型，每条独立清空隔离学习状态。记录开始时间和 `adb shell dumpsys activity exit-info local.rime.unified.qa`，遇到崩溃时把该次尝试和进程退出原因一并保存。 [beta.58 冷启动和切换测试](BETA-58.md)

准备生成工程后，从源码根目录运行文字整理测试。以下命令适用于 Windows、macOS 和 Linux 的 JDK 21。

```sh
javac --release 11 -encoding UTF-8 -d text-tests build/trime-3.3.13/app/src/main/java/com/osfans/trime/unified/VoicePhraseHints.java unified/src/unified/DictationEditor.java unified/src/unified/MandarinReview.java unified/src/unified/SpokenFormula.java unified/src/unified/DictationRange.java unified/src/unified/VoiceRegression.java unified/tests/DictationEditorTest.java
java -cp text-tests com.osfans.trime.unified.DictationEditorTest unified/tests/dictation.tsv unified/res-selftest/voice-v1.tsv
javac -encoding UTF-8 -d text-tests voice/SpeechSegments.java unified/tests/SpeechSegmentsTest.java
java -cp text-tests local.rime.voice.SpeechSegmentsTest
javac -encoding UTF-8 -d text-tests voice/SpeechCaptureBuffer.java unified/tests/SpeechCaptureBufferTest.java
java -cp text-tests local.rime.voice.SpeechCaptureBufferTest
```

### 诊断回归

1. 打开「高级 → 诊断与自检」。开始一次自检，在准备词库时取消，确认返回诊断后没有新报告。再用同一手机和安装包连续跑三次，核对 `corpus_sha256`、`profile_sha256`，以及三组样本的首选及排名。用三次 P50 的极差除以中位数，记录是否在 10% 以内。
2. 只开启「记录本机输入指标」，在诊断页输入拼音，确认事件里有按键名。再开启「记录试打文本」，用虚拟键盘打「今天天气好」并上屏，检查 `ime_show`、`key`、`compose`、`commit`、`ime_hide`。关闭主开关，确认子开关关掉。重新打开诊断并启用主开关，确认子开关仍处于关闭。
3. 收起键盘，记下当前 JSONL 的字节数或 SHA-256。打开密码测试框，键入虚构测试值并再次收起。对比目录中的文件名和哈希。关闭记录后，在普通试打框输入 30 秒并重复哈希校验。对比版本时，可用 `adb shell dumpsys gfxinfo local.rime.unified reset` 清除帧计数，再读取 `adb shell dumpsys gfxinfo local.rime.unified framestats` 中的 `InputMethod` 窗口。
4. 点「导出诊断文件」，核对字段。样本来自随包的拼音、听写文字和公开录音。事件仅保留脱敏指标。部署信息包含耗时、状态和警告数。
5. 点「高级 → 部署词库」，检查界面显示当前阶段、已用时间，结束后保留耗时。有警告时打开详情，检查同一警告合并后的次数，以及引擎实际给出的文件名和行号。用相同配置部署两次时，可以比较本机部署记录中的阶段耗时。
6. 覆盖安装后，首次打开设置时保持键盘收起。再打开试打框，测量首次显示以及收起后再次打开的首帧，记录 `keyboard_preinflated` 和 `frame_source`。
7. 在全拼输入 `shi`，记下紧凑栏的第七项。展开更多候选，依次检查第 1、2、3、2、1、2 页。点选第二页第一项，核对上屏文字与引擎记录的全局序号。再展开、翻页、收起并重新打开，确认返回第 1 页。

`ime-selftest.tsv`、`ime-holdout.tsv` 和 `ime-holdout-v2.tsv` 分别包含 30、20 和 40 条样本，覆盖日常表达、人名地名、术语、简拼、中英混输和长句。旧独立集的「重复校验」使用 `chongfujiaoyan`。每句先预热一次，再取三次耗时的中位数。计时从首个引擎按键到读出前 50 名候选。每组的首句计入命中率，其余样本计算 P50、P90 和总体标准差。候选排名从 1 开始，`null` 表示前 50 名中未找到。

`ime-inline-mixed.tsv` 另测 13 条整句混输，结果见报告的 `inline_mixed`。对比版本时，先核对三组原语料的 SHA-256 和万象开关，再比首选和前七命中。用相同设置回放 [中文和英文保护样本](tests/ime-inline-mixed-guards.tsv)，逐项核对旧版首选。

小鹤双拼候选去重有一条真机回归。在安装万象组句的隔离测试版里，等首页显示「键盘已就绪」后切到小鹤，输入 `ujmduinjjivzde`。候选栏应只显示一个 `⛰️`，空格提交「山脉是南极洲的」。按 [beta.36 自测说明](BETA-36.md) 使用独立词库和空白学习状态。

全拼简拼使用随包词表生成分片索引。检索测试输入 `zhxs` 和 `bjzch`，核对第 5 位的「章回小说」和「邦交正常化」。用「更多」找到词条，点选并核对上屏。分别用中文和英文打开候选面板，核对页码及翻页按钮、展开及收起的文字与无障碍名称。 [beta.38 复现步骤](BETA-38.md)

测试整句简拼时，用雾凇全拼打 `qxxwdh`，点「更多」选「请相信我的话」。核对候选页和上屏文字。用相同语法模型与空白词频回放 450 条独立题，分别统计前七候选、手机上可见的位置和上屏结果。 [beta.39 复现步骤](BETA-39.md)

新增专业词后，在两版的独立简拼题里逐条比较首选和前七。如果原首选被新专业词挤出，即使原题目标两版都没命中，也要另开复现题。在空白词频下复验该候选、专业词的全拼和小鹤输入，以及同码长一字的候选。 [beta.41 复现步骤](BETA-41.md)

检查常规题集未覆盖的入库简拼时，从词表提取五到八位纯声母编码。每个编码在两个自有版本的全新会话里各输入一次，同样取前七项。把新专业词升到首选且旧首选离开前七的结果列给人工核对。先核实旧候选是否自然、专业词是否正确，再选取可重复的案例补入回归集。

新版本在 `keyboard-b42-reviewed-initials.json` 里固定了受影响的简拼、同码术语、双方全拼和小鹤输入，以及长一键的对照。用同一离线模型在两套空白词频上各回放一次，评分后再单开学习测试。学习测试从另一套空白词频开始，重复点选术语，核对已学会的候选能回到首选。 [beta.42 复现步骤](BETA-42.md)

对新词分别去掉最后一键、最后一整个音节，再检查旧首选是否还在前七。筛出确实能用在句子里的旧候选后，用完整读音重新比较全拼和小鹤。例如，同音新词「由始而终」曾挡住「有十二种」。把完整读音的测试纳入每次扩词回归。 [完整读音保护题](tests/keyboard-b42-homophone-guards.json)

两种写法都常用时，可以在共用词表 `keyboard/suishen_reviewed_homophones.dict.yaml` 给旧写法补完整拼音。测试包含裸拼、带上下文的整句和手机候选点击。两个写法都要能在前两位找到，并检查扩充前可找到的长句。 [60 条同音及上下文回归题](tests/keyboard-b42-shared-homophones.json)

手动复验时，按题里的 `scheme` 选择全拼或小鹤，逐键输入 `keys`，找 `target` 的位置。`expected_ranks` 依次是旧版和新版的预期名次，`null` 表示前 50 项里未找到。带 `preserve_rank` 的整句对照两版，只要求原来能找到的候选保持名次或前移。

beta.43 额外回放 64 条整句和 48 条扩词碰撞保护题。用同一套万象模型，逐题从空白词频开始，勾选「更多整句候选」，比较首选、前七和实际上屏。把原词和拟新增词的完整读音都测一遍，例如「他累了」和「她累了」。另用关闭该设置和限制个性化学习的输入框检查。 [beta.43 自测步骤](BETA-43.md)

beta.44 的分词题覆盖全拼和小鹤，每组运行时使用相同的万象模型、空白词频和键盘设置。比较「药都留样」等长句的首选、前七与点选结果。新增词先查全拼和小鹤完整键序，再截短一键或最后一个音节，确认上一版首选仍能在前七找到。 [beta.44 自测步骤](BETA-44.md) · [224 条分词和整句题](tests/keyboard-b44-sentence-segmentation.json)

beta.45 用相同设置对照 beta.44。完整拼音表分别查每个全拼和小鹤编码。截短或加入显式音节分隔符时，对照前七候选的完整顺序。另测新编的 64 条长句按键用例和旧回归题。运行真机测试时使用空白词频，语音输入通过离线 PCM 直送识别器。 [beta.45 自测步骤](BETA-45.md) · [长句题](tests/keyboard-b45-holdout.json) · [词库题](tests/keyboard-b45-catalog.json)

beta.46 以 beta.45 为基线，增加 84 条独立按键用例，覆盖同音词、数字、成语和词边界。逐条检查新增完整编码及抽取的前缀和显式音节分隔输入。完整编码沿用上一版已占用的全拼和小鹤编码。 [beta.46 自测步骤](BETA-46.md) · [长句题](tests/keyboard-b46-holdout.json) · [词库题](tests/keyboard-b46-catalog.json)

在结果页点「从失败项添加短语」，检查词语和实际输入编码已经带入，编辑并保存，再部署词库。另从「词频 → 自定义短语」单条添加和导入 [16 条示例](tests/phrases-seed.tsv)，检查同词同编码的条目数量和部署后的候选。自检固定使用随安装包的词库。

实打上屏延迟从触发选词计到输入连接返回。新版首帧事件记录 `onStartInput` 到 `onStartInputView`、以及 `onStartInputView` 到首帧提交。已有输入连接的重新显示可能只有第二段。API 29 起在硬件渲染时记录帧提交，其余设备记录绘制前回调。提交回调记录画面进入渲染队列的时刻。 [Android 帧回调](https://developer.android.com/reference/android/view/ViewTreeObserver#registerFrameCommitCallback(java.lang.Runnable))

### 设置回归

1. 在「外观 → 尺寸与配色」打开「候选字号」，确认可以调整，返回后应回到设置。在「搜索设置」分别输入 `USB`、`cursor` 和 `preview`，确认搜索结果能直接定位到 USB 词频交换、编辑与剪贴板、输出与校对。
2. 记下当前键盘高度。逐一调整为 85%、100%、115%、130%，每次回到首页试打框，检查编辑器和键盘是否完整显示。再横屏试打 `nihao`，确认「你好」在键盘上方可见，收起后恢复顶部导航。测试后恢复原来的高度和旋转设置。
3. 在「外观」确认振动和按键音的状态。再打开「键盘布局」，确认两项的说明指向「外观」。修改过开关时，测试后恢复原值。
4. 分别搜索「模糊」「语法」「字典」，确认可以打开对应说明、应用数据目录设置和用户词典。
5. 在「高级 → 界面语言」选择 English，逐页检查 Keyboard、Voice、Sync、Theme 和 Advanced。改回跟随系统，再确认页面跟随手机语言。切换时保留打字方案和识别语言。
6. 在「语音 → 长按空格」分别选按住说、停顿结束和关闭。用试打框确认短按空格、长按后录音、松手结束、松手后等待停顿，以及关闭后无录音。用虚构语句跑普通话和英语，再用空录音确认无文字插入。
7. 在已设好 USB 交换的隔离包上，覆盖更新后用 `adb -s SERIAL shell am start -W -S -n local.rime.unified.qa/com.osfans.trime.unified.UnifiedSettingsActivity` 连续冷启动五次。检查设置仍能打开，USB 选项可用，且该进程的 `AndroidRuntime` 没有 WorkManager 初始化异常。首次打开设置会接触后台词频任务，统一由应用提供 WorkManager 配置。 [Android 后台任务初始化](https://developer.android.com/develop/background-work/background-tasks/persistent/configuration/custom-configuration)

每轮候选调整使用相同手机、同一版语料和相同回放设置。把前后首选命中、变化的样本和耗时写入 PR。APK 内含的词库及补丁由报告的配置哈希标识。用户学习词频的变化用单独的实际选词测试验证。

### 增强包与录音

1. 在独立测试包上首次启用键盘，确认全拼、小鹤双拼和英文联想可用。跑自检，检查 `primary_suite=holdout_v2`，以及 `voice.audio.status=pack_missing`。
2. 在系统选择器导入一个缺失成员的测试 ZIP。确认显示错误，没有把增强包标为已安装。依次导入语音、翻译、语法 ZIP。翻译验证两个方向。语法模型导入后，用「保存并部署」启用。
3. 再跑自检，找到 `voice.audio.status=complete`、15 条真人录音及两条对照。加装混说增强包时，用 `voice.audio.mixed_comparison` 对照同一批录音。留存错误数、加载耗时及静音结果。自检直接用 16 kHz 单声道音频回放。 [录音来源与评分口径](res-selftest/voice-audio-v1/NOTICE.md)
4. 用旧版的同签名 APK 建立独立测试配置，更新到新版。对比升级前后中英文学习库的文件校验值和部署状态。语音模型可在新版重新导入。

### 编辑、数字、剪贴板与混说

在独立的测试输入框输入两行合成文本，点键盘上方「编辑」。检查行首行尾、逐字和逐词移动、向上向下移动。开启「选字」，用左右箭头选中片段，测试复制、剪切和粘贴。在支持撤销的原生输入框删除一个字符后，验证撤销及重做。切换输入框时应返回字母键盘，可继续打拼音并选词。

在隔离测试框预填带表情的前文和后文，分别从长按空格和顶部麦克风听写。核对原稿，点「整理」检查明确改口，逐条采用「术语建议」，再点「换回原文」。逐字核对前后文和原稿。另测移动光标、选中文字、同长度改字、拼音组字、切换同一应用内的输入框、网页输入框和长度受限的输入框。位置无法验证时可复制稿件。安卓 14 起编辑器可提供原地替换。

1. 在试打框键入 `nihao`，点「123」再输入 `2`，确认「你好2」上屏。实打 `-123.45%`，用退格删除一个字符，再从「更多」进完整符号面板。返回字母键盘，切换上排英文标点，用英文逗号重试。再打开一个系统小数输入框，验证数字键盘仍适配输入类型。用「123」和长按数字分别试打一个含数字的中英混输术语。 [按键与预期结果](BETA-48.md)
2. 在独立测试应用复制合成文本。打开「剪贴板」，用「粘贴当前内容」粘贴一次，再直接选历史条目。用 `⋯` 置顶其中一项，打开「设置」清空未置顶历史，再验证置顶条目仍可粘贴。从一个限制个性化学习的测试输入框打开剪贴板，检查历史区域是否隐藏。
3. 在「语音 → 识别」选择「中英自动」或「中英混说增强」。短句按住空格，录入一句包含人名、英文术语或数字的混合句，松手核对识别内容。关闭「输出与校对 → 中英文之间留空格」复测。「混说二次识别」位于中英自动模式，默认关闭。提前准备测试需先完成并插入一次听写，再重新启动键盘进程。在普通输入框等待时检查模型加载，在密码框和关闭开关时检查是否跳过。

### 打包核对

用 `apksigner verify --print-certs APK_PATH` 核对证书，用 `aapt dump badging APK_PATH` 核对生产包名 `local.rime.unified`、版本及 `arm64-v8a`，用 `aapt dump permissions APK_PATH` 核对权限中没有 `android.permission.INTERNET`。发布记录需附 APK 的 SHA-256。隔离测试包可同时安装，带个人词频的测试记录应留在设备或私人目录。
