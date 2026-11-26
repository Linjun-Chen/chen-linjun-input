// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.database.ContentObserver
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.widget.doAfterTextChanged
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.osfans.trime.BuildConfig
import com.osfans.trime.daemon.RimeDaemon
import com.osfans.trime.data.db.ClipboardHelper
import com.osfans.trime.data.prefs.AppPrefs
import com.osfans.trime.data.prefs.PreferenceDelegateProvider
import com.osfans.trime.data.theme.ThemeManager
import com.osfans.trime.ime.core.TrimeInputMethodService
import com.osfans.trime.ui.main.MainActivity
import com.osfans.trime.ui.main.NavigationRoute
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import local.rime.ui.UiStyle
import org.json.JSONObject

class UnifiedSettingsActivity : ComponentActivity() {
    private enum class Page(val label: String) {
        KEYBOARD("键盘"), VOICE("语音"), SYNC("词频"), APPEARANCE("外观"), ADVANCED("高级")
    }
    private enum class Preparation { LOADING, READY, FAILED }
    private enum class KeyboardSetup { DISABLED, SELECT, ACTIVE }

    private lateinit var style: UiStyle
    private lateinit var body: LinearLayout
    private var page = Page.KEYBOARD
    private var busy = false
    private var feedback = ""
    private var keyboardState: TextView? = null
    private var setupButton: Button? = null
    private var testDraft = ""
    private var practiceHint: TextView? = null
    private var practicePrompt = ""
    private var preparation = Preparation.LOADING
    private var pickerPending = false
    private var searching = false
    private lateinit var leaveSearch: OnBackPressedCallback
    private var deploymentBusy = false
    private var deploymentStatus: TextView? = null
    private var deploymentButton: Button? = null
    private var deploymentWarnings: Button? = null
    private val userDictionary = UserDictionaryPanel(this) {
        open(Page.ADVANCED)
        deploy()
    }

    private data class Setting(
        val title: String,
        val group: String,
        val keywords: String = "",
        val open: () -> Unit,
    )

