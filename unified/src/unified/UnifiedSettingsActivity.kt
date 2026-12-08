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
import android.os.SystemClock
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
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.widget.doAfterTextChanged
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.osfans.trime.BuildConfig
import com.osfans.trime.R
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import local.rime.ui.UiStyle
import org.json.JSONObject
import timber.log.Timber

class UnifiedSettingsActivity : LocalizedActivity() {
    private enum class Page(val chinese: String, val english: String) {
        KEYBOARD("键盘", "Keyboard"), VOICE("语音", "Voice"), SYNC("词频", "Sync"),
        APPEARANCE("外观", "Theme"), ADVANCED("高级", "Advanced"),
        PACKS("离线增强包", "Offline packs")
    }
    private enum class Group(val page: Page, val chinese: String, val english: String) {
        TYPING(Page.KEYBOARD, "输入与候选", "Typing and candidates"),
        EDITING(Page.KEYBOARD, "编辑与剪贴板", "Editing and clipboard"),
        SIZE(Page.APPEARANCE, "尺寸与配色", "Size and colors"),
        POSITION(Page.APPEARANCE, "键盘位置", "Keyboard position"),
        FEEDBACK(Page.APPEARANCE, "按键反馈与朗读", "Key feedback and speech"),
        SHORT(Page.VOICE, "长按空格", "Hold the spacebar"),
        RECORDING(Page.VOICE, "录音", "Recording"),
        RECOGNITION(Page.VOICE, "识别", "Recognition"),
        TERMS(Page.VOICE, "术语与上下文", "Terms and context"),
        OUTPUT(Page.VOICE, "输出与校对", "Output and review"),
        USB(Page.SYNC, "USB 词频交换", "Sync learned words over USB"),
        DICTIONARY(Page.SYNC, "词典与短语", "Dictionary and phrases"),
        LANGUAGE(Page.ADVANCED, "界面语言与隐私", "App language and privacy"),
        MAINTENANCE(Page.ADVANCED, "维护与诊断", "Maintenance and diagnostics"),
        VERSION(Page.ADVANCED, "版本与更新", "Version and updates"),
    }
    private enum class Preparation { LOADING, READY, FAILED }
    private enum class KeyboardSetup { DISABLED, SELECT, ACTIVE }
    private fun t(zh: String, en: String) = UiLanguage.text(this, zh, en)

