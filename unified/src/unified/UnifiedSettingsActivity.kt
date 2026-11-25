// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.database.ContentObserver
import android.graphics.Rect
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
import androidx.lifecycle.lifecycleScope
import com.osfans.trime.BuildConfig
import com.osfans.trime.daemon.RimeDaemon
import com.osfans.trime.data.prefs.AppPrefs
import com.osfans.trime.data.prefs.PreferenceDelegateProvider
import com.osfans.trime.data.theme.ThemeManager
import com.osfans.trime.ime.core.TrimeInputMethodService
import com.osfans.trime.ui.main.MainActivity
import com.osfans.trime.ui.main.NavigationRoute
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import local.rime.ui.UiStyle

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
    private var preparation = Preparation.LOADING
    private var pickerPending = false
    private var searching = false
    private lateinit var leaveSearch: OnBackPressedCallback
    private var deploymentBusy = false
    private var deploymentStatus: TextView? = null
    private var deploymentButton: Button? = null
    private var deploymentWarnings: Button? = null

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
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        open(if (intent.getBooleanExtra("voice", false)) Page.VOICE else Page.KEYBOARD)
    }

    override fun onStart() {
        super.onStart()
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
                        if (ready) awaitCancellation()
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
        body = style.activityPage(this)
        body.isFocusableInTouchMode = true
        body.requestFocus()
        keyboardState = null
        setupButton = null
        deploymentStatus = null
        deploymentButton = null
        deploymentWarnings = null
        if (searching) {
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
        style.add(body, header, 0)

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
        style.add(body, tabs, 14)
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
        keyboardState = description(card, "")
        setupButton = action(card, "启用随身输入", true) { enableKeyboard() }

        val test = EditText(this).apply {
            id = TEST_FIELD
            setText(testDraft)
            textSize = 16f
            setTextColor(style.ink)
            setHintTextColor(style.muted)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            minHeight = style.dp(66)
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
        val practiceActions = LinearLayout(this)
        gridButton(practiceActions, "清空") { test.text.clear() }
        gridButton(practiceActions, "复制") {
            if (!test.text.isNullOrEmpty()) getSystemService(android.content.ClipboardManager::class.java)
                .setPrimaryClip(android.content.ClipData.newPlainText("试打结果", test.text.toString()))
        }
        style.add(card, practiceActions, 6)
        action(card, "重试准备词库") { prepareKeyboard() }.id = RETRY_BUTTON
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

    private fun shortcuts(): List<Setting> {
        val keyboard = AppPrefs.defaultInstance().keyboard
        return listOf(
            Setting("键盘布局", "键盘", "布局 九宫格 横屏 全键盘") { openNative(NavigationRoute.VirtualKeyboard) },
            Setting("候选栏", "键盘", "候选数量 候选数 排列") {
                openNative(NavigationRoute.VirtualKeyboard, keyboard.horizontalCandidateMode.key)
            },
            Setting("候选字号", "外观", "字体 大小 字号") { openNative(NavigationRoute.VirtualKeyboard, keyboard.candidateFontScale.key) },
            Setting("键盘高度", "外观", "按键大小 高矮") { openNative(NavigationRoute.VirtualKeyboard, keyboard.heightScale.key) },
            Setting("按键振动", "外观", "震动 触感") { open(Page.APPEARANCE) },
            Setting("按键音", "外观", "声音 音效") { open(Page.APPEARANCE) },
            Setting("主题配色", "外观", "深色 夜间 暗黑 亮色") { openNative(NavigationRoute.Theme) },
            Setting("输入方案", "高级", "雾凇 拼音 英文") { openNative(NavigationRoute.SchemaList) },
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
        val card = section("尺寸与配色")
        for (item in shortcuts().filter { it.title in setOf("候选字号", "键盘高度", "主题配色") }) {
            action(card, item.title, block = item.open)
        }
    }

    private fun advancedPage() {
        val card = section("词库与工具")
        action(card, "输入方案") { openNative(NavigationRoute.SchemaList) }
        action(card, "剪贴板") { openNative(NavigationRoute.Clipboard) }
        action(card, "诊断与自检") { startActivity(Intent(this, DiagnosticsActivity::class.java)) }
        val catalog = section("引擎设置")
        for (setting in engineSettings()) action(catalog, setting.title) { setting.open() }
        action(catalog, "常规") { openNative(NavigationRoute.General) }
        action(catalog, "悬浮候选窗口") { openNative(NavigationRoute.CandidatesWindow) }
        action(catalog, "键盘布局与方案") { openNative() }
        action(catalog, "进阶选项") { openNative(NavigationRoute.Advanced) }
        deploymentCard()
        val version = section("版本与更新")
        description(version, "当前版本 ${BuildConfig.VERSION_NAME}")
        description(version, "下载同一签名的新版安装包，打开后点「更新」，可保留现有设置和学习词频。")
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
            val result = try {
                withContext(Dispatchers.IO) {
                    val session = RimeDaemon.createSession(sessionKey)
                    try {
                        session.runOnReady { deploy() }
                    } finally {
                        RimeDaemon.destroySession(sessionKey)
                    }
                }
                "词库部署已完成"
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                "词库部署失败，可到诊断页核对"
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
        Setting("用户词典", "引擎", "字典 词库 学习 自造词") { openNative(NavigationRoute.UserDict) },
        Setting("模糊音", "引擎", "模糊 拼音 口音 前后鼻音 平翘舌") {
            showEngineHelp(
                "模糊音",
                "在「词库与文件」打开应用数据目录，用编辑器修改 rime_ice.custom.yaml 的 speller/algebra 规则。保存后回到「高级」点「部署词库」。",
            )
        },
        Setting("语法模型", "引擎", "组句 长句 八股文 万象 RIME-LMDG") {
            val model = if (assets.list("rime").orEmpty().contains("wanxiang-lts-zh-hans.gram")) {
                "此安装包包含万象简体 LTS。"
            } else {
                "此安装包需要另外准备语法模型文件。"
            }
            showEngineHelp(
                "语法模型",
                "${model}组句模型由 rime_ice.custom.yaml 的 grammar/language 指定。修改配置后回到「高级」点「部署词库」。",
            )
        },
        Setting("词库与文件", "引擎", "目录 配置 存储路径") { openNative(NavigationRoute.Profile) },
    )

    private fun showEngineHelp(title: String, message: String) {
        AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setNegativeButton("关闭", null)
            .setPositiveButton("词库与文件") { _, _ -> openNative(NavigationRoute.Profile) }.show()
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
            Setting("诊断与自检", "高级", "性能 日志 测试 导出") {
                startActivity(Intent(this, DiagnosticsActivity::class.java))
            },
            Setting("部署词库", "高级", "更新版本") { open(Page.ADVANCED) },
            Setting("剪贴板", "高级", "复制 粘贴 历史") { openNative(NavigationRoute.Clipboard) },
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
        description(card, "点键盘上的麦克风开始听写。说完核对结果，再插入当前输入框。")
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

        val prefs = getSharedPreferences("unified_voice", MODE_PRIVATE)
        val terms = VoiceTermsDialog(this, style, prefs, ::render)
        val common = section("常用术语")
        description(common, "人名或术语反复听错时，填入识别结果和正确写法。")
        action(common, "添加术语") { terms.showEditor() }
        val count = terms.count
        if (count > 0) action(common, "管理术语（$count 条）") { terms.showList() }

        val controls = section("录音")
        pauseSetting(controls, prefs)
        toggle(controls, "点麦克风直接录音", prefs.getBoolean("start_on_tap", true)) {
            prefs.edit().putBoolean("start_on_tap", it).apply()
        }
        toggle(controls, "听写后自动插入", prefs.getBoolean("insert_on_stop", false)) {
            prefs.edit().putBoolean("insert_on_stop", it).apply()
        }
        description(controls, "遇到术语建议时仍会打开预览，等你确认。")

        val context = section("文字整理")
        toggle(context, "自动整理听写结果", prefs.getBoolean("polish", true)) {
            prefs.edit().putBoolean("polish", it).apply()
        }
        description(context, "去掉部分语气词，整理明确的改口和列表，并修正有明确上下文的术语。预览时可查看原文。")
        toggle(context, "参考输入框里的前文", prefs.getBoolean("context", true)) {
            prefs.edit().putBoolean("context", it).apply()
        }
        description(context, "参考光标前最多 96 个字符生成术语建议。识别和整理都在手机上完成。")
        toggle(context, "记住我采用的术语建议", prefs.getBoolean(InlineVoice.REMEMBER_CORRECTIONS, false)) {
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
        })
    }

    private fun syncPage() {
        val card = section("USB 词频交换")
        val folder = LearningSync.usbFolderName(this)
        if (folder == null) {
            description(card, "把两份电脑词频快照复制到「下载」里的一个子文件夹，再选择它。")
            action(card, "选择交换文件夹", true, ::chooseUsbFolder).isEnabled = !busy
        } else {
            description(card, "正在使用「$folder」。复制新的电脑快照后，点「再次交换」。")
            action(card, "再次交换", true) { transfer { LearningSync.usb(this) } }.isEnabled = !busy
            action(card, "更换文件夹", block = ::chooseUsbFolder).isEnabled = !busy
        }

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