    private val keyboardObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) { refreshKeyboardStatus() }
    }

    private val keyboardSettings = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refreshKeyboardStatus()
        pickerPending = page == Page.KEYBOARD && keyboardSetup() == KeyboardSetup.SELECT
        window.decorView.post { showPendingPicker() }
    }

    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        feedback = if (allowed) "麦克风已允许。打开键盘即可使用离线语音。" else "麦克风未授权，可在系统应用设置中开启。"
        render()
    }

    private val usbFolder = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { tree -> transfer { LearningSync.usb(this, tree) } }
        }
    }

    private val phraseImport = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) fileAction {
            val count = PersonalPhrases.merge(this, PersonalPhrases.parse(readTextFile(uri, PersonalPhrases.MAX_BYTES)))
            "已导入 $count 条新短语，部署后生效。"
        }
    }

    private val termsImport = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) fileAction {
            val prefs = getSharedPreferences("unified_voice", MODE_PRIVATE)
            val count = VoiceTermsDialog.mergeTerms(prefs, readTextFile(uri, 32_768))
            "已加入 $count 条术语。已有写法保留。"
        }
    }

    private val gifImport = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) fileAction { GifShelf.import(this, uri) }
    }

    private val versionFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            rememberVersionFile(uri)
            compareVersion(uri)
        }
    }

    private val backupExport = registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) transfer { withContext(Dispatchers.IO) { ProfileBackup.export(this@UnifiedSettingsActivity, uri) } }
    }

    private val backupImport = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) AlertDialog.Builder(this).setTitle("合并备份？")
            .setMessage("会读取并校验两种词频、短语和语音术语。本机已有的自定义短语与术语优先。")
            .setNegativeButton("取消", null)
            .setPositiveButton("合并") { _, _ ->
                transfer { withContext(Dispatchers.IO) { ProfileBackup.restore(this@UnifiedSettingsActivity, uri) } }
            }.show()
    }

    private val phraseExport = registerForActivityResult(ActivityResultContracts.CreateDocument("text/tab-separated-values")) { uri ->
        if (uri != null) fileAction {
            checkNotNull(contentResolver.openOutputStream(uri, "wt")).bufferedWriter().use {
                it.write(PersonalPhrases.formatted(PersonalPhrases.read(this)))
            }
            "已导出自定义短语。"
        }
    }

    private val drivePicker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data ?: return@registerForActivityResult
            val uris = data.clipData?.let { clip -> (0 until clip.itemCount).map { clip.getItemAt(it).uri } }
                ?: listOfNotNull(data.data)
            transfer {
                LearningSync.connectDrive(this, uris)
                LearningSync.drive(this)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        UiStyle.applySystemTheme(this)
        super.onCreate(savedInstanceState)
        testDraft = savedInstanceState?.getString("draft").orEmpty()
        page = savedInstanceState?.getString("page")?.let { Page.valueOf(it) }
            ?: if (intent.getBooleanExtra("voice", false)) Page.VOICE else Page.KEYBOARD
        onBackPressedDispatcher.addCallback(this, enabled = false) {
            searching = false
            render()
        }.also { leaveSearch = it }
        render()
        prepareKeyboard()
        lifecycleScope.launch { ImeDiagnostics.trialStats.collect { updatePracticeHint() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        open(if (intent.getBooleanExtra("voice", false)) Page.VOICE else Page.KEYBOARD)
    }

    override fun onStart() {
        super.onStart()
        LearningSync.refreshUsbSchedule(this)
        for (setting in listOf(Settings.Secure.ENABLED_INPUT_METHODS, Settings.Secure.DEFAULT_INPUT_METHOD)) {
            contentResolver.registerContentObserver(Settings.Secure.getUriFor(setting), false, keyboardObserver)
        }
    }

    override fun onStop() {
        contentResolver.unregisterContentObserver(keyboardObserver)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        refreshKeyboardStatus()
        refreshDeployment()
        if (!searching && page != Page.KEYBOARD && ::body.isInitialized) render()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            refreshKeyboardStatus()
            showPendingPicker()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        rememberDraft()
        outState.putString("page", page.name)
        outState.putString("draft", testDraft)
        super.onSaveInstanceState(outState)
    }

    private fun rememberDraft() {
        findViewById<EditText>(TEST_FIELD)?.let { testDraft = it.text.toString() }
    }

    private fun prepareKeyboard() {
        preparation = Preparation.LOADING
        refreshKeyboardStatus()
        lifecycleScope.launch {
            val name = "unified-settings-${System.identityHashCode(this@UnifiedSettingsActivity)}"
            try {
                withContext(Dispatchers.IO) {
                    val session = RimeDaemon.createSession(name)
                    try {
                        val ready = session.awaitKeyboardProfile()
                        withContext(Dispatchers.Main) {
                            preparation = if (ready) Preparation.READY else Preparation.FAILED
                            refreshKeyboardStatus()
                        }
                        if (ready) {
                            if (!LearnedWords.hasBaseline(this@UnifiedSettingsActivity) && !PrivacyControls.blocksHistory) {
                                try {
                                    LearningSync.refreshLearned(this@UnifiedSettingsActivity)
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    // The next sync or a manual refresh can establish the baseline.
                                }
                            }
                            awaitCancellation()
                        }
                    } finally {
                        RimeDaemon.destroySession(name)
                    }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                preparation = Preparation.FAILED
                refreshKeyboardStatus()
            }
        }
    }

    private fun open(target: Page) {
        if (target == page && !searching) return
        rememberDraft()
        pickerPending = false
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(window.decorView.windowToken, 0)
        searching = false
        page = target
        feedback = ""
        render()
    }

    private fun render() {
        leaveSearch.isEnabled = searching
        style = UiStyle(this)
        val navigation = if (searching) null else style.column()
        body = style.activityPage(this, navigation)
        body.isFocusableInTouchMode = true
        body.requestFocus()
        keyboardState = null
        setupButton = null
        practiceHint = null
        deploymentStatus = null
        deploymentButton = null
        deploymentWarnings = null
        if (navigation == null) {
            searchPage()
            return
        }
        val header = LinearLayout(this).apply { gravity = android.view.Gravity.CENTER_VERTICAL }
        header.addView(style.label("随身输入", 27, style.ink, true),
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        header.addView(style.button("搜索设置", false) {
            rememberDraft()
            searching = true
            render()
        }, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        style.add(navigation, header, 0)

        val tabs = LinearLayout(this)
        tabs.setPadding(style.dp(4), style.dp(4), style.dp(4), style.dp(4))
        tabs.background = style.fill(style.surface, 18)
        Page.entries.forEachIndexed { index, item ->
            val button = style.button(item.label, item == page) { open(item) }
            button.isSelected = item == page
            button.setPadding(0, style.dp(7), 0, style.dp(7))
            tabs.addView(button, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
                if (index > 0) marginStart = style.dp(4)
            })
        }
        style.add(navigation, tabs, 8)
        when (page) {
            Page.KEYBOARD -> keyboardPage()
            Page.VOICE -> voicePage()
            Page.SYNC -> syncPage()
            Page.APPEARANCE -> appearancePage()
            Page.ADVANCED -> advancedPage()
        }
    }

    private fun keyboardPage() {
        val card = section("启用与试打")

        val test = EditText(this).apply {
            id = TEST_FIELD
            setText(testDraft)
            textSize = 16f
            setTextColor(style.ink)
            setHintTextColor(style.muted)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            privateImeOptions = ImeDiagnostics.MAIN_PRACTICE
            minHeight = style.dp(66)
            maxLines = 3
            hint = "在这里试打"
            val edge = style.dp(13)
            setPadding(edge, edge, edge, edge)
            background = style.fill(style.control, 13)
        }
        style.add(card, test, 10)
        test.setOnFocusChangeListener { view, focused ->
            if (focused) view.post {
                view.requestRectangleOnScreen(Rect(0, 0, view.width, view.height), false)
            }
        }
        ViewCompat.setOnApplyWindowInsetsListener(test) { view, insets ->
            if (test.hasFocus() && insets.isVisible(WindowInsetsCompat.Type.ime())) view.post {
                view.requestRectangleOnScreen(Rect(0, 0, view.width, view.height), false)
            }
            insets
        }
        test.setOnLongClickListener {
            val text = test.text.toString().trim()
            if (text.isBlank()) false else {
                AlertDialog.Builder(this).setTitle("使用试打结果")
                    .setItems(arrayOf("加入自定义短语", "加入语音术语")) { _, choice ->
                        if (choice == 0) phrases().edit(suggestedText = text)
                        else VoiceTermsDialog(this, style, getSharedPreferences("unified_voice", MODE_PRIVATE), ::refreshDeployment)
                            .showEditor(suggested = text)
                    }.setNegativeButton("继续编辑", null).show()
                true
            }
        }
        val practiceActions = LinearLayout(this)
        gridButton(practiceActions, "清空") {
            ImeDiagnostics.clearTrial()
            test.text.clear()
        }
        gridButton(practiceActions, "复制") {
            if (!test.text.isNullOrEmpty()) getSystemService(android.content.ClipboardManager::class.java)
                .setPrimaryClip(android.content.ClipData.newPlainText("试打结果", test.text.toString()))
        }
        val prompts = listOf("下午开会要带电脑", "这次先备份词频，再修改词库", "王小明明天去重庆北站",
            "请检查 USB 接口和 IP 地址", "晚点再发给同事", "请把取件码发给我")
        if (practicePrompt.isEmpty()) practicePrompt = prompts.random()
        practiceHint = description(card, "").apply { maxLines = 2 }
        test.doAfterTextChanged { updatePracticeHint() }
        updatePracticeHint()
        gridButton(practiceActions, "再试一句") {
            practicePrompt = prompts.filterNot { it == practicePrompt }.random()
            ImeDiagnostics.clearTrial()
            test.text.clear()
            test.requestFocus()
        }
        style.add(card, practiceActions, 6)
        keyboardState = description(card, "")
        setupButton = action(card, "启用随身输入", true) { enableKeyboard() }
        action(card, "重试准备词库") { prepareKeyboard() }.id = RETRY_BUTTON
        if (LearningSync.usbFolderName(this) != null) {
            action(card, "合并 USB 词频") { transfer { LearningSync.usb(this) } }.isEnabled = !busy
        }
        val quick = section("常用设置")
        for (pair in shortcuts().chunked(2)) {
            val row = LinearLayout(this)
            pair.forEach { item -> gridButton(row, item.title, item.open) }
            style.add(quick, row, 6)
        }
        action(card, "切换键盘") { enableKeyboard() }.id = SWITCH_BUTTON
        refreshKeyboardStatus()
        deploymentCard()
    }

    private fun updatePracticeHint() {
        val hint = practiceHint ?: return
        val text = findViewById<EditText>(TEST_FIELD)?.text?.toString().orEmpty()
        val stats = ImeDiagnostics.trialStats.value
        hint.text = if (text.isEmpty() && stats.backspaces == 0) "试一句　$practicePrompt"
            else "本次 ${text.codePointCount(0, text.length)} 字 · 首选上屏 ${stats.first} 次 · 退格 ${stats.backspaces} 次"
    }

    private fun shortcuts(): List<Setting> {
        val keyboard = AppPrefs.defaultInstance().keyboard
        return listOf(
            Setting("键盘布局", "键盘", "布局 九宫格 横屏 全键盘") { openNative(NavigationRoute.VirtualKeyboard) },
            Setting("候选栏", "键盘", "候选数量 候选数 排列") { candidateCount() },
            Setting("候选字号", "外观", "字体 大小 字号") { openNative(NavigationRoute.VirtualKeyboard, keyboard.candidateFontScale.key) },
            Setting("键盘高度", "外观", "按键大小 高矮") { openNative(NavigationRoute.VirtualKeyboard, keyboard.heightScale.key) },
            Setting("按键振动", "外观", "震动 触感") { open(Page.APPEARANCE) },
            Setting("按键音", "外观", "声音 音效") { open(Page.APPEARANCE) },
            Setting("主题配色", "外观", "深色 夜间 暗黑 亮色") { openNative(NavigationRoute.Theme) },
            Setting("输入方案", "高级", "雾凇 小鹤 双拼 万象 拼音 英文") { schemeCatalog() },
        )
    }

    private fun gridButton(parent: LinearLayout, label: String, block: () -> Unit) {
        parent.addView(style.button(label, false, block).apply {
            setPadding(style.dp(3), style.dp(7), style.dp(3), style.dp(7))
        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
            if (parent.childCount > 0) marginStart = style.dp(6)
        })
    }

    private fun appearancePage() {
        val feedback = section("按键反馈")
        val keyboard = AppPrefs.defaultInstance().keyboard
        toggle(feedback, "按键振动", keyboard.vibrateOnKeyPress.getValue()) {
            keyboard.vibrateOnKeyPress.setValue(it)
        }
        toggle(feedback, "按键音", keyboard.soundOnKeyPress.getValue()) {
            keyboard.soundOnKeyPress.setValue(it)
        }
        description(feedback, "按键音初次使用时默认关闭，可随时开启。")
        toggle(feedback, "朗读按键", keyboard.speakOnKeyPress.getValue()) { keyboard.speakOnKeyPress.setValue(it) }
        toggle(feedback, "朗读上屏内容", keyboard.speakOnCommit.getValue()) { keyboard.speakOnCommit.setValue(it) }
        val card = section("尺寸与配色")
        for (item in shortcuts().filter { it.title in setOf("候选字号", "键盘高度", "主题配色") }) {
            action(card, item.title, block = item.open)
        }
        toggle(card, "大字号模式", keyboard.heightScale.getValue() == 130 && keyboard.candidateFontScale.getValue() == 140) {
            keyboard.heightScale.setValue(if (it) 130 else 100)
            keyboard.candidateFontScale.setValue(if (it) 140 else 100)
        }
        action(card, "单手模式 · ${InputOptions.hand(this).label}") { oneHandSettings() }
        toggle(card, "悬浮键盘", InputOptions.floating(this)) { InputOptions.setFloating(this, it) }
        toggle(card, "大屏自动分体", InputOptions.split(this)) { InputOptions.setSplit(this, it) }
        toggle(card, "长按候选显示来源", InputOptions.explain(this)) { InputOptions.setExplain(this, it) }
        description(card, "读屏支持按键焦点。可在上方选择是否朗读按键和上屏内容。")
        action(card, "查看键盘诊断") { startActivity(Intent(this, DiagnosticsActivity::class.java)) }
    }

    private fun oneHandSettings() {
        val modes = InputOptions.Hand.entries
        AlertDialog.Builder(this).setTitle("单手模式")
            .setSingleChoiceItems(modes.map { it.label }.toTypedArray(), InputOptions.hand(this).ordinal) { dialog, index ->
                InputOptions.setHand(this, modes[index])
                dialog.dismiss()
                render()
            }.setNegativeButton("关闭", null).show()
    }

    private fun advancedPage() {
        val card = section("词库与工具")
        action(card, "输入方案") { schemeCatalog() }
        if (Build.VERSION.SDK_INT >= 28) {
            action(card, "离线翻译") { startActivity(Intent(this, TranslationActivity::class.java)) }
        }
        action(card, "剪贴板") { clipboardSettings() }
        action(card, "本地 GIF") { gifSettings() }
        action(card, "隐私") { privacySettings() }
        action(card, "诊断与自检") { startActivity(Intent(this, DiagnosticsActivity::class.java)) }
        val catalog = section("引擎设置")
        for (setting in engineSettings()) action(catalog, setting.title) { setting.open() }
        action(catalog, "常规") { openNative(NavigationRoute.General) }
        action(catalog, "悬浮候选窗口") { openNative(NavigationRoute.CandidatesWindow) }
        action(catalog, "键盘布局与方案") { openNative() }
        action(catalog, "进阶选项") { openNative(NavigationRoute.Advanced) }
        action(catalog, "恢复默认输入设置") { resetInputSettings() }
        deploymentCard()
        val version = section("版本与更新")
        description(version, "当前版本 ${BuildConfig.VERSION_NAME} · ${BuildConfig.VERSION_CODE}")
        description(version, "下载同一签名的新版安装包，打开后点「更新」，可保留现有设置和学习词频。")
        action(version, "在浏览器打开更新页") { openUpdates() }
        action(version, "检查更新") {
            val previous = getPreferences(MODE_PRIVATE).getString("version_manifest", null)
            if (previous == null) selectVersionFile() else compareVersion(Uri.parse(previous))
        }
        action(version, "选择更新清单") { selectVersionFile() }
        action(version, "本版更新日志") {
            showNote(BuildConfig.VERSION_NAME, "用户词典可搜索、按词频排序、批量移除、调节词频和导入导出。")
        }
        description(version, "安卓会拦截直接覆盖旧版。保留备份，回退时使用同一签名、版本编号更高的回退包。")
    }

    private fun schemeCatalog() {
        val panel = settingsDialogBody()
        description(panel, "点一种方案启用并切换。原有方案可在键盘工具中切换。")
        description(panel, "全拼和小鹤共用雾凇词库。中英文词频使用固定名称交换。")
        val dialog = AlertDialog.Builder(this).setTitle("输入方案").setView(panel)
            .setPositiveButton("关闭", null).create()
        for ((label, id) in listOf("雾凇全拼" to "rime_ice", "小鹤双拼" to "double_pinyin_flypy")) {
            action(panel, label) {
                dialog.dismiss()
                chooseScheme(id)
            }
        }
        action(panel, "管理全部已安装方案") {
            dialog.dismiss()
            openNative(NavigationRoute.SchemaList)
        }
        action(panel, "在浏览器查看万象方案") { openExternal("https://github.com/amzxyz/rime-wanxiang") }
        dialog.show()
    }

    private fun chooseScheme(id: String) {
        if (deploymentBusy || busy || preparation != Preparation.READY) {
            Toast.makeText(this, "词库正在准备中，请稍后重试。", Toast.LENGTH_SHORT).show()
            return
        }
        deploymentBusy = true
        refreshDeployment()
        lifecycleScope.launch {
            val key = "unified-scheme-picker"
            val session = RimeDaemon.createSession(key)
            try {
                session.runOnReady {
                    val previous = enabledSchemata().map { it.id }
                    val adding = id !in previous
                    if (adding) {
                        check(availableSchemata().any { it.id == id }) { "此方案未随当前安装包提供。" }
                        check(setEnabledSchemata((previous + id).toTypedArray())) { "无法启用输入方案。" }
                    }
                    try {
                        if (adding) deploy()
                        check(selectedSchemaId() == id || selectSchema(id)) { "无法切换输入方案。" }
                    } catch (error: Exception) {
                        if (adding) withContext(NonCancellable) {
                            runCatching {
                                check(setEnabledSchemata(previous.toTypedArray()))
                                deploy()
                            }.onFailure(error::addSuppressed)
                        }
                        throw error
                    }
                }
                InputOptions.setChineseSchema(this@UnifiedSettingsActivity, id)
                Toast.makeText(this@UnifiedSettingsActivity, "已切换输入方案。", Toast.LENGTH_SHORT).show()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Toast.makeText(this@UnifiedSettingsActivity, error.message ?: "输入方案切换失败。", Toast.LENGTH_LONG).show()
            } finally {
                RimeDaemon.destroySession(key)
                deploymentBusy = false
                refreshDeployment()
            }
        }
    }

    private fun deploymentCard() {
        val card = section("词库部署")
        deploymentStatus = description(card, "")
        deploymentWarnings = action(card, "查看部署警告") { showDeploymentWarnings(this) }
        deploymentButton = action(card, "部署词库") { deploy() }
        refreshDeployment()
    }

    private fun refreshDeployment() {
        val previous = ImeDiagnostics.latestDeploy()
        deploymentStatus?.text = when {
            deploymentBusy -> "正在部署词库…"
            InputOptions.dirty(this) -> "有未部署的改动，部署后生效。"
            previous == null -> "手动编辑方案后，可在这里部署。"
            previous.optBoolean("ok") -> "上次部署成功 · ${previous.optLong("elapsed_ms")} ms"
            else -> "上次部署未完成，可检查词库后重试。"
        }
        deploymentWarnings?.let { button ->
            updateDeploymentWarnings(button, previous.takeUnless { deploymentBusy })
        }
        deploymentButton?.isEnabled = !deploymentBusy && preparation == Preparation.READY
    }

    private fun deploy() {
        if (deploymentBusy || preparation != Preparation.READY) return
        deploymentBusy = true
        refreshDeployment()
        lifecycleScope.launch {
            val sessionKey = "unified-manual-deploy"
            val revision = InputOptions.revision(this@UnifiedSettingsActivity)
            val result = try {
                withContext(Dispatchers.IO) {
                    val session = RimeDaemon.createSession(sessionKey)
                    try {
                        val originals = if (InputOptions.dirty(this@UnifiedSettingsActivity)) InputOptions.savedFiles()
                            else emptyMap()
                        try {
                            if (originals.isNotEmpty()) InputOptions.stage(this@UnifiedSettingsActivity)
                            session.runOnReady { deploy() }
                        } catch (error: Exception) {
                            if (originals.isNotEmpty()) withContext(NonCancellable) {
                                try {
                                    InputOptions.restoreFiles(originals)
                                    session.runOnReady { deploy() }
                                } catch (rollback: Exception) {
                                    error.addSuppressed(rollback)
                                }
                            }
                            throw error
                        }
                    } finally {
                        RimeDaemon.destroySession(sessionKey)
                    }
                }
                InputOptions.markDeployed(this@UnifiedSettingsActivity, revision)
                "词库部署已完成"
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                "词库部署失败 · ${error.javaClass.simpleName}。可在诊断页核对。"
            } finally {
                deploymentBusy = false
                refreshDeployment()
            }
            deploymentStatus?.text = result
        }
    }

    private fun openNative(route: NavigationRoute? = null, field: String? = null) {
        startActivity(Intent(this, MainActivity::class.java).apply {
            if (route != null) {
                action = Intent.ACTION_RUN
                putExtra(MainActivity.EXTRA_SETTINGS_ROUTE, route)
                putExtra(MainActivity.EXTRA_SETTINGS_FIELD, field)
                putExtra(MainActivity.EXTRA_RETURN_TO_SETTINGS, true)
            }
        })
    }

    private fun engineSettings(): List<Setting> = listOf(
        Setting("用户词典", "引擎", "字典 词库 学习 自造词 调权 重建") { userDictionary.open() },
        Setting("自定义短语", "引擎", "地址 工号 邮箱 自造词 导入 导出") { phraseSettings() },
        Setting("模糊音", "引擎", "模糊 拼音 口音 前后鼻音 平翘舌") { fuzzySettings() },
        Setting("语法模型", "引擎", "组句 长句 八股文 万象 RIME-LMDG") { grammarSettings() },
        Setting("词库与文件", "引擎", "目录 配置 存储路径") { openNative(NavigationRoute.Profile) },
    )

    private fun grammarSettings() {
        if (!InputOptions.grammarAvailable(this)) {
            showEngineHelp("语法模型", "此安装包未包含万象组句模型。雾凇仍可提供拼音候选。")
            return
        }
        val enabled = InputOptions.grammarRequested(this)
        val deployed = InputOptions.grammarDeployed()
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(style.dp(24), style.dp(8), style.dp(24), 0)
        }
        val current = when (deployed) {
            true -> "已启用"
            false -> "已关闭"
            null -> "等待部署"
        }
        val pending = if (deployed != null && enabled != deployed) " · 有待部署的修改" else ""
        description(panel, "当前状态 · $current$pending")
        description(panel, "万象简体 LTS 用于全拼和小鹤的长句排序。部署期间先完成正在输入的拼音。")
        var selected = enabled
        toggle(panel, "启用万象组句", enabled) { selected = it }
        AlertDialog.Builder(this).setTitle("语法模型").setView(panel)
            .setNegativeButton("取消", null)
            .setPositiveButton("保存并部署") { _, _ ->
                if (selected != enabled || selected != deployed) {
                    InputOptions.changed(this) { putBoolean("grammar", selected) }
                    open(Page.ADVANCED)
                    deploy()
                }
            }.show()
    }

    private fun showEngineHelp(title: String, message: String) {
        AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setNegativeButton("关闭", null)
            .setPositiveButton("词库与文件") { _, _ -> openNative(NavigationRoute.Profile) }.show()
    }

    private fun fuzzySettings() {
        val groups = InputOptions.Fuzzy.entries
        val selected = groups.map { InputOptions.fuzzy(this, it) }.toBooleanArray()
        AlertDialog.Builder(this).setTitle("模糊音 · 部署后生效")
            .setMultiChoiceItems(groups.map { it.label }.toTypedArray(), selected) { _, index, checked ->
                selected[index] = checked
            }.setNegativeButton("取消", null)
            .setPositiveButton("保存") { _, _ ->
                InputOptions.changed(this) { groups.forEachIndexed { index, group -> putBoolean(group.name, selected[index]) } }
                refreshDeployment()
            }.show()
    }

    private fun candidateCount() {
        val sizes = listOf(5, 7, 9)
        AlertDialog.Builder(this).setTitle("每页候选数 · 部署后生效")
            .setSingleChoiceItems(sizes.map(Int::toString).toTypedArray(), sizes.indexOf(InputOptions.count(this))) { dialog, index ->
                InputOptions.changed(this) { putInt("candidate_count", sizes[index]) }
                refreshDeployment()
                dialog.dismiss()
            }.setNegativeButton("关闭", null).show()
    }

    private fun resetInputSettings() {
        AlertDialog.Builder(this).setTitle("恢复默认输入设置？")
            .setMessage("将恢复候选数、模糊音、键盘尺寸、位置和按键反馈。词频、短语、术语和同步目录会保留。")
            .setNegativeButton("取消", null)
            .setPositiveButton("恢复") { _, _ ->
                InputOptions.reset(this)
                val keyboard = AppPrefs.defaultInstance().keyboard
                keyboard.heightScale.setValue(100)
                keyboard.candidateFontScale.setValue(100)
                keyboard.vibrateOnKeyPress.setValue(true)
                keyboard.soundOnKeyPress.setValue(false)
                keyboard.speakOnKeyPress.setValue(false)
                keyboard.speakOnCommit.setValue(false)
                refreshDeployment()
            }.show()
    }

    private fun phrases() = PhrasesDialog(this, style, ::refreshDeployment)

    private fun phraseSettings() {
        AlertDialog.Builder(this).setTitle("自定义短语")
            .setItems(arrayOf("搜索、编辑与权重排序", "导入 TSV", "导出 TSV")) { _, index ->
                when (index) {
                    0 -> phrases().open()
                    1 -> phraseImport.launch(arrayOf("text/*", "application/octet-stream"))
                    2 -> phraseExport.launch("随身输入-自定义短语.tsv")
                }
            }.setNegativeButton("关闭", null).show()
    }

    private fun privacySettings() {
        val info = packageManager.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
        val permissions = info.requestedPermissions.orEmpty().sorted()
        val panel = settingsDialogBody()
        description(panel, if (Manifest.permission.INTERNET !in permissions) "无 INTERNET 权限" else "安装包声明了 INTERNET 权限")
        description(panel, if (LearnedWords.hasBaseline(this)) "今日在本机记录到 ${LearnedWords.today(this)} 个新学词"
            else "首次扫描词频后开始统计新学词")
        description(panel, "开启后暂停学习、剪贴板历史和输入事件记录。词频同步也会暂停。")
        toggle(panel, "隐私模式", PrivacyControls.enabled) { PrivacyControls.setEnabled(it) }
        description(panel, permissions.joinToString("\n"))
        AlertDialog.Builder(this).setTitle("隐私与权限")
            .setView(android.widget.ScrollView(this).apply { addView(panel) })
            .setPositiveButton("关闭", null).show()
    }

    private fun clipboardSettings() {
        val prefs = AppPrefs.defaultInstance().clipboard
        val panel = settingsDialogBody()
        description(panel, "剪贴板历史只保存在本机。敏感标记、常见验证码、卡号与带标签的密码会跳过。")
        toggle(panel, "记录剪贴板历史", prefs.clipboardListening.getValue()) { prefs.clipboardListening.setValue(it) }
        action(panel, "历史容量　${prefs.clipboardLimit.getValue()} 条") {
            AlertDialog.Builder(this).setTitle("普通历史条数")
                .setItems(arrayOf("10", "30", "50")) { _, index ->
                    prefs.clipboardLimit.setValue(listOf(10, 30, 50)[index])
                    panel.findViewWithTag<Button>("history_limit")?.text = "历史容量　${prefs.clipboardLimit.getValue()} 条"
                }.show()
        }.tag = "history_limit"
        action(panel, "查看历史") { openNative(NavigationRoute.Clipboard) }.isEnabled = !PrivacyControls.enabled
        action(panel, "清空历史") {
            AlertDialog.Builder(this).setTitle("清空普通历史和置顶内容？")
                .setMessage("清空后无法恢复。")
                .setNegativeButton("取消", null)
                .setPositiveButton("清空") { _, _ ->
                    fileAction { ClipboardHelper.deleteAll(false); "已清空剪贴板历史。" }
                }.show()
        }
        AlertDialog.Builder(this).setTitle("剪贴板").setView(panel).setPositiveButton("关闭", null).show()
    }

    private fun settingsDialogBody() = style.column().apply {
        val edge = style.dp(16)
        setPadding(edge, 0, edge, edge)
    }

    private fun gifSettings() {
        val files = GifShelf.entries(this)
        val panel = settingsDialogBody()
        description(panel, "GIF 仅保存在本机。打开键盘工具可发送到支持 GIF 的输入框。最多 12 个，每个 2 MB。")
        val dialog = AlertDialog.Builder(this).setTitle("本地 GIF").setView(panel)
            .setNegativeButton("关闭", null)
            .setPositiveButton("添加 GIF") { _, _ -> gifImport.launch(arrayOf("image/gif")) }
            .create()
        if (files.isNotEmpty()) action(panel, "移除 GIF") {
            AlertDialog.Builder(this).setTitle("选择要移除的 GIF")
                .setItems(Array(files.size) { "GIF ${it + 1}" }) { _, index ->
                    AlertDialog.Builder(this).setTitle("移除 GIF ${index + 1}？")
                        .setNegativeButton("保留", null).setPositiveButton("移除") { _, _ ->
                            val removed = files[index].delete()
                            Toast.makeText(this, if (removed) "已从本机收藏移除。" else "未能移除。", Toast.LENGTH_SHORT).show()
                            dialog.dismiss()
                        }.show()
                }.show()
        }
        dialog.show()
    }

    private fun showNote(title: String, content: String) {
        AlertDialog.Builder(this).setTitle(title).setMessage(content).setPositiveButton("关闭", null).show()
    }

    private fun openUpdates() = openExternal("https://github.com/example.invalid/archived-input/releases")

    private fun openExternal(url: String) {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }.onFailure {
            Toast.makeText(this, "未找到可打开此页面的浏览器。", Toast.LENGTH_LONG).show()
        }
    }

    private fun selectVersionFile() = versionFile.launch(arrayOf("application/json", "text/plain"))

    private fun rememberVersionFile(uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
        if (runCatching { contentResolver.takePersistableUriPermission(uri, flags) }.isSuccess) {
            val preferences = getPreferences(MODE_PRIVATE)
            preferences.edit().putString("version_manifest", uri.toString()).apply()
        }
    }

    private fun compareVersion(uri: Uri) {
        lifecycleScope.launch {
            val message = try {
                val info = withContext(Dispatchers.IO) { JSONObject(readTextFile(uri, 16_384)) }
                val code = info.opt("versionCode") as? Int
                val name = info.optString("versionName")
                val sha256 = info.optString("sha256").lowercase()
                require(code != null && code > 0 && name.matches(Regex("[a-zA-Z0-9.+-]{1,40}")) &&
                    sha256.matches(Regex("[0-9a-f]{64}")))
                val state = when {
                    code > BuildConfig.VERSION_CODE -> "发现更高版本"
                    code == BuildConfig.VERSION_CODE -> "当前版本编号相同"
                    else -> "该清单属于较早版本"
                }
                "$state\n当前 ${BuildConfig.VERSION_NAME} · ${BuildConfig.VERSION_CODE}\n" +
                    "清单 $name · $code\n\n${info.optString("notes").take(1800)}\n\nSHA-256\n$sha256"
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                "无法读取版本清单（${error.javaClass.simpleName}）。请使用随发布提供的 version.json。"
            }
            showNote("检查更新", message)
        }
    }

    private fun readTextFile(uri: Uri, limit: Int): String {
        val bytes = checkNotNull(contentResolver.openInputStream(uri)).use { readBounded(it, limit) }
        return Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString()
    }

    private fun fileAction(operation: suspend () -> String) {
        lifecycleScope.launch {
            val result = try {
                withContext(Dispatchers.IO) { operation() }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                error.message ?: "操作失败，请检查文件格式和访问权限。"
            }
            refreshDeployment()
            if (page == Page.VOICE) render()
            Toast.makeText(this@UnifiedSettingsActivity, result, Toast.LENGTH_LONG).show()
        }
    }

    private fun settingsIndex(): List<Setting> {
        val prefs = AppPrefs.defaultInstance()
        val pages: List<Triple<String, NavigationRoute, PreferenceDelegateProvider>> = listOf(
            Triple("键盘布局", NavigationRoute.VirtualKeyboard, prefs.keyboard),
            Triple("候选栏", NavigationRoute.CandidatesWindow, prefs.candidates),
            Triple("剪贴板", NavigationRoute.Clipboard, prefs.clipboard),
            Triple("常规", NavigationRoute.General, prefs.general),
            Triple("主题配色", NavigationRoute.Theme, ThemeManager.prefs),
            Triple("进阶选项", NavigationRoute.Advanced, prefs.advanced),
        )
        return shortcuts() + listOf(
            Setting("离线语音", "语音", "麦克风 听写 识别 自动插入 语音整理") { open(Page.VOICE) },
            Setting("术语表", "语音", "名词 热词 纠错") { open(Page.VOICE) },
            Setting("词频与同步", "词频", "USB Drive 云盘 自动同步") { open(Page.SYNC) },
            Setting("单手模式", "外观", "左手 右手 键盘位置") { oneHandSettings() },
            Setting("悬浮键盘", "外观", "浮动 移动 拖动 停靠") { open(Page.APPEARANCE) },
            Setting("大屏自动分体", "外观", "平板 分屏 两边") { open(Page.APPEARANCE) },
            Setting("长按候选显示来源", "外观", "候选 词频 解释") { open(Page.APPEARANCE) },
            Setting("最近学习", "词频", "学习 词频 清除") { showLearned() },
            Setting("恢复默认输入设置", "高级", "重置 默认设置") { resetInputSettings() },
            Setting("诊断与自检", "高级", "性能 日志 测试 导出") {
                startActivity(Intent(this, DiagnosticsActivity::class.java))
            },
            Setting("部署词库", "高级", "更新版本") { open(Page.ADVANCED) },
            Setting("剪贴板", "高级", "复制 粘贴 历史") { clipboardSettings() },
            Setting("本地 GIF", "高级", "表情 动图 图片") { gifSettings() },
            Setting("版本与更新", "高级", "检查更新 日志 回滚 APK 安装") { open(Page.ADVANCED) },
            Setting("隐私", "高级", "权限 无网 学习 无痕") { privacySettings() },
        ) + listOfNotNull(
            Setting("离线翻译", "高级", "英译中 中译英") { startActivity(Intent(this, TranslationActivity::class.java)) }
                .takeIf { Build.VERSION.SDK_INT >= 28 },
        ) + engineSettings() + pages.flatMap { (name, route, provider) ->
            val managed = setOf(prefs.keyboard.vibrateOnKeyPress.key, prefs.keyboard.soundOnKeyPress.key)
            provider.preferenceDelegatesUi.filterNot { it.key in managed }.map { pref ->
                Setting(getString(pref.title), name) { openNative(route, pref.key) }
            }
        }
    }

    private fun searchPage() {
        heading(body, "搜索设置", 24)
        val input = EditText(this).apply {
            hint = "输入设置名称"
            isSingleLine = true
            textSize = 16f
            setTextColor(style.ink)
            setHintTextColor(style.muted)
            setPadding(style.dp(12), 0, style.dp(12), 0)
            minHeight = style.dp(50)
            background = style.fill(style.surface, 13)
            imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_EXTRACT_UI
        }
        style.add(body, input, 10)
        action(body, "返回设置") {
            searching = false
            render()
        }
        val results = style.column()
        style.add(body, results, 6)
        val index = settingsIndex()
        fun showMatches(query: String) {
            val words = query.trim().lowercase().split(Regex("\\s+")).filter(String::isNotEmpty)
            val matches = index.filter { item ->
                val haystack = "${item.title} ${item.group} ${item.keywords}".lowercase()
                words.all(haystack::contains)
            }.sortedBy { item -> if (item.title.startsWith(query.trim(), ignoreCase = true)) 0 else 1 }
                .distinctBy { it.title }
                .take(16)
            results.removeAllViews()
            if (matches.isEmpty()) description(results, "没有找到设置，试试简短名称。")
            for (item in matches) action(results, "${item.title} · ${item.group}") { item.open() }
        }
        input.doAfterTextChanged { query ->
            if (query != null && BaseInputConnection.getComposingSpanStart(query) < 0) {
                showMatches(query.toString())
            }
        }
        showMatches("")
        input.requestFocus()
        input.post { getSystemService(InputMethodManager::class.java).showSoftInput(input, 0) }
    }

    private fun keyboardSetup(): KeyboardSetup {
        val own = ComponentName(this, TrimeInputMethodService::class.java)
        val current = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.let(ComponentName::unflattenFromString) == own
        if (current) return KeyboardSetup.ACTIVE
        val manager = getSystemService(InputMethodManager::class.java)
        return if (manager.enabledInputMethodList.any { ComponentName.unflattenFromString(it.id) == own }) {
            KeyboardSetup.SELECT
        } else KeyboardSetup.DISABLED
    }

    private fun refreshKeyboardStatus() {
        refreshDeployment()
        val label = keyboardState ?: return
        val setup = keyboardSetup()
        label.text = when (setup) {
            KeyboardSetup.ACTIVE -> "正在使用随身输入。"
            KeyboardSetup.SELECT -> "在系统键盘列表里选中随身输入。"
            KeyboardSetup.DISABLED -> "在安卓设置中启用随身输入，然后返回。"
        }
        setupButton?.visibility = if (setup == KeyboardSetup.ACTIVE) View.GONE else View.VISIBLE
        setupButton?.text = when (setup) {
            KeyboardSetup.ACTIVE -> ""
            KeyboardSetup.SELECT -> "选择随身输入"
            KeyboardSetup.DISABLED -> "启用随身输入"
        }
        findViewById<Button>(SWITCH_BUTTON)?.visibility = if (setup == KeyboardSetup.ACTIVE) View.VISIBLE else View.GONE
        val test = findViewById<EditText>(TEST_FIELD) ?: return
        test.isEnabled = setup == KeyboardSetup.ACTIVE && preparation == Preparation.READY
        test.hint = when (preparation) {
            Preparation.LOADING -> "正在准备离线词库…"
            Preparation.READY -> if (test.isEnabled) "点这里试打中文或英文" else "选择随身输入后，可在这里试打"
            Preparation.FAILED -> "词库准备中断，请重试"
        }
        val retry = findViewById<Button>(RETRY_BUTTON) ?: return
        retry.visibility = if (preparation == Preparation.FAILED) View.VISIBLE else View.GONE
    }

    private fun enableKeyboard() {
        if (keyboardSetup() == KeyboardSetup.DISABLED) {
            keyboardSettings.launch(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        } else {
            getSystemService(InputMethodManager::class.java).showInputMethodPicker()
        }
    }

    private fun showPendingPicker() {
        if (!pickerPending || !hasWindowFocus()) return
        pickerPending = false
        if (page == Page.KEYBOARD && keyboardSetup() == KeyboardSetup.SELECT) enableKeyboard()
    }

    private fun voicePage() {
        val card = section("离线语音")
        val prefs = getSharedPreferences("unified_voice", MODE_PRIVATE)
        description(card, "点键盘上的麦克风开始听写。术语有歧义时会先显示预览。")
        val model = runCatching { VoiceEngine.name(assets) }.getOrDefault("")
        description(card, "${if (model == "sensevoice") "SenseVoice INT8" else "离线模型"} · ${VoiceRuntime.INSTANCE.state(assets)}")
        if (!PrivacyControls.enabled && prefs.contains("last_response_ms")) {
            val timing = buildList {
                add("停止到结果 ${prefs.getLong("last_response_ms", 0)} ms")
                if (prefs.contains("last_first_ms") && prefs.getLong("last_first_ms", -1) >= 0) {
                    add("首段 ${prefs.getLong("last_first_ms", 0)} ms")
                }
                if (prefs.contains("last_insert_ms")) add("到插入 ${prefs.getLong("last_insert_ms", 0)} ms")
            }
            description(card, timing.joinToString(" · "))
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            action(card, "允许麦克风", true) {
                if (getPreferences(0).getBoolean("asked_mic", false) &&
                    !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$packageName")))
                } else {
                    getPreferences(0).edit().putBoolean("asked_mic", true).apply()
                    micPermission.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        } else {
            val ready = keyboardSetup() == KeyboardSetup.ACTIVE
            action(card, if (ready) "在试打框试用语音" else "设置键盘后试用", true) {
                open(Page.KEYBOARD)
                findViewById<EditText>(TEST_FIELD).let { edit ->
                    if (edit.isEnabled) {
                        edit.requestFocus()
                        edit.post { getSystemService(InputMethodManager::class.java).showSoftInput(edit, InputMethodManager.SHOW_IMPLICIT) }
                    }
                }
            }
        }
        if (feedback.isNotBlank()) description(card, feedback)

        val terms = VoiceTermsDialog(this, style, prefs, ::render) { phrases().edit(suggestedText = it) }
        val common = section("常用术语")
        description(common, "人名或术语反复听错时，填入识别结果和正确写法。")
        action(common, "添加术语") { terms.showEditor() }
        val count = terms.count
        if (count > 0) action(common, "管理术语（$count 条）") { terms.showList() }
        action(common, "从最近的术语建议添加") { terms.showSuggestions() }
        action(common, "导入术语 TXT") {
            termsImport.launch(arrayOf("text/*", "application/octet-stream"))
        }
        description(common, "TXT 每行填写「识别写法=正确写法」。")

        val controls = section("录音")
        pauseSetting(controls, prefs)
        toggle(controls, "连续听写", prefs.getBoolean(InlineVoice.CONTINUOUS, false)) {
            prefs.edit().putBoolean(InlineVoice.CONTINUOUS, it).apply()
        }
        description(controls, "停顿时继续录音，最多两分钟。点停止后分段识别。")
        toggle(controls, "点麦克风直接录音", prefs.getBoolean("start_on_tap", true)) {
            prefs.edit().putBoolean("start_on_tap", it).apply()
        }
        toggle(controls, "听写后自动插入", prefs.getBoolean("insert_on_stop", true)) {
            prefs.edit().putBoolean("insert_on_stop", it).apply()
        }
        description(controls, "收到术语建议或编辑框无法撤回整理时，会先预览。自动插入整理稿后可点「换回原文」。")

        val context = section("文字整理")
        toggle(context, "自动整理听写结果", prefs.getBoolean("polish", true)) {
            prefs.edit().putBoolean("polish", it).apply()
        }
        description(context, "会清理重复口癖和明确的改口，并排齐清单。预览里可以切回原文。")
        toggle(context, "数字与时间用数字显示", prefs.getBoolean(InlineVoice.NORMALIZE_NUMBERS, false)) {
            prefs.edit().putBoolean(InlineVoice.NORMALIZE_NUMBERS, it).apply()
        }
        description(context, "开启整理后，明确的时间和金额可以写成「15:30」和「2300 元」。")
        toggle(context, "参考输入框里的前文", prefs.getBoolean("context", true)) {
            prefs.edit().putBoolean("context", it).apply()
        }
        description(context, "参考光标前最多 96 个字符生成术语建议。识别和整理都在手机上完成。")
        toggle(context, "记住我采用的术语建议", prefs.getBoolean(InlineVoice.REMEMBER_CORRECTIONS, true)) {
            prefs.edit().putBoolean(InlineVoice.REMEMBER_CORRECTIONS, it).apply()
        }
        description(context, "选用一条术语建议并插入后，相同场景下会尝试直接使用。仅保存术语规则。")
        val remembered = prefs.getStringSet(InlineVoice.CORRECTIONS, emptySet()).orEmpty()
        if (remembered.isNotEmpty()) {
            action(context, "清除已记住的术语建议（${remembered.size} 条）") {
                AlertDialog.Builder(this)
                    .setTitle("清除术语建议记录？")
                    .setNegativeButton("取消", null)
                    .setPositiveButton("清除") { _, _ ->
                        prefs.edit().remove(InlineVoice.CORRECTIONS).apply()
                        render()
                    }
                    .show()
            }
        }
    }

    private fun pauseSetting(parent: LinearLayout, prefs: SharedPreferences) {
        val choices = arrayOf("快速 · 0.9 秒", "标准 · 1.7 秒", "长段 · 3 秒", "手动停止")
        val modes = InlineVoice.EndMode.values()
        action(parent, "结束录音 · ${choices[InlineVoice.EndMode.read(prefs).ordinal]}") {
            AlertDialog.Builder(this)
                .setTitle("说完多久开始识别？")
                .setSingleChoiceItems(choices, InlineVoice.EndMode.read(prefs).ordinal) { dialog, index ->
                    modes[index].save(prefs)
                    dialog.dismiss()
                    render()
                }
                .setNegativeButton("取消", null)
                .show()
        }
        description(parent, "快速适合短句，长段给思考留出时间。每段最多 60 秒，也可以随时点停止。")
    }

    private fun chooseUsbFolder() {
        usbFolder.launch(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            val folder = if (packageName.endsWith(".qa")) "SuishenInputExchangeQA" else "SuishenInputExchange"
            putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI,
                android.provider.DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Download/$folder"))
        })
    }

    private fun syncPage() {
        val card = section("USB 词频交换")
        val folder = LearningSync.usbFolderName(this)
        if (folder == null) {
            val folderName = if (packageName.endsWith(".qa")) "SuishenInputExchangeQA" else "SuishenInputExchange"
            description(card, "在 Windows 启用随身输入同步，或手动把两份电脑快照复制到「下载/$folderName」。首次使用需授权这个文件夹。")
            action(card, "选择交换文件夹", true, ::chooseUsbFolder).isEnabled = !busy
        } else {
            description(card, "正在使用「$folder」。自动检查开启时，无需每次点「再次交换」。")
            action(card, "再次交换", true) { transfer { LearningSync.usb(this) } }.isEnabled = !busy
            action(card, "更换文件夹", block = ::chooseUsbFolder).isEnabled = !busy
        }
        toggle(card, "自动检查 USB 交换目录", LearningSync.usbAutomatic(this)) { LearningSync.setUsbAutomatic(this, it) }
        description(card, "授权后，安卓大约每 15 分钟安排一次检查，输入期间会推迟。也可以随时手动交换。")

        val files = section("词频管理")
        action(files, "合并规则 · ${LearningSync.strategy(this).title}") { mergeRule() }.isEnabled = !busy
        action(files, "最近 7 天新学词") { showLearned() }.isEnabled = !busy && !PrivacyControls.enabled
        action(files, "交换记录") { exchangeHistory() }
        action(files, "备份词频、短语和术语") { backupExport.launch("随身输入-词频备份.zip") }.isEnabled = !busy
        action(files, "从 ZIP 恢复") {
            backupImport.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
        }.isEnabled = !busy && !PrivacyControls.enabled

        val report = if (busy) "正在检查并合并词频…" else feedback.ifEmpty { LearningSync.lastResult(this) }
        if (report.isNotBlank()) {
            val status = description(section("最近操作"), report)
            status.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }

        val bound = LearningSync.connected(this)
        val hasDrive = runCatching { packageManager.getApplicationInfo("com.google.android.apps.docs", 0) }.isSuccess
        if (!bound && !hasDrive) return
        val cloud = section("Google Drive")
        description(cloud, if (bound) "已连接。安卓会在有网络时约每小时安排同步。"
            else "登录 Drive 后，选择同一交换目录的四份快照，即可开启自动同步。")
        action(cloud, if (bound) "立即同步" else "连接四份 Drive 快照", true) {
            if (bound) transfer { LearningSync.drive(this) }
            else drivePicker.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            })
        }.isEnabled = !busy
        if (bound) action(cloud, "断开 Drive") { transfer { LearningSync.disconnectDrive(this) } }.isEnabled = !busy
    }

    private fun mergeRule() {
        val modes = LearningSync.Strategy.entries
        AlertDialog.Builder(this).setTitle("词频合并规则")
            .setSingleChoiceItems(modes.map { it.title }.toTypedArray(), LearningSync.strategy(this).ordinal) { dialog, index ->
                LearningSync.setStrategy(this, modes[index])
                dialog.dismiss()
                render()
            }.setNeutralButton("说明") { _, _ ->
                showEngineHelp("合并规则",
                    "取大沿用 Rime，保留绝对次数较大的记录。按输入次数优先采用已有选词。按快照时间优先使用已校验的最新修改时间。Rime 保留更强记录时，交换详情会标出条数。")
            }.setNegativeButton("关闭", null).show()
    }

    private fun exchangeHistory() {
        val entries = LearningSync.recentResults(this)
        val summary = (0 until entries.length()).joinToString("\n\n") { index ->
            val entry = entries.getJSONObject(index)
            val date = java.text.DateFormat.getDateTimeInstance().format(java.util.Date(entry.getLong("recorded_at")))
            val rows = listOf("zh" to "中文", "en" to "英文").joinToString("\n") { (key, label) ->
                val counts = entry.getJSONObject(key)
                "$label  新增 ${counts.getInt("added")} · 冲突 ${counts.getInt("conflicts")} · 跳过 ${counts.getInt("skipped")} · 本机保留 ${counts.getInt("native_retained")}"
            }
            "$date  ${entry.getString("channel")} · ${entry.getString("strategy")}\n$rows"
        }
        showEngineHelp("最近交换记录", summary.ifEmpty { "完成第一次词频交换后，记录会显示在这里。" })
    }

    private fun showLearned() {
        val panel = settingsDialogBody()
        val message = description(panel, "正在扫描本机词频…")
        val dialog = AlertDialog.Builder(this).setTitle("最近 7 天新学词")
            .setView(android.widget.ScrollView(this).apply { addView(panel) })
            .setPositiveButton("关闭", null).show()
        lifecycleScope.launch {
            try {
                LearningSync.refreshLearned(this@UnifiedSettingsActivity)
                if (!dialog.isShowing) return@launch
                val words = withContext(Dispatchers.IO) { LearnedWords.recent(this@UnifiedSettingsActivity) }
                message.text = if (words.isEmpty()) "暂无新学词。首次扫描建立基线，之后统计在这台手机新出现的学习记录。"
                    else "扫描记录 ${words.size} 条 · 点词条可从本机学习词频中移除"
                for (word in words.take(100)) action(panel, "${word.text} · ${word.dictionary.title} · ${word.code}") {
                    AlertDialog.Builder(this@UnifiedSettingsActivity).setTitle("移除「${word.text}」的学习记录？")
                        .setMessage("作用于当前编码的学习词频。词库原有的候选仍可使用。")
                        .setNegativeButton("取消", null)
                        .setPositiveButton("移除") { _, _ ->
                            dialog.dismiss()
                            transfer { LearningSync.forgetLearned(this@UnifiedSettingsActivity, word); "已回读并确认移除该词频。" }
                        }.show()
                }
                if (words.size > 100) description(panel, "显示最近观察到的 100 条。")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                message.text = LearningSync.errorMessage(error)
            }
        }
    }

    private fun transfer(block: suspend () -> String) {
        if (busy) return
        busy = true
        render()
        lifecycleScope.launch {
            try {
                feedback = block()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                feedback = LearningSync.errorMessage(error)
                LearningSync.recordFailure(this@UnifiedSettingsActivity, error)
            } finally {
                busy = false
                if (page == Page.SYNC) render()
            }
            if (page != Page.SYNC) Toast.makeText(this@UnifiedSettingsActivity, feedback, Toast.LENGTH_LONG).show()
        }
    }

    private fun heading(parent: LinearLayout, text: String, size: Int) {
        style.add(parent, style.label(text, size, style.ink, true).apply {
            if (android.os.Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        }, 0)
    }

    private fun section(title: String): LinearLayout = style.column().also { card ->
        val padding = style.dp(14)
        card.setPadding(padding, padding, padding, padding)
        card.background = style.fill(style.surface, 19)
        style.add(body, card, 12)
        heading(card, title, 18)
    }

    private fun description(parent: LinearLayout, text: String): TextView =
        style.label(text, 15, style.muted, false).also { style.add(parent, it, 5) }

    private fun action(parent: LinearLayout, text: String, primary: Boolean = false, block: () -> Unit): Button =
        style.button(text, primary) { block() }.also { style.add(parent, it, 9) }

    private fun toggle(parent: LinearLayout, text: String, checked: Boolean, update: (Boolean) -> Unit) {
        val switch = android.widget.Switch(this).apply {
            this.text = text
            setTextColor(style.ink)
            textSize = 15f
            isChecked = checked
            minHeight = style.dp(48)
            thumbTintList = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(style.accent, style.muted),
            )
            setOnCheckedChangeListener { _, on -> update(on) }
        }
        parent.addView(switch, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }

    companion object {
        private val TEST_FIELD = View.generateViewId()
        private val RETRY_BUTTON = View.generateViewId()
        private val SWITCH_BUTTON = View.generateViewId()
    }
}