    private lateinit var style: UiStyle
    private lateinit var body: LinearLayout
    private val groups = mutableMapOf<Group, LinearLayout>()
    private var page = Page.KEYBOARD
    private var packsBackPage = Page.KEYBOARD
    private var busy = false
    private var feedback = ""
    private var keyboardState: TextView? = null
    private var keyboardDetails: TextView? = null
    private var setupButton: Button? = null
    private var practiceCard: LinearLayout? = null
    private var testDraft = ""
    private var practiceHint: TextView? = null
    private var practicePrompt = ""
    private var preparation = Preparation.LOADING
    private var pickerPending = false
    private var searching = false
    private lateinit var backInSettings: OnBackPressedCallback
    private var deploymentBusy = false
    private var deploymentStarted = 0L
    private var deploymentStatus: TextView? = null
    private var deploymentProgress: android.widget.ProgressBar? = null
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
        feedback = if (allowed) t("麦克风已允许。打开键盘即可使用离线语音。", "Microphone access granted. Open the keyboard to use offline dictation.") else t("麦克风未授权，可在系统应用设置中开启。", "To enable the microphone, allow access in Android settings.")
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
            t("已导入 $count 条新短语，部署后生效。", "Imported $count phrases. Deploy the dictionary to use them.")
        }
    }

    private val enhancementImport = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) installEnhancement(uri)
    }

    private val termsImport = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) fileAction {
            val prefs = getSharedPreferences("unified_voice", MODE_PRIVATE)
            val count = VoiceTermsDialog.mergeTerms(prefs, readTextFile(uri, 32_768))
            t("已加入 $count 条术语。已有写法保留。", "Added $count terms and kept existing spellings.")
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
        if (uri != null) AlertDialog.Builder(this).setTitle(t("合并备份？", "Merge this backup?"))
            .setMessage(t("会读取并校验两种词频、短语和语音术语。本机已有的自定义短语与术语优先。", "Checks both learning dictionaries, phrases and voice terms. Your current phrases and terms take priority."))
            .setNegativeButton(t("取消", "Cancel"), null)
            .setPositiveButton(t("合并", "Merge")) { _, _ ->
                transfer { withContext(Dispatchers.IO) { ProfileBackup.restore(this@UnifiedSettingsActivity, uri) } }
            }.show()
    }

    private val phraseExport = registerForActivityResult(ActivityResultContracts.CreateDocument("text/tab-separated-values")) { uri ->
        if (uri != null) fileAction {
            checkNotNull(contentResolver.openOutputStream(uri, "wt")).bufferedWriter().use {
                it.write(PersonalPhrases.formatted(PersonalPhrases.read(this)))
            }
            t("已导出自定义短语。", "Custom phrases exported.")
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
        packsBackPage = savedInstanceState?.getString("packs_back")?.let { Page.valueOf(it) } ?: Page.KEYBOARD
        onBackPressedDispatcher.addCallback(this, enabled = false) {
            if (searching) closeSearch() else open(packsBackPage)
        }.also { backInSettings = it }
        render()
        openRequestedSettings()
        prepareKeyboard()
        lifecycleScope.launch { ImeDiagnostics.trialStats.collect { updatePracticeHint() } }
        lifecycleScope.launch { ImeDiagnostics.deploymentStage.collect { refreshDeployment() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        open(if (intent.getBooleanExtra("voice", false)) Page.VOICE else Page.KEYBOARD)
        openRequestedSettings()
    }

    private fun openRequestedSettings() {
        if (intent.getBooleanExtra(CLIPBOARD_SETTINGS, false)) {
            intent.removeExtra(CLIPBOARD_SETTINGS)
            clipboardSettings()
        } else if (intent.getBooleanExtra(ENHANCEMENT_SETTINGS, false)) {
            intent.removeExtra(ENHANCEMENT_SETTINGS)
            open(Page.PACKS)
        }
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
        outState.putString("packs_back", packsBackPage.name)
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

    private fun open(target: Page, group: Group? = null) {
        if (target == page && !searching) {
            if (group != null) scrollTo(group)
            return
        }
        rememberDraft()
        pickerPending = false
        hideKeyboard()
        searching = false
        if (target == Page.PACKS && page != Page.PACKS) packsBackPage = page
        page = target
        feedback = ""
        render(keepPosition = false)
        if (group != null) scrollTo(group)
    }

    private fun settingsScroll() = (body.parent as? View)?.parent as? ScrollView

    private fun scrollTo(group: Group) {
        val card = groups[group] ?: return
        settingsScroll()?.let { scroll -> scroll.post { scroll.scrollTo(0, card.top) } }
    }

    private fun groupName(group: Group) = t(group.chinese, group.english)

    private fun hideKeyboard() {
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(window.decorView.windowToken, 0)
    }

    private fun closeSearch() {
        hideKeyboard()
        searching = false
        render(keepPosition = false)
    }

    private fun render(keepPosition: Boolean = true) {
        val position = if (keepPosition && ::body.isInitialized) settingsScroll()?.scrollY ?: 0 else 0
        backInSettings.isEnabled = searching || page == Page.PACKS
        groups.clear()
        style = UiStyle(this)
        val navigation = if (searching) null else style.column()
        body = style.activityPage(this, navigation)
        body.isFocusableInTouchMode = true
        body.requestFocus()
        keyboardState = null
        keyboardDetails = null
        setupButton = null
        practiceCard = null
        practiceHint = null
        deploymentStatus = null
        deploymentProgress = null
        deploymentButton = null
        deploymentWarnings = null
        if (navigation == null) {
            searchPage()
            return
        }
        val header = LinearLayout(this).apply { gravity = android.view.Gravity.CENTER_VERTICAL }
        if (page == Page.PACKS) {
            header.addView(style.button(t("‹ 返回", "‹ Back"), false) { open(packsBackPage) })
            header.addView(style.label(t(page.chinese, page.english), 23, style.ink, true).apply {
                ViewCompat.setAccessibilityHeading(this, true)
            }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = style.dp(12) })
            style.add(navigation, header, 0)
            packsPage()
            if (position > 0) settingsScroll()?.let { scroll -> scroll.post { scroll.scrollTo(0, position) } }
            return
        }
        header.addView(ImageView(this).apply {
            setImageResource(R.drawable.unified_app_icon)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(style.dp(34), style.dp(34)).apply { marginEnd = style.dp(8) })
        val appTitle = style.column()
        appTitle.addView(style.label(getString(R.string.unified_app_name), 27, style.ink, true))
        if (packageName.endsWith(".qa")) {
            appTitle.addView(style.label(t("测试版", "Test build"), 12, style.muted, true))
        }
        header.addView(appTitle, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        header.addView(style.button(t("搜索", "Search"), false) {
            rememberDraft()
            searching = true
            render(keepPosition = false)
        }.apply { contentDescription = t("搜索设置", "Search settings") },
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        style.add(navigation, header, 0)

        val tabs = LinearLayout(this)
        tabs.setPadding(style.dp(4), style.dp(4), style.dp(4), style.dp(4))
        tabs.background = style.fill(style.surface, 18)
        Page.entries.filterNot { it == Page.PACKS }.forEachIndexed { index, item ->
            val button = style.button(t(item.chinese, item.english), item == page) { open(item) }
            button.isSelected = item == page
            button.maxLines = 1
            button.ellipsize = android.text.TextUtils.TruncateAt.END
            button.setPadding(style.dp(2), 0, style.dp(2), 0)
            button.setAutoSizeTextTypeUniformWithConfiguration(10, 16, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
            tabs.addView(button, LinearLayout.LayoutParams(0, style.dp(48), 1f).apply {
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
            Page.PACKS -> Unit
        }
        if (position > 0) settingsScroll()?.let { scroll -> scroll.post { scroll.scrollTo(0, position) } }
    }

    private fun keyboardPage() {
        val setup = style.card(body, "")
        keyboardState = style.label("", 24, style.ink, true).apply {
            ViewCompat.setAccessibilityHeading(this, true)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            style.add(setup, this, 0)
        }
        keyboardDetails = description(setup, "")
        setupButton = action(setup, "", true, ::enableKeyboard)
        action(setup, t("重试准备词库", "Retry dictionary setup"), true) { prepareKeyboard() }.id = RETRY_BUTTON
        action(setup, t("切换键盘", "Switch keyboard")) { enableKeyboard() }.id = SWITCH_BUTTON

        val card = section(t("试打", "Practice"))
        practiceCard = card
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
            hint = t("在这里试打中文或英文", "Try typing in Chinese or English")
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
                AlertDialog.Builder(this).setTitle(t("使用试打结果", "Use practice text"))
                    .setItems(arrayOf(t("加入自定义短语", "Add as a custom phrase"), t("加入语音术语", "Add as a voice term"))) { _, choice ->
                        if (choice == 0) phrases().edit(suggestedText = text)
                        else VoiceTermsDialog(this, style, getSharedPreferences("unified_voice", MODE_PRIVATE), ::refreshDeployment)
                            .showEditor(suggested = text)
                    }.setNegativeButton(t("继续编辑", "Keep editing"), null).show()
                true
            }
        }
        val practiceActions = LinearLayout(this)
        gridButton(practiceActions, t("清空", "Clear")) {
            ImeDiagnostics.clearTrial()
            test.text.clear()
        }
        gridButton(practiceActions, t("复制", "Copy")) {
            if (!test.text.isNullOrEmpty()) getSystemService(android.content.ClipboardManager::class.java)
                .setPrimaryClip(android.content.ClipData.newPlainText("试打结果", test.text.toString()))
        }
        val prompts = listOf(t("下午开会要带电脑", "Bring your laptop to the afternoon meeting"), t("这次先备份词频，再修改词库", "Back up learned words before changing the dictionary"), t("王小明明天去重庆北站", "Alex is taking the train tomorrow"),
            t("请检查 USB 接口和 IP 地址", "Please check the USB port and IP address"), t("晚点再发给同事", "Send it to the team later"), t("请把取件码发给我", "Please send me the pickup code"))
        if (practicePrompt.isEmpty()) practicePrompt = prompts.random()
        practiceHint = description(card, "").apply { maxLines = 2 }
        test.doAfterTextChanged { updatePracticeHint() }
        updatePracticeHint()
        gridButton(practiceActions, t("再试一句", "Try another sentence")) {
            practicePrompt = prompts.filterNot { it == practicePrompt }.random()
            ImeDiagnostics.clearTrial()
            test.text.clear()
            test.requestFocus()
        }
        style.add(card, practiceActions, 6)
        refreshKeyboardStatus()

        val packs = section(t("离线增强包", "Offline packs"))
        description(packs, t("按需添加听写、长句排序或中英互译。", "Add dictation, sentence ranking or Chinese–English translation."))
        action(packs, t("下载与管理", "Downloads and installed packs")) { open(Page.PACKS) }
        val typing = section(Group.TYPING)
        settingGrid(typing, typingSettings())
        toggle(typing, t("长按候选显示来源", "Hold candidates to show their source"), InputOptions.explain(this)) {
            InputOptions.setExplain(this, it)
        }
        toggle(typing, t("更多整句候选", "More sentence choices"), InputOptions.sentenceAlternatives(this)) {
            InputOptions.setSentenceAlternatives(this, it)
        }
        toggle(typing, t("英文拼写纠错", "English spelling correction"), InputOptions.englishCorrection(this)) {
            InputOptions.setEnglishCorrection(this, it)
        }
        toggle(typing, t("优先补全常用英文词", "Prioritize common English completions"), InputOptions.englishCompletion(this)) {
            InputOptions.setEnglishCompletion(this, it)
        }
        toggle(typing, t("英文下一词联想", "Predict the next English word"), InputOptions.englishContinuation(this)) {
            InputOptions.setEnglishContinuation(this, it)
        }
        if (Enhancements.englishModelDirectory(this) != null) {
            toggle(typing, t("用本地模型补充英文下一词", "Use a local model for English suggestions"),
                InputOptions.englishModel(this)) { InputOptions.setEnglishModel(this, it) }
        }
        val editing = section(Group.EDITING)
        settingGrid(editing, editingSettings())
        description(editing, t("键盘顶栏的「编辑」可移动光标、选字和撤销。", "Tap Edit on the keyboard toolbar to move the cursor, select text or undo."))
    }

    private fun updatePracticeHint() {
        val hint = practiceHint ?: return
        val text = findViewById<EditText>(TEST_FIELD)?.text?.toString().orEmpty()
        val stats = ImeDiagnostics.trialStats.value
        hint.text = if (text.isEmpty() && stats.backspaces == 0) t("试一句　$practicePrompt", "Try this: $practicePrompt")
            else t("本次 ${text.codePointCount(0, text.length)} 字 · 首选上屏 ${stats.first} 次 · 退格 ${stats.backspaces} 次", "${text.codePointCount(0, text.length)} characters · ${stats.first} top picks · ${stats.backspaces} backspaces")
    }

    private fun typingSettings(): List<Setting> = listOf(
        Setting(t("键盘布局", "Keyboard layout"), groupName(Group.TYPING), "布局 九宫格 横屏 全键盘") { openNative(NavigationRoute.VirtualKeyboard) },
        Setting(t("输入方案", "Input schemes"), groupName(Group.TYPING), "雾凇 小鹤 双拼 万象 拼音 英文") { schemeCatalog() },
        Setting(t("候选栏", "Candidate bar"), groupName(Group.TYPING), "候选数量 候选数 排列") { candidateCount() },
        Setting(t("模糊音", "Fuzzy Pinyin"), groupName(Group.TYPING), "模糊 拼音 口音 前后鼻音 平翘舌") { fuzzySettings() },
        Setting(t("语法模型", "Sentence model"), groupName(Group.TYPING), "组句 长句 八股文 万象 RIME-LMDG") { grammarSettings() },
    )

    private fun editingSettings(): List<Setting> = listOf(
        Setting(t("数字与符号", "Numbers & symbols"), groupName(Group.EDITING), "标点 数字 符号 punctuation 123") { punctuationSettings() },
        Setting(t("剪贴板", "Clipboard"), groupName(Group.EDITING), "复制 粘贴 历史 paste copy clipboard") { clipboardSettings() },
    )

    private fun sizeSettings(): List<Setting> = AppPrefs.defaultInstance().keyboard.let { keyboard ->
        listOf(
            Setting(t("键盘高度", "Keyboard height"), groupName(Group.SIZE), "按键大小 高矮") { openNative(NavigationRoute.VirtualKeyboard, keyboard.heightScale.key) },
            Setting(t("候选字号", "Candidate text size"), groupName(Group.SIZE), "字体 大小 字号") { openNative(NavigationRoute.VirtualKeyboard, keyboard.candidateFontScale.key) },
            Setting(t("主题配色", "Theme colors"), groupName(Group.SIZE), "深色 夜间 暗黑 亮色 dark light") { openNative(NavigationRoute.Theme) },
        )
    }

    private fun settingGrid(parent: LinearLayout, items: List<Setting>) {
        for (pair in items.chunked(2)) {
            val row = LinearLayout(this)
            pair.forEach { item -> gridButton(row, item.title, item.open) }
            style.add(parent, row, 6)
        }
    }

    private fun gridButton(parent: LinearLayout, label: String, block: () -> Unit) {
        parent.addView(style.button(label, false, block).apply {
            setPadding(style.dp(3), style.dp(7), style.dp(3), style.dp(7))
        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
            if (parent.childCount > 0) marginStart = style.dp(6)
        })
    }

    private fun appearancePage() {
        val keyboard = AppPrefs.defaultInstance().keyboard
        val size = section(Group.SIZE)
        for (item in sizeSettings()) action(size, item.title, block = item.open)
        toggle(size, t("大字号模式", "Large text"), keyboard.heightScale.getValue() == 130 && keyboard.candidateFontScale.getValue() == 140) {
            keyboard.heightScale.setValue(if (it) 130 else 100)
            keyboard.candidateFontScale.setValue(if (it) 140 else 100)
        }
        val position = section(Group.POSITION)
        action(position, t("单手模式", "One-handed mode") + " · " + InputOptions.hand(this).label(this)) { oneHandSettings() }
        toggle(position, t("悬浮键盘", "Floating keyboard"), InputOptions.floating(this)) { InputOptions.setFloating(this, it) }
        toggle(position, t("大屏自动分体", "Auto-split on large screens"), InputOptions.split(this)) { InputOptions.setSplit(this, it) }
        val feedback = section(Group.FEEDBACK)
        toggle(feedback, t("按键振动", "Key vibration"), keyboard.vibrateOnKeyPress.getValue()) { keyboard.vibrateOnKeyPress.setValue(it) }
        toggle(feedback, t("按键音", "Key sound"), keyboard.soundOnKeyPress.getValue()) { keyboard.soundOnKeyPress.setValue(it) }
        toggle(feedback, t("朗读按键", "Speak key presses"), keyboard.speakOnKeyPress.getValue()) { keyboard.speakOnKeyPress.setValue(it) }
        toggle(feedback, t("朗读上屏内容", "Speak inserted text"), keyboard.speakOnCommit.getValue()) { keyboard.speakOnCommit.setValue(it) }
    }

    private fun oneHandSettings() {
        val modes = InputOptions.Hand.entries
        AlertDialog.Builder(this).setTitle(t("单手模式", "One-handed mode"))
            .setSingleChoiceItems(modes.map { it.label(this) }.toTypedArray(), InputOptions.hand(this).ordinal) { dialog, index ->
                InputOptions.setHand(this, modes[index])
                dialog.dismiss()
                render()
            }.setNegativeButton(t("关闭", "Close"), null).show()
    }

    private fun advancedPage() {
        val general = section(Group.LANGUAGE)
        languageSetting(general)
        action(general, t("隐私", "Privacy")) { privacySettings() }
        val maintenance = section(Group.MAINTENANCE)
        action(maintenance, t("诊断与自检", "Diagnostics and self-test")) { startActivity(Intent(this, DiagnosticsActivity::class.java)) }
        deploymentCard(maintenance)
        action(maintenance, t("恢复默认输入设置", "Reset input settings")) { resetInputSettings() }
        val card = section(t("扩展工具", "Extra tools"))
        action(card, t("离线增强包", "Offline packs")) { open(Page.PACKS) }
        if (Build.VERSION.SDK_INT >= 28) {
            action(card, t("离线翻译", "Offline translation")) { startActivity(Intent(this, TranslationActivity::class.java)) }
        }
        action(card, t("本地 GIF", "Saved GIFs")) { gifSettings() }
        val catalog = section(t("引擎设置", "Input engine"))
        for (setting in engineSettings()) action(catalog, setting.title, block = setting.open)
        val version = section(Group.VERSION)
        description(version, t("当前版本 ${BuildConfig.VERSION_NAME} · ${BuildConfig.VERSION_CODE}", "Installed version ${BuildConfig.VERSION_NAME} · ${BuildConfig.VERSION_CODE}"))
        description(version, t("下载同一签名的新版安装包，打开后点「更新」，可保留现有设置和学习词频。", "Open the newer APK signed with the same key and tap Update to keep settings and learned words."))
        action(version, t("在浏览器打开更新页", "Open the updates page")) { openUpdates() }
        action(version, t("检查更新", "Check for updates")) {
            val previous = getPreferences(MODE_PRIVATE).getString("version_manifest", null)
            if (previous == null) selectVersionFile() else compareVersion(Uri.parse(previous))
        }
        action(version, t("选择更新清单", "Choose an update manifest")) { selectVersionFile() }
        action(version, t("本版更新日志", "Release notes")) {
            showNote(BuildConfig.VERSION_NAME, t("启用键盘后可直接试打。离线增强包页可下载、导入和查看模型状态。GitHub 提供中英文安装指引。",
                "Practice after enabling the keyboard. Open Offline packs to download, import and check models. GitHub has installation guides in Chinese and English."))
        }
        description(version, t("安卓会拦截直接覆盖旧版。保留备份，回退时使用同一签名、版本编号更高的回退包。", "To roll back and keep your data, use a rollback APK with the same signing key and a higher version code."))
    }

    private fun packsPage() {
        val card = section(t("安装增强包", "Install an offline pack"))
        description(card, t("在 GitHub 下载所需的 ZIP，再从「下载」导入。保留 ZIP 格式。", "Download the ZIP you need from GitHub, then import it from Downloads. Keep it zipped."))
        action(card, t("导入 ZIP", "Import ZIP"), true, ::chooseEnhancement)
        action(card, t("在 GitHub 下载", "Download from GitHub")) {
            val version = BuildConfig.VERSION_NAME.removeSuffix("-qa")
            openExternal("https://github.com/example.invalid/archived-input/releases/tag/v$version")
        }
        if (feedback.isNotBlank()) description(card, feedback).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        for (kind in Enhancements.Kind.entries) {
            if (!Enhancements.offered(this, kind) || kind == Enhancements.Kind.TRANSLATE && Build.VERSION.SDK_INT < 28) continue
            val pack = section(kind.label(this))
            val installed = Enhancements.installed(this, kind)
            val purpose = when (kind) {
                Enhancements.Kind.SPEECH -> t("听写普通话、英语和简单中英混说。", "Dictate in Mandarin, English or a simple mix of both.")
                Enhancements.Kind.MIXED_SPEECH -> t("在一句话里交替说普通话和英语。", "Switch between Mandarin and English within a sentence.")
                Enhancements.Kind.PRECISION_ENGLISH -> t("单独用于英语听写。占用空间和内存较多，首次开始时加载。",
                    "For English-only dictation. Uses more storage and memory and loads when you first dictate.")
                Enhancements.Kind.NUMBER_REVIEW -> t("整理普通话听写时复听可能漏掉的乘数。采用建议前可先核对。",
                    "Recheck a possibly missed multiplier when formatting Mandarin dictation. Review the suggestion before applying it.")
                Enhancements.Kind.ENGLISH_MODEL -> t("词表缺少较长的英文前文时，用手机上的模型补充下一词候选。",
                    "Use an on-device model to add suggestions when a longer English context is missing from the dictionary.")
                Enhancements.Kind.GRAMMAR -> t("调整全拼和小鹤双拼的长句候选顺序。", "Rank longer sentences in Full Pinyin and Xiaohe.")
                Enhancements.Kind.TRANSLATE -> t("在本机翻译简体中文和英语。", "Translate between Simplified Chinese and English on your phone.")
            }
            description(pack, purpose)
            val status = when {
                installed && kind == Enhancements.Kind.GRAMMAR && InputOptions.grammarDeployed() == true -> t("已安装 · 已启用", "Installed · On")
                installed && kind == Enhancements.Kind.GRAMMAR -> t("已安装 · 未启用", "Installed · Off")
                installed -> t("已安装", "Installed")
                else -> {
                    val size = android.text.format.Formatter.formatShortFileSize(this, Enhancements.bytes(this, kind))
                    t("未安装 · 导入后占用 $size", "Available · $size after import")
                }
            }
            style.add(pack, style.label(status, 14, if (installed) style.accent else style.muted, true), 8)
            if (!installed) {
                style.add(pack, style.label(kind.filename, 13, style.muted, false), 2)
                continue
            }
            when (kind) {
                Enhancements.Kind.SPEECH -> action(pack, t("打开语音设置", "Open voice settings")) { open(Page.VOICE) }
                Enhancements.Kind.MIXED_SPEECH, Enhancements.Kind.PRECISION_ENGLISH ->
                    action(pack, t("选择识别语言", "Choose speech language")) { open(Page.VOICE, Group.RECOGNITION) }
                Enhancements.Kind.NUMBER_REVIEW -> action(pack, t("打开语音设置", "Open voice settings")) { open(Page.VOICE) }
                Enhancements.Kind.ENGLISH_MODEL -> action(pack, t("输入与候选", "Typing and candidates")) { open(Page.KEYBOARD, Group.TYPING) }
                Enhancements.Kind.GRAMMAR -> action(pack, t("语法模型", "Sentence model")) { grammarSettings() }
                Enhancements.Kind.TRANSLATE -> action(pack, t("打开离线翻译", "Open offline translation")) {
                    startActivity(Intent(this, TranslationActivity::class.java))
                }
            }
        }
    }

    private fun chooseEnhancement() {
        hideKeyboard()
        enhancementImport.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
    }

    private fun installEnhancement(uri: Uri) {
        val progress = android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100 }
        val panel = settingsDialogBody()
        description(panel, t("正在核对增强包…", "Checking the enhancement pack…"))
        style.add(panel, progress, 8)
        val dialog = AlertDialog.Builder(this).setTitle(t("安装离线增强", "Install offline enhancement"))
            .setView(panel).setNegativeButton(t("取消", "Cancel"), null).create()
        val job = lifecycleScope.launch {
            val result = try {
                val hadGrammar = InputOptions.grammarAvailable(this@UnifiedSettingsActivity)
                val kind = withContext(Dispatchers.IO) {
                    Enhancements.import(this@UnifiedSettingsActivity, uri) { progress.post { progress.progress = it } }
                }
                when (kind) {
                    Enhancements.Kind.GRAMMAR -> {
                        if (!hadGrammar && InputOptions.grammarRequested(this@UnifiedSettingsActivity)) {
                            InputOptions.changed(this@UnifiedSettingsActivity)
                        }
                        t("万象已安装。可在「语法模型」启用并部署长句排序。", "Wanxiang installed. Use Sentence model to enable and deploy sentence ranking.")
                    }
                    Enhancements.Kind.ENGLISH_MODEL ->
                        t("英文联想已安装。可在「键盘 → 输入与候选」调整开关。", "English context suggestions installed. Change this under Keyboard → Typing and candidates.")
                    Enhancements.Kind.MIXED_SPEECH ->
                        t("已安装。可在「语音 → 识别 → 识别语言」选择中英混说增强。", "Installed. Choose Enhanced Chinese and English under Voice → Recognition → Speech language.")
                    Enhancements.Kind.PRECISION_ENGLISH ->
                        t("已安装。可在「语音 → 识别 → 识别语言」选择英语（精准）。", "Installed. Choose Precision English under Voice → Recognition → Speech language.")
                    else -> t("${kind.label(this@UnifiedSettingsActivity)}已安装。", "${kind.label(this@UnifiedSettingsActivity)} installed.")
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Enhancements.InvalidPack) {
                t("文件缺失、损坏或版本不匹配。请重新下载对应的增强 ZIP。", "The pack is incomplete, damaged, or incompatible. Download the matching ZIP again.")
            } catch (_: java.util.zip.ZipException) {
                t("ZIP 已损坏。请重新下载。", "The ZIP is damaged. Download it again.")
            } catch (_: Exception) {
                t("无法读取或安装增强包。请检查文件和剩余空间。", "Could not read or install the pack. Check the file and available storage.")
            }
            dialog.setOnDismissListener(null)
            dialog.dismiss()
            feedback = result
            render()
            Toast.makeText(this@UnifiedSettingsActivity, result, Toast.LENGTH_LONG).show()
        }
        dialog.setOnDismissListener { job.cancel() }
        dialog.show()
    }

    private fun languageSetting(panel: LinearLayout) {
        val tags = listOf("", "zh-CN", "en")
        val labels = listOf(t("跟随系统", "Device language"), "简体中文", "English")
        option(panel, t("界面语言", "App language"), labels, tags.indexOf(UiLanguage.selection(this))) { index ->
            rememberDraft()
            UiLanguage.set(this, tags[index])
        }
        description(panel, t("只切换设置和键盘菜单的语言。中英文输入仍可随时切换。",
            "Changes the settings and keyboard menus. You can still type in Chinese or English."))
    }

    private fun schemeCatalog() {
        val schemes = mapOf(
            "rime_ice" to t("雾凇全拼", "Rime Ice Full Pinyin"),
            "double_pinyin_flypy" to t("小鹤双拼", "Xiaohe Double Pinyin"),
        )
        val panel = settingsDialogBody()
        val currentId = InputOptions.chineseSchema(this)
        val current = schemes[currentId] ?: currentId
        description(panel, t("当前中文方案 · $current", "Current Chinese scheme · $current"))
        val status = description(panel, t("全拼和小鹤共用雾凇词库。", "Full Pinyin and Xiaohe share the Rime Ice dictionary.")).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        val dialog = AlertDialog.Builder(this).setTitle(t("输入方案", "Input schemes"))
            .setView(ScrollView(this).apply { addView(panel) })
            .setPositiveButton(t("关闭", "Close"), null).create()
        val actions = mutableListOf<Button>()
        for ((id, label) in schemes) {
            actions += action(panel, label, primary = id == currentId) {
                if (deploymentBusy || busy) {
                    status.text = t("词库正在更新。完成后可在这里重试。", "The dictionary is updating. Try again here when it finishes.")
                    return@action
                }
                deploymentBusy = true
                refreshDeployment()
                status.text = t("正在切换到「$label」…", "Switching to $label…")
                actions.forEach { it.isEnabled = false }
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = false
                dialog.setCancelable(false)
                lifecycleScope.launch {
                    try {
                        switchScheme(id)
                        dialog.dismiss()
                        Toast.makeText(this@UnifiedSettingsActivity, t("已切换输入方案。", "Input scheme switched."), Toast.LENGTH_SHORT).show()
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        Timber.w(error, "Input scheme transition failed: %s", id)
                        status.text = t("未能切换。", "Could not switch. ") +
                            (error.message ?: t("请重试。", "Try again."))
                    } finally {
                        deploymentBusy = false
                        refreshDeployment()
                        if (dialog.isShowing) {
                            actions.forEach { it.isEnabled = true }
                            dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = true
                            dialog.setCancelable(true)
                        }
                    }
                }
            }
        }
        actions += action(panel, t("管理全部已安装方案", "Manage installed schemes")) {
            dialog.dismiss()
            openNative(NavigationRoute.SchemaList)
        }
        actions += action(panel, t("在浏览器查看万象方案", "View the Wanxiang scheme")) { openExternal("https://github.com/amzxyz/rime-wanxiang") }
        dialog.show()
    }

    private suspend fun switchScheme(id: String) = withContext(Dispatchers.IO) {
        val key = "unified-scheme-picker-${System.identityHashCode(this@UnifiedSettingsActivity)}"
        val session = RimeDaemon.createSession(key)
        try {
            check(withTimeoutOrNull(30_000) { session.awaitKeyboardProfile() } == true) {
                t("词库仍在准备中，请稍后重试。", "The dictionary is still loading. Try again shortly.")
            }
            session.runOnReady {
                val previous = enabledSchemata().map { it.id }
                val adding = id !in previous
                if (adding) {
                    check(availableSchemata().any { it.id == id }) {
                        t("此方案未随当前安装包提供。", "This scheme is unavailable in the installed build.")
                    }
                    check(setEnabledSchemata((previous + id).toTypedArray())) {
                        t("启用方案失败，请重试。", "Could not enable the scheme. Try again.")
                    }
                }
                try {
                    if (adding) deploy()
                    withContext(NonCancellable) {
                        check(selectVerifiedSchema(id)) {
                            t("键盘未确认新方案，请重试。", "The keyboard could not confirm the scheme. Try again.")
                        }
                        InputOptions.setChineseSchema(this@UnifiedSettingsActivity, id)
                    }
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
        } finally {
            RimeDaemon.destroySession(key)
        }
    }

    private fun deploymentCard(card: LinearLayout) {
        deploymentStatus = description(card, "")
        deploymentProgress = android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = true
            style.add(card, this, 6)
        }
        deploymentWarnings = action(card, t("查看部署警告", "View deployment warnings")) { showDeploymentWarnings(this) }
        deploymentButton = action(card, t("部署词库", "Deploy dictionary")) { deploy() }
        refreshDeployment()
    }

    private fun refreshDeployment() {
        val previous = ImeDiagnostics.latestDeploy()
        deploymentStatus?.text = when {
            deploymentBusy -> {
                val phase = when (ImeDiagnostics.deploymentStage.value) {
                    ImeDiagnostics.DeployStage.SYNC -> t("1/4 同步词库文件", "1/4 Syncing dictionary files")
                    ImeDiagnostics.DeployStage.CONFIG -> t("2/4 检查方案配置", "2/4 Checking scheme configuration")
                    ImeDiagnostics.DeployStage.COMPILE -> t("3/4 检查并编译词表", "3/4 Checking and compiling tables")
                    ImeDiagnostics.DeployStage.REPORT -> t("4/4 保存部署结果", "4/4 Saving deployment results")
                    null -> t("准备部署配置…", "Preparing deployment…")
                }
                val seconds = (SystemClock.elapsedRealtime() - deploymentStarted) / 1000
                if (deploymentStarted > 0 && seconds > 0) "$phase · " + t("已用 $seconds 秒", "${seconds}s elapsed") else phase
            }
            InputOptions.dirty(this) -> t("有未部署的改动，部署后生效。", "Deploy the dictionary to apply pending changes.")
            previous == null -> t("手动编辑方案后，可在这里部署。", "Deploy here after editing your schemes.")
            previous.optBoolean("ok") -> {
                val seconds = formatDeploySeconds(previous.optLong("elapsed_ms"))
                t("上次部署成功 · $seconds 秒", "Last deployment succeeded · $seconds s")
            }
            else -> t("上次部署未完成，可检查词库后重试。", "The last deployment stopped. Check the dictionary before trying again.")
        }
        deploymentWarnings?.let { button ->
            updateDeploymentWarnings(button, previous.takeUnless { deploymentBusy })
        }
        deploymentButton?.isEnabled = !deploymentBusy && preparation == Preparation.READY
        deploymentProgress?.visibility = if (deploymentBusy) View.VISIBLE else View.GONE
    }

    private fun deploy() {
        if (deploymentBusy || preparation != Preparation.READY) return
        deploymentBusy = true
        deploymentStarted = SystemClock.elapsedRealtime()
        refreshDeployment()
        val timer = lifecycleScope.launch {
            while (isActive) {
                delay(1_000)
                refreshDeployment()
            }
        }
        lifecycleScope.launch {
            val sessionKey = "unified-manual-deploy"
            val revision = InputOptions.revision(this@UnifiedSettingsActivity)
            try {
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
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                Toast.makeText(this@UnifiedSettingsActivity,
                    t("词库部署失败。可以在诊断页查看结果。", "Dictionary deployment failed. See Diagnostics for details."), Toast.LENGTH_LONG).show()
            } finally {
                timer.cancel()
                deploymentBusy = false
                deploymentStarted = 0L
                refreshDeployment()
            }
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
        Setting(t("词库与文件", "Dictionary files"), t("引擎设置", "Input engine"), "目录 配置 存储路径") { openNative(NavigationRoute.Profile) },
        Setting(t("常规", "General"), t("引擎设置", "Input engine")) { openNative(NavigationRoute.General) },
        Setting(t("悬浮候选窗口", "Floating candidate window"), t("引擎设置", "Input engine")) { openNative(NavigationRoute.CandidatesWindow) },
        Setting(t("键盘布局与方案", "Keyboard layouts and schemes"), t("引擎设置", "Input engine")) { openNative() },
        Setting(t("进阶选项", "Engine advanced options"), t("引擎设置", "Input engine")) { openNative(NavigationRoute.Advanced) },
    )

    private fun dictionarySettings(): List<Setting> = listOf(
        Setting(t("用户词典", "User dictionary"), groupName(Group.DICTIONARY), "字典 词库 学习 自造词 调权 重建") { userDictionary.open() },
        Setting(t("自定义短语", "Custom phrases"), groupName(Group.DICTIONARY), "地址 工号 邮箱 自造词 导入 导出") { phraseSettings() },
    )

    private fun grammarSettings() {
        if (!InputOptions.grammarAvailable(this)) {
            open(Page.PACKS)
            return
        }
        val enabled = InputOptions.grammarRequested(this)
        val deployed = InputOptions.grammarDeployed()
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(style.dp(24), style.dp(8), style.dp(24), 0)
        }
        val current = when (deployed) {
            true -> t("已启用", "On")
            false -> t("已关闭", "Off")
            null -> t("等待部署", "Pending deployment")
        }
        val pending = if (deployed != null && enabled != deployed) t(" · 有待部署的修改", " · Pending changes") else ""
        description(panel, t("当前状态 · $current$pending", "Status · $current$pending"))
        description(panel, t("万象简体 LTS 用于全拼和小鹤的长句排序。部署期间先完成正在输入的拼音。", "Wanxiang LTS ranks long sentences in Full Pinyin and Xiaohe. Finish typing before redeploying."))
        var selected = enabled
        toggle(panel, t("启用万象组句", "Use the Wanxiang sentence model"), enabled) { selected = it }
        AlertDialog.Builder(this).setTitle(t("语法模型", "Sentence model")).setView(panel)
            .setNegativeButton(t("取消", "Cancel"), null)
            .setPositiveButton(t("保存并部署", "Save and deploy")) { _, _ ->
                if (selected != enabled || selected != deployed) {
                    InputOptions.changed(this) { putBoolean("grammar", selected) }
                    open(Page.ADVANCED)
                    deploy()
                }
            }.show()
    }

    private fun showEngineHelp(title: String, message: String) {
        AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setNegativeButton(t("关闭", "Close"), null)
            .setPositiveButton(t("词库与文件", "Dictionary files")) { _, _ -> openNative(NavigationRoute.Profile) }.show()
    }

    private fun fuzzySettings() {
        val groups = InputOptions.Fuzzy.entries
        val selected = groups.map { InputOptions.fuzzy(this, it) }.toBooleanArray()
        AlertDialog.Builder(this).setTitle(t("模糊音 · 部署后生效", "Fuzzy Pinyin · Deploy to apply"))
            .setMultiChoiceItems(groups.map { it.label }.toTypedArray(), selected) { _, index, checked ->
                selected[index] = checked
            }.setNegativeButton(t("取消", "Cancel"), null)
            .setPositiveButton(t("保存", "Save")) { _, _ ->
                InputOptions.changed(this) { groups.forEachIndexed { index, group -> putBoolean(group.name, selected[index]) } }
                refreshDeployment()
            }.show()
    }

    private fun candidateCount() {
        val sizes = listOf(5, 7, 9)
        AlertDialog.Builder(this).setTitle(t("每页候选数 · 部署后生效", "Candidates per page · Deploy to apply"))
            .setSingleChoiceItems(sizes.map(Int::toString).toTypedArray(), sizes.indexOf(InputOptions.count(this))) { dialog, index ->
                InputOptions.changed(this) { putInt("candidate_count", sizes[index]) }
                refreshDeployment()
                dialog.dismiss()
            }.setNegativeButton(t("关闭", "Close"), null).show()
    }

    private fun resetInputSettings() {
        AlertDialog.Builder(this).setTitle(t("恢复默认输入设置？", "Reset input settings?"))
            .setMessage(t("将恢复候选数、模糊音、键盘尺寸、位置和按键反馈。词频、短语、术语和同步目录会保留。", "Resets candidate count, fuzzy Pinyin, keyboard size, position and key feedback. Learned words, phrases, terms and sync folders are kept."))
            .setNegativeButton(t("取消", "Cancel"), null)
            .setPositiveButton(t("恢复", "Reset")) { _, _ ->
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
        AlertDialog.Builder(this).setTitle(t("自定义短语", "Custom phrases"))
            .setItems(arrayOf(t("添加短语", "Add a phrase"), t("搜索和编辑", "Search and edit"),
                t("导入 TSV", "Import TSV"), t("导出 TSV", "Export TSV"))) { _, index ->
                when (index) {
                    0 -> phrases().edit()
                    1 -> phrases().open()
                    2 -> phraseImport.launch(arrayOf("text/*", "application/octet-stream"))
                    3 -> phraseExport.launch("随身输入-自定义短语.tsv")
                }
            }.setNegativeButton(t("关闭", "Close"), null).show()
    }

    private fun privacySettings() {
        val info = packageManager.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
        val permissions = info.requestedPermissions.orEmpty().sorted()
        val panel = settingsDialogBody()
        description(panel, if (Manifest.permission.INTERNET !in permissions) t("无 INTERNET 权限", "No internet permission") else t("安装包声明了 INTERNET 权限", "Internet permission declared"))
        description(panel, if (LearnedWords.hasBaseline(this)) t("今日在本机记录到 ${LearnedWords.today(this)} 个新学词", "${LearnedWords.today(this)} new words learned on this device today")
            else t("首次扫描词频后开始统计新学词", "New words are counted after the first scan"))
        description(panel, t("开启后暂停学习、剪贴板历史和输入事件记录。词频同步也会暂停。", "Pauses learning, clipboard history, input logs and learning sync."))
        toggle(panel, t("隐私模式", "Private mode"), PrivacyControls.enabled) { PrivacyControls.setEnabled(it) }
        description(panel, permissions.joinToString("\n"))
        AlertDialog.Builder(this).setTitle(t("隐私与权限", "Privacy and permissions"))
            .setView(android.widget.ScrollView(this).apply { addView(panel) })
            .setPositiveButton(t("关闭", "Close"), null).show()
    }

    private fun punctuationSettings() {
        val panel = settingsDialogBody()
        description(panel, t("点键盘左下角的「123」，可直接输入数字和常用标点。", "Tap 123 on the keyboard for digits and common punctuation."))
        toggle(panel, t("上排使用英文标点", "Use English punctuation on top"), InputOptions.englishPunctuation(this)) {
            InputOptions.setEnglishPunctuation(this, it)
        }
        AlertDialog.Builder(this).setTitle(t("数字与符号", "Numbers & symbols")).setView(panel)
            .setPositiveButton(t("关闭", "Close"), null).show()
    }

    private fun clipboardSettings() {
        val prefs = AppPrefs.defaultInstance().clipboard
        val panel = settingsDialogBody()
        description(panel, t("剪贴板历史只保存在本机。敏感标记、常见验证码、卡号与带标签的密码会跳过。", "Clipboard history stays on this device. Sensitive items, common verification codes, card numbers and labeled passwords are skipped."))
        toggle(panel, t("记录剪贴板历史", "Save clipboard history"), prefs.clipboardListening.getValue()) { prefs.clipboardListening.setValue(it) }
        toggle(panel, t("在键盘上提示刚复制的文字", "Suggest recently copied text on the keyboard"), prefs.clipboardSuggestion.getValue()) {
            prefs.clipboardSuggestion.setValue(it)
        }
        toggle(panel, t("粘贴后返回字母键盘", "Return to letters after pasting"), prefs.clipboardReturnAfterPaste.getValue()) {
            prefs.clipboardReturnAfterPaste.setValue(it)
        }
        action(panel, t("历史容量　${prefs.clipboardLimit.getValue()} 条", "History limit · ${prefs.clipboardLimit.getValue()} items")) {
            AlertDialog.Builder(this).setTitle(t("普通历史条数", "Clipboard history limit"))
                .setItems(arrayOf("10", "30", "50")) { _, index ->
                    prefs.clipboardLimit.setValue(listOf(10, 30, 50)[index])
                    panel.findViewWithTag<Button>("history_limit")?.text = t("历史容量　${prefs.clipboardLimit.getValue()} 条", "History limit · ${prefs.clipboardLimit.getValue()} items")
                }.show()
        }.tag = "history_limit"
        action(panel, t("查看历史", "View history")) { openNative(NavigationRoute.Clipboard) }.isEnabled = !PrivacyControls.enabled
        action(panel, t("清空未置顶历史", "Clear unpinned history")) {
            AlertDialog.Builder(this).setTitle(t("清空未置顶历史？", "Clear unpinned history?"))
                .setMessage(t("仅删除最近复制的普通记录。", "This deletes recent unpinned items."))
                .setNegativeButton(t("取消", "Cancel"), null)
                .setPositiveButton(t("清空", "Clear")) { _, _ ->
                    fileAction { ClipboardHelper.deleteAll(); t("已清空未置顶历史。", "Unpinned history cleared.") }
                }.show()
        }
        AlertDialog.Builder(this).setTitle(t("剪贴板", "Clipboard"))
            .setView(android.widget.ScrollView(this).apply { addView(panel) }).setPositiveButton(t("关闭", "Close"), null).show()
    }

    private fun settingsDialogBody() = style.column().apply {
        val edge = style.dp(16)
        setPadding(edge, 0, edge, edge)
    }

    private fun gifSettings() {
        val files = GifShelf.entries(this)
        val panel = settingsDialogBody()
        description(panel, t("GIF 仅保存在本机。打开键盘工具可发送到支持 GIF 的输入框。最多 12 个，每个 2 MB。", "GIFs stay on this device. Send them from Keyboard tools in supported apps. Up to 12 files, 2 MB each."))
        val dialog = AlertDialog.Builder(this).setTitle(t("本地 GIF", "Saved GIFs")).setView(panel)
            .setNegativeButton(t("关闭", "Close"), null)
            .setPositiveButton(t("添加 GIF", "Add GIF")) { _, _ -> gifImport.launch(arrayOf("image/gif")) }
            .create()
        if (files.isNotEmpty()) action(panel, t("移除 GIF", "Remove GIF")) {
            AlertDialog.Builder(this).setTitle(t("选择要移除的 GIF", "Choose a GIF to remove"))
                .setItems(Array(files.size) { "GIF ${it + 1}" }) { _, index ->
                    AlertDialog.Builder(this).setTitle(t("移除 GIF ${index + 1}？", "Remove GIF ${index + 1}?"))
                        .setNegativeButton(t("保留", "Keep"), null).setPositiveButton(t("移除", "Remove")) { _, _ ->
                            val removed = files[index].delete()
                            Toast.makeText(this, if (removed) t("已从本机收藏移除。", "Removed from saved GIFs.") else t("未能移除。", "Could not remove this item."), Toast.LENGTH_SHORT).show()
                            dialog.dismiss()
                        }.show()
                }.show()
        }
        dialog.show()
    }

    private fun showNote(title: String, content: String) {
        AlertDialog.Builder(this).setTitle(title).setMessage(content).setPositiveButton(t("关闭", "Close"), null).show()
    }

    private fun openUpdates() = openExternal("https://github.com/example.invalid/archived-input/releases")

    private fun openExternal(url: String) {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }.onFailure {
            Toast.makeText(this, t("未找到可打开此页面的浏览器。", "No browser is available to open this page."), Toast.LENGTH_LONG).show()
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
                    code > BuildConfig.VERSION_CODE -> t("发现更高版本", "An update is available")
                    code == BuildConfig.VERSION_CODE -> t("当前版本编号相同", "You have this version")
                    else -> t("该清单属于较早版本", "This manifest is for an older version")
                }
                t("$state\n当前 ${BuildConfig.VERSION_NAME} · ${BuildConfig.VERSION_CODE}\n", "$state\nInstalled ${BuildConfig.VERSION_NAME} · ${BuildConfig.VERSION_CODE}\n") +
                    t("清单 $name · $code\n\n${info.optString("notes").take(1800)}\n\nSHA-256\n$sha256", "Manifest $name · $code\n\n${info.optString("notes").take(1800)}\n\nSHA-256\n$sha256")
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                t("无法读取版本清单（${error.javaClass.simpleName}）。请使用随发布提供的 version.json。", "Could not read the update manifest (${error.javaClass.simpleName}). Use the version.json provided with the release.")
            }
            showNote(t("检查更新", "Check for updates"), message)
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
                error.message ?: t("操作失败，请检查文件格式和访问权限。", "Could not finish. Check the file format and access permissions.")
            }
            refreshDeployment()
            if (page == Page.VOICE) render()
            Toast.makeText(this@UnifiedSettingsActivity, result, Toast.LENGTH_LONG).show()
        }
    }

    private fun settingsIndex(): List<Setting> {
        val prefs = AppPrefs.defaultInstance()
        val pages: List<Triple<String, NavigationRoute, PreferenceDelegateProvider>> = listOf(
            Triple(t("键盘布局", "Keyboard layout"), NavigationRoute.VirtualKeyboard, prefs.keyboard),
            Triple(t("候选栏", "Candidate bar"), NavigationRoute.CandidatesWindow, prefs.candidates),
            Triple(t("剪贴板", "Clipboard"), NavigationRoute.Clipboard, prefs.clipboard),
            Triple(t("常规", "General"), NavigationRoute.General, prefs.general),
            Triple(t("主题配色", "Theme colors"), NavigationRoute.Theme, ThemeManager.prefs),
            Triple(t("进阶选项", "Engine advanced options"), NavigationRoute.Advanced, prefs.advanced),
        )
        fun jump(group: Group, zh: String, en: String, keywords: String) =
            Setting(t(zh, en), groupName(group), keywords) { open(group.page, group) }
        return typingSettings() + editingSettings() + sizeSettings() + dictionarySettings() + listOf(
            jump(Group.EDITING, "编辑文字", "Edit text", "光标 选字 选中 移动 撤销 重做 undo redo cursor"),
            jump(Group.TYPING, "长按候选显示来源", "Hold candidates to show their source", "词频 解释"),
            jump(Group.TYPING, "更多整句候选", "More sentence choices", "候选 组句 全拼 双拼 sentence alternatives"),
            jump(Group.TYPING, "英文拼写纠错", "English spelling correction", "英文 拼写 纠错 typo"),
            jump(Group.TYPING, "英文单词补全", "Complete English words", "英文 单词 补全 completion"),
            jump(Group.TYPING, "英文下一词联想", "Predict the next English word", "英文 联想 下一词 next word"),
            jump(Group.SHORT, "长按空格", "Hold the spacebar", "短句 麦克风 语音 short dictation push to talk"),
            jump(Group.RECORDING, "录音时长与停顿", "Recording length and pause", "长听写 连续 时长 结束 microphone continuous"),
            jump(Group.RECOGNITION, "识别语言", "Speech language", "英文 中文 中英混说 language offline model"),
            jump(Group.TERMS, "术语表", "Voice terms", "名词 热词 纠错 上下文 前文 context corrections"),
            jump(Group.OUTPUT, "文字整理与预览", "Formatting and preview", "自动插入 数字 空格 改口 校对 原文 preview"),
            jump(Group.LANGUAGE, "界面语言", "App language", "中文 English locale"),
            jump(Group.USB, "词频与同步", "Learned words and sync", "USB Drive 云盘 自动同步"),
            jump(Group.POSITION, "单手与悬浮键盘", "One-handed and floating keyboard", "左手 右手 浮动 移动 拖动 停靠 大屏 分体 平板 split"),
            jump(Group.FEEDBACK, "按键音与振动", "Key sound and vibration", "声音 音效 震动 触感 朗读 feedback speak"),
            Setting(t("离线增强包", "Offline packs"), t("高级", "Advanced"), "语音 模型 万象 ZIP 导入 翻译") { open(Page.PACKS) },
            Setting(t("最近学习", "Recently learned"), t("词频", "Sync"), "学习 词频 清除") { showLearned() },
            Setting(t("恢复默认输入设置", "Reset input settings"), t("高级", "Advanced"), "重置 默认设置") { resetInputSettings() },
            Setting(t("诊断与自检", "Diagnostics and self-test"), t("高级", "Advanced"), "性能 日志 测试 导出") {
                startActivity(Intent(this, DiagnosticsActivity::class.java))
            },
            jump(Group.MAINTENANCE, "部署词库", "Deploy dictionary", "警告 更新版本"),
            Setting(t("本地 GIF", "Saved GIFs"), t("高级", "Advanced"), "表情 动图 图片") { gifSettings() },
            jump(Group.VERSION, "版本与更新", "Version and updates", "检查更新 日志 回滚 APK 安装"),
            Setting(t("隐私", "Privacy"), t("高级", "Advanced"), "权限 无网 学习 无痕") { privacySettings() },
        ) + listOfNotNull(
            Setting(t("离线翻译", "Offline translation"), t("高级", "Advanced"), "英译中 中译英") { startActivity(Intent(this, TranslationActivity::class.java)) }
                .takeIf { Build.VERSION.SDK_INT >= 28 },
        ) + engineSettings() + pages.flatMap { (name, route, provider) ->
            val managed = setOf(prefs.keyboard.vibrateOnKeyPress.key, prefs.keyboard.soundOnKeyPress.key,
                prefs.keyboard.speakOnKeyPress.key, prefs.keyboard.speakOnCommit.key)
            provider.preferenceDelegatesUi.filterNot { it.key in managed }.map { pref ->
                Setting(getString(pref.title), name) { openNative(route, pref.key) }
            }
        }
    }

    private fun searchPage() {
        heading(body, t("搜索设置", "Search settings"), 24)
        val input = EditText(this).apply {
            hint = t("输入设置名称", "Find a setting")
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
        action(body, t("返回设置", "Back to settings"), block = ::closeSearch)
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
            if (matches.isEmpty()) description(results, t("没有找到设置，试试简短名称。", "No settings found. Try a shorter search."))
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
        val ready = setup == KeyboardSetup.ACTIVE && preparation == Preparation.READY
        label.text = when {
            setup == KeyboardSetup.DISABLED -> t("启用你的键盘", "Set up your keyboard")
            setup == KeyboardSetup.SELECT -> t("选择默认键盘", "Choose your keyboard")
            preparation == Preparation.LOADING -> t("正在准备词库", "Preparing the dictionary")
            preparation == Preparation.FAILED -> t("词库准备中断", "Dictionary setup stopped")
            else -> t("键盘已就绪", "Your keyboard is ready")
        }
        keyboardDetails?.text = when {
            setup == KeyboardSetup.DISABLED -> t("在系统设置打开随身输入，返回后选中它。", "Enable Suishen Input in Android settings, then return to choose it.")
            setup == KeyboardSetup.SELECT -> t("从安卓的键盘列表选中随身输入。", "Select Suishen Input from Android’s keyboard list.")
            preparation == Preparation.LOADING -> t("首次打开需要准备离线词库。", "First launch prepares your offline dictionary.")
            preparation == Preparation.FAILED -> t("请重试准备离线词库。", "Try preparing the offline dictionary again.")
            else -> t("可在任意应用中输入中文和英文。", "You can type in Chinese or English in any app.")
        }
        setupButton?.visibility = if (setup == KeyboardSetup.ACTIVE) View.GONE else View.VISIBLE
        setupButton?.text = when (setup) {
            KeyboardSetup.ACTIVE -> ""
            KeyboardSetup.SELECT -> t("选择随身输入", "Choose Suishen Input")
            KeyboardSetup.DISABLED -> t("启用随身输入", "Enable Suishen Input")
        }
        findViewById<Button>(SWITCH_BUTTON)?.visibility = if (setup == KeyboardSetup.ACTIVE) View.VISIBLE else View.GONE
        practiceCard?.visibility = if (ready) View.VISIBLE else View.GONE
        findViewById<EditText>(TEST_FIELD)?.isEnabled = ready
        findViewById<Button>(RETRY_BUTTON)?.visibility = if (setup == KeyboardSetup.ACTIVE && preparation == Preparation.FAILED) {
            View.VISIBLE
        } else {
            View.GONE
        }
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
        val card = section(t("离线语音", "Offline dictation"))
        val prefs = VoiceOptions.preferences(this)
        val language = VoiceOptions.language(this)
        val mixedAvailable = Enhancements.installed(this, Enhancements.Kind.MIXED_SPEECH)
        val standardAvailable = Enhancements.installed(this, Enhancements.Kind.SPEECH)
        val precisionAvailable = Enhancements.installed(this, Enhancements.Kind.PRECISION_ENGLISH)
        description(card, t("长按空格说短句，也可以点键盘上的麦克风开始听写。",
            "Hold the spacebar for short dictation, or tap the keyboard microphone."))
        val voiceAvailable = standardAvailable || mixedAvailable || precisionAvailable
        if (voiceAvailable) {
            val name = VoiceOptions.recognizerName(language)
            description(card, t("$name · 可离线使用", "$name · Available offline"))
        } else {
            action(card, t("获取离线语音包", "Get an offline dictation pack"), true) { open(Page.PACKS) }
        }
        if (!PrivacyControls.enabled && prefs.contains("last_response_ms")) {
            val timing = buildList {
                add(t("停止到结果 ${prefs.getLong("last_response_ms", 0)} ms", "Result after ${prefs.getLong("last_response_ms", 0)} ms"))
                if (prefs.contains("last_first_ms") && prefs.getLong("last_first_ms", -1) >= 0) {
                    add(t("首段 ${prefs.getLong("last_first_ms", 0)} ms", "First segment ${prefs.getLong("last_first_ms", 0)} ms"))
                }
                if (prefs.contains("last_insert_ms")) add(t("到插入 ${prefs.getLong("last_insert_ms", 0)} ms", "Inserted after ${prefs.getLong("last_insert_ms", 0)} ms"))
            }
            description(card, timing.joinToString(" · "))
        }
        if (voiceAvailable && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            action(card, t("允许麦克风", "Allow microphone access"), true) {
                if (getPreferences(0).getBoolean("asked_mic", false) &&
                    !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$packageName")))
                } else {
                    getPreferences(0).edit().putBoolean("asked_mic", true).apply()
                    micPermission.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        } else if (voiceAvailable) {
            val ready = keyboardSetup() == KeyboardSetup.ACTIVE
            action(card, if (ready) t("在试打框试用语音", "Try dictation") else t("设置键盘后试用", "Set up the keyboard to try dictation"), true) {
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

        val short = section(Group.SHORT)
        val spaceActions = VoiceOptions.SpaceAction.values()
        val space = VoiceOptions.spaceAction(this)
        option(short, t("长按动作", "Long-press action"), listOf(
            t("按住说，松开识别", "Hold to talk, release to transcribe"),
            t("长按开始，停顿结束", "Hold to start, pause to finish"),
            t("关闭", "Off"),
        ), space.ordinal) { index ->
            VoiceOptions.setSpaceAction(this, spaceActions[index])
            render()
        }
        if (space != VoiceOptions.SpaceAction.OFF) {
            val holdTimes = listOf(320, 450, 650)
            option(short, t("触发时间", "Hold duration"), holdTimes.map { "$it ms" },
                holdTimes.indexOf(VoiceOptions.holdDelay(this))) { index ->
                prefs.edit().putInt("space_hold_ms", holdTimes[index]).apply()
                render()
            }
            val lengths = listOf(8, 15, 30)
            option(short, t("短句最长录音", "Short dictation limit"), lengths.map { t("$it 秒", "$it seconds") },
                lengths.indexOf(VoiceOptions.shortSeconds(prefs))) { index ->
                prefs.edit().putInt("short_seconds", lengths[index]).apply()
                render()
            }
            if (space == VoiceOptions.SpaceAction.PAUSE) {
                option(short, t("停顿时长", "End after a pause"), listOf(t("0.9 秒", "0.9 seconds"), t("1.7 秒", "1.7 seconds")),
                    if (VoiceOptions.shortPause(prefs) == 900) 0 else 1) { index ->
                    prefs.edit().putInt("short_pause_ms", if (index == 0) 900 else 1700).apply()
                    render()
                }
            }
        }

        val controls = section(Group.RECORDING)
        pauseSetting(controls, prefs)
        toggle(controls, t("连续听写", "Continuous dictation"), prefs.getBoolean(InlineVoice.CONTINUOUS, false)) {
            prefs.edit().putBoolean(InlineVoice.CONTINUOUS, it).apply()
        }
        description(controls, t("停顿时继续录音，最多两分钟。点停止后分段识别。", "Keeps recording through pauses for up to two minutes. Tap Stop to transcribe in segments."))
        toggle(controls, t("点麦克风直接录音", "Record when microphone is tapped"), prefs.getBoolean("start_on_tap", true)) {
            prefs.edit().putBoolean("start_on_tap", it).apply()
        }

        val recognition = section(Group.RECOGNITION)
        val languages = buildList {
            if (standardAvailable || !(mixedAvailable || precisionAvailable)) {
                add("auto" to t("中英自动", "Chinese and English (auto)"))
                add("zh" to t("普通话", "Mandarin"))
                add("en" to "English")
            }
            if (mixedAvailable) add(VoiceEngine.X_ASR to t("中英混说增强", "Enhanced Chinese and English"))
            if (precisionAvailable) add(VoiceEngine.PARAKEET to t("英语（精准）", "Precision English"))
        }
        option(recognition, t("识别语言", "Speech language"),
            languages.map { it.second }, languages.indexOfFirst { it.first == language }) { index ->
            prefs.edit().putString("recognition_language", languages[index].first).apply()
            render()
        }
        if (standardAvailable && !mixedAvailable) {
            action(recognition, t("导入中英混说增强包", "Import enhanced dictation pack"), block = ::chooseEnhancement)
        } else if (voiceAvailable && !standardAvailable) {
            action(recognition, t("导入标准语音包", "Import standard dictation pack"), block = ::chooseEnhancement)
        }
        if (language == VoiceEngine.X_ASR) {
            description(recognition, t("适合一句话里混说普通话和英文。", "For sentences that mix Mandarin and English."))
        }
        if (language == VoiceEngine.PARAKEET) {
            description(recognition, t("适合全程说英语。模型在打开听写时加载，退出后空闲 20 秒释放。",
                "For English-only speech. The model loads when dictation opens and releases after 20 seconds idle."))
        } else {
            toggle(recognition, t("提前准备语音模型", "Prepare the dictation model in advance"),
                prefs.getBoolean(VoiceOptions.PREPARE_IN_ADVANCE, true)) {
                prefs.edit().putBoolean(VoiceOptions.PREPARE_IN_ADVANCE, it).apply()
            }
            description(recognition, t("用过听写后，键盘首次打开时可在后台加载模型。点麦克风或长按空格才开始录音。",
                "After you’ve used dictation, the keyboard can load the model when first opened. Recording starts when you tap the microphone or hold the spacebar."))
        }
        if (language == "auto" && standardAvailable) {
            toggle(recognition, t("混说二次识别", "Retry mixed speech"), prefs.getBoolean(VoiceOptions.MIXED_RECOVERY, false)) {
                prefs.edit().putBoolean(VoiceOptions.MIXED_RECOVERY, it).apply()
            }
            description(recognition, t("非连续听写混入其他文字时尝试再识别一次。偶尔会多等几秒。",
                "Retries once when another script appears in a single recording. Some clips may take a few extra seconds."))
        }

        val terms = VoiceTermsDialog(this, style, prefs, ::render) { phrases().edit(suggestedText = it) }
        val common = section(Group.TERMS)
        description(common, t("人名或术语反复听错时，填入识别结果和正确写法。", "For names or terms often misheard, add the recognized text and its correct spelling."))
        action(common, t("添加术语", "Add a term")) { terms.showEditor() }
        val count = terms.count
        if (count > 0) action(common, t("管理术语（$count 条）", "Manage terms ($count)")) { terms.showList() }
        action(common, t("从最近的术语建议添加", "Add a suggested term")) { terms.showSuggestions() }
        action(common, t("导入术语 TXT", "Import terms from TXT")) {
            termsImport.launch(arrayOf("text/*", "application/octet-stream"))
        }
        description(common, t("TXT 每行填写「识别写法=正确写法」。", "Use one correction per line in the form recognized=correct."))

        toggle(common, t("参考输入框里的前文", "Use nearby text for context"), prefs.getBoolean("context", true)) {
            prefs.edit().putBoolean("context", it).apply()
        }
        description(common, t("参考光标前最多 96 个字符生成术语建议。识别和整理都在手机上完成。", "Uses up to 96 characters before the cursor for term suggestions. Recognition and formatting happen on your phone."))
        description(common, t("点「术语建议」核对人名和术语，逐条采用。", "Open Term suggestions to review names and terms and apply them individually."))
        val remembered = prefs.getStringSet("accepted_term_corrections", emptySet()).orEmpty()
        if (remembered.isNotEmpty()) {
            action(common, t("清除旧版术语记录（${remembered.size} 条）", "Clear legacy term records (${remembered.size})")) {
                AlertDialog.Builder(this)
                    .setTitle(t("清除术语建议记录？", "Clear remembered term suggestions?"))
                    .setNegativeButton(t("取消", "Cancel"), null)
                    .setPositiveButton(t("清除", "Clear")) { _, _ ->
                        prefs.edit().remove("accepted_term_corrections").apply()
                        render()
                    }
                    .show()
            }
        }
        val output = section(Group.OUTPUT)
        toggle(output, t("听写结束插入原稿", "Insert the original transcript when done"), prefs.getBoolean("insert_on_stop", true)) {
            prefs.edit().putBoolean("insert_on_stop", it).apply()
        }
        description(output, t("短句和长段都先出原稿。点键盘上的「整理」处理改口、重复和排版，点「换回原文」可撤回。", "Short and long dictation start with the original transcript. Use Format on the keyboard to tidy restarts, repetitions and layout. Restore original reverts the edit."))
        toggle(output, t("中英文之间留空格", "Space Chinese and English words"), prefs.getBoolean(InlineVoice.MIXED_SPACING, true)) {
            prefs.edit().putBoolean(InlineVoice.MIXED_SPACING, it).apply()
        }
        toggle(output, t("数字与时间用数字显示", "Use digits for numbers and times"), prefs.getBoolean(InlineVoice.NORMALIZE_NUMBERS, false)) {
            prefs.edit().putBoolean(InlineVoice.NORMALIZE_NUMBERS, it).apply()
        }
        description(output, t("点「整理」时，明确的时间和金额可以写成「15:30」和「2300 元」。", "When you tap Format, clear times and amounts can appear as 15:30 and 2,300 yuan."))
    }

    private fun option(parent: LinearLayout, title: String, choices: List<String>, current: Int, select: (Int) -> Unit) {
        val value = choices.getOrElse(current) { choices.first() }
        action(parent, "$title · $value") {
            AlertDialog.Builder(this).setTitle(title)
                .setSingleChoiceItems(choices.toTypedArray(), current) { dialog, index ->
                    dialog.dismiss()
                    select(index)
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
    }

    private fun pauseSetting(parent: LinearLayout, prefs: SharedPreferences) {
        val choices = arrayOf(t("快速 · 0.9 秒", "Fast · 0.9 seconds"), t("标准 · 1.7 秒", "Standard · 1.7 seconds"), t("长段 · 3 秒", "Long · 3 seconds"), t("手动停止", "Stop manually"))
        val modes = InlineVoice.EndMode.values()
        action(parent, t("结束录音 · ${choices[InlineVoice.EndMode.read(prefs).ordinal]}", "End recording · ${choices[InlineVoice.EndMode.read(prefs).ordinal]}")) {
            AlertDialog.Builder(this)
                .setTitle(t("说完多久开始识别？", "End recording after how long a pause?"))
                .setSingleChoiceItems(choices, InlineVoice.EndMode.read(prefs).ordinal) { dialog, index ->
                    modes[index].save(prefs)
                    dialog.dismiss()
                    render()
                }
                .setNegativeButton(t("取消", "Cancel"), null)
                .show()
        }
        description(parent, t("快速适合短句，长段给思考留出时间。每段最多 60 秒，也可以随时点停止。", "Use a shorter delay for brief phrases or a longer one for thinking. Tap Stop anytime. Each take lasts up to 60 seconds."))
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
        val card = section(Group.USB)
        val folder = LearningSync.usbFolderName(this)
        if (folder == null) {
            val folderName = if (packageName.endsWith(".qa")) "SuishenInputExchangeQA" else "SuishenInputExchange"
            description(card, t("在 Windows 启用随身输入同步，或手动把两份电脑快照复制到「下载/$folderName」。首次使用需授权这个文件夹。", "Enable Suishen sync on Windows or copy the two computer snapshots to Download/$folderName. Grant access the first time."))
            action(card, t("选择交换文件夹", "Choose sync folder"), true, ::chooseUsbFolder).isEnabled = !busy
        } else {
            description(card, t("正在使用「$folder」。自动检查开启时，无需每次点「再次交换」。", "Using $folder. Automatic checks sync this folder for you."))
            action(card, t("再次交换", "Sync again"), true) { transfer { LearningSync.usb(this) } }.isEnabled = !busy
            action(card, t("更换文件夹", "Change folder"), block = ::chooseUsbFolder).isEnabled = !busy
        }
        toggle(card, t("自动检查 USB 交换目录", "Check USB folder automatically"), LearningSync.usbAutomatic(this)) { LearningSync.setUsbAutomatic(this, it) }
        description(card, t("授权后，安卓大约每 15 分钟安排一次检查，输入期间会推迟。也可以随时手动交换。", "Android schedules checks about every 15 minutes and defers them while you type. You can also sync manually."))

        settingGrid(section(Group.DICTIONARY), dictionarySettings())
        val files = section(t("词频管理", "Manage learned words"))
        action(files, t("合并规则", "Merge rule") + " · " + LearningSync.strategy(this).label(this)) { mergeRule() }.isEnabled = !busy
        action(files, t("最近 7 天新学词", "Words learned in the past 7 days")) { showLearned() }.isEnabled = !busy && !PrivacyControls.enabled
        action(files, t("交换记录", "Sync history")) { exchangeHistory() }
        action(files, t("备份词频、短语和术语", "Back up learned words, phrases and terms")) { backupExport.launch("随身输入-词频备份.zip") }.isEnabled = !busy
        action(files, t("从 ZIP 恢复", "Restore from ZIP")) {
            backupImport.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
        }.isEnabled = !busy && !PrivacyControls.enabled

        val report = if (busy) t("正在检查并合并词频…", "Checking and merging learned words…") else feedback.ifEmpty { LearningSync.lastResult(this) }
        if (report.isNotBlank()) {
            val status = description(section(t("最近操作", "Recent activity")), report)
            status.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }

        val bound = LearningSync.connected(this)
        val hasDrive = runCatching { packageManager.getApplicationInfo("com.google.android.apps.docs", 0) }.isSuccess
        if (!bound && !hasDrive) return
        val cloud = section("Google Drive")
        description(cloud, if (bound) t("已连接。安卓会在有网络时约每小时安排同步。", "Connected. Android schedules sync about once an hour when online.")
            else t("登录 Drive 后，选择同一交换目录的四份快照，即可开启自动同步。", "Sign in to Drive and select the four snapshots in the same folder to enable automatic sync."))
        action(cloud, if (bound) t("立即同步", "Sync now") else t("连接四份 Drive 快照", "Connect four Drive snapshots"), true) {
            if (bound) transfer { LearningSync.drive(this) }
            else drivePicker.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            })
        }.isEnabled = !busy
        if (bound) action(cloud, t("断开 Drive", "Disconnect Drive")) { transfer { LearningSync.disconnectDrive(this) } }.isEnabled = !busy
    }

    private fun mergeRule() {
        val modes = LearningSync.Strategy.entries
        AlertDialog.Builder(this).setTitle(t("词频合并规则", "Learning merge rules"))
            .setSingleChoiceItems(modes.map { it.label(this) }.toTypedArray(), LearningSync.strategy(this).ordinal) { dialog, index ->
                LearningSync.setStrategy(this, modes[index])
                dialog.dismiss()
                render()
            }.setNeutralButton(t("说明", "Details")) { _, _ ->
                showEngineHelp(t("合并规则", "Merge rule"),
                    t("取大沿用 Rime，保留绝对次数较大的记录。按输入次数优先采用已有选词。按快照时间优先使用已校验的最新修改时间。Rime 保留更强记录时，交换详情会标出条数。", "Rime maximum keeps the larger absolute count. Selection count favors the most-used candidate. Snapshot time favors the latest verified timestamp. The sync record shows how many stronger local entries Rime kept."))
            }.setNegativeButton(t("关闭", "Close"), null).show()
    }

    private fun exchangeHistory() {
        val entries = LearningSync.recentResults(this)
        val summary = (0 until entries.length()).joinToString("\n\n") { index ->
            val entry = entries.getJSONObject(index)
            val date = java.text.DateFormat.getDateTimeInstance().format(java.util.Date(entry.getLong("recorded_at")))
            val rows = listOf("zh" to t("中文", "Chinese"), "en" to t("英文", "English")).joinToString("\n") { (key, label) ->
                val counts = entry.getJSONObject(key)
                t("$label  新增 ${counts.getInt("added")} · 冲突 ${counts.getInt("conflicts")} · 跳过 ${counts.getInt("skipped")} · 本机保留 ${counts.getInt("native_retained")}", "$label  Added ${counts.getInt("added")} · Conflicts ${counts.getInt("conflicts")} · Skipped ${counts.getInt("skipped")} · Kept local ${counts.getInt("native_retained")}")
            }
            val savedRule = entry.getString("strategy")
            val rule = LearningSync.Strategy.entries.firstOrNull { it.title == savedRule }?.label(this) ?: savedRule
            "$date  ${entry.getString("channel")} · $rule\n$rows"
        }
        showEngineHelp(t("最近交换记录", "Recent sync history"), summary.ifEmpty { t("完成第一次词频交换后，记录会显示在这里。", "Your first sync will appear here.") })
    }

    private fun showLearned() {
        val panel = settingsDialogBody()
        val message = description(panel, t("正在扫描本机词频…", "Scanning words learned on this device…"))
        val dialog = AlertDialog.Builder(this).setTitle(t("最近 7 天新学词", "Words learned in the past 7 days"))
            .setView(android.widget.ScrollView(this).apply { addView(panel) })
            .setPositiveButton(t("关闭", "Close"), null).show()
        lifecycleScope.launch {
            try {
                LearningSync.refreshLearned(this@UnifiedSettingsActivity)
                if (!dialog.isShowing) return@launch
                val words = withContext(Dispatchers.IO) { LearnedWords.recent(this@UnifiedSettingsActivity) }
                message.text = if (words.isEmpty()) t("暂无新学词。首次扫描建立基线，之后统计在这台手机新出现的学习记录。", "No newly learned words. The first scan sets the baseline for this device.")
                    else t("扫描记录 ${words.size} 条 · 点词条可从本机学习词频中移除", "${words.size} records found. Tap a word to remove its local learning record.")
                for (word in words.take(100)) action(panel, "${word.text} · ${word.dictionary.label(this@UnifiedSettingsActivity)} · ${word.code}") {
                    AlertDialog.Builder(this@UnifiedSettingsActivity).setTitle(t("移除「${word.text}」的学习记录？", "Remove the learning record for “${word.text}”?"))
                        .setMessage(t("作用于当前编码的学习词频。词库原有的候选仍可使用。", "Removes learning for this spelling. Standard dictionary candidates remain available."))
                        .setNegativeButton(t("取消", "Cancel"), null)
                        .setPositiveButton(t("移除", "Remove")) { _, _ ->
                            dialog.dismiss()
                            transfer { LearningSync.forgetLearned(this@UnifiedSettingsActivity, word); t("已回读并确认移除该词频。", "Learning record removed and verified.") }
                        }.show()
                }
                if (words.size > 100) description(panel, t("显示最近观察到的 100 条。", "Showing the 100 most recent items."))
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

    private fun section(group: Group) = section(groupName(group)).also { groups[group] = it }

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
        const val CLIPBOARD_SETTINGS = "open_clipboard_settings"
        const val ENHANCEMENT_SETTINGS = "open_enhancement_settings"
        private val TEST_FIELD = View.generateViewId()
        private val RETRY_BUTTON = View.generateViewId()
        private val SWITCH_BUTTON = View.generateViewId()
    }
}
