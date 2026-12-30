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
import android.view.Gravity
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
import androidx.appcompat.app.AppCompatDelegate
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
        KEYBOARD("键盘", "Keyboard"), VOICE("语音", "Voice"), SYNC("同步", "Sync"),
        APPEARANCE("外观", "Theme"), ADVANCED("高级", "Advanced"),
        PACKS("离线增强包", "Offline packs")
    }
    private enum class Group(val page: Page, val chinese: String, val english: String) {
        TYPING(Page.KEYBOARD, "打字和选词", "Typing"),
        EDITING(Page.KEYBOARD, "编辑和剪贴板", "Edit and paste"),
        DISPLAY(Page.APPEARANCE, "主题", "Theme"),
        SIZE(Page.APPEARANCE, "尺寸", "Size"),
        POSITION(Page.APPEARANCE, "键盘位置", "Keyboard position"),
        FEEDBACK(Page.APPEARANCE, "按键反馈与朗读", "Key feedback and speech"),
        INSERTION(Page.VOICE, "插入前确认", "Review before inserting"),
        SHORT(Page.VOICE, "长按空格", "Hold the spacebar"),
        RECORDING(Page.VOICE, "长段听写", "Long dictation"),
        RECOGNITION(Page.VOICE, "语言和麦克风", "Language and microphone"),
        TERMS(Page.VOICE, "听错的词", "Dictation fixes"),
        OUTPUT(Page.VOICE, "整理文字", "Format text"),
        DRIVE(Page.SYNC, SyncPanels.Area.DRIVE.zh, SyncPanels.Area.DRIVE.en),
        USB(Page.SYNC, SyncPanels.Area.USB.zh, SyncPanels.Area.USB.en),
        DICTIONARY(Page.SYNC, SyncPanels.Area.DICTIONARY.zh, SyncPanels.Area.DICTIONARY.en),
        BACKUP(Page.SYNC, SyncPanels.Area.BACKUP.zh, SyncPanels.Area.BACKUP.en),
        HISTORY(Page.SYNC, SyncPanels.Area.HISTORY.zh, SyncPanels.Area.HISTORY.en),
        MERGE(Page.SYNC, SyncPanels.Area.MERGE.zh, SyncPanels.Area.MERGE.en),
        LANGUAGE(Page.ADVANCED, "界面语言与隐私", "App language and privacy"),
        MAINTENANCE(Page.ADVANCED, "维护与诊断", "Maintenance and diagnostics"),
        VERSION(Page.ADVANCED, "版本与更新", "Version and updates"),
    }
    private enum class Preparation { LOADING, READY, FAILED }
    private fun t(zh: String, en: String) = UiLanguage.text(this, zh, en)

    private lateinit var style: UiStyle
    private lateinit var body: LinearLayout
    private val groups = mutableMapOf<Group, LinearLayout>()
    private var page = Page.KEYBOARD
    private var packsBackPage = Page.KEYBOARD
    private var returnPoints = TypingPanels.ReturnPoints()
    private var busy = false
    private var feedback = ""
    private var keyboardState: TextView? = null
    private var keyboardDetails: TextView? = null
    private var practiceButton: Button? = null
    private var setupButton: Button? = null
    private lateinit var controls: SettingsControls
    private var practiceCard: LinearLayout? = null
    private var testDraft = ""
    private var refreshPractice: (() -> Unit)? = null
    private var launchPractice: ((String?) -> Unit)? = null
    private var practicePrompt = PracticeCoach.FREE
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
    private val userDictionary = UserDictionaryPanel(this, { word -> phrases().wordShortcut(word) }) {
        open(Page.ADVANCED)
        deploy()
    }

    private val searchVisit = SearchVisit<Page>()
    private var searchField: EditText? = null
    private var restoringResults: SearchVisit.Origin<Page>? = null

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
            t("已添加 $count 条常用语。现在就能点选。带简写的请点「应用简写」。", "Added $count phrases. Tap to insert now. Apply shortcuts if you included letters.")
        }
    }

    private val enhancementImport = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { selected ->
        val files = selected.distinct()
        if (files.size > PackCenter.limit) {
            showNote(t("选择增强包", "Select packs"),
                t("一次最多选 8 个 ZIP。请只选要安装的包。", "Choose at most 8 ZIPs at once. Select only the packs you need."))
        } else if (files.isNotEmpty()) {
            installEnhancements(files.map { PackSource.Selected(it) })
        }
    }

    private val termsImport = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) fileAction {
            val prefs = getSharedPreferences("unified_voice", MODE_PRIVATE)
            val body = readTextFile(uri, 32_768)
            val count = try {
                VoiceTermsDialog.mergeTerms(prefs, body)
            } catch (error: IllegalArgumentException) {
                throw IllegalArgumentException(t("请检查每行是否写成「听错的字=正确写法」，不要重复，合计最多 50 种。", "Use one misheard=correct pair per line, without duplicates. Keep up to 50 in total."), error)
            }
            t("已添加 $count 种写法。已有写法保留。", "Added $count spellings and kept existing ones.")
        }
    }

    private val gifImport = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) fileAction { GifShelf.import(this, uri) }
    }

    private val versionFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            compareVersion(uri, remember = true)
        }
    }

    private val backupExport = registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) transfer { withContext(Dispatchers.IO) { ProfileBackup.export(this@UnifiedSettingsActivity, uri) } }
    }

    private val backupImport = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) AlertDialog.Builder(this).setTitle(t("合并备份？", "Merge this backup?"))
            .setMessage(t("会检查中英文学过的词、常用语和听错的词。发生重复时保留本机写法。", "Checks learned words in both languages, phrases and dictation fixes. Your saved spellings take priority."))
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
            t("已保存一份常用语。", "Phrase backup saved.")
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

    private var windowIsDark = false

    override fun onCreate(savedInstanceState: Bundle?) {
        windowIsDark = UiStyle.applyActivityTheme(this)
        super.onCreate(savedInstanceState)
        syncOverviewY = savedInstanceState?.getInt("sync_overview_y") ?: 0
        voiceOverviewY = savedInstanceState?.getInt("voice_overview_y") ?: 0
        syncPanels = SyncPanels(savedInstanceState?.getString("sync_simple"), savedInstanceState?.getString("sync_full"))
        voicePanels = VoicePanels(savedInstanceState?.getString("voice_simple"), savedInstanceState?.getString("voice_full"))
        typingPanels = TypingPanels(savedInstanceState?.getString("typing_simple"), savedInstanceState?.getString("typing_full"))
        typingPanels.restoreTrail(false, savedInstanceState?.getString("typing_return_simple"))
        typingPanels.restoreTrail(true, savedInstanceState?.getString("typing_return_full"))
        testDraft = savedInstanceState?.getString("draft").orEmpty()
        practicePrompt = practiceCoach().restore(savedInstanceState?.getString("practice_exercise"))
        if (savedInstanceState == null) ImeDiagnostics.clearTrial()
        page = savedInstanceState?.getString("page")?.let { Page.valueOf(it) }
            ?: if (intent.getBooleanExtra("voice", false)) Page.VOICE else Page.KEYBOARD
        packsBackPage = savedInstanceState?.getString("packs_back")?.let { Page.valueOf(it) } ?: Page.KEYBOARD
        returnPoints = TypingPanels.ReturnPoints(
            savedInstanceState?.getInt("search_y") ?: 0,
            savedInstanceState?.getInt("packs_y") ?: 0,
        )
        onBackPressedDispatcher.addCallback(this, enabled = false) {
            when {
                searching -> closeSearch()
                searchVisit.active -> backToResults()
                page == Page.PACKS -> closePacks()
                page == Page.VOICE -> collapseVoice()
                page == Page.SYNC -> collapseSync()
                else -> returnToTypingArea()
            }
        }.also { backInSettings = it }
        render()
        openRequestedSettings()
        prepareKeyboard()
        lifecycleScope.launch { ImeDiagnostics.trialStats.collect { updatePracticeHint() } }
        lifecycleScope.launch { PracticeDraft.visible.collect { updatePracticeHint() } }
        lifecycleScope.launch { ImeDiagnostics.deploymentStage.collect { refreshDeployment() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val returningFromSearch = searchVisit.active
        searchVisit.clear()
        searchField = null
        setIntent(intent)
        val target = if (intent.getBooleanExtra("voice", false)) Page.VOICE else Page.KEYBOARD
        // open() reuses an existing overview. Drop its now-stale Results button.
        if (returningFromSearch && target == page && detailGroup() == null) {
            rememberDraft()
            render(keepPosition = false)
        }
        // A fresh Settings request may reuse the practice page. Keep its draft,
        // but don't let the old editor cover the controls. A normal resume
        // (such as returning from a picker) still keeps the user's position.
        if (target == Page.KEYBOARD && page == target && !searching) {
            body.requestFocus()
            hideKeyboard()
            settingsScroll()?.scrollTo(0, 0)
        }
        open(target)
        openRequestedSettings()
    }

    private fun openRequestedSettings() {
        if (intent.getBooleanExtra(PHRASE_SETTINGS, false)) {
            intent.removeExtra(PHRASE_SETTINGS)
            phraseSettings()
        } else if (intent.getBooleanExtra(CLIPBOARD_SETTINGS, false)) {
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
        practiceReturn.clear()
        contentResolver.unregisterContentObserver(keyboardObserver)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        if (windowIsDark != UiStyle.isDark(this)) {
            recreate()
            return
        }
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
        outState.putInt("search_y", returnPoints.search)
        outState.putInt("packs_y", returnPoints.packs)
        outState.putString("draft", testDraft)
        outState.putString("practice_exercise", practicePrompt)
        outState.putInt("sync_overview_y", syncOverviewY)
        outState.putInt("voice_overview_y", voiceOverviewY)
        outState.putString("sync_simple", syncPanels[false]?.name)
        outState.putString("sync_full", syncPanels[true]?.name)
        outState.putString("voice_simple", voicePanels[false]?.name)
        outState.putString("voice_full", voicePanels[true]?.name)
        outState.putString("typing_simple", typingPanels[false]?.name)
        outState.putString("typing_full", typingPanels[true]?.name)
        outState.putString("typing_return_simple", typingPanels.snapshot(false))
        outState.putString("typing_return_full", typingPanels.snapshot(true))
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

    // Only an actual page change consumes a search visit. Dialogs and external
    // pickers leave the results view in place. The query never goes in a Bundle.
    private fun rememberSearchResult(query: String? = null) {
        if (!searching || searchVisit.active) return
        val text = query ?: searchField?.text?.toString() ?: return
        searchVisit.enter(page, InputOptions.fullToolbar(this), syncPanels, text,
            returnPoints.search, settingsScroll()?.scrollY ?: 0, voicePanels, typingPanels,
            syncOverviewY, voiceOverviewY)
    }

    private fun open(target: Page, group: Group? = null, searchText: String? = null) {
        rememberSearchResult(searchText)
        val fromResults = searching && searchVisit.active
        if (!fromResults && target != page) searchVisit.clear()
        val full = InputOptions.fullToolbar(this)
        if (!searching && target == page && group == null && detailGroup() != null) {
            if (searchVisit.active) backToResults() else if (page == Page.SYNC) collapseSync() else collapseVoice()
            return
        }
        if (target == Page.SYNC && (target != page || syncPanels[full] == null || searching)) {
            syncOverviewY = if (page == target && !searching) settingsScroll()?.scrollY ?: 0 else 0
            if (group == null) syncPanels.collapse(full)
        }
        if (target == Page.VOICE && (target != page || voicePanels[full] == null || searching)) {
            voiceOverviewY = if (page == target && !searching) settingsScroll()?.scrollY ?: 0 else 0
            if (group == null) voicePanels.collapse(full)
        }
        val openSync = target == Page.SYNC && group?.page == Page.SYNC &&
            syncPanels.open(InputOptions.fullToolbar(this), group.name)
        val openVoice = target == Page.VOICE && group?.page == Page.VOICE &&
            voicePanels.open(InputOptions.fullToolbar(this), group.name)
        if (target == page && !searching) {
            if (openVoice || openSync) render(keepPosition = false)
            if (group != null) scrollTo(group)
            return
        }
        rememberDraft()
        pickerPending = false
        hideKeyboard()
        if (target == Page.PACKS && page != Page.PACKS) {
            returnPoints.packsFrom(settingsScroll()?.scrollY ?: 0, searching)
            packsBackPage = page
        }
        if (searching) returnPoints.finishSearch()
        searchField = null
        searching = false
        if (!fromResults && page == Page.KEYBOARD && target != Page.KEYBOARD && target != Page.PACKS) {
            typingPanels.forgetLinks(false)
            typingPanels.forgetLinks(true)
        }
        page = target
        feedback = ""
        render(keepPosition = false)
        if (group != null) scrollTo(group)
    }

    private fun settingsScroll() = (body.parent as? View)?.parent as? ScrollView

    private fun scrollTo(group: Group) {
        if (detailGroup() == group) return
        val card = groups[group] ?: return
        val scroll = settingsScroll() ?: return
        scroll.post {
            if (scroll !== settingsScroll() || !card.isAttachedToWindow) return@post
            val rect = android.graphics.Rect()
            card.getDrawingRect(rect)
            scroll.offsetDescendantRectToMyCoords(card, rect)
            scroll.scrollTo(0, (rect.top - style.dp(8)).coerceAtLeast(0))
            card.getChildAt(0)?.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED)
        }
    }

    private fun groupName(group: Group) = t(group.chinese, group.english)

    private fun hideKeyboard() {
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(window.decorView.windowToken, 0)
    }

    private fun backToResults() {
        val previous = searchVisit.back(syncPanels, voicePanels, typingPanels) ?: return
        rememberDraft()
        if (page == Page.PACKS) returnPoints.finishPacks()
        syncOverviewY = previous.syncY
        voiceOverviewY = previous.voiceY
        hideKeyboard()
        page = previous.page
        feedback = ""
        searching = true
        returnPoints.searchFrom(previous.settingsY)
        restoringResults = previous
        render(keepPosition = false)
    }

    private fun startSearch() {
        if (searching) return
        rememberDraft()
        returnPoints.searchFrom(settingsScroll()?.scrollY ?: 0)
        searching = true
        render(keepPosition = false)
    }

    private fun restorePosition(position: Int) {
        if (position <= 0) return
        val scroll = settingsScroll() ?: return
        scroll.post {
            if (scroll === settingsScroll() && scroll.isAttachedToWindow) scroll.scrollTo(0, position)
        }
    }

    private fun closeSearch() {
        hideKeyboard()
        searchField = null
        searching = false
        val position = returnPoints.finishSearch()
        render(keepPosition = false)
        restorePosition(position)
    }

    private fun closePacks() {
        if (page != Page.PACKS) return
        val position = returnPoints.finishPacks()
        open(packsBackPage)
        restorePosition(position)
    }

    private fun render(keepPosition: Boolean = true) {
        practiceReturn.clear()
        val position = if (keepPosition && ::body.isInitialized) settingsScroll()?.scrollY ?: 0 else 0
        backInSettings.isEnabled = searching || searchVisit.active || page == Page.PACKS ||
            (page == Page.SYNC && syncPanels[InputOptions.fullToolbar(this)] != null) ||
            (page == Page.VOICE && voicePanels[InputOptions.fullToolbar(this)] != null)
        groups.clear()
        typingTargets.clear()
        style = UiStyle(this)
        val navigation = if (searching) null else style.column()
        controls = SettingsControls(this, style)
        val tabs = if (!searching && page != Page.PACKS && detailGroup() == null) bottomNavigation() else null
        body = style.activityPage(this, navigation, tabs)
        practiceButton = null
        body.isFocusableInTouchMode = true
        body.requestFocus()
        keyboardState = null
        keyboardDetails = null
        setupButton = null
        practiceCard = null
        refreshPractice = null
        launchPractice = null
        deploymentStatus = null
        deploymentProgress = null
        deploymentButton = null
        deploymentWarnings = null
        if (navigation == null) {
            searchPage()
            return
        }
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val config = resources.configuration
        val english = !UiLanguage.usesChinese(this)
        val width = config.screenWidthDp
        val compact = SettingsMeasure.compactHeader(width, config.fontScale, english)
        val narrowDetail = SettingsMeasure.compactDetail(width, config.fontScale, english)
        fun searchButton(iconOnly: Boolean) = style.button(t("搜索", "Search"), false, ::startSearch).apply {
            showTitleIcon(R.drawable.su_search, iconOnly)
            contentDescription = t("搜索设置", "Search settings")
        }
        if (page == Page.PACKS) {
            val back = if (searchVisit.active) t("搜索结果", "Results") else t("返回", "Back")
            header.addView(style.button(back, false) {
                if (searchVisit.active) backToResults() else closePacks()
            }.apply { showBackIcon() })
            header.addView(style.label(t("本机增强", "On-device features"), 21, style.ink, true).apply {
                ViewCompat.setAccessibilityHeading(this, true)
            }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = style.dp(12) })
            style.add(navigation, header, 0)
            packsPage()
            restorePosition(position)
            return
        }
        val detail = detailGroup()
        if (detail != null) {
            val back = if (searchVisit.active) t("搜索结果", "Results") else t(page.chinese, page.english)
            header.addView(style.button(back, false) {
                if (searchVisit.active) backToResults() else if (page == Page.SYNC) collapseSync() else collapseVoice()
            }.apply {
                showBackIcon(narrowDetail)
                contentDescription = t("返回$back", "Back to $back")
            })
            header.addView(style.label(groupName(detail), 19, style.ink, true).apply {
                ViewCompat.setAccessibilityHeading(this, true)
            }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = style.dp(12) })
            if (!searchVisit.active) header.addView(searchButton(narrowDetail))
            style.add(navigation, header, 0)
            if (page == Page.SYNC) syncPage() else voicePage()
            restorePosition(position)
            return
        }
        val markSize = style.dp(if (compact) 36 else 42)
        header.addView(ImageView(this).apply {
            setImageResource(R.drawable.unified_app_icon)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(markSize, markSize).apply { marginEnd = style.dp(10) })
        val appTitle = style.column()
        val titleSize = SettingsMeasure.titleSize(width, config.fontScale, english)
        appTitle.addView(style.label(getString(R.string.unified_app_name), titleSize, style.ink, true).apply {
            ViewCompat.setAccessibilityHeading(this, true)
            setLineSpacing(0f, 1f)
        })
        if (packageName.endsWith(".qa")) {
            appTitle.addView(style.label(t("测试版", "Test build"), 12, style.accent, true))
        }
        header.addView(appTitle, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = style.dp(6) })
        val action = if (searchVisit.active) {
            style.button(t("搜索结果", "Results"), false, ::backToResults).apply {
                showBackIcon(narrowDetail)
                contentDescription = t("返回搜索结果", "Back to search results")
            }
        } else searchButton(compact)
        header.addView(action, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        style.add(navigation, header, 0)

        when (page) {
            Page.KEYBOARD -> keyboardPage()
            Page.VOICE -> voicePage()
            Page.SYNC -> syncPage()
            Page.APPEARANCE -> appearancePage()
            Page.ADVANCED -> advancedPage()
            Page.PACKS -> Unit
        }
        restorePosition(position)
    }

    private fun bottomNavigation() = LinearLayout(this).apply {
        setPadding(style.dp(4), style.dp(4), style.dp(4), style.dp(4))
        for (item in Page.entries) {
            val image = when (item) {
                Page.KEYBOARD -> R.drawable.su_keyboard
                Page.VOICE -> R.drawable.su_mic
                Page.SYNC -> R.drawable.su_refresh_cw
                Page.APPEARANCE -> R.drawable.su_palette
                Page.ADVANCED -> R.drawable.su_settings
                Page.PACKS -> continue
            }
            controls.tab(this, t(item.chinese, item.english), image, item == page) {
                if (page == item) {
                    hideKeyboard()
                    settingsScroll()?.smoothScrollTo(0, 0)
                } else open(item)
            }
        }
    }

    private var typingPanels = TypingPanels()
    private var voicePanels = VoicePanels()
    private var syncPanels = SyncPanels()

    private var syncOverviewY = 0
    private var voiceOverviewY = 0

    private fun detailGroup(): Group? {
        val full = InputOptions.fullToolbar(this)
        val name = when (page) {
            Page.SYNC -> syncPanels[full]?.name
            Page.VOICE -> voicePanels[full]?.name
            else -> null
        }
        return name?.let(Group::valueOf)
    }

    private fun collapseSync() {
        syncPanels.collapse(InputOptions.fullToolbar(this)) ?: return
        hideKeyboard()
        render(keepPosition = false)
        restorePosition(syncOverviewY)
    }

    private fun collapseVoice() {
        voicePanels.collapse(InputOptions.fullToolbar(this)) ?: return
        hideKeyboard()
        render(keepPosition = false)
        restorePosition(voiceOverviewY)
    }
    private val typingTargets = mutableMapOf<TypingArea, View>()

    private fun revealTypingArea(area: TypingArea) {
        val target = typingTargets[area] ?: return
        val scroll = settingsScroll() ?: return
        scroll.post {
            if (!target.isAttachedToWindow || scroll !== settingsScroll()) return@post
            val rect = android.graphics.Rect()
            target.getDrawingRect(rect)
            scroll.offsetDescendantRectToMyCoords(target, rect)
            scroll.scrollTo(0, (rect.top - style.dp(8)).coerceAtLeast(0))
            target.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED)
        }
    }

    private fun showTypingArea(area: TypingArea) {
        rememberSearchResult()
        typingPanels.select(InputOptions.fullToolbar(this), area)
        displayTypingArea(area)
    }

    private fun followTypingLink(area: TypingArea) {
        if (searching || page != Page.KEYBOARD) return showTypingArea(area)
        typingPanels.follow(InputOptions.fullToolbar(this), area)
        displayTypingArea(area)
    }

    private fun returnToTypingArea() {
        val step = typingPanels.stepOut(InputOptions.fullToolbar(this))
        if (step != null) displayTypingArea(step.heading)
        else backInSettings.isEnabled = false
    }

    private fun watchTypingArea(full: Boolean, header: View, panel: View) {
        val scroll = settingsScroll() ?: return
        val bounds = android.graphics.Rect()
        fun visible(target: View) = target.isAttachedToWindow && target.getLocalVisibleRect(bounds)
        fun update() {
            if (!searching && page == Page.KEYBOARD && scroll === settingsScroll()) {
                backInSettings.isEnabled = searchVisit.active || typingPanels.canStepOut(full, visible(header), visible(panel))
            }
        }
        scroll.setOnScrollChangeListener { _, _, _, _, _ -> update() }
        scroll.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> update() }
        scroll.post { update() }
    }

    private fun displayTypingArea(area: TypingArea) {
        if (page == Page.KEYBOARD && !searching) {
            rememberDraft()
            hideKeyboard()
            render(keepPosition = true)
        } else {
            open(Page.KEYBOARD)
        }
        revealTypingArea(area)
    }

    private val practiceReturn = PracticeReturn()

    private fun tryFromHeader() {
        val field = findViewById<EditText>(TEST_FIELD) ?: return
        if (field.isEnabled) {
            val shown = ViewCompat.getRootWindowInsets(field)?.isVisible(WindowInsetsCompat.Type.ime()) == true
            val composing = android.view.inputmethod.BaseInputConnection.getComposingSpanStart(field.text) >= 0
            if (PracticeCoach.startsTrial(field.text, composing, shown && field.hasFocus())) {
                ImeDiagnostics.clearTrial()
            }
            practiceReturn.start(settingsScroll()?.scrollY ?: 0, shown)
        }
        tryTyping()
    }

    private fun tryTyping() {
        val field = findViewById<EditText>(TEST_FIELD) ?: return
        if (!field.isEnabled) {
            enableKeyboard()
            return
        }
        field.requestFocus()
        field.post {
            if (!field.isAttachedToWindow) return@post
            val box = android.graphics.Rect()
            field.getDrawingRect(box)
            field.requestRectangleOnScreen(box, true)
            getSystemService(InputMethodManager::class.java).showSoftInput(field, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private val toolbarRevert = ToolbarRevert()

    private fun currentButtons(full: Boolean): List<String> =
        if (full) InputOptions.fullTools(this)
        else ToolbarChoices.tools(false, InputOptions.toolbarPin(this, false))

    private fun keyboardPage() {
        val setup = style.card(body, "")
        val status = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        keyboardState = style.label("", 18, style.ink, true).apply {
            ViewCompat.setAccessibilityHeading(this, true)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            status.addView(this, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        }
        val display = resources.configuration
        val stacked = SettingsMeasure.stackActions(display.screenWidthDp, display.fontScale)
        val commands = if (stacked) LinearLayout(this) else status
        fun buttonLayout(start: Int) = if (stacked) {
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
                if (commands.childCount > 0) marginStart = style.dp(start)
            }
        } else LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
            marginStart = style.dp(start)
        }
        commands.addView(style.button(t("切换键盘", "Switch"), false) { enableKeyboard() }.apply {
            id = SWITCH_BUTTON
            contentDescription = t("切换键盘", "Switch keyboard")
            textSize = 14f
            minimumWidth = style.dp(72)
            minimumHeight = style.dp(48)
            setPadding(style.dp(12), 0, style.dp(12), 0)
        }, buttonLayout(8))
        practiceButton = style.button(t("试打", "Try"), true, ::tryFromHeader).apply {
            textSize = 14f
            minimumWidth = style.dp(56)
            setPadding(style.dp(12), 0, style.dp(12), 0)
            commands.addView(this, buttonLayout(6))
        }
        style.add(setup, status, 0)
        if (stacked) style.add(setup, commands, 6)
        keyboardDetails = description(setup, "")
        setupButton = action(setup, "", true, ::enableKeyboard)
        action(setup, t("重试准备词库", "Retry dictionary setup"), true) { prepareKeyboard() }.id = RETRY_BUTTON
        bundledSetup(setup)
        val fullToolbar = InputOptions.fullToolbar(this)

        val modes = controls.modes()
        for (full in listOf(false, true)) {
            val label = if (full) t("完整", "Full") else t("简洁", "Simple")
            val current = full == fullToolbar
            val state = if (current) t("使用中", "In use") else t("未选中", "Not selected")
            controls.mode(modes, label, current, state) {
                if (InputOptions.fullToolbar(this) != full) {
                    rememberDraft()
                    InputOptions.setFullToolbar(this, full)
                    render()
                }
            }
        }
        style.add(setup, modes, 8)
        val english = !UiLanguage.usesChinese(this)
        val pin = InputOptions.toolbarPin(this, fullToolbar)
        val toolbarTitle = when {
            fullToolbar -> t("排列常用按钮", "Arrange shortcuts")
            pin == ToolbarChoices.DEFAULT -> t("选择快捷按钮", "Choose a shortcut")
            else -> t("快捷按钮", "Shortcut") + " · " + ToolbarChoices.simpleTitle(pin, english)
        }
        controls.toolbar(setup, toolbarTitle, currentButtons(fullToolbar), english, ::pinnedTool)
        if (toolbarRevert.available(fullToolbar, currentButtons(fullToolbar))) {
            val undo = if (fullToolbar) t("撤销刚保存的排列", "Undo saved layout")
                else t("撤销刚才的选择", "Undo button change")
            action(setup, undo) {
                if (InputOptions.fullToolbar(this) != fullToolbar) return@action
                val previous = toolbarRevert.take(fullToolbar, currentButtons(fullToolbar))
                rememberDraft()
                if (previous != null) {
                    if (fullToolbar) InputOptions.saveFullTools(this, previous)
                    else InputOptions.setToolbarPin(this, false, previous.firstOrNull() ?: ToolbarChoices.DEFAULT)
                }
                render()
            }
        }

        toggle(setup, t("在键盘上方显示拼音", "Show Pinyin above the keyboard"), InputOptions.showPinyin(this)) {
            InputOptions.setShowPinyin(this, it)
        }

        fun shortcuts() = LinearLayout(this).apply {
            if (SettingsMeasure.singleColumn(display.screenWidthDp, display.fontScale, english)) {
                orientation = LinearLayout.VERTICAL
            }
        }
        val personal = shortcuts()
        controls.shortcut(personal, t("我的词典", "My dictionary"), R.drawable.su_book_open_text, ::myDictionary)
        controls.shortcut(personal, t("常用语", "My phrases"), R.drawable.su_message_square_text, ::phraseSettings)
        style.add(body, personal, 12)
        val jump = shortcuts()
        controls.shortcut(jump, t("打字和选词", "Typing"), R.drawable.su_text_cursor_input) {
            hideKeyboard()
            scrollTo(Group.TYPING)
        }
        controls.shortcut(jump, t("编辑和剪贴板", "Edit and paste"), R.drawable.su_clipboard_pen_line) {
            hideKeyboard()
            scrollTo(Group.EDITING)
        }
        style.add(body, jump, 10)
        controls.link(body, t("本机增强", "On-device features"), performanceSummary(),
            R.drawable.su_cpu) { open(Page.PACKS) }
        val card = style.card(body, "")
        practiceCard = card
        val stackedPractice = SettingsMeasure.stackedPractice(display.screenWidthDp, display.fontScale, english)
        val switcher = LinearLayout(this)
        val exerciseHeader = LinearLayout(this).apply {
            orientation = if (stackedPractice) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val title = style.label(t("试打", "Practice"), 18, style.ink, true)
            ViewCompat.setAccessibilityHeading(title, true)
            addView(title, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
            if (stackedPractice) {
                style.add(this, switcher, 6)
            } else {
                addView(switcher, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = style.dp(14) })
            }
        }
        style.add(card, exerciseHeader, 0)
        val undoArea = style.column().also { style.add(card, it, 0) }
        val coach = practiceCoach()
        practicePrompt = coach.restore(practicePrompt)
        val promptView = style.label("", 16, style.ink, true).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            style.add(card, this, 6)
        }
        val fieldHint = t("在这里试打中文或英文", "Try typing in Chinese or English")
        val sampleHint = t("插入后，句子会出现在这里", "Your sentence will appear here")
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
            hint = fieldHint
            val edge = style.dp(13)
            setPadding(edge, edge, edge, edge)
            background = style.fill(style.control, 13)
        }
        style.add(card, test, 10)
        fun showPrompt() {
            if (!test.isAttachedToWindow || !test.hasFocus()) return
            val prompt = if (promptView.visibility == View.VISIBLE) test.top - promptView.top else 0
            // Allow the first row of actions to appear without shifting the
            // field on every keystroke. Leave room before the row is inflated.
            val nextRow = (card.indexOfChild(test) + 1 until card.childCount)
                .map { card.getChildAt(it) }
                .firstOrNull { it.visibility == View.VISIBLE && it.height > 0 }
            val rowHeight = ((nextRow?.bottom ?: test.bottom) - test.bottom)
                .coerceIn(style.dp(56), style.dp(112))
            val space = SettingsMeasure.practiceInsets(
                settingsScroll()?.height ?: 0, test.height, prompt, test.top - exerciseHeader.top,
                style.dp(if (InputOptions.showPinyin(this)) 32 else 12), rowHeight,
            )
            val area = Rect()
            test.getDrawingRect(area)
            area.top -= space.above
            area.bottom += space.below
            test.requestRectangleOnScreen(area, true)
        }
        test.setOnFocusChangeListener { view, focused -> if (focused) view.post { showPrompt() } }
        val practiceScroll = settingsScroll()
        // Leave the user's position alone after an intentional scroll. Inset changes
        // and EditText's automatic reveal are layout events, not touch gestures.
        practiceScroll?.setOnTouchListener { _, event ->
            if (event.actionMasked == android.view.MotionEvent.ACTION_MOVE) practiceReturn.clear()
            false
        }
        practiceScroll?.setOnGenericMotionListener { _, event ->
            if (event.actionMasked == android.view.MotionEvent.ACTION_SCROLL) practiceReturn.clear()
            false
        }
        ViewCompat.setOnApplyWindowInsetsListener(test) { view, insets ->
            val visible = insets.isVisible(WindowInsetsCompat.Type.ime())
            if (test.hasFocus() && visible) view.post { showPrompt() }
            if (practiceReturn.onIme(visible) && practiceScroll != null) {
                view.postOnAnimation {
                    if (!test.isAttachedToWindow || practiceScroll !== settingsScroll()) return@postOnAnimation
                    val open = ViewCompat.getRootWindowInsets(test)?.isVisible(WindowInsetsCompat.Type.ime()) == true
                    val position = practiceReturn.take(open) ?: return@postOnAnimation
                    if (test.hasFocus() && test.hasWindowFocus()) practiceScroll.scrollTo(0, position)
                }
            }
            insets
        }
        // Leave long-press to Android so selection, Paste and Select all work.
        val selectedActions = LinearLayout(this)
        fun practiceText(): String? {
            val part = TypingTips.practiceText(test.text, test.selectionStart, test.selectionEnd)
            if (part == null) Toast.makeText(this, t("请先选中要用的文字", "Select some text first"), Toast.LENGTH_SHORT).show()
            return part
        }
        gridButton(selectedActions, t("存为常用语", "Save a phrase")) {
            practiceText()?.let { phrases().edit(suggestedText = it) }
        }
        gridButton(selectedActions, t("纠正听写", "Fix dictation")) {
            val text = practiceText()
            if (text != null) {
                AlertDialog.Builder(this).setTitle(t("这段文字是？", "What did you select?"))
                    .setItems(arrayOf(t("这是听错的字", "This was misheard"),
                        t("这是正确写法", "This is the right spelling"))) { _, choice ->
                        val fixes = VoiceTermsDialog(this, style, VoiceOptions.preferences(this), ::refreshDeployment)
                        if (choice == 0) fixes.showEditor(misheard = text) else fixes.showEditor(suggested = text)
                    }
                    .setNegativeButton(t("取消", "Cancel"), null).show()
            }
        }
        for (i in 0 until selectedActions.childCount) {
            (selectedActions.getChildAt(i) as Button).apply {
                setSingleLine(false)
                minHeight = style.dp(48)
            }
        }
        style.add(card, selectedActions, 6)
        val selectionHint = if (fullToolbar && InputOptions.typingExamples(this, fullToolbar)) {
            description(card, t("长按选中几个字，就只用选中的部分。没选时用整段。保存前还能改。",
                "Long-press to select part of the text, or use the whole draft. You can edit it before saving."))
        } else null
        fun updatePracticeActions(result: Boolean) {
            val state = if (test.text.isNullOrBlank()) View.GONE else View.VISIBLE
            selectedActions.visibility = state
            selectionHint?.visibility = if (result) View.GONE else state
        }
        typingPanels[fullToolbar]?.let { area ->
            action(card, TypingPanels.returnLabel(area, english)) { displayTypingArea(area) }.apply {
                setSingleLine(false)
                minHeight = style.dp(48)
            }
        }
        val undo = TypingTips.PracticeUndo()
        val details = if (fullToolbar) description(card, "").apply { visibility = View.GONE } else null
        val edits = LinearLayout(this)
        fun clearPractice() {
            undo.clear(test.text, practicePrompt, { test.text.clear() }, ImeDiagnostics::clearTrial)
            if (test.hasFocus()) getSystemService(InputMethodManager::class.java).restartInput(test)
        }
        fun resume() {
            test.requestFocus()
            test.post {
                if (test.isAttachedToWindow && test.hasFocus()) {
                    showPrompt()
                    getSystemService(InputMethodManager::class.java).showSoftInput(test, InputMethodManager.SHOW_IMPLICIT)
                }
            }
        }
        action(undoArea, t("撤销清空", "Undo clear")) {
            undo.take(test.text)?.let { (original, prompt) ->
                practicePrompt = prompt
                test.setText(original)
                test.setSelection(test.text.length)
                resume()
            }
        }.apply {
            setSingleLine(false)
            minHeight = style.dp(48)
        }

        fun sampleOpen() = test.hasFocus() && practicePrompt == PracticeDraft.GOAL && PracticeDraft.visible.value
        fun choose(next: String) {
            if (!test.isAttachedToWindow || sampleOpen()) return
            fun applyLesson() {
                if (!test.isAttachedToWindow) return
                if (next != practicePrompt && next != PracticeCoach.FREE) {
                    clearPractice()
                } else if (PracticeCoach.startsTrial(test.text,
                        android.view.inputmethod.BaseInputConnection.getComposingSpanStart(test.text) >= 0, false)) {
                    ImeDiagnostics.clearTrial()
                }
                practicePrompt = next
                updatePracticeHint()
                resume()
            }
            val composing = android.view.inputmethod.BaseInputConnection.getComposingSpanStart(test.text) >= 0
            if (!coach.confirm(practicePrompt, test.text, next, composing)) {
                applyLesson()
                return
            }
            AlertDialog.Builder(this)
                .setTitle(t("清空试打，换一道练习？", "Clear this draft for a new exercise?"))
                .setMessage(t("换题后，开始打字前还可以点「撤销清空」。", "You can undo the clear until you start typing."))
                .setNegativeButton(t("继续写", "Keep typing")) { _, _ -> resume() }
                .setPositiveButton(t("清空并换题", "Clear and switch")) { _, _ -> applyLesson() }
                .show()
        }
        fun pick() {
            if (sampleOpen()) return
            val choices = coach.choices()
            AlertDialog.Builder(this)
                .setTitle(t("想练什么？", "Choose an exercise"))
                .setSingleChoiceItems(PracticeRows(style, choices),
                    choices.indexOfFirst { it.first == practicePrompt }) { dialog, position ->
                    dialog.dismiss()
                    choose(choices[position].first)
                }
                .setNegativeButton(t("取消", "Cancel"), null)
                .show().listView.showPracticeContext()
        }
        launchPractice = { prompt ->
            if (prompt == null) pick() else choose(coach.restore(prompt))
        }
        val help = LinearLayout(this)
        gridButton(help, t("新手指南", "Quick start"), ::beginners)
        gridButton(help, t("练习存一句", "Try a reply")) { phrases().learnReply() }
        style.add(card, help, 8)
        fun openSample() {
            if (sampleOpen()) return
            val manager = getSystemService(InputMethodManager::class.java)
            fun tryHere(): Boolean = test.hasFocus() && test.isAttachedToWindow && test.hasWindowFocus() &&
                test.text.isEmpty() && manager.isActive(test) && PracticeDraft.start(test.id)
            if (tryHere()) return
            resume()
            // Wait for the practice editor to be served after the keyboard reopens.
            test.postDelayed({
                if (test.hasFocus() && test.hasWindowFocus() && test.isAttachedToWindow &&
                    practicePrompt == PracticeDraft.GOAL && test.text.isEmpty() && !sampleOpen() && !tryHere()) {
                    android.widget.Toast.makeText(this,
                        t("点一下空白试打框，再打开例稿。已有的听写稿请先处理。",
                            "Tap the empty practice box and try again. Finish any existing draft first."),
                        android.widget.Toast.LENGTH_LONG).show()
                }
            }, 360)
        }
        gridButton(switcher, t("选练习", "Exercises"), ::pick)
        gridButton(switcher, t("换一句", "Next")) {
            val composing = android.view.inputmethod.BaseInputConnection.getComposingSpanStart(test.text) >= 0
            if (practicePrompt == PracticeDraft.GOAL && test.text.isEmpty() && !composing) {
                openSample()
            } else if (coach.retry(practicePrompt, test.text, composing)) {
                clearPractice()
                resume()
            } else {
                choose(coach.next(practicePrompt))
            }
        }
        val sampleStatus = style.label(t("听写改字 · 未录音", "Practice draft · Mic off"), 15, style.accent, true).apply {
            minHeight = style.dp(48)
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            visibility = View.GONE
        }
        switcher.addView(sampleStatus, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        gridButton(edits, t("清空", "Clear")) { clearPractice() }
        gridButton(edits, t("复制", "Copy")) {
            if (test.text.isNotEmpty()) getSystemService(android.content.ClipboardManager::class.java)
                .setPrimaryClip(android.content.ClipData.newPlainText(t("试打结果", "Practice"), test.text.toString()))
        }
        style.add(card, edits, 6)
        refreshPractice = {
            val draft = test.text
            val composing = android.view.inputmethod.BaseInputConnection.getComposingSpanStart(draft) >= 0
            val showingSample = sampleOpen()
            val usual = if (showingSample) View.GONE else View.VISIBLE
            switcher.getChildAt(0).visibility = usual
            switcher.getChildAt(1).visibility = usual
            sampleStatus.visibility = if (showingSample) View.VISIBLE else View.GONE
            val hint = if (showingSample) sampleHint else fieldHint
            if (test.hint != hint) test.hint = hint
            val message = if (showingSample) {
                t("在下方把「他」换成「她」，再点「插入」。", "Change 他 to 她 below, then tap Insert.")
            } else coach.message(practicePrompt, draft, composing)
            if (promptView.text != message) promptView.text = message
            promptView.visibility = if (message.isEmpty()) View.GONE else View.VISIBLE
            val typed = draft.isNotEmpty()
            edits.visibility = if (typed) View.VISIBLE else View.GONE
            help.visibility = if (typed || practicePrompt.isNotEmpty()) View.GONE else View.VISIBLE
            val showRestore = undo.available(draft) && !showingSample
            if (showRestore != (undoArea.visibility == View.VISIBLE)) {
                undoArea.visibility = if (showRestore) View.VISIBLE else View.GONE
                if (showRestore && test.hasFocus()) test.post { showPrompt() }
            }
            val done = !composing && coach.complete(practicePrompt, draft)
            val retry = coach.retry(practicePrompt, draft, composing)
            // Keep both rows of actions together after feedback. Bring back
            // the help and metrics if the user edits or returns to free typing.
            val lessonResult = done || retry
            updatePracticeActions(lessonResult)
            val next = switcher.getChildAt(1) as Button
            val label = when {
                done -> t("下一句", "Next example")
                practicePrompt == PracticeDraft.GOAL && !typed && !composing -> t("打开例稿", "Open sample")
                retry -> t("重试", "Retry")
                practicePrompt.isEmpty() -> t("开始练习", "Start")
                else -> t("换一句", "Next")
            }
            if (next.text != label) next.text = label
            if (details != null) {
                val stats = ImeDiagnostics.trialStats.value
                val count = Character.codePointCount(draft, 0, draft.length)
                details.visibility = if (!lessonResult && (typed || stats.backspaces > 0)) View.VISIBLE else View.GONE
                details.text = t("${count} 字 · 选第一个词 ${stats.first} 次 · 退格 ${stats.backspaces} 次",
                    "$count characters · ${stats.first} first picks · ${stats.backspaces} backspaces")
            }
        }
        test.doAfterTextChanged {
            updatePracticeHint()
        }
        updatePracticeHint()
        if (packageName == "local.rime.unified.qa") {
            val voice = VoiceOptions.preferences(this)
            val mode = PracticeDecoding.read(voice.getInt(PracticeDecoding.KEY, PracticeDecoding.OFF))
            val choices = listOf(t("原方式", "Original"), t("轻量模型", "Acoustic model"), t("人声检测", "Speech detection"),
                t("中英对照", "Bilingual check"), t("自然停顿", "Natural pauses"))
            option(card, t("长听写试验", "Long dictation test"), choices, mode) { index ->
                if (index != mode) {
                    testDraft = test.text.toString()
                    voice.edit().putInt(PracticeDecoding.KEY, PracticeDecoding.read(index)).apply()
                    render()
                }
            }
            if (mode != PracticeDecoding.OFF) {
                val issue = when {
                    PrivacyControls.blocksHistory -> t("隐私模式下沿用原方式。", "The original mode stays active during private input.")
                    voice.getString("recognition_language", "auto") != "auto" ->
                        t("请把识别语言设为「中英自动」。", "Choose Chinese and English (auto) for speech.")
                    voice.getBoolean(VoiceOptions.MIXED_RECOVERY, false) ->
                        t("请先关闭「混说二次识别」。", "Turn off Retry mixed speech first.")
                    InlineVoice.longLimitSeconds(voice) != 0 || InlineVoice.EndMode.read(voice) != InlineVoice.EndMode.MANUAL ->
                        t("请将长段听写设为不限时、手动结束。", "Use unlimited dictation with manual stop.")
                    VoiceOptions.insertOnStop(voice, false) ->
                        t("请先开启「长段写入前确认」。", "Turn on Confirm long dictation first.")
                    mode == PracticeDecoding.PAUSES ->
                        t("只在上方试打框生效。中英混说超过 40 秒、最多 60 秒时，手动结束后按停顿分段识别。思考时不会自动暂停，其他时长沿用原方式。",
                            "Only in this field. After you stop, mixed speech over 40 and up to 60 seconds is split at pauses for recognition. Thinking never pauses recording. Other lengths use the original mode.")
                    mode == PracticeDecoding.BILINGUAL ->
                        t("仅限上方试打。说 40 到 60 秒中英混合内容，手动停止。符合条件时会多识别一次，选一份原稿给你确认，等待会久一些。",
                            "Only in this field. Speak Chinese and English for 40–60 seconds, then stop manually. Eligible takes run twice, so your draft takes longer. Review before inserting.")
                    else -> null
                }
                description(card, issue ?: t("只在上方试打框生效。点麦克风说 40 多秒，手动结束后先看原稿。超过 60 秒沿用原方式。",
                    "Only in this field. Tap the mic and speak for over 40 seconds. Stop to review your draft. Over 60 seconds uses the original mode."))
            }
        }
        refreshKeyboardStatus()

        val typing = section(Group.TYPING)
        settingGrid(typing, typingSettings())
        val examples = InputOptions.typingExamples(this, fullToolbar)
        fun showTypingOptions() {
            rememberDraft()
            render(keepPosition = true)
        }
        toggle(typing, t("显示详细用法和例子", "Show typing examples"), examples) {
            InputOptions.setTypingExamples(this, fullToolbar, it)
            showTypingOptions()
        }
        // Inline examples share the same type sizes and contrast as the surrounding settings.
        // No extra screen or persistent setting is needed to reveal a recipe.
        fun moreExamples(panel: LinearLayout, title: String, body: (LinearLayout) -> Unit) {
            val reveal = action(panel, title) {}
            val content = style.column()
            style.add(panel, content, 0)
            body(content)
            fun show(open: Boolean) {
                content.visibility = if (open) View.VISIBLE else View.GONE
                reveal.text = if (open) t("收起例子", "Hide examples") else title
                reveal.isSelected = open
                ViewCompat.setStateDescription(reveal, if (open) t("已展开", "Expanded") else t("已收起", "Collapsed"))
            }
            reveal.setSingleLine(false)
            reveal.minHeight = style.dp(48)
            show(false)
            reveal.setOnClickListener { show(content.visibility != View.VISIBLE) }
        }
        val active = typingPanels[fullToolbar]
        fun topic(area: TypingArea, content: (LinearLayout) -> Unit) {
            val expanded = active == area
            val name = t(area.zh, area.en)
            val title = if (expanded) "▾  $name" else "›  $name"
            val header = action(typing, title, expanded) {
                rememberDraft()
                typingPanels.select(fullToolbar, area, toggle = true)
                render(keepPosition = true)
                revealTypingArea(area)
            }.apply {
                gravity = android.view.Gravity.START or android.view.Gravity.CENTER_VERTICAL
                setSingleLine(false)
                minHeight = style.dp(48)
                setPaddingRelative(style.dp(16), style.dp(10), style.dp(12), style.dp(10))
                contentDescription = name
                ViewCompat.setAccessibilityHeading(this, true)
                ViewCompat.setStateDescription(this, if (expanded) t("已展开", "Expanded") else t("已收起", "Collapsed"))
            }
            typingTargets[area] = header
            if (expanded) {
                val panel = style.column()
                style.add(typing, panel, 6)
                typingPanels.previous(fullToolbar)?.let { source ->
                    action(panel, TypingPanels.returnLabel(source, english), false, ::returnToTypingArea).apply {
                        setSingleLine(false)
                        minHeight = style.dp(48)
                    }
                }
                content(panel)
                val footer = LinearLayout(this)
                val back = if (typingPanels.previous(fullToolbar) == null) t("收起这组", "Collapse") else t("返回上一步", "Go back")
                gridButton(footer, back, ::returnToTypingArea)
                gridButton(footer, t("回到试打", "Try typing"), ::tryTyping)
                style.add(panel, footer, 8)
                watchTypingArea(fullToolbar, header, panel)
            } else if (fullToolbar && examples && active == null) {
                description(typing, t(area.summary, area.hint))
            }
        }
        topic(TypingArea.WORDS) { panel ->
            val on = InputOptions.sentenceAlternatives(this)
            val mode = InputOptions.everydayMode(this)
            val local = InputOptions.localChoice(this)
            val reply = currentReplyStep()
            val help = TypingTips.sentencePanel(on, local, mode, reply, examples)
            toggle(panel, t("更多整句候选", "More sentence choices"), on) {
                InputOptions.setSentenceAlternatives(this, it)
                showTypingOptions()
            }
            help.note?.let { description(panel, t(it.first, it.second)) }

            // Keep one route to these controls even when a settings search opens a paused panel.
            val controls = style.column()
            if (!on) {
                val closed = t("查看已保留的设置", "Review saved settings")
                val opened = t("收起已保留的设置", "Hide saved settings")
                controls.visibility = View.GONE
                val reveal = action(panel, closed) {}
                fun expand(show: Boolean) {
                    controls.visibility = if (show) View.VISIBLE else View.GONE
                    reveal.text = if (show) opened else closed
                    reveal.isSelected = show
                    ViewCompat.setStateDescription(reveal, if (show) t("已展开", "Expanded") else t("已收起", "Collapsed"))
                }
                expand(false)
                reveal.setOnClickListener { expand(controls.visibility != View.VISIBLE) }
            }
            style.add(panel, controls, 0)
            val replyLabel = replyLabels()[mode.ordinal]
            action(controls, t("打字时提示常用句", "Suggest everyday replies") + " · " + replyLabel) { replyMode() }
            help.reply?.let { description(controls, t(it.first, it.second)) }
            when (help.link) {
                TypingTips.ReplyStep.COUNT -> action(controls, t("查看候选栏", "Review candidate bar")) { candidateCount() }
                else -> Unit
            }
            toggle(controls, t("本地整句优选", "Rank Chinese sentences locally"), local) {
                InputOptions.setLocalChoice(this, it)
                showTypingOptions()
            }
            help.rank?.let { description(controls, t(it.first, it.second)) }
            toggle(panel, t("长按候选显示来源", "Hold candidates to show their source"), InputOptions.explain(this)) {
                InputOptions.setExplain(this, it)
            }
        }
        topic(TypingArea.STREETS) { panel ->
            val streetMode = InputOptions.addressMode(this)
            val streetChoice = InputOptions.streetChoice(this)
            val options = TypingTips.streetOrder
            option(panel, t("地址优先", "Prioritize street names"), options.map { mode ->
                TypingTips.streetChoiceLabel(mode).let { t(it.first, it.second) }
            }, options.indexOf(streetChoice)) { index ->
                InputOptions.setAddressMode(this, options[index])
                showTypingOptions()
            }
            val streetStep = TypingTips.streetStep(streetChoice,
                InputOptions.chineseSchema(this) == "double_pinyin_flypy", InputOptions.count(this))
            TypingTips.streetTip(streetChoice, streetStep, examples)?.let { description(panel, t(it.first, it.second)) }
            when (streetStep) {
                TypingTips.StreetStep.FLY -> action(panel, t("查看输入方式", "Review typing method")) { schemeCatalog() }
                TypingTips.StreetStep.COUNT -> action(panel, t("查看候选栏", "Review candidate bar")) { candidateCount() }
                else -> Unit
            }
            action(panel, t("存一个常用路名", "Save a street name")) { phrases().wordShortcut(street = true) }
            toggle(panel, t("理科术语简拼", "Science abbreviations"), InputOptions.subjectInitials(this)) {
                InputOptions.setSubjectInitials(this, it)
                showTypingOptions()
            }
            val scienceExample = examples && fullToolbar && InputOptions.subjectInitials(this) &&
                InputOptions.chineseSchema(this) != "double_pinyin_flypy"
            toggle(panel, t("用首字母找词", "Find words by initials"), InputOptions.showWholeTerms(this)) {
                InputOptions.setShowWholeTerms(this, it)
                showTypingOptions()
            }
            val wordStep = TypingTips.wordStep(
                InputOptions.showWholeTerms(this), streetMode, InputOptions.subjectInitials(this),
                InputOptions.sentenceAlternatives(this), InputOptions.count(this),
                InputOptions.chineseSchema(this) == "double_pinyin_flypy",
            )
            val wordTip = TypingTips.extraWord(wordStep, examples).let { t(it.first, it.second) }
            description(panel, wordTip.substringBefore('\n'))
            val later = InputOptions.deferInitials(this)
            val orderHint = TypingTips.orderHint(wordStep, later, fullToolbar, PrivacyControls.enabled)
            if (orderHint != null) {
                toggle(panel, t("补全词放后面", "Show extra matches later"), later) {
                    InputOptions.setDeferInitials(this, it)
                    showTypingOptions()
                }
                if (fullToolbar || later) description(panel, t(orderHint.first, orderHint.second))
            }
            val twoLetters = TypingTips.twoLetters(wordStep, fullToolbar, examples, PrivacyControls.enabled)
            val teachWord = examples && wordStep == TypingTips.WordStep.READY && !PrivacyControls.enabled
            if (teachWord && !fullToolbar) {
                twoLetters?.let { description(panel, t(it.first, it.second)) }
                action(panel, t("试着打「糯米粥」", "Practice typing 糯米粥")) { openPractice(PracticeCoach.REFINE) }
            } else if (teachWord || (scienceExample && !PrivacyControls.enabled)) {
                moreExamples(panel, t("看首字母的用法", "See how initials work")) { more ->
                    if (teachWord) {
                        twoLetters?.let { description(more, t(it.first, it.second)) }
                        description(more, wordTip.substringAfter('\n'))
                        action(more, t("试着打「糯米粥」", "Practice typing 糯米粥")) { openPractice(PracticeCoach.REFINE) }
                        action(more, t("试着打「数据线」", "Practice typing 数据线")) { openPractice(PracticeCoach.EXPAND) }
                    }
                    if (scienceExample) description(more, t("打 yglsl 找「依概率收敛」。也可以打全一个字，比如 mdengjz 找「幂等矩阵」。",
                        "Try yglsl for 依概率收敛. Spell out one syllable in mdengjz for 幂等矩阵."))
                }
            }
            when (wordStep) {
                TypingTips.WordStep.SENTENCES -> action(panel, t("查看整句设置", "Review sentence settings")) {
                    followTypingLink(TypingArea.WORDS)
                }
                TypingTips.WordStep.FLY -> {
                    if (streetStep != TypingTips.StreetStep.FLY) action(panel, t("查看输入方式", "Review typing method")) { schemeCatalog() }
                }
                TypingTips.WordStep.COUNT -> {
                    if (streetStep != TypingTips.StreetStep.COUNT) action(panel, t("查看候选栏", "Review candidate bar")) { candidateCount() }
                }
                else -> Unit
            }
            action(panel, t("查中文词的首字母", "Look up Chinese initials")) { findMixedWord() }
            if (!PrivacyControls.enabled) {
                action(panel, t("还找不到？给这个词加简写", "Still missing? Save a shortcut")) {
                    phrases().wordShortcut()
                }
            }
        }
        topic(TypingArea.MIXED) { panel ->
            val englishWord = InputOptions.showEnglishWord(this)
            val lesson = TypingTips.mixedLesson(
                InputOptions.mixedExact(this), InputOptions.showSpaced(this), InputOptions.latinPriority(this),
                englishWord, InputOptions.mixedFirst(this), InputOptions.brandSlot(this),
                InputOptions.englishCompletion(this), InputOptions.addressMode(this) != 0,
                InputOptions.chineseSchema(this) == "double_pinyin_flypy", fullToolbar, examples,
            )
            toggle(panel, t("小写输入中英混合词", "Mixed terms in lowercase"), InputOptions.mixedExact(this)) {
                InputOptions.setMixedExact(this, it)
                showTypingOptions()
            }
            toggle(panel, t("也显示带空格的写法", "Show a version with spaces"), InputOptions.showSpaced(this)) {
                InputOptions.setShowSpaced(this, it)
                showTypingOptions()
            }
            toggle(panel, t("品牌与英文优先", "Prioritize brands and English"), InputOptions.latinPriority(this)) {
                InputOptions.setLatinPriority(this, it)
                showTypingOptions()
            }
            toggle(panel, t("中文里也提示英文单词", "Suggest English words in Chinese"), englishWord) {
                InputOptions.setShowEnglishWord(this, it)
                showTypingOptions()
            }
            toggle(panel, t("完整品牌词排第一", "Show mixed brand names first"), InputOptions.mixedFirst(this)) {
                InputOptions.setMixedFirst(this, it)
                showTypingOptions()
            }
            toggle(panel, t("为品牌和术语留一位", "Reserve a spot for brands and terms"), InputOptions.brandSlot(this)) {
                InputOptions.setBrandSlot(this, it)
                showTypingOptions()
            }
            lesson.needed?.let { description(panel, t(it.first, it.second)) }
            if (lesson.reviewEnglish) {
                action(panel, t("查看英文补全", "Review English completions")) { followTypingLink(TypingArea.ENGLISH) }
            }
            if (lesson.reviewStreet) {
                description(panel, t("当前优先找路名。需要在中文里提示英文时，可以先关掉「地址优先」。",
                    "Street names come first. To see English words here, turn off Prioritize street names."))
                action(panel, t("查看地址优先设置", "Review street priority")) { followTypingLink(TypingArea.STREETS) }
            }
            if (lesson.samples.isNotEmpty()) {
                fun usage(parent: LinearLayout) {
                    lesson.samples.forEach { description(parent, t(it.first, it.second)) }
                    action(parent, t("找品牌、地名和机场", "Find brands, places and airports")) { lookupHelp() }
                    if (lesson.practice) action(parent, t("试着打「USB接口」", "Practice typing USB接口")) { openPractice(PracticeCoach.MIX) }
                }
                if (fullToolbar) moreExamples(panel, t("看中英混输例子", "See mixed typing examples"), ::usage)
                else usage(panel)
            }
        }
        topic(TypingArea.ENGLISH) { panel ->
            val spelling = InputOptions.englishCorrection(this)
            val completions = InputOptions.englishCompletion(this)
            val spaces = InputOptions.englishSpacing(this)
            toggle(panel, t("英文拼写纠错", "English spelling correction"), spelling) {
                InputOptions.setEnglishCorrection(this, it)
                showTypingOptions()
            }
            TypingTips.spellingHelp(spelling, examples).let { description(panel, t(it.first, it.second)) }
            if (spelling) {
                if (Build.VERSION.SDK_INT >= 34) {
                    description(panel, t("按空格纠错后，点候选栏的「还原」可换回刚打的拼写。",
                        "After Space corrects a word, tap Undo in the suggestion bar to restore your spelling."))
                }
                val keepRepeat = InputOptions.protectRepeatedLetter(this)
                toggle(panel, t("多按一个字母时保留原样", "Keep accidental doubles on Space"), keepRepeat) {
                    InputOptions.setProtectRepeatedLetter(this, it)
                    showTypingOptions()
                }
                TypingTips.repeatedLetterHelp(keepRepeat, examples).let { description(panel, t(it.first, it.second)) }
            }
            action(panel, t("练习选对英文单词", "Practice picking a spelling")) { spellingLesson() }
            toggle(panel, t("优先补全常用英文词", "Prioritize common English completions"), completions) {
                InputOptions.setEnglishCompletion(this, it)
                showTypingOptions()
            }
            if (examples) TypingTips.completionHelp(completions).let { description(panel, t(it.first, it.second)) }
            val spaceCompletion = InputOptions.englishSpaceCompletion(this)
            toggle(panel, t("空格接受英文补全", "Accept English completions with Space"), spaceCompletion) {
                InputOptions.setEnglishSpaceCompletion(this, it)
                showTypingOptions()
            }
            if (!spaceCompletion) description(panel, t("只打了开头时，空格保留已输入的字母。想补全，点候选词。",
                "Space keeps the prefix you typed. Tap a suggestion to complete the word."))
            toggle(panel, t("连点英文候选时自动加空格", "Add spaces between English candidate taps"), spaces) {
                InputOptions.setEnglishSpacing(this, it)
                showTypingOptions()
            }
            if (examples) TypingTips.spacingHelp(spaces).let { description(panel, t(it.first, it.second)) }
        }
        topic(TypingArea.NEXT) { panel ->
            if (Build.VERSION.SDK_INT >= 31) {
                action(panel, t("选完中文后，接着写", "After choosing Chinese words")) { chineseSuggestions() }
                if (examples) description(panel, t("设置下一个词的提示，也能用自己存的常用语补全。", "Set up suggestions for the next word or the rest of your saved reply."))
            }
            action(panel, t("英文打完一个词，接着写", "Keep writing in English")) { englishSuggestions() }
            if (examples) description(panel, t("选择要提示的单词、品牌和刚用过的搭配。", "Choose suggestions for words, brands and repeated phrases."))
            action(panel, t("打了两个字母，没找到词？", "Can’t find a word after two letters?")) { prefixHelp() }
            action(panel, t("先显示中文还是时间？", "Words or time first?")) { calendarHelp() }
        }
        val editing = section(Group.EDITING)
        option(editing, t("长按退格", "Hold Backspace"), listOf(
            t("上滑清空", "Swipe up to clear"),
            t("连续删除", "Repeat Backspace"),
        ), if (InputOptions.backspaceClear(this)) 0 else 1) { index ->
            InputOptions.setBackspaceClear(this, index == 0)
            render()
        }
        TypingPanels.backspaceHelp(InputOptions.backspaceClear(this)).let {
            description(editing, t(it.first, it.second))
        }
        settingGrid(editing, editingSettings())
        description(editing, t("打开「工具 → 编辑文字」，可以移动光标、选字和撤销。",
            "Open Edit text under Tools to move the cursor, select text, or undo."))
    }

    private fun practiceCoach(): PracticeCoach {
        val full = InputOptions.fullToolbar(this)
        return PracticeCoach(InputOptions.chineseSchema(this), !UiLanguage.usesChinese(this), full,
            InputOptions.typingExamples(this, full), InputOptions.latinPriority(this) && InputOptions.mixedExact(this),
            canExpand = !PrivacyControls.enabled && TypingTips.wordStep(
                InputOptions.showWholeTerms(this), InputOptions.addressMode(this), InputOptions.subjectInitials(this),
                InputOptions.sentenceAlternatives(this), InputOptions.count(this),
                InputOptions.chineseSchema(this) == "double_pinyin_flypy",
            ) == TypingTips.WordStep.READY,
            canChangeReading = !PrivacyControls.enabled && InputOptions.sentenceAlternatives(this),
            canEditDraft = !PrivacyControls.enabled && keyboardSetup() == KeyboardSetup.ACTIVE)
    }

    private fun updatePracticeHint() { refreshPractice?.invoke() }

    private fun typingSettings(): List<Setting> = listOf(
        Setting(t("键盘布局", "Keyboard layout"), groupName(Group.TYPING), "布局 九宫格 横屏 全键盘") { openNative(NavigationRoute.VirtualKeyboard) },
        Setting(t("选择拼音或英文", "Choose Pinyin or English"), groupName(Group.TYPING), "输入方案 雾凇 小鹤 双拼 万象 拼音 英文 input schemes") { schemeCatalog() },
        Setting(t("候选栏", "Candidate bar"), groupName(Group.TYPING), "候选数量 候选数 排列 每页 七个 7 个词 candidates per page") { candidateCount() },
        Setting(t("近音也能找词", "Similar sounds"), groupName(Group.TYPING), "模糊音 拼音 打全 优先匹配 原顺序 全拼 首选 读音 口音 前后鼻音 平翘舌 in ing z zh c ch s sh n l fuzzy pinyin exact spelling similar sounds") { fuzzySettings() },
        Setting(t("长句选词", "Words in sentences"), groupName(Group.TYPING), "语法模型 组句 长句 八股文 万象 RIME-LMDG sentence model") { grammarSettings() },
    )

    private fun editingSettings(): List<Setting> = listOf(
        Setting(t("数字与符号", "Numbers & symbols"), groupName(Group.EDITING), "标点 数字 符号 punctuation 123") { punctuationSettings() },
        Setting(t("剪贴板", "Clipboard"), groupName(Group.EDITING), "复制 粘贴 历史 paste copy clipboard", HelpTopic.CLIP) { clipboardSettings() },
    )

    private fun sizeSettings(): List<Setting> = AppPrefs.defaultInstance().keyboard.let { keyboard ->
        listOf(
            Setting(t("键盘高度", "Keyboard height"), groupName(Group.SIZE), "按键大小 高矮", HelpTopic.HEIGHT) { openNative(NavigationRoute.VirtualKeyboard, keyboard.heightScale.key) },
            Setting(t("候选字号", "Candidate text size"), groupName(Group.SIZE), "字体 大小 字号 紧凑 候选栏 preview font compact", HelpTopic.FONT) { showCandidateSize() },
        )
    }

    private fun showCandidateSize() {
        val pref = AppPrefs.defaultInstance().keyboard.candidateFontScale
        val initial = pref.getValue()
        val theme = runCatching { ThemeManager.activeTheme }.getOrNull()
        val base = theme?.style?.candidateTextSize ?: 18f
        val font = runCatching { theme?.fonts?.candidate }.getOrNull()
        val body = settingsDialogBody()
        val title = t("候选字号", "Candidate text size")
        val caption = style.label("", 15, style.muted, false)
        style.add(body, caption, 8)
        val line = LinearLayout(this).apply {
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(style.dp(4), style.dp(6), style.dp(4), style.dp(6))
        }
        val sample = android.widget.HorizontalScrollView(this).apply {
            background = style.fill(style.page, 15)
            isHorizontalScrollBarEnabled = false
            addView(line)
        }
        val words = t("你好 你 好 您好 你们 你好吗", "Hello Help Here He Hey Held").split(" ")
        val candidates = words.mapIndexed { i, word ->
            style.label(word, 18, if (i == 0) style.onAccent else style.ink, false).apply {
                if (font != null) typeface = font
                setSingleLine(true)
                gravity = android.view.Gravity.CENTER
                minWidth = style.dp(40)
                minHeight = style.dp(40)
                setPadding(style.dp(5), 0, style.dp(5), 0)
                if (i == 0) background = style.fill(style.accent, 11)
                line.addView(this)
            }
        }
        style.add(body, sample, 8)
        val slider = android.widget.SeekBar(this).apply {
            max = CandidateScale.STEPS
            progress = CandidateScale.position(initial)
            minimumHeight = style.dp(48)
            thumbTintList = ColorStateList.valueOf(style.accent)
            progressTintList = thumbTintList
            isSoundEffectsEnabled = false
        }
        style.add(body, slider, 6)
        val row = LinearLayout(this)
        val labels = listOf(t("紧凑", "Compact"), t("标准", "Default"), t("大字", "Large"))
        val presets = CandidateScale.presets.mapIndexed { i, value ->
            style.button(labels[i], false) { slider.progress = CandidateScale.position(value) }.apply {
                setPadding(style.dp(2), style.dp(6), style.dp(2), style.dp(6))
                isSoundEffectsEnabled = false
                minWidth = 0
                minimumWidth = 0
                row.addView(this, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
                    if (i > 0) marginStart = style.dp(6)
                })
            }
        }
        style.add(body, row, 0)
        description(body, t("只调整候选文字大小，键盘高度不变。", "Only candidate text changes. Keyboard height stays the same."))
        fun preview(value: Int) {
            caption.text = t("候选预览", "Candidate preview") + "  ·  $value%"
            slider.contentDescription = "$title $value%"
            candidates.forEach { it.textSize = CandidateScale.sp(base, value) }
            sample.scrollTo(0, 0)
            presets.forEachIndexed { i, button ->
                val selected = CandidateScale.presets[i] == value
                if (button.isSelected != selected) {
                    button.isSelected = selected
                    button.setTextColor(if (selected) style.onAccent else style.ink)
                    button.background = style.ripple(if (selected) style.accent else style.control, 15)
                }
            }
        }
        slider.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: android.widget.SeekBar, index: Int, fromUser: Boolean) {
                preview(CandidateScale.percent(index))
            }
            override fun onStartTrackingTouch(bar: android.widget.SeekBar) = Unit
            override fun onStopTrackingTouch(bar: android.widget.SeekBar) = Unit
        })
        preview(initial)
        AlertDialog.Builder(this).setTitle(title)
            .setView(ScrollView(this).apply { addView(body) })
            .setNegativeButton(t("取消", "Cancel"), null)
            .setPositiveButton(t("应用", "Apply")) { _, _ ->
                val value = CandidateScale.percent(slider.progress)
                if (value != initial) {
                    pref.setValue(value)
                    render()
                }
            }.show()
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
            setSingleLine(false)
            minHeight = style.dp(48)
            setPadding(style.dp(3), style.dp(7), style.dp(3), style.dp(7))
        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
            if (parent.childCount > 0) marginStart = style.dp(6)
        })
    }

    private fun appearancePage() {
        val keyboard = AppPrefs.defaultInstance().keyboard
        val display = section(Group.DISPLAY)
        val mode = AppPrefs.defaultInstance().advanced.uiMode
        val modes = AppPrefs.Advanced.UiMode.entries
        val choices = listOf(t("跟随系统", "Follow system"), t("浅色", "Light"), t("深色", "Dark"))
        option(display, t("显示模式", "Display mode"), choices, mode.getValue().ordinal) { index ->
            val selected = modes[index]
            if (selected != mode.getValue()) {
                mode.setValue(selected)
                AppCompatDelegate.setDefaultNightMode(selected.nightMode)
                recreate()
            }
        }
        toggle(display, t("完整模式显示「复制」等小字", "Show shortcut labels in Full mode"),
            InputOptions.shortcutLabels(this)) { InputOptions.setShortcutLabels(this, it) }
        action(display, t("键盘配色", "Keyboard colors")) { openNative(NavigationRoute.Theme) }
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
        val version = section(Group.VERSION)
        val testing = packageName == "local.rime.unified.qa"
        val track = if (testing) t("独立测试版", "Isolated test") else t("日用版", "Daily")
        description(version, "$track · ${BuildConfig.VERSION_NAME}")
        if (PackCenter.latest(packageName) != null) {
            controls.menu(version, t("检查更新", "Check for updates"), R.drawable.su_circle_arrow_down,
                t("只在有新版时下载$track", if (testing) "Only download a newer test build" else "Only download a newer daily build"),
                ::openUpdates)
        }
        if (UpdateProfiles.forPackage(packageName) != null) {
            controls.menu(version, t("自动检查新版本", "Automatic update checks"),
                R.drawable.su_refresh_cw, t("用 Obtainium 定期检查", "Optional · Set up Obtainium"), ::updateChecks)
        }
        controls.menu(version, t("下载和安装指南", "Download and setup guide"),
            R.drawable.su_external_link, t("无需登录 · 新机安装与常见问题", "No sign-in needed · Setup and troubleshooting"), ::openDownloadGuide)
        controls.menu(version, t("其他更新方式", "Other update options"), R.drawable.su_file_down) { updateOptions() }
        val general = section(Group.LANGUAGE)
        controls.menu(general, t("界面语言", "App language"), R.drawable.su_globe, when (UiLanguage.selection(this)) {
            "zh-CN" -> "简体中文"
            "en" -> "English"
            else -> t("跟随系统", "Device language")
        }) { pickLanguage() }
        controls.menu(general, t("隐私", "Privacy"), R.drawable.su_shield_check) { privacySettings() }
        val card = section(t("扩展工具", "Extra tools"))
        controls.menu(card, t("本机增强", "On-device features"), R.drawable.su_cpu,
            t("语音、整句优选与离线增强包", "Voice, ranking and offline packs")) { open(Page.PACKS) }
        if (Build.VERSION.SDK_INT >= 28) {
            controls.menu(card, t("离线翻译", "Offline translation"), R.drawable.su_languages) {
                startActivity(WindowAppearance.launch(this, TranslationActivity::class.java))
            }
        }
        controls.menu(card, t("本地 GIF", "Saved GIFs"), R.drawable.su_image) { gifSettings() }
        val maintenance = section(Group.MAINTENANCE)
        controls.menu(maintenance, t("诊断与自检", "Diagnostics and self-test"), R.drawable.su_stethoscope) {
            startActivity(Intent(this, DiagnosticsActivity::class.java))
        }
        deploymentCard(maintenance)
        controls.menu(maintenance, t("输入法维护", "Input maintenance"), R.drawable.su_wrench,
            t("引擎选项和恢复默认设置", "Engine options and reset")) { maintenanceTools() }
    }

    private fun openDownloadGuide() {
        openExternal(PackCenter.guide(packageName, !UiLanguage.usesChinese(this)))
    }

    private fun updateChecks() = guide(t("自动检查新版本", "Automatic update checks")) { box, go ->
        description(box, t("由开源应用 Obtainium 定期检查。只添加当前版本类型，更新时保留原应用。",
            "Use the open-source app Obtainium to check for updates. This adds only your current channel. Keep your current app installed."))
        description(box, t("无需 GitHub 账号或令牌。已用过旧地址？请在 Obtainium 里把旧来源换成新地址，保留手机上的键盘。",
            "No GitHub account or token is needed. If you tracked the former repository, change the source in Obtainium and keep the keyboard installed."))
        go(t("添加到 Obtainium", "Add to Obtainium"), true, ::sendUpdateProfile)
        go(t("查看设置步骤", "See setup steps"), false, ::openDownloadGuide)
    }

    private fun sendUpdateProfile() {
        val preset = UpdateProfiles.forPackage(packageName) ?: return
        val link = Uri.parse("obtainium://app/" + Uri.encode(preset))
        for (target in listOf("dev.imranr.obtainium", "dev.imranr.obtainium.fdroid")) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, link).setPackage(target))
                return
            } catch (_: android.content.ActivityNotFoundException) {
                // F-Droid and upstream builds have distinct package names.
            } catch (_: SecurityException) {
                // A work profile might prevent an app-to-app handoff.
            }
        }
        guide(t("无法打开 Obtainium", "Cannot open Obtainium")) { box, go ->
            description(box, t("可以先按指南安装 Obtainium，也可以直接从 GitHub 下载新版。",
                "See how to set up Obtainium or download directly from GitHub."))
            go(t("打开指南", "Open guide"), true, ::openDownloadGuide)
            PackCenter.latest(packageName)?.let { apk ->
                go(t("直接下载", "Download directly"), false) { openExternal(apk) }
            }
        }
    }

    private fun updateOptions() = guide(t("其他更新方式", "Other update options")) { box, go ->
        description(box, t("只安装同一渠道、相同签名的新版本。若提示卸载，请取消。",
            "Use a newer build from the same channel and signer. Cancel any uninstall prompt."))
        PackCenter.latest(packageName)?.let { link ->
            go(t("从 GitHub 直接下载", "Download directly from GitHub"), true) { openExternal(link) }
        }
        go(t("选择本地版本清单", "Choose a local update manifest"), false, ::selectVersionFile)
        getPreferences(MODE_PRIVATE).getString("version_manifest", null)?.let { previous ->
            go(t("重新核对上次的清单", "Check the last manifest again"), false) { compareVersion(Uri.parse(previous)) }
        }
        go(t("本版更新日志", "Release notes"), false) {
            showNote(BuildConfig.VERSION_NAME, t("随身输入现已更名。保留原应用即可升级，词库和设置继续使用。检查更新和下载增强包无需登录。试打统计只留在内存里。",
                "Suishen Input has a new name. Update in place to keep your dictionary and settings. Updates and packs no longer need sign-in. Typing statistics stay in memory."))
        }
    }

    private fun maintenanceTools() = guide(t("输入法维护", "Input maintenance")) { box, go ->
        for (item in engineSettings()) go(item.title, false, item.open)
        description(box, t("以下操作会改变键盘设置，操作前会再次询问。",
            "The following action changes your keyboard settings. You will be asked to confirm."))
        go(t("恢复默认输入设置", "Reset input settings"), false, ::resetInputSettings)
    }

    private fun performanceSummary(): String {
        val profile = when (OnDevicePerformance.mode(this)) {
            "fast" -> t("优先加速", "Prefer speed")
            "standard" -> t("标准", "Standard")
            else -> t("自动", "Auto")
        }
        return profile + t(" · 整句优选、语音和离线包", " · Ranking, voice and offline packs")
    }

    private fun performanceCard() {
        val panel = section(t("加载速度", "Loading speed"))
        val modes = listOf("auto", "fast", "standard")
        val current = modes.indexOf(OnDevicePerformance.mode(this)).coerceAtLeast(0)
        val choices = listOf(t("自动", "Auto"), t("优先加速", "Prefer speed"), t("标准", "Standard"))
        val row = LinearLayout(this)
        choices.forEachIndexed { index, caption ->
            val selected = index == current
            val button = style.button(caption, selected) {
                if (!selected) {
                    OnDevicePerformance.setMode(this, modes[index])
                    render()
                }
            }.apply {
                isSelected = selected
                textSize = 14f
                setSingleLine(false)
                setPadding(style.dp(3), style.dp(6), style.dp(3), style.dp(6))
                minimumHeight = style.dp(48)
                ViewCompat.setStateDescription(this, if (selected) t("使用中", "In use") else t("未选中", "Not selected"))
            }
            row.addView(button, LinearLayout.LayoutParams(0, MATCH_PARENT, if (index == 1) 1.35f else 1f).apply {
                if (index != 0) marginStart = style.dp(5)
            })
        }
        style.add(panel, row, 10)
        description(panel, when {
            current == 2 -> t("按常规速度加载模型，减少启动时的内存占用。", "Load models normally to reduce peak memory use.")
            OnDevicePerformance.isFast(this) -> t("当前可加速。打开键盘后更早准备模型，发热或内存不足时自动回到标准。",
                "Faster loading is available. The keyboard falls back to standard when hot or low on memory.")
            current == 1 -> t("暂用标准速度。内存、电量和温度允许时优先加速。",
                "Using standard for now. Faster loading resumes when memory, power and temperature allow.")
            else -> t("当前使用标准速度。自动根据手机内存、温度和省电模式调整。",
                "Standard for now. Auto adapts to memory, temperature and battery saver.")
        })
        val alternatives = InputOptions.sentenceAlternatives(this)
        toggle(panel, t("本地整句优选", "Rank Chinese sentences locally"), alternatives && InputOptions.localChoice(this)) {
            if (it && !alternatives) InputOptions.setSentenceAlternatives(this, true)
            InputOptions.setLocalChoice(this, it)
            if (!alternatives) render()
        }
        if (!alternatives) description(panel, t("开启时也会打开「更多整句候选」。", "Turning this on also enables more sentence choices."))
        if (VoiceOptions.language(this) == VoiceEngine.PARAKEET) {
            description(panel, t("精准英语在开始听写时加载。", "Precision English loads when dictation starts."))
        } else {
            val prefs = VoiceOptions.preferences(this)
            toggle(panel, t("提前准备语音模型", "Prepare dictation in advance"), prefs.getBoolean(VoiceOptions.PREPARE_IN_ADVANCE, true)) {
                prefs.edit().putBoolean(VoiceOptions.PREPARE_IN_ADVANCE, it).apply()
            }
            description(panel, t("只提前加载模型，不会打开麦克风。", "Preloading leaves the microphone off."))
        }
    }

    private var showAvailablePacks: Boolean? = null

    private fun packsPage() {
        performanceCard()
        val kinds = Enhancements.Kind.entries.filter {
            (it != Enhancements.Kind.TRANSLATE || Build.VERSION.SDK_INT >= 28) && Enhancements.offered(this, it)
        }
        val (ready, available) = kinds.partition { Enhancements.installed(this, it) }
        val showAvailable = when {
            ready.isEmpty() -> true
            available.isEmpty() -> false
            else -> showAvailablePacks ?: false
        }
        val card = section(t("离线增强包", "Offline packs"))
        bundledSetup(card, showRepair = true)
        val row = LinearLayout(this)
        fun filter(title: String, missing: Boolean, count: Int) {
            val selected = missing == showAvailable
            val button = style.button("$title · $count", selected) {
                if (!selected) {
                    showAvailablePacks = missing
                    render()
                }
            }.apply {
                isSelected = selected
                isEnabled = count > 0
                textSize = 14f
                setPadding(style.dp(3), style.dp(6), style.dp(3), style.dp(6))
            }
            row.addView(button, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f).apply {
                if (missing) marginStart = style.dp(8)
            })
        }
        if (ready.isNotEmpty() && available.isNotEmpty()) {
            filter(t("已安装", "Installed"), false, ready.size)
            filter(t("可添加", "Available"), true, available.size)
            style.add(card, row, 8)
        }
        if (available.isEmpty()) {
            description(card, t("${ready.size} 项已装齐。更新键盘时可以继续使用。",
                "All ${ready.size} packs installed. Keep them when updating the keyboard."))
            controls.menu(card, t("核对或修复已安装的包", "Verify or repair installed packs"),
                R.drawable.su_package_check, t("选择原始 ZIP，支持多选", "Choose one or more original ZIPs"), ::chooseEnhancement)
        } else {
            if (showAvailable) description(card, t("点下方的下载按钮。回到这里，选择一个或多个 ZIP，无需解压。",
                "Download the packs below. Come back to select one or more ZIPs without unzipping them."))
            action(card, t("导入 ZIP", "Import ZIPs"), true, ::chooseEnhancement)
            controls.menu(card, t("批量下载与更新", "Batch downloads and updates"),
                R.drawable.su_cloud_download, t("按功能选包 · 无需登录", "Choose packs by feature · No sign-in needed"), ::openDownloadGuide)
        }
        if (feedback.isNotBlank()) description(card, feedback).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        if (!showAvailable && ready.isNotEmpty()) {
            val manage = section(t("已安装 · ${ready.size}", "Installed · ${ready.size}"))
            for (kind in ready) {
                val details = when (kind) {
                    Enhancements.Kind.GRAMMAR -> if (InputOptions.grammarDeployed() == true)
                        t("已启用 · 调整长句排序", "On · Adjust sentence ranking")
                    else t("未启用 · 选择排序方式", "Off · Choose sentence ranking")
                    Enhancements.Kind.SPEECH -> t("打开听写设置", "Dictation settings")
                    Enhancements.Kind.MIXED_SPEECH -> t("中文里夹着英文", "Switch between languages in a sentence")
                    Enhancements.Kind.PRECISION_ENGLISH -> t("选择英语听写", "Choose English dictation")
                    Enhancements.Kind.NUMBER_REVIEW -> t("整理听写时核对数字", "Review numbers in dictation")
                    Enhancements.Kind.MANDARIN_REVIEW -> t("整理时核对同音字", "Review similar sounding words")
                    Enhancements.Kind.ENGLISH_MODEL -> t("打完一个词，提示下一个", "Suggest the next English word")
                    Enhancements.Kind.TRANSLATE -> t("打开中英翻译", "Translate Chinese or English")
                }
                controls.menu(manage, kind.label(this), packIcon(kind), details) { configurePack(kind) }
            }
            return
        }
        for (kind in available) {
            if (kind in bundled) continue
            val pack = section(kind.label(this))
            val purpose = when (kind) {
                Enhancements.Kind.SPEECH -> t("普通话和英文听写，日常说话先选它。", "Start here for everyday Mandarin or English.")
                Enhancements.Kind.MIXED_SPEECH -> t("同一句话里夹着英文时用。可单独安装。", "Mix both languages in one sentence. Works on its own.")
                Enhancements.Kind.PRECISION_ENGLISH -> t("以英语为主的听写。可单独安装。", "For English dictation. Works on its own.")
                Enhancements.Kind.NUMBER_REVIEW -> t("整理听写时，复听可能漏掉的乘数。", "Recheck a possible missing multiplier during formatting.")
                Enhancements.Kind.MANDARIN_REVIEW -> t("搭配中英混说增强，整理时核对同音字。", "Review Mandarin homophones with the mixed dictation pack.")
                Enhancements.Kind.ENGLISH_MODEL -> t("根据前文提示下一个英文单词。", "Suggest the next English word using your recent text.")
                Enhancements.Kind.GRAMMAR -> t("优化全拼和小鹤双拼的长句候选。", "Rank longer sentences in Full Pinyin or Xiaohe.")
                Enhancements.Kind.TRANSLATE -> t("在手机上离线翻译中文和英语。", "Translate Chinese and English offline.")
            }
            description(pack, purpose)
            val size = android.text.format.Formatter.formatShortFileSize(this, Enhancements.bytes(this, kind))
            controls.menu(pack, t("下载 ZIP", "Download ZIP"), R.drawable.su_download,
                t("导入后占用 $size", "Uses $size after import")) { openExternal(PackCenter.download(kind)) }
            style.add(pack, style.label(kind.filename, 13, style.muted, false), 2)
        }
    }

    private fun packIcon(kind: Enhancements.Kind) = when (kind) {
        Enhancements.Kind.SPEECH -> R.drawable.su_mic
        Enhancements.Kind.MIXED_SPEECH -> R.drawable.su_audio_lines
        Enhancements.Kind.PRECISION_ENGLISH -> R.drawable.su_headphones
        Enhancements.Kind.NUMBER_REVIEW -> R.drawable.su_calculator
        Enhancements.Kind.MANDARIN_REVIEW -> R.drawable.su_spell_check
        Enhancements.Kind.ENGLISH_MODEL -> R.drawable.su_case_sensitive
        Enhancements.Kind.GRAMMAR -> R.drawable.su_list_checks
        Enhancements.Kind.TRANSLATE -> R.drawable.su_languages
    }

    private fun configurePack(kind: Enhancements.Kind) {
        when (kind) {
            Enhancements.Kind.SPEECH, Enhancements.Kind.NUMBER_REVIEW, Enhancements.Kind.MANDARIN_REVIEW -> open(Page.VOICE)
            Enhancements.Kind.MIXED_SPEECH, Enhancements.Kind.PRECISION_ENGLISH -> open(Page.VOICE, Group.RECOGNITION)
            Enhancements.Kind.ENGLISH_MODEL -> showTypingArea(TypingArea.NEXT)
            Enhancements.Kind.GRAMMAR -> grammarSettings()
            Enhancements.Kind.TRANSLATE -> startActivity(WindowAppearance.launch(this, TranslationActivity::class.java))
        }
    }

    private fun chooseEnhancement() {
        hideKeyboard()
        enhancementImport.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
    }

    private val bundled by lazy { OfflineSetup.included(applicationContext) }

    private fun bundledSetup(parent: LinearLayout, showRepair: Boolean = false) {
        if (bundled.isEmpty()) return
        val missing = OfflineSetup.missing(bundled) { Enhancements.installed(this, it) }
        if (missing.isEmpty() && !showRepair) return
        val items = missing.ifEmpty { bundled }
        val bytes = items.sumOf { Enhancements.bytes(this, it) }
        val size = android.text.format.Formatter.formatShortFileSize(this, bytes)
        val caption = when {
            missing.isEmpty() -> t("核对内置的 3 项增强", "Check 3 included packs")
            missing.size == 3 -> t("一键准备听写和长句", "Set up speech and sentences")
            else -> t("继续准备 · 还剩 ${missing.size} 项", "Resume setup · ${missing.size} remaining")
        }
        val detail = if (missing.isEmpty()) t("离线核对，需要时修复", "Check offline and repair if needed")
            else t("已随安装包下载 · 约占 $size", "Already downloaded · Uses $size")
        controls.menu(parent, caption, R.drawable.su_package_check, detail) {
            hideKeyboard()
            val reserve = OfflineSetup.reserve(items) { Enhancements.bytes(this, it) }
            val free = noBackupFilesDir.usableSpace
            if (free in 1L until reserve) {
                val space = android.text.format.Formatter.formatShortFileSize(this, reserve)
                showNote(caption, t("请先留出 $space 空间。现有词库和设置会保留。",
                    "Free up $space for setup. Existing dictionaries and settings will be kept."))
            } else {
                installEnhancements(items.map { PackSource.Included(it) })
            }
        }
    }

    private fun installEnhancements(files: List<PackSource>) {
        val builtIn = files.all { it is PackSource.Included }
        val previousRevision = if (builtIn && !deploymentBusy && !InputOptions.dirty(this))
            InputOptions.revision(this) else null
        var grammarChanged = false
        val progress = android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100 }
        val panel = settingsDialogBody()
        val checking = description(panel, "")
        style.add(panel, progress, 8)
        val dialog = AlertDialog.Builder(this).setTitle(t("核对并安装增强包", "Check and install packs"))
            .setView(panel).setNegativeButton(t("取消", "Cancel"), null).create()
        val batch = PackCenter.Batch(files.size)
        val english = !UiLanguage.usesChinese(this)
        val owner = this
        dialog.show()
        val job = lifecycleScope.launch {
            try {
                for (source in files) {
                    if (!isActive) break
                    val at = batch.current
                    checking.text = source.expected?.let { "$at/${files.size} · ${it.label(owner)}" }
                        ?: t("正在核对第 $at 个文件，共 ${files.size} 个", "Checking file $at of ${files.size}")
                    progress.progress = batch.progress(0)
                    try {
                        withContext(Dispatchers.IO) {
                            val result = Enhancements.import(owner, source) { percent ->
                                progress.post {
                                    if (batch.current == at && dialog.isShowing) progress.progress = batch.progress(percent)
                                }
                            }
                            // Once a verified atomic replacement succeeds, count it even if Cancel just arrived.
                            withContext(NonCancellable + Dispatchers.Main.immediate) {
                                if (result.kind == Enhancements.Kind.GRAMMAR && result.state != PackCenter.Outcome.REUSED &&
                                    InputOptions.grammarRequested(owner)
                                ) {
                                    InputOptions.changed(owner)
                                    grammarChanged = true
                                }
                                batch.accepted(result)
                            }
                        }
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Enhancements.InvalidPack) {
                        batch.rejected(t("文件不完整或版本不符，请重新下载。", "Missing or incompatible files. Download again."))
                    } catch (_: java.util.zip.ZipException) {
                        batch.rejected(t("压缩包损坏，请重新下载。", "Damaged ZIP. Download again."))
                    } catch (_: SecurityException) {
                        batch.rejected(t("无法读取，请重新选择文件。", "Access denied. Select the file again."))
                    } catch (_: java.io.IOException) {
                        batch.rejected(t("请检查文件和手机剩余空间。", "Check the file and available storage."))
                    } catch (_: IllegalStateException) {
                        batch.rejected(t("安装后未能核实，请重新选择文件。", "Installation could not be verified. Select the file again."))
                    } catch (_: IllegalArgumentException) {
                        batch.rejected(t("无法识别文件，请选择原始 ZIP。", "Unknown format. Select the original ZIP."))
                    }
                }
            } finally {
                dialog.setOnDismissListener(null)
                if (dialog.isShowing) dialog.dismiss()
                if (!owner.isFinishing && !owner.isDestroyed && owner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) {
                    val names = batch.done.map { it.kind.label(owner) }.distinct()
                    val summary = batch.summary(english)
                    val canApply = OfflineSetup.shouldApply(
                        previousRevision, InputOptions.revision(owner), grammarChanged && InputOptions.grammarRequested(owner),
                        !deploymentBusy && preparation == Preparation.READY,
                        isActive && batch.failed.isEmpty() && batch.remaining == 0,
                    )
                    val next = when {
                        canApply -> t("正在应用长句排序。听写可在「语音」里设置。", "Applying sentence ranking. Set up dictation in Voice.")
                        builtIn && grammarChanged -> t("键盘准备好后，点「应用改动」启用长句排序。", "When the keyboard is ready, apply pending changes for sentence ranking.")
                        batch.done.any { it.kind == Enhancements.Kind.GRAMMAR } ->
                            t("在「万象长句排序」查看是否已启用。", "Review Wanxiang sentence ranking to turn it on.")
                        batch.done.any { it.kind == Enhancements.Kind.MIXED_SPEECH || it.kind == Enhancements.Kind.PRECISION_ENGLISH } ->
                            t("可在「语音 → 听写语言」切换。", "Switch languages under Voice → Speech language.")
                        else -> ""
                    }
                    feedback = listOf(summary, names.joinToString(if (english) ", " else "、"), next)
                        .filter { it.isNotBlank() }.joinToString("\n")
                    showAvailablePacks = batch.failed.isNotEmpty()
                    render()
                    if (canApply) deploy()
                    val installedSpeech = batch.done.any { it.kind == Enhancements.Kind.SPEECH ||
                        it.kind == Enhancements.Kind.MIXED_SPEECH || it.kind == Enhancements.Kind.PRECISION_ENGLISH }
                    val complete = isActive && batch.failed.isEmpty() && batch.remaining == 0
                    if (SpeechLanguageMenu.suggestPicker(complete, installedSpeech,
                            if (complete && installedSpeech) speechChoices().size else 0)) {
                        AlertDialog.Builder(owner).setTitle(t("增强包已就绪", "Packs ready"))
                            .setMessage(feedback)
                            .setPositiveButton(t("选择听写语言", "Choose speech language")) { _, _ -> chooseSpeechLanguage() }
                            .setNegativeButton(t("完成", "Done"), null).show()
                    } else if (batch.failed.isNotEmpty() || batch.remaining > 0 || page != Page.PACKS) {
                        showNote(t("增强包安装结果", "Pack installation results"), feedback)
                    } else {
                        Toast.makeText(owner, summary, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
        dialog.setOnDismissListener { job.cancel() }
    }

    private fun pickLanguage() {
        val tags = listOf("", "zh-CN", "en")
        val labels = arrayOf(t("跟随系统", "Device language"), "简体中文", "English")
        val selected = tags.indexOf(UiLanguage.selection(this)).coerceAtLeast(0)
        AlertDialog.Builder(this).setTitle(t("界面语言", "App language"))
            .setSingleChoiceItems(labels, selected) { dialog, index ->
                dialog.dismiss()
                if (index != selected) {
                    rememberDraft()
                    UiLanguage.set(this, tags[index])
                }
            }
            .setNegativeButton(t("取消", "Cancel"), null).show()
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
                        if (!searching && page == Page.KEYBOARD) {
                            rememberDraft()
                            render(keepPosition = true)
                        }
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
        deploymentWarnings = action(card, t("查看需要处理的问题", "Check for problems")) { showDeploymentWarnings(this) }
        deploymentButton = action(card, t("应用词库改动", "Apply dictionary changes")) { deploy() }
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
                    ImeDiagnostics.DeployStage.REPORT -> t("4/4 保存结果", "4/4 Saving results")
                    null -> t("正在准备更新词库…", "Preparing dictionary update…")
                }
                val seconds = (SystemClock.elapsedRealtime() - deploymentStarted) / 1000
                if (deploymentStarted > 0 && seconds > 0) "$phase · " + t("已用 $seconds 秒", "${seconds}s elapsed") else phase
            }
            InputOptions.dirty(this) -> t("还有改动没生效。点下方按钮应用改动。", "Tap below to apply pending changes.")
            previous == null -> t("改过打字设置后，可以在这里应用改动。", "Apply changes to your typing settings here.")
            previous.optBoolean("ok") -> {
                val seconds = formatDeploySeconds(previous.optLong("elapsed_ms"))
                t("上次已更新 · 用时 $seconds 秒", "Last update took $seconds s")
            }
            else -> t("上次更新未完成。请查看问题后重试。", "The last update stopped. Check for problems and try again.")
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
                    t("词库没能更新。请到「诊断」查看原因。", "Could not update the dictionary. See Diagnostics for details."), Toast.LENGTH_LONG).show()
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
        Setting(t("查一个词怎么打", "How do I type this word?"), groupName(Group.DICTIONARY),
            "折扣原则 zkyze 拼全一个字 拼一个字 spell one character 画shtz zh ch sh 画shetz 数据fenx 汉字拼音一起查 拼音汉字混合查 mix pinyin and characters 数据fx 拼不全 只记得一半 拆开查 分开查 组合查词 部分拼音 只记得几个字 分开搜 记不全 只记得开头 查一句话 一句话怎么打 查常用句 parts of a word search by parts 查中文词 中文词典 查首字母 再查更多中文词 拼音查词 查读音 搜拼音 search more Chinese words full pinyin 词语怎么打 专业词 怎么拼 按什么键 拼法 查简写 拼音提示 混合词 试试中英混输 品牌 AI客服 Google地图 USB接口 aikf googledt how to spell typing tips mixed word finder") { findMixedWord() },
        Setting(t("我的词典", "My dictionary"), groupName(Group.DICTIONARY),
            "我的词库 我的字典 个人词典 自定义词典 字典在哪 哪个词典 词典怎么用 personal dictionary vocabulary my dictionary", HelpTopic.BOOK) { myDictionary() },
        Setting(t("加一个名字或词", "Add a name or word"), groupName(Group.DICTIONARY),
            "给词加简写 Add a word shortcut 名字 人名 品牌 牌子 专有名词 路名 名字打不出来 搜不到 找不到词 记住这个词 添加新词 添加词语 自定义词典 加词 简写 缩写 brand street name missing word add personal dictionary shortcut", HelpTopic.ADD) { phrases().wordShortcut() },
        Setting(t("学过的词", "Learned words"), groupName(Group.DICTIONARY), "字典 词库 用户词典 生词 自造词 调权 重建 自己的词 怎么让词排在前面 学习 词频 常用字 常用词 排序 user dictionary favorites move up learned words", HelpTopic.LEARN) { userDictionary.open() },
        Setting(t("在哪种键盘显示简写", "Where shortcuts appear"), groupName(Group.DICTIONARY),
            "双拼用简写 小鹤双拼 全拼常用语 关闭简写 隐藏简写 密码框 双拼常用语 flypy double pinyin hide shortcuts turn off replies", HelpTopic.SHORTCUTS) { shortcutSettings() },
        Setting(t("我的常用语", "My phrases"), groupName(Group.DICTIONARY), "照着旧句写一句 另存为 复制一句 复制短语 改几个字 相似回复 copy reply reuse duplicate phrase 同一开头 简写开头 分组 私人短语 自己的句子 推荐字母 批量简写 帮我想简写 自动简写 快速加多句 prefix start letters group my own phrases suggest letters suggest shortcuts 挑选回复 挑句子 找例句 按场景找 换个场景 常用回复 怎么说 搜例句 查看已选 现成的 例句 挑几句 常用回复 回复模板 示例 现成回复 先修改 pick replies search all replies choose a topic browse topics canned responses ready-made messages saved answers examples 试简写 试试我的简写 怎么用简写 哪里试用 试用短语 试打短语 try my shortcuts test shortcut try letters 简写不好找 检查一下 简写重了 快捷键重复 check my shortcuts duplicates 带简写一起添加 多条简写 一次添加多句 批量 一行一句 add replies with shortcuts 粘贴 导入短语 整句回复 常说的话 自定义短语 快捷回复 常用句 发一句话 怎么加短语 简写 固定回复 缩写 个人词典 地址 工号 邮箱 签名 自造词 导入 导出 模板 custom phrases quick replies paste many several batch add shortcut template signature import export", HelpTopic.PHRASE) { phraseSettings() },
    )

    private fun grammarSettings() {
        if (!InputOptions.grammarAvailable(this)) {
            open(Page.PACKS)
            return
        }
        val requested = InputOptions.sentenceModel(this)
        val deployed = InputOptions.deployedSentenceModel()
        var selected = requested
        val modes = InputOptions.SentenceModel.entries
        val labels = modes.map { mode ->
            val label = when (mode) {
                InputOptions.SentenceModel.SUPPLEMENT ->
                    t("补充长句候选（保留首选）", "Add candidates (keep first choice)")
                else -> mode.label(this)
            }
            label + if (mode == deployed) t(" · 当前", " · Current") else ""
        }.toTypedArray()
        AlertDialog.Builder(this).setTitle(t("语法模型", "Sentence model"))
            .setSingleChoiceItems(labels, modes.indexOf(requested)) { _, index -> selected = modes[index] }
            .setNegativeButton(t("取消", "Cancel"), null)
            .setPositiveButton(t("保存并应用", "Save and apply")) { _, _ ->
                if (selected != requested || selected != deployed) {
                    InputOptions.setSentenceModel(this, selected)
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
        val draft = SpellingPriority(groups.filter { InputOptions.fuzzy(this, it) }.toSet(), InputOptions.preferExact(this))
        val panel = settingsDialogBody()
        val detailed = InputOptions.typingExamples(this, InputOptions.fullToolbar(this))
        val dialog = AlertDialog.Builder(this).setTitle(t("近音也能找词", "Similar sounds"))
            .setView(ScrollView(this).apply { addView(panel) })
            .setNegativeButton(t("取消", "Cancel"), null)
            .setPositiveButton(t("保存", "Save"), null).create()
        val applyNow = !deploymentBusy && !busy && preparation == Preparation.READY && !InputOptions.dirty(this)
        val hint = style.label("", 15, style.muted, false).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        val status = style.label("", 15, style.muted, false)
        fun preview() {
            val (zh, en) = draft.tip(detailed, InputOptions.chineseSchema(this) == "rime_ice", InputOptions.streetChoice(this) in 1..2)
            hint.text = t(zh, en)
            val changed = draft.change()
            val submit = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            submit?.isEnabled = changed != SpellingPriority.Change.NONE
            submit?.text = if (applyNow && changed == SpellingPriority.Change.SOUNDS)
                t("保存并应用", "Save and apply") else t("保存", "Save")
            status.text = when (changed) {
                SpellingPriority.Change.NONE -> ""
                SpellingPriority.Change.ORDER -> t("保存后，下次打开键盘就生效。", "Save, then reopen the keyboard.")
                SpellingPriority.Change.SOUNDS -> if (applyNow)
                    t("改了近音组合，应用时需要稍等。", "Applying sound pairs may take a moment.")
                else t("保存后，去「高级」点「应用词库改动」。", "After saving, open Advanced and tap Apply dictionary changes.")
            }
            status.visibility = if (status.text.isEmpty()) View.GONE else View.VISIBLE
        }
        toggle(panel, t("拼音打全时优先匹配", "Prefer exact spelling"), draft.preferExact) {
            draft.preferExact = it
            preview()
        }
        style.add(panel, hint, 4)
        style.add(panel, style.label(t("哪些读音可以混用", "Sounds you can mix"), 16, style.ink, true), 16)
        if (detailed) description(panel, t("比如打开 z / zh，打 z 也能找到 zh 开头的词。只开自己需要的几组。", "With z / zh on, typing z can also find words starting with zh. Choose only the pairs you need."))
        for (group in groups) {
            toggle(panel, group.label, draft.enabled(group)) {
                draft.select(group, it)
                preview()
            }
        }
        style.add(panel, status, 6)
        dialog.show()
        preview()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            when (draft.change()) {
                SpellingPriority.Change.NONE -> return@setOnClickListener
                SpellingPriority.Change.ORDER -> InputOptions.setPreferExact(this, draft.preferExact)
                SpellingPriority.Change.SOUNDS -> {
                    val ready = applyNow && !deploymentBusy && !busy && preparation == Preparation.READY && !InputOptions.dirty(this)
                    InputOptions.changed(this) {
                        groups.forEach { putBoolean(it.name, draft.enabled(it)) }
                        putBoolean(InputOptions.EXACT_SPELLING, draft.preferExact)
                    }
                    refreshDeployment()
                    if (ready) deploy() else {
                        open(Page.ADVANCED, Group.MAINTENANCE)
                        Toast.makeText(this, t("已保存。点「应用词库改动」后生效。", "Saved. Tap Apply dictionary changes to finish."), Toast.LENGTH_LONG).show()
                    }
                }
            }
            dialog.dismiss()
        }
    }

    private fun candidateCount() {
        val sizes = listOf(5, 7, 9)
        AlertDialog.Builder(this).setTitle(t("每页候选数 · 应用后生效", "Candidates per page · Apply changes to use"))
            .setSingleChoiceItems(sizes.map(Int::toString).toTypedArray(), sizes.indexOf(InputOptions.count(this))) { dialog, index ->
                InputOptions.changed(this) { putInt("candidate_count", sizes[index]) }
                dialog.dismiss()
                if (!searching && page == Page.KEYBOARD) {
                    rememberDraft()
                    render(keepPosition = true)
                }
                refreshDeployment()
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

    private fun phrases() = PhrasesDialog(this, style, ::refreshDeployment, ::applyPhraseShortcuts)

    private fun applyPhraseShortcuts() {
        if (deploymentBusy || preparation != Preparation.READY) {
            Toast.makeText(this, t("词库还没准备好。稍后回到「我的常用语」点「应用简写」。", "The dictionary is busy. Return to My phrases and tap Apply shortcuts later."), Toast.LENGTH_LONG).show()
            return
        }
        open(Page.ADVANCED, Group.MAINTENANCE)
        deploy()
    }

    private fun guide(title: String, build: (LinearLayout, (String, Boolean, () -> Unit) -> Button) -> Unit) {
        val box = settingsDialogBody()
        val dialog = AlertDialog.Builder(this).setTitle(title)
            .setView(android.widget.ScrollView(this).apply { addView(box) })
            .setNegativeButton(t("关闭", "Close"), null).create()
        build(box) { label, primary, next ->
            action(box, label, primary) {
                dialog.dismiss()
                next()
            }
        }
        dialog.show()
    }

    private fun chatHelp() = guide(t("聊天常用词排前面", "Chat words first")) { box, go ->
        description(box, t("中文全拼里，试试用 xx 打「谢谢」或「学校」。按空格选第一个，点第二个还能选原来的词。",
            "In full Pinyin, try xx for 谢谢 or 学校. Space picks the first word. Tap the second if the first word changed."))
        var mode = InputOptions.chatMode(this)
        val labels = listOf(t("保持原样", "Keep the usual order"), t("聊天和写作分开", "Separate chat and writing"),
            t("都按聊天习惯", "Use chat order everywhere"))
        val group = android.widget.RadioGroup(this).apply {
            orientation = android.widget.RadioGroup.VERTICAL
            isSaveEnabled = false
        }
        val buttons = labels.mapIndexed { index, label ->
            android.widget.RadioButton(this).apply {
                id = View.generateViewId()
                text = label
                setTextColor(style.ink)
                textSize = 15f
                minHeight = style.dp(48)
                isSaveEnabled = false
                buttonTintList = ColorStateList.valueOf(style.accent)
                group.addView(this, android.widget.RadioGroup.LayoutParams(-1, -2))
                if (index == mode) group.check(id)
            }
        }
        style.add(box, group, 6)
        val preview = description(box, "")
        fun showStatus() {
            preview.text = when (mode) {
                ChatInitials.AUTO -> t("应用标记为短消息或使用发送键时，xx 先出「谢谢」。普通输入框、长邮件正文先出「学校」。有些聊天框会被当作普通输入框。",
                    "Short messages and regular fields with Send use 谢谢 first. Other text and long messages keep 学校. Some apps do not mark their chats.")
                ChatInitials.ALWAYS -> t("普通输入框也优先用聊天词。xx 先出「谢谢」，gs 先出「告诉」。",
                    "Regular fields also prefer chat words. Try xx for 谢谢 or gs for 告诉.")
                else -> t("沿用平时的顺序。下面可以先看看换了会怎样。",
                    "Keep your usual order. Preview the alternatives below.")
            }
        }
        showStatus()
        description(box, t("重新点进输入框生效。只挪动第一页已有的词。隐私输入时不调整。判断场景只看输入框的类型和按键标记，不看你写的内容。",
            "Reopen the field to apply. Only existing first-page words move. Private fields stay unchanged. This choice uses field and key labels only, without reading your text."))
        heading(box, t("试查一组字母", "Preview a pair"), 17)
        val lookup = EditText(this).apply {
            isSaveEnabled = false
            importantForAutofill = android.view.View.IMPORTANT_FOR_AUTOFILL_NO
            filters = arrayOf(android.text.InputFilter.LengthFilter(128))
            hint = t("输入字母或词，比如 sd、明天", "Try letters or a word, like sd or 明天")
            isSingleLine = true
            textSize = 16f
            setTextColor(style.ink)
            setHintTextColor(style.muted)
            setPadding(style.dp(12), 0, style.dp(12), 0)
            minHeight = style.dp(50)
            background = style.fill(style.surface, 13)
            imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_EXTRACT_UI
        }
        style.add(box, lookup, 8)
        val examples = description(box, "")
        fun showExamples(raw: String) {
            val choices = ChatInitials.lookup(raw)
            examples.text = if (choices.isEmpty()) t("这里没有相应的例子。你可以在下面加一句。", "No match. Add your own shortcut below.")
                else choices.joinToString("\n\n") { e ->
                    val chat = ChatInitials.exampleWord(e, ChatInitials.CONVERSATION)
                    val writing = ChatInitials.exampleWord(e, ChatInitials.WRITING)
                    val usual = e.original
                    when (mode) {
                        ChatInitials.AUTO -> e.code + "    " + t("聊天 $chat  ·  写作 $writing", "Chat $chat  ·  Writing $writing")
                        ChatInitials.ALWAYS -> e.code + "    " + t("平时 $usual  ·  现在 $chat", "Usual $usual  ·  Now $chat")
                        else -> e.code + "    " + t("平时 $usual  ·  聊天 $chat  ·  写作 $writing", "Usual $usual  ·  Chat $chat  ·  Writing $writing")
                    }
                }
        }
        showExamples("")
        group.setOnCheckedChangeListener { _, id ->
            val selected = buttons.indexOfFirst { it.id == id }
            if (selected in labels.indices && selected != mode) {
                mode = selected
                InputOptions.setChatMode(this, mode)
                showStatus()
                showExamples(lookup.text.toString())
            }
        }
        val fillHint = description(box, t("点一个词带到下面，下一步还能改。现在不会保存。", "Pick a word to fill in below. You can edit it next. Nothing is saved yet."))
        val picks = List(2) { index ->
            action(box, "", false) {
                val row = ChatInitials.pairFor(lookup.text.toString()) ?: return@action
                val word = if (index == 0) row.original else row.chat
                lookup.setText(word)
                lookup.setSelection(word.length)
                lookup.clearFocus()
            }.apply {
                isSaveEnabled = false
                minHeight = style.dp(48)
            }
        }
        fun refreshPicks(query: String) {
            val row = ChatInitials.pairFor(query)
            fillHint.visibility = if (row == null) View.GONE else View.VISIBLE
            picks.forEachIndexed { index, button ->
                button.visibility = fillHint.visibility
                if (row != null) {
                    val word = if (index == 0) row.original else row.chat
                    button.text = t("用 ${row.code} 打「$word」", "Use ${row.code} for $word")
                }
            }
        }
        val previewDraft = description(box, "")
        fun showDraft(query: String) {
            refreshPicks(query)
            val draft = ChatInitials.draft(query)
            previewDraft.text = when {
                draft.code.isNotEmpty() && draft.text.isNotEmpty() ->
                    t("用 ${draft.code} 打「${draft.text}」。可以改成自己的话。", "Use ${draft.code} for ${draft.text}. Edit it if you like.")
                draft.code.isNotEmpty() ->
                    t("已填好字母 ${draft.code}，下一步写想说的话。", "The letters ${draft.code} are ready. Add a reply next.")
                draft.text.isNotEmpty() ->
                    t("会带上你写的内容。下一步可选几个好记的字母。", "Your words carry over. Choose a few letters next.")
                query.isNotBlank() -> t("新简写只能用英文字母，最多 64 个。可以在下一步重填。", "Use up to 64 English letters for new shortcuts. Edit on the next screen.")
                else -> t("试试搜「学校」或 sd，也可以从空白开始。", "Search for 学校 or sd, or start with a blank reply.")
            }
        }
        showDraft("")
        lookup.doAfterTextChanged {
            val raw = it?.toString().orEmpty()
            showExamples(raw)
            showDraft(raw)
        }
        description(box, t("想单独改这一组？保存常用语后点「应用简写」。已有同名简写，去「我的常用语」修改。",
            "Save a reply and tap Apply shortcuts for just this pair. Edit existing shortcuts in My phrases."))
        go(t("下一步，编辑常用语", "Next, edit reply"), true) {
            val draft = ChatInitials.draft(lookup.text.toString())
            phrases().edit(suggestedText = draft.text, suggestedCode = draft.code)
        }
        go(t("我的常用语", "My phrases"), false) { phraseSettings() }
    }

    private fun findMixedWord() = guide(t("查一个词怎么打", "How do I type this word?")) { box, go ->
        val expandedTips = InputOptions.typingExamples(this, InputOptions.fullToolbar(this))
        val fullMode = InputOptions.fullToolbar(this)
        if (expandedTips) {
            description(box, if (fullMode) t("记得一半也能查。试试「画shtz」找「画蛇添足」。只在手机上查，不记历史。",
                "Try 画shtz for 画蛇添足. Mix characters and initials. Searches stay on this phone and are never saved.")
                else t("试试「数据fx」，找「数据分析」。", "Try 数据fx to find 数据分析."))
        }
        val readyForWord = TypingTips.wordStep(
            InputOptions.showWholeTerms(this), InputOptions.addressMode(this), InputOptions.subjectInitials(this),
            InputOptions.sentenceAlternatives(this), InputOptions.count(this),
            InputOptions.chineseSchema(this) == "double_pinyin_flypy",
        ) == TypingTips.WordStep.READY
        val canShowReading = expandedTips && readyForWord
        var readingTip: ((MixedWordBook.Row) -> ReadingTip.Choice?)? = null
        val field = EditText(this).apply {
            isSaveEnabled = false
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            filters = arrayOf(android.text.InputFilter.LengthFilter(128))
            isSingleLine = true
            textSize = 16f
            setTextColor(style.ink)
            setHintTextColor(style.muted)
            hint = t("输入词语、拼音或首字母", "Word, pinyin or initials")
            setPadding(style.dp(12), 0, style.dp(12), 0)
            minHeight = style.dp(50)
            background = style.fill(style.surface, 13)
            imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_ACTION_SEARCH
        }
        style.add(box, field, 8)
        val status = description(box, t("正在打开词表…", "Opening the word list…"))
        val more = action(box, t("再查更多中文词", "Search more Chinese words")) {}
        more.visibility = View.GONE
        var spelling = emptyMap<MixedWordBook.Row, String>()
        var splitAt = emptyMap<MixedWordBook.Row, Int>()
        var ordinaryPage = 0
        var extended = false
        var truncated = false
        if (expandedTips) {
            val queryExample = if (fullMode) "画shtz" else "数据fx"
            val example = t("试试「$queryExample」", "Try $queryExample")
            val sample = action(box, example) {}
            sample.setOnClickListener {
                if (field.text.isNullOrBlank()) {
                    field.setText(queryExample)
                    field.setSelection(field.length())
                }
            }
            field.doAfterTextChanged { sample.visibility = if (it.isNullOrBlank()) View.VISIBLE else View.GONE }
        }
        val matches = style.column()
        style.add(box, matches, 0)
        val detail = description(box, "")
        val practice = action(box, t("在这里试打", "Practice here"), true) {}
        val lesson = style.column()
        style.add(box, lesson, 0)
        val prompt = description(lesson, "")
        val trial = EditText(this).apply {
            isSaveEnabled = false
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            filters = arrayOf(android.text.InputFilter.LengthFilter(96))
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or
                EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_ACTION_DONE
            privateImeOptions = FinderPractice.EDITOR
            textSize = 18f
            minHeight = style.dp(52)
            setTextColor(style.ink)
            setHintTextColor(style.muted)
            val inset = style.dp(12)
            setPadding(inset, inset, inset, inset)
            background = style.fill(style.control, 13)
        }
        style.add(lesson, trial, 4)
        val again = action(lesson, t("再练一次", "Try again")) {}
        val useSpace = android.widget.CheckBox(this).apply {
            isSaveEnabled = false
            setTextColor(style.ink)
            textSize = 16f
            minHeight = style.dp(48)
            visibility = View.GONE
        }
        style.add(box, useSpace, 0)
        var selected: MixedWordBook.Row? = null
        val buttons = mutableListOf<Pair<MixedWordBook.Row, Button>>()
        fun titleFor(row: MixedWordBook.Row) = row.text + "   ·   " + (spelling[row] ?: row.keys)
        fun closeSearchKeys() {
            field.clearFocus()
            getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(field.windowToken, 0)
        }
        val navigation = style.column()
        lateinit var choose: Button
        lateinit var addOwn: Button
        var mixedNote: View? = null
        var mixedButton: Button? = null
        val swapSpelling = action(lesson, t("换成全拼", "Use full Pinyin")) {}
        lateinit var openKeyboard: Button
        val canPracticeHere = readyForWord && keyboardSetup() == KeyboardSetup.ACTIVE &&
            preparation == Preparation.READY && InputOptions.chineseSchema(this) == "rime_ice"
        var lessonKeys = ""
        var route = FinderPractice.Lesson("", null)
        fun refreshSpellingButton() {
            swapSpelling.visibility =
                if (route.showFullSwitch(fullMode, trial.text.isNullOrEmpty())) View.VISIBLE else View.GONE
            swapSpelling.text = if (lessonKeys == route.keys) t("换成全拼", "Use full Pinyin")
                else t("换回短写", "Use fewer letters")
        }
        fun stopTrial() {
            lesson.visibility = View.GONE
            if (trial.hasFocus()) {
                trial.clearFocus()
                getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(trial.windowToken, 0)
            }
            trial.text.clear()
            trial.hint = ""
            prompt.text = ""
            again.visibility = View.GONE
            swapSpelling.visibility = View.GONE
            practice.text = t("在这里试打", "Practice here")
        }
        fun revealTrial() {
            trial.requestFocus()
            trial.post {
                if (!trial.isShown || !trial.hasFocus()) return@post
                getSystemService(InputMethodManager::class.java).showSoftInput(trial, InputMethodManager.SHOW_IMPLICIT)
                trial.requestRectangleOnScreen(Rect(0, -prompt.height, trial.width, trial.height), true)
            }
        }
        fun promptFor(word: MixedWordBook.Row) =
            t("打 $lessonKeys，再选「${word.text}」", "Type $lessonKeys and choose ${word.text}")
        practice.setOnClickListener {
            val word = selected ?: return@setOnClickListener
            if (lesson.visibility == View.VISIBLE) {
                stopTrial()
            } else if (keyboardSetup() != KeyboardSetup.ACTIVE || preparation != Preparation.READY ||
                PrivacyControls.enabled || InputOptions.chineseSchema(this) != "rime_ice") {
                openKeyboard.performClick()
            } else if (lessonKeys.isNotEmpty()) {
                lessonKeys = route.keys
                refreshSpellingButton()
                trial.hint = word.text
                prompt.text = promptFor(word)
                lesson.visibility = View.VISIBLE
                practice.text = t("收起练习", "Close practice")
                revealTrial()
            }
        }
        again.setOnClickListener {
            val word = selected ?: return@setOnClickListener
            if (!trial.isShown || PrivacyControls.enabled) return@setOnClickListener
            val composing = android.view.inputmethod.BaseInputConnection.getComposingSpanStart(trial.text) >= 0
            val status = FinderPractice.check(word.text, trial.text, composing)
            if (status != FinderPractice.Result.RETRY && status != FinderPractice.Result.MATCH) return@setOnClickListener
            route.retryFull(lessonKeys, status)?.let { lessonKeys = it }
            trial.text.clear()
            prompt.text = promptFor(word)
            refreshSpellingButton()
            revealTrial()
        }
        swapSpelling.setOnClickListener {
            val word = selected ?: return@setOnClickListener
            if (!route.showFullSwitch(fullMode, trial.text.isNullOrEmpty())) return@setOnClickListener
            lessonKeys = if (lessonKeys == route.keys) route.full ?: return@setOnClickListener else route.keys
            prompt.text = promptFor(word)
            refreshSpellingButton()
            revealTrial()
        }
        trial.doAfterTextChanged { current ->
            val word = selected ?: return@doAfterTextChanged
            if (lesson.visibility != View.VISIBLE) return@doAfterTextChanged
            val composing = current != null && android.view.inputmethod.BaseInputConnection.getComposingSpanStart(current) >= 0
            val result = FinderPractice.check(word.text, current, composing)
            refreshSpellingButton()
            val matched = result == FinderPractice.Result.MATCH
            val retry = result == FinderPractice.Result.RETRY
            val alternative = route.retryFull(lessonKeys, result)
            again.text = if (alternative != null) t("清空练习，改用全拼", "Clear practice and try full Pinyin")
                else t("再练一次", "Try again")
            again.visibility = if (matched || retry) View.VISIBLE else View.GONE
            prompt.text = when {
                matched -> t("打对了！${word.text}  ·  $lessonKeys", "Got it! ${word.text}  ·  $lessonKeys")
                alternative != null -> t("没找到「${word.text}」？试试全拼 $alternative", "Try $alternative for ${word.text}")
                retry -> t("想打「${word.text}」？再试 $lessonKeys", "Try $lessonKeys for ${word.text}")
                else -> promptFor(word)
            }
            if (matched) prompt.announceForAccessibility(prompt.text)
        }
        trial.setOnEditorActionListener { view, actionId, _ ->
            if (actionId != EditorInfo.IME_ACTION_DONE) false else {
                getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(view.windowToken, 0)
                true
            }
        }
        fun clearSelection() {
            stopTrial()
            lessonKeys = ""
            route = FinderPractice.Lesson("", null)
            practice.visibility = View.GONE
            openKeyboard.visibility = View.VISIBLE
            selected = null
            useSpace.isChecked = false
            useSpace.visibility = View.GONE
            detail.text = ""
            detail.visibility = View.GONE
            matches.removeAllViews()
            navigation.removeAllViews()
            buttons.clear()
            choose.visibility = View.GONE
            mixedNote?.visibility = View.GONE
            mixedButton?.visibility = View.GONE
            addOwn.visibility = View.VISIBLE
        }
        fun show(word: MixedWordBook.Row) {
            if (selected != word) {
                stopTrial()
                useSpace.isChecked = false
            }
            selected = word
            choose.visibility = View.VISIBLE
            choose.text = t("给「" + word.text + "」设简写", "Set a shortcut for " + word.text)
            val visibility = if (word.hanOnly) View.GONE else View.VISIBLE
            mixedNote?.visibility = visibility
            mixedButton?.visibility = visibility
            addOwn.visibility = if (word.text == field.text.toString().trim()) View.GONE else View.VISIBLE
            useSpace.text = t("存简写时用「" + word.spaced + "」", "Save the shortcut as " + word.spaced)
            useSpace.visibility = if (word.spaced != word.text) View.VISIBLE else View.GONE
            for ((row, button) in buttons) {
                val current = row == word
                button.isSelected = current
                button.text = (if (current) "✓  " else "") + titleFor(row)
                button.contentDescription = titleFor(row) + if (current) t("，已选中", ", selected") else ""
            }
            val splitReading = (splitAt[word] ?: 0) > 0
            val suggestion = if (word.hanOnly && !splitReading) readingTip?.invoke(word) else null
            val localPractice = word.hanOnly && !splitReading && canPracticeHere && !PrivacyControls.enabled
            route = if (localPractice) FinderPractice.lesson(word.keys, suggestion, spelling[word], splitReading)
                else FinderPractice.Lesson("", null)
            lessonKeys = route.keys
            practice.visibility = if (localPractice) View.VISIBLE else View.GONE
            openKeyboard.visibility = if (localPractice) View.GONE else View.VISIBLE
            detail.text = buildString {
                if (word.hanOnly) {
                    val reading = spelling[word]
                    val note = suggestion?.takeIf { canShowReading }?.let { tip ->
                        val ch = word.text[tip.index]
                        if (fullMode) {
                            val guide = t("\n试试 ${tip.keys}，把「$ch」拼成 ${tip.syllable}。",
                                "\nTry ${tip.keys}. Spell out $ch as ${tip.syllable}.")
                            if (reading == null) guide + t("\n完整拼音  ", "\nFull Pinyin  ") + tip.full else guide
                        }
                        else t("\n也可以试 ${tip.keys}", "\nAlso try ${tip.keys}")
                    }
                    if (!fullMode && !expandedTips && localPractice) {
                        append(t("打 $lessonKeys，再选「${word.text}」", "Type $lessonKeys and choose ${word.text}"))
                        return@buildString
                    }
                    if (reading != null) {
                        val split = splitAt[word] ?: 0
                        if (split > 0) {
                            val pair = word.text.take(split) + " + " + word.text.drop(split)
                            append(t("没查到整个词。可以分开打 ", "No exact entry. Type these separately ") + pair + "\n")
                            append(t("想一次打出？核对读音，再设简写。\n", "Check the reading, then set a shortcut to type it in one go.\n"))
                        }
                        append(t("拼音  ", "Pinyin  ") + reading)
                        append(t("\n首字母  ", "\nInitials  ") + word.keys)
                        if (split == 0 && note != null) append(note)
                        if (expandedTips && fullMode && split == 0 && !localPractice) append(t("\n想固定一种打法？点下面的按钮设简写，保存后点「应用简写」。",
                            "\nFor your own shortcut, choose letters below, save and tap Apply shortcuts."))
                        return@buildString
                    }
                    if (fullMode) append(word.steps())
                    else append(t("打 ${word.keys}，再选「${word.text}」", "Type ${word.keys} and choose ${word.text}"))
                    if (!expandedTips) return@buildString
                    if (note != null) append(note)
                    else if (canShowReading) append(t("\n没找到？试试把其中一个字拼完整。",
                        "\nMissing the word? Try spelling out one character."))
                    if (!fullMode || localPractice) return@buildString
                    append(t("\n想用自己的写法？在下面设简写，保存后点「应用简写」。",
                        "\nChoose your letters below, save and tap Apply shortcuts."))
                    return@buildString
                }
                append(t("想打「" + word.text + "」，用中文键盘打 " + word.keys + "，再点这个词。",
                    "Type " + word.keys + " on your Chinese keyboard and tap " + word.text + "."))
                if (!expandedTips) return@buildString
                if (word.full.isNotEmpty() && word.full == word.fly) {
                    append(t("\n也可以打 ", "\nYou can also type ") + word.full)
                } else {
                    if (word.full.isNotEmpty()) append(t("\n全拼还可以打 ", "\nFull Pinyin also accepts ") + word.full)
                    if (word.fly.isNotEmpty()) append(t("\n小鹤还可以打 ", "\nXiaohe also accepts ") + word.fly)
                }
            }
        }
        style.add(box, navigation, 0)
        fun display(result: MixedWordBook.Results, number: Int) {
            if (!extended) ordinaryPage = number
            val results = result.page(number)
            clearSelection()
            detail.visibility = if (results.isEmpty()) View.GONE else View.VISIBLE
            status.text = when {
                results.isEmpty() && !extended && MoreWords.canExplore(field.text.toString()) ->
                    t("已停止查找。可以改字或重试。", "Search stopped. Edit your query or try again.")
                extended && splitAt.isNotEmpty() -> t("分开查到了两个词", "Found two separate words")
                results.isEmpty() -> t("这里没找到。可以换个写法，或点「自己加一个词」。",
                    "Try another spelling or choose Add my own word.")
                result.pages > 1 -> t("找到 " + result.total + " 个词，第 " + (number + 1) + " / " + result.pages + " 页。点一个看怎么打。",
                    result.total.toString() + " matches · Page " + (number + 1) + " of " + result.pages + ". Tap a word for tips.")
                else -> t("点一个词查看按键", "Tap a word for typing tips")
            }
            if (extended && truncated) {
                status.append(t("\n只列前 24 个词。换成汉字或拼音，可缩小范围。",
                    "\nShowing the first 24. Use Chinese characters or pinyin to narrow this down."))
            }
            results.forEach { item ->
                val button = action(matches, titleFor(item)) {
                    closeSearchKeys()
                    show(item)
                    detail.post {
                        detail.requestRectangleOnScreen(android.graphics.Rect(0, 0, detail.width, detail.height))
                        detail.announceForAccessibility(detail.text)
                    }
                }
                buttons.add(item to button)
            }
            results.firstOrNull()?.let(::show)
            if (result.pages > 1) {
                fun turn(to: Int) {
                    closeSearchKeys()
                    display(result, to)
                    status.post {
                        status.requestRectangleOnScreen(android.graphics.Rect(0, 0, status.width, status.height))
                        status.announceForAccessibility(status.text)
                    }
                }
                if (number + 1 < result.pages) action(navigation, t("下一页", "Next page")) { turn(number + 1) }
                if (number > 0) action(navigation, t("上一页", "Previous page")) { turn(number - 1) }
            }
        }
        if (!InputOptions.mixedExact(this)) {
            mixedNote = description(box, t("「小写输入中英混合词」已关闭。要在打字时看到这些词，请先打开它。", "Mixed terms in lowercase is off. Turn it on to see these words as you type."))
            mixedButton = go(t("去看开关", "Show settings"), true) { abbreviations() }
        }
        choose = go(t("给这个词设简写", "Choose my own shortcut"), false) {
            val word = selected ?: return@go
            if (word.hanOnly) phrases().wordShortcut(word.text, fromBook = word.keys)
            else if (useSpace.isChecked) phrases().wordShortcut(word.spaced)
            else phrases().wordShortcut(word.text)
        }
        openKeyboard = go(t("去试打", "Try the keyboard"), true) {
            open(Page.KEYBOARD)
            tryTyping()
        }
        addOwn = go(t("自己加一个词", "Add my own word"), false) {
            val draft = PhraseTools.missingWord(field.text.toString(), PrivacyControls.blocksHistory)
            phrases().wordShortcut(draft.orEmpty())
        }
        go(t("存一句常用的话", "Save a frequent reply"), false) { phrases().edit() }
        clearSelection()
        var search: kotlinx.coroutines.Job? = null
        val load = lifecycleScope.launch {
            val book = try {
                withContext(Dispatchers.IO) {
                    assets.open("rime/suishen_mixed_examples.tsv").bufferedReader().useLines { MixedWordBook.read(it) }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                status.text = t("词表没打开。请关闭后重试。", "Couldn’t load examples. Close and try again.")
                return@launch
            }
            val replies = try {
                withContext(Dispatchers.IO) {
                    assets.open("rime/lua/suishen_replies_keys.lua").bufferedReader().useLines { ChineseTermBook.read(it) }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                description(box, t("常用句暂时打不开。可以继续查词，也可以自己写一句。",
                    "Everyday replies could not be loaded. You can still find words and add a phrase."))
                null
            }
            val han = try {
                withContext(Dispatchers.IO) {
                    assets.open("rime/lua/suishen_whole_keys.lua").bufferedReader().useLines { ChineseTermBook.read(it) }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                description(box, t("中文词表暂时打不开。仍可查中英混合词，或自己加一个词。",
                    "Chinese terms are unavailable. You can still look up mixed names or add your own word."))
                null
            }
            if ((canShowReading || (canPracticeHere && !PrivacyControls.enabled)) && han != null) {
                val table = try {
                    withContext(Dispatchers.IO) {
                        assets.open("rime/lua/suishen_one_syllable.lua").bufferedReader().useLines { ReadingTip.read(it) }
                    }
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    null
                }
                if (table != null) readingTip = { word -> table.tip(word, han) }
            }
            var ordinary: MixedWordBook.Results? = null
            fun showInitial(initial: MixedWordBook.Results) {
                extended = false
                spelling = emptyMap()
                splitAt = emptyMap()
                truncated = false
                more.text = t("再查更多中文词", "Search more Chinese words")
                more.visibility = View.VISIBLE
                display(initial, ordinaryPage)
            }
            suspend fun searchChinese(query: String, initial: MixedWordBook.Results) {
                val canReturn = initial.total > 0
                extended = true
                clearSelection()
                more.visibility = View.VISIBLE
                more.text = if (canReturn) t("返回原来的结果", "Back to first results")
                    else t("停止查找", "Stop searching")
                status.text = t("正在查手机里的中文词库…", "Checking the built-in Chinese dictionaries…")
                val found = try {
                    withContext(Dispatchers.IO) {
                        MoreWords.explore(query, { isActive }) { assets.open(it) }
                    }
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Exception) {
                    if (kotlinx.coroutines.currentCoroutineContext().isActive && query == field.text.toString()) {
                        if (!canReturn) {
                            extended = false
                            more.text = t("重试", "Retry")
                        }
                        status.text = t("暂时查不了。可以重试，或自己添加。", "Couldn’t search. Try again or add your word.")
                    }
                    return
                }
                if (!kotlinx.coroutines.currentCoroutineContext().isActive || !extended || query != field.text.toString()) return
                spelling = found.words.associate { it.row to it.spelling }
                splitAt = found.words.filter { it.split > 0 }.associate { it.row to it.split }
                truncated = found.truncated
                if (!canReturn) more.visibility = View.GONE
                display(MixedWordBook.Results(found.words.map { it.row }), 0)
            }
            fun refresh(immediate: Boolean) {
                search?.cancel()
                ordinary = null
                ordinaryPage = 0
                splitAt = emptyMap()
                truncated = false
                extended = false
                spelling = emptyMap()
                more.visibility = View.GONE
                more.text = t("再查更多中文词", "Search more Chinese words")
                clearSelection()
                val query = field.text.toString()
                if (query.isBlank()) {
                    status.text = t("写下记得的字或拼音就能查。", "Enter the part you remember.")
                    return
                }
                status.text = t("正在查找…", "Looking up…")
                search = lifecycleScope.launch {
                    if (!immediate) delay(110)
                    val result = withContext(Dispatchers.Default) {
                        book.search(query).withTerms(han?.search(query).orEmpty() + replies?.search(query).orEmpty(), query)
                    }
                    if (!isActive || query != field.text.toString()) return@launch
                    ordinary = result
                    if (MoreWords.needsFallback(query, result.total)) {
                        // Only in this dialog. Keep the keyboard open and wait for a typing pause.
                        if (!immediate) delay(420)
                        if (isActive && query == field.text.toString()) searchChinese(query, result)
                    } else {
                        if (query == field.text.toString()) display(result, 0) else return@launch
                        more.visibility = if (MoreWords.canExplore(query)) View.VISIBLE else View.GONE
                    }
                }
            }
            more.setOnClickListener {
                val initial = ordinary ?: return@setOnClickListener
                val query = field.text.toString()
                search?.cancel()
                if (extended) {
                    showInitial(initial)
                } else {
                    closeSearchKeys()
                    search = lifecycleScope.launch { searchChinese(query, initial) }
                }
            }
            field.setOnEditorActionListener { _, actionId, _ ->
                if (actionId != EditorInfo.IME_ACTION_SEARCH) false else {
                    closeSearchKeys()
                    refresh(true)
                    true
                }
            }
            refresh(true)
            field.doAfterTextChanged { refresh(false) }
        }
        box.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = Unit
            override fun onViewDetachedFromWindow(v: View) { load.cancel(); search?.cancel() }
        })
    }

    private fun abbreviations() = guide(t("打小写，选大写", "Type lowercase, pick capitals")) { box, go ->
        description(box, t("全拼和小鹤双拼都能用。打 api 点 API，打 usb 点 USB。按空格仍选第一个词。如果打 vpn 时首选是 vpn，按空格保留小写，点 VPN 才会变成大写。",
            "In full Pinyin or Xiaohe, type api and tap API. Or type usb and tap USB. Space picks the first choice. For example, when vpn comes first, Space keeps it lowercase. Tap VPN for capitals."))
        heading(box, t("没看到大写缩写？", "Can’t see uppercase suggestions?"), 17)
        description(box, t("下面两项都要开。改完再点进输入框。它们也会影响品牌排序和中英混写的词。",
            "Both switches need to be on. Tap back into the text field after changes. These settings also affect brand order and mixed Chinese and English words."))
        val status = description(box, "")
        fun updateStatus() {
            val mixed = InputOptions.mixedExact(this)
            val brands = InputOptions.latinPriority(this)
            status.text = when {
                mixed && brands -> t("已开启。可以去试打了。", "Ready to try.")
                !mixed && !brands -> t("两项都关着。", "Both switches are off.")
                !mixed -> t("还差「小写输入中英混合词」。", "Turn on Mixed terms in lowercase.")
                else -> t("还差「品牌与英文优先」。", "Turn on Prioritize brands and English.")
            }
        }
        updateStatus()
        toggle(box, t("小写输入中英混合词", "Mixed terms in lowercase"), InputOptions.mixedExact(this)) {
            InputOptions.setMixedExact(this, it)
            updateStatus()
            render()
        }
        toggle(box, t("品牌与英文优先", "Prioritize brands and English"), InputOptions.latinPriority(this)) {
            InputOptions.setLatinPriority(this, it)
            updateStatus()
            render()
        }
        go(t("去试打", "Try the keyboard"), true) {
            open(Page.KEYBOARD)
            val field = findViewById<EditText>(TEST_FIELD)
            field?.post {
                field.requestFocus()
                getSystemService(InputMethodManager::class.java).showSoftInput(field, InputMethodManager.SHOW_IMPLICIT)
            }
        }
        heading(box, t("想用自己的写法？", "Need your own spelling?"), 17)
        description(box, t("例如用 gd 找 Google Drive。存好后点「应用简写」。",
            "Try gd for Google Drive. Save it, then tap Apply shortcuts."))
        go(t("存自己的简写", "Save my own shortcut"), false) { phrases().wordShortcut() }
    }

    private fun myDictionary() = guide(t("我的词典", "My dictionary")) { box, go ->
        val full = InputOptions.fullToolbar(this)
        val tips = InputOptions.typingExamples(this, full)
        go(t("查一个词怎么打", "How do I type this word?"), true, ::findMixedWord)
        if (tips) description(box, t("记得前两个字？试试「数据fx」，找「数据分析」。",
            "Know part of the word? Try 数据fx to find 数据分析."))
        go(t("加一个名字或词", "Add a name or word"), false) { phrases().wordShortcut() }
        go(t("自己写一句", "Write a reply"), false) { phrases().edit() }
        go(t("查找或修改存过的内容", "Find or edit saved items"), false) { phrases().open() }
        // Keep the four everyday actions in the same positions in both modes.
        // Only one extra group can be open. This state is local to this dialog.
        val labels = listOf(
            t("常用语怎么用", "Use saved replies"),
            t("让常用的词排前面", "Move a word up"),
            t("简写和大小写", "Shortcuts and capitals"),
            t("改听错的名字", "Fix a misheard name"),
        )
        val tabs = mutableListOf<Button>()
        val panels = mutableListOf<List<View>>()
        fun present(index: Int) {
            for ((i, tab) in tabs.withIndex()) {
                val open = index == i
                tab.text = (if (open) "−  " else "+  ") + labels[i]
                tab.isSelected = open
                tab.contentDescription = labels[i] + if (open) t("，已展开，点按收起", ", expanded, tap to collapse")
                    else t("，已收起，点按展开", ", collapsed, tap to expand")
                panels[i].forEach { it.visibility = if (open) View.VISIBLE else View.GONE }
            }
        }
        fun topic(index: Int, block: () -> Unit) {
            val tab = action(box, labels[index]) {}
            tabs.add(tab)
            val first = box.childCount
            block()
            panels.add((first until box.childCount).map { box.getChildAt(it) })
            tab.setOnClickListener {
                val show = !tab.isSelected
                present(if (show) index else -1)
                tab.post {
                    if (!tab.isAttachedToWindow) return@post
                    val h = tab.height + if (show) panels[index].first().height else 0
                    tab.requestRectangleOnScreen(Rect(0, 0, tab.width, h), true)
                }
            }
        }
        heading(box, t("按需要展开", "More help"), 17)
        topic(0) {
            description(box, t("存好后，聊天时点「工具 → 常用语」。想少打几个字？把「我在路上」存成 wzls，保存后点「应用简写」。",
                "In a chat, tap Tools → Phrases. To type less, save “On my way” with omw and tap Apply shortcuts."))
            description(box, if (InputOptions.fullToolbar(this))
                t("在常用语里上下滑。存了简写时，点「按简写」按字母找。点句子只会输入正文。",
                    "Scroll through Phrases. If you see A–Z, tap it to sort by shortcut. Tap a phrase to insert just its text.")
                else t("在常用语里上下滑，点一句就能输入。", "Scroll through Phrases and tap a reply to insert it."))
            go(t("练习存一句", "Practice saving a reply"), false) { phrases().learnReply() }
            go(t("我的常用语", "My phrases"), false, ::phraseSettings)
        }
        topic(1) {
            description(box, t("打开「学过的词」，选一个词，再点「更常用」。",
                "In Learned words, pick a word to move it up."))
            go(t("学过的词", "Learned words"), false) { userDictionary.open() }
            go(t("聊天常用词排前面", "Chat words first"), false) { chatHelp() }
        }
        topic(2) {
            if (tips) description(box, t("比如打 xz 找「小舟」。切换键盘后找不到它，可以检查下面的开关。",
                "Try gd for Google Drive. Missing a shortcut after switching keyboards? Check where it appears."))
            go(t("在哪种键盘显示简写", "Where shortcuts appear"), false, ::shortcutSettings)
            go(t("打小写，选大写", "Type lowercase, pick capitals"), false) { abbreviations() }
        }
        topic(3) {
            description(box, t("把听错的字和正确的写法各填一次。下次听写后点「整理」，由你确认要不要改。",
                "Enter the misheard and correct spellings. Tap Format after dictation to review each suggestion."))
            go(t("添加听写建议", "Add a dictation suggestion"), false) { open(Page.VOICE, Group.TERMS) }
        }
        present(-1)
    }

    private fun beginners() = guide(t("第一次用，从这里开始", "Get started")) { box, go ->
        description(box, t("不必记住设置的名字。比如想看清选字栏，直接搜「字太小」。",
            "You don’t need to know a setting’s name. Try searching for “bigger words”."))
        go(t("按问题找设置", "Find a setting by problem"), false) {
            startSearch()
        }
        heading(box, t("简洁和完整有什么区别？", "Simple or Full?"), 17)
        description(box, TypingPanels.modeHelp(InputOptions.fullToolbar(this),
            InputOptions.toolbarPin(this, false), InputOptions.toolbarPin(this, true), !UiLanguage.usesChinese(this), InputOptions.fullTools(this)))
        description(box, t("两种模式各自记住你放在键盘上方的按钮。切换模式不会改动词典和常用语。",
            "Each mode remembers its toolbar shortcuts. Switching keeps your dictionary and saved replies."))
        val coach = practiceCoach()
        val status = keyboardSetup()
        val active = status == KeyboardSetup.ACTIVE
        description(box, when (status) {
            KeyboardSetup.DISABLED -> t("先在系统设置中启用「${getString(R.string.trime_app_name)}」，再回来选择键盘。", "Enable ${getString(R.string.trime_app_name)} in Android settings, then return to choose it.")
            KeyboardSetup.SELECT -> t("从手机的键盘列表中选择「${getString(R.string.trime_app_name)}」。", "Choose ${getString(R.string.trime_app_name)} in the keyboard list.")
            KeyboardSetup.ACTIVE -> coach.message(coach.first, "")
        })
        go(when (status) {
            KeyboardSetup.DISABLED -> t("打开键盘设置", "Open keyboard settings")
            KeyboardSetup.SELECT -> t("选择键盘", "Choose keyboard")
            KeyboardSetup.ACTIVE -> t("去试打", "Try the keyboard")
        }, true) {
            if (active) openPractice(coach.first) else enableKeyboard()
        }
        if (active) go(t("选一句练习", "Choose an exercise"), false) { openPractice() }
        heading(box, t("少打几次字", "Save a few taps"), 17)
        description(box, t("先用「我在路上。」练习。可以换成自己的话，最后再决定存不存。", "Try “I'm on my way.” or your own words. You can decide whether to save at the end."))
        go(t("练习存一句", "Practice saving a reply"), false) { phrases().learnReply() }
        go(t("挑选回复", "Pick replies"), false) { phrases().chooseExamples() }
        description(box, t("已经写好了几句话？一行写一句，直接保存就能点选。也可以先点「帮我想简写」，再检查字母。", "Paste one reply per line. Save them for tapping, or choose Suggest letters and check the result first."))
        go(t("一次添加多句", "Add several replies"), false) { phrases().pasteReplies() }
        go(t("我的常用语", "My phrases"), false, ::phraseSettings)
        heading(box, t("打不出想要的词", "Find the right word"), 17)
        go(t("查一个词怎么打", "How do I type this word?"), false, ::findMixedWord)
        go(t("加一个名字或词", "Add a name or word"), false) { phrases().wordShortcut() }
        go(t("加名字、改错词或调整顺序", "Add names, fix words or move them up"), false, ::myDictionary)
        go(t("打了两个字母，没找到词？", "Can’t find a word after two letters?"), false) { prefixHelp() }
        go(t("怎么打日期和时间？", "How do I type a date or time?"), false) { calendarHelp() }
        if (Build.VERSION.SDK_INT >= 31) go(t("打出开头，点一下补全", "Finish a reply with one tap"), false) { chineseSuggestions() }
        go(t("英文怎么接着打？", "How do I continue in English?"), false) { englishSuggestions() }
        heading(box, t("用起来更顺手", "Make it comfortable"), 17)
        description(box, t("说一句就长按空格，松手结束。要边想边说，点麦克风开始，讲完再点停止。", "Hold Space for one sentence and release to finish. For a longer thought, tap the microphone and stop when ready."))
        go(t("教它写对名字", "Teach a name"), false) { open(Page.VOICE, Group.TERMS) }
        go(t("设置语音和确认方式", "Voice and review settings"), false) { open(Page.VOICE, Group.INSERTION) }
        go(t("调键盘大小和位置", "Keyboard size and position"), false) { open(Page.APPEARANCE, Group.SIZE) }
        go(t("设置打字和地名提示", "Typing and place names"), false) { showTypingArea(TypingArea.STREETS) }
    }

    private fun lookupHelp() = guide(t("找品牌、地名和机场", "Find brands, places and airports")) { box, go ->
        description(box, t("在普通聊天或笔记里切到中文全拼。连着打小写字母，中间不加空格，看到想要的词就点它。",
            "Use Chinese full Pinyin in a chat or note. Type lowercase letters without spaces, then tap the match."))
        TypingTips.lookupExamples.forEach { description(box, t(it.first, it.second)) }
        description(box, t("从手机里的词库查找，无需定位。试打框、密码框和隐私模式下可能看不到这些词。",
            "Uses the offline dictionary without location access. Suggestions may be hidden in practice, password fields and private mode."))
        when (TypingTips.lookupStep(InputOptions.chineseSchema(this) == "rime_ice",
                InputOptions.latinPriority(this), PrivacyControls.enabled)) {
            TypingTips.LookupStep.PRIVATE ->
                description(box, t("现在开着隐私模式，查词提示已暂停。", "Private mode is on. Lookup suggestions are paused."))
            TypingTips.LookupStep.SCHEME -> {
                description(box, t("这两个简写需要切到全拼。", "These shortcuts need full Pinyin."))
                go(t("查看输入方案", "View input schemes"), false) { schemeCatalog() }
            }
            TypingTips.LookupStep.PRIORITY -> {
                description(box, t("打开「品牌与英文优先」后，重新点进输入框。", "Turn on Prioritize brands and English, then refocus the text field."))
                go(t("查看打字设置", "View typing settings"), false) { showTypingArea(TypingArea.MIXED) }
            }
            TypingTips.LookupStep.READY -> Unit
        }
    }

    private fun prefixHelp() = guide(t("打了两个字母，没找到词？", "Can’t find a word after two letters?")) { box, go ->
        val scheme = InputOptions.chineseSchema(this)
        if (scheme == "double_pinyin_flypy") {
            description(box, t("小鹤双拼每个字打两个字母。打 di，再打 tp，就能选「地铁」。",
                "In Xiaohe, type two letters per character. Type di, then tp, and pick 地铁."))
        } else if (scheme == "rime_ice") {
            description(box, t("先打 ditie，选「地铁」。想少打几个字母？可以从 dt 开始，没找到再补一个 i。",
                "Type ditie and pick 地铁. For a shorter route, start with dt and add i if needed."))
            toggle(box, t("多提示一个词", "One more suggestion"), InputOptions.prefixHint(this)) {
                InputOptions.setPrefixHint(this, it)
            }
            description(box, t("每页显示 7 个词时，打开后重新点进输入框。打 dti，第 7 个位置可能会提示「地铁」。原来的词移到下一页。",
                "With 7 words per page, turn this on and reopen the text field. Type dti. 地铁 may appear seventh, moving the previous word to the next page."))
            go(t("试试 xx 先出「谢谢」", "Offer 谢谢 first for xx"), false) { chatHelp() }
        } else {
            go(t("选择拼音", "Choose Pinyin"), false) { schemeCatalog() }
        }
        description(box, t("想让几个字母打出整句话？去「我的常用语」加一句，再给它填个简写。",
            "Want a few letters to type a whole reply? Add a sentence and a shortcut in My phrases."))
        go(t("我的常用语", "My phrases"), false) { phraseSettings() }
        if (scheme == "rime_ice" || scheme == "double_pinyin_flypy") {
            go(t("试打「地铁」", "Practice 地铁"), true) {
                openPractice(PracticeCoach.METRO)
            }
        }
    }

    private fun openPractice(example: String? = null) {
        open(Page.KEYBOARD)
        val field = findViewById<EditText>(TEST_FIELD) ?: return
        if (keyboardSetup() != KeyboardSetup.ACTIVE) {
            enableKeyboard()
        } else if (!field.isEnabled) {
            Toast.makeText(this, t("请等词库准备好再试。", "Try again when the dictionary is ready."), Toast.LENGTH_SHORT).show()
        } else {
            field.post { if (field.isAttachedToWindow) launchPractice?.invoke(example) }
        }
    }

    private fun calendarHelp() = guide(t("先显示中文还是时间？", "Words or time first?")) { box, go ->
        description(box, t("用中文全拼打 sj，前面先放词，接着能点当前时间。想看更多时间格式，往后翻。", "In full Pinyin, try sj. Words come first, followed by the current time. Browse further for more formats."))
        toggle(box, t("日期和时间放第一位", "Show dates and times first"), InputOptions.calendarFirst(this)) {
            InputOptions.setCalendarFirst(this, it)
        }
        description(box, t("打开后，打 sj 按空格就能填入时间。关掉恢复中文在前。重新点进输入框就生效。", "Turn this on to enter the time with sj and Space. Turn it off for words first. Reopen the text field to apply."))
        description(box, t("sj　现在几点\nrq　今天几号\nxq　星期几\ndt　日期和时间\nts　从 1970 年起经过的秒数",
            "sj   Time now\nrq   Today’s date\nxq   Day of the week\ndt   Date and time\nts   Seconds since 1970"))
        description(box, t("小鹤双拼用 time、date、week、datetime、timestamp。这个开关只改中文全拼。", "For Flypy, use time, date, week, datetime or timestamp. This switch only affects full Pinyin."))
        go(t("去试打", "Try the keyboard"), true) {
            open(Page.KEYBOARD)
            val field = findViewById<EditText>(TEST_FIELD)
            field?.post {
                field.requestFocus()
                getSystemService(InputMethodManager::class.java).showSoftInput(field, InputMethodManager.SHOW_IMPLICIT)
            }
        }
    }

    private fun englishSuggestions() {
        guide(t("英文打完一个词，接着写", "Keep writing in English")) { box, go ->
            val enabled = InputOptions.englishContinuation(this)
            val choices = style.column()
            val hint = style.label("", 15, style.muted, false).apply {
                accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            }
            val hasModel = Enhancements.englishModelDirectory(this) != null
            fun useModel() = hasModel && InputOptions.englishModel(this)
            var practice: Button? = null
            fun refresh(on: Boolean) {
                val visible = if (on) View.VISIBLE else View.GONE
                choices.visibility = visible
                practice?.visibility = visible
                hint.text = EnglishPractice.hint(on, InputOptions.englishPhrases(this), InputOptions.englishRepeat(this),
                    useModel(), !UiLanguage.usesChinese(this))
            }
            toggle(box, t("提示下一个英文单词", "Suggest the next English word"), enabled) {
                InputOptions.setEnglishContinuation(this, it)
                refresh(it)
            }
            style.add(box, hint, 5)
            if (keyboardSetup() == KeyboardSetup.ACTIVE) {
                practice = go(t("试打这一句", "Try this example"), false) {
                    val prompt = EnglishPractice.prompt(InputOptions.englishContinuation(this),
                        InputOptions.englishPhrases(this), InputOptions.englishRepeat(this), useModel())
                    if (prompt != null) openPractice(prompt)
                }
            }
            style.add(box, choices, 6)
            description(choices, t("打完 latte 再按空格，试着找 with。点提示才会写进去。",
                "Try typing latte followed by a space. Tap with to add it, or keep typing."))
            toggle(choices, t("逗号后也提示", "Suggest after a comma"), InputOptions.englishComma(this)) {
                InputOptions.setEnglishComma(this, it)
            }
            toggle(choices, t("英文句末提示下一句", "Suggest a sentence starter"), InputOptions.englishSentenceStart(this)) {
                InputOptions.setEnglishSentenceStart(this, it)
            }
            description(choices, t("在 Yes, 或 Good morning! 后按空格，试着选 I 或 How。",
                "Press space after Yes, or Good morning! Look for I or How."))
            toggle(choices, t("提示品牌和常见搭配", "Suggest brands and phrases"), InputOptions.englishPhrases(this)) {
                InputOptions.setEnglishPhrases(this, it)
                refresh(InputOptions.englishContinuation(this))
            }
            description(choices, t("例如 Google Drive。放不下的提示在「更多」里。",
                "For example, Google Drive. Find extra suggestions under More."))
            toggle(choices, t("提示这段里用过的搭配", "Suggest repeated word pairs"), InputOptions.englishRepeat(this)) {
                InputOptions.setEnglishRepeat(this, it)
                refresh(InputOptions.englishContinuation(this))
            }
            description(choices, t("刚打过 green tea，再打 green 时可以选 tea。只看前面一小段，不会保存原文。",
                "After green tea, type green again to find tea. Uses a short stretch of text without saving a copy."))
            if (hasModel) {
                toggle(choices, t("在手机上补充长句提示", "Suggest words in longer sentences"),
                    InputOptions.englishModel(this)) {
                    InputOptions.setEnglishModel(this, it)
                    refresh(InputOptions.englishContinuation(this))
                }
                description(choices, t("长句中用离线模型补充提示。这时会优先显示它的结果。",
                    "For longer sentences, suggestions from the offline model take priority over repeated pairs."))
            }
            refresh(enabled)
        }
    }

    private fun chineseSuggestions() {
        guide(t("选完中文后，接着写", "After choosing Chinese words")) { box, go ->
            toggle(box, t("选完中文，提示下一个词", "Suggest the next Chinese word"), InputOptions.chineseContinuation(this)) {
                InputOptions.setChineseContinuation(this, it)
            }
            description(box, t("试试选「生日」，再点「快乐」。不想接着选？直接打字，或点 × 找回工具。", "Choose 生日, then tap 快乐. Keep typing to skip, or tap × to see tools."))
            toggle(box, t("用我的常用语接着写", "Finish my saved Chinese replies"), InputOptions.chineseReplies(this)) {
                InputOptions.setChineseReplies(this, it)
            }
            description(box, t("默认关闭。只提示你在「我的常用语」里亲自勾选的句子。关掉后全部暂停，已勾选的句子会保留。", "Off by default. Only replies you check in My phrases can appear. Turning this off pauses suggestions and keeps your choices."))
            go(t("写一句自己的回复", "Save a reply of my own"), false, ::phraseSettings)
        }
    }

    private fun fullToolPicker() {
        val english = !UiLanguage.usesChinese(this)
        val original = InputOptions.fullTools(this)
        val draft = ToolbarDraft(original)
        val box = settingsDialogBody()
        val scroll = android.widget.ScrollView(this).apply { addView(box) }
        val display = resources.configuration
        val pinned = SettingsMeasure.pinPreview(display.screenHeightDp, display.fontScale)
        val chooser = if (pinned) style.column() else null
        val sample = if (pinned) settingsDialogBody().apply {
            setPaddingRelative(style.dp(16), 0, style.dp(16), style.dp(6))
        } else box
        val preview = style.label("", 14, style.muted, true).apply {
            setPaddingRelative(style.dp(6), style.dp(5), 0, 0)
        }
        val strip = ToolbarPreview(this, style, english).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        style.add(sample, preview, 0)
        style.add(sample, strip, 6)
        if (chooser != null) {
            style.add(chooser, sample, 0)
            chooser.addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, 1f))
        }
        val overflow = description(box, "")
        val bringForward = action(box, "") {}
        val recipes = LinearLayout(this)
        style.add(box, recipes, 8)
        description(box, t("选一套排列，或自己勾选。点箭头换位置，长按 ↑ 排第一。",
            "Try a layout or pick your buttons. Tap arrows to reorder. Hold ↑ to move first."))
        val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val dialog = object : AlertDialog(this@UnifiedSettingsActivity) {
            private var confirming = false
            override fun cancel() {
                if (!draft.changed()) {
                    super.cancel()
                    return
                }
                if (confirming || isFinishing || isDestroyed || !isShowing) return
                confirming = true
                AlertDialog.Builder(this@UnifiedSettingsActivity)
                    .setTitle(t("保存这次排列吗？", "Save this layout?"))
                    .setMessage(draft.summary(english))
                    .setNegativeButton(t("继续调整", "Keep editing"), null)
                    .setNeutralButton(t("放弃修改", "Discard")) { _, _ -> dismiss() }
                    .setPositiveButton(t("保存", "Save")) { _, _ ->
                        getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                    }
                    .setOnDismissListener { confirming = false }
                    .show()
            }
        }.apply {
            setTitle(t("键盘工具栏 · 完整", "Toolbar · Full"))
            setView(chooser ?: scroll)
            setButton(AlertDialog.BUTTON_NEGATIVE, getString(android.R.string.cancel),
                null as android.content.DialogInterface.OnClickListener?)
            setButton(AlertDialog.BUTTON_POSITIVE, t("保存", "Save"),
                null as android.content.DialogInterface.OnClickListener?)
            setCanceledOnTouchOutside(true)
        }
        val history = LinearLayout(this)
        val defaults = LinearLayout(this)
        fun control(parent: LinearLayout, text: String) = style.button(text, false) {}.apply {
            setSingleLine(false)
            minimumHeight = style.dp(48)
            setPadding(style.dp(4), style.dp(8), style.dp(4), style.dp(8))
            parent.addView(this, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
                if (parent.childCount > 0) marginStart = style.dp(8)
            })
        }
        val undo = control(history, t("撤销", "Undo"))
        val redo = control(history, t("重做", "Redo"))
        val clear = control(defaults, t("中间留空", "Leave empty"))
        val reset = control(defaults, t("恢复默认", "Use default"))
        val positions = mutableMapOf<String, LinearLayout>()
        val checks = mutableMapOf<String, android.widget.CheckBox>()
        val arrows = mutableMapOf<String, Pair<Button, Button>>()
        fun refresh() {
            val fit = ToolbarChoices.placement(draft.order, resources.configuration.screenWidthDp, english)
            preview.text = draft.preview(original, english).substringBefore('\n')
            strip.show(fit)
            overflow.text = fit.note(english)
            overflow.visibility = if (fit.rest.isEmpty()) View.GONE else View.VISIBLE
            val promote = fit.promote
            bringForward.visibility = if (promote == null) View.GONE else View.VISIBLE
            if (promote != null) {
                val name = ToolbarChoices.title(promote, english)
                bringForward.text = t("把「$name」放到最前面", "Move $name to the front")
                bringForward.setOnClickListener {
                    draft.change(ToolbarChoices.first(draft.order, promote))
                    refresh()
                }
            } else bringForward.setOnClickListener(null)
            undo.isEnabled = draft.canUndo()
            redo.isEnabled = draft.canRedo()
            reset.isEnabled = draft.order != ToolbarChoices.standard
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = draft.changed()
            clear.isEnabled = draft.order.isNotEmpty()
            for ((index, id) in draft.rows().withIndex()) {
                val row = positions.getValue(id)
                if (rows.indexOfChild(row) != index) {
                    rows.removeView(row)
                    rows.addView(row, index)
                }
                val check = checks.getValue(id)
                val shown = index < draft.order.size
                check.isChecked = shown
                val tucked = id in fit.rest
                check.text = draft.line(id, english) + if (tucked) t(" · 见工具", " · In Tools") else ""
                ViewCompat.setStateDescription(check, if (shown) {
                    t("第 ${index + 1} 位，共 ${draft.order.size} 个", "Button ${index + 1} of ${draft.order.size}")
                } else t("未选中", "Not selected"))
                val (up, down) = arrows.getValue(id)
                up.isEnabled = shown && index > 0
                down.isEnabled = shown && index < draft.order.lastIndex
                for (button in listOf(up, down)) {
                    button.visibility = if (shown) View.VISIBLE else View.GONE
                    button.alpha = if (button.isEnabled) 1f else 0.35f
                }
            }
        }
        for (id in ToolbarChoices.options.drop(1)) {
            val title = ToolbarChoices.title(id, english)
            val row = LinearLayout(this).apply {
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPaddingRelative(0, style.dp(3), 0, style.dp(3))
            }
            val button = android.widget.CheckBox(this).apply {
                textSize = 16f
                setTextColor(style.ink)
                buttonTintList = ColorStateList.valueOf(style.accent)
                minimumHeight = style.dp(48)
                setSingleLine(false)
                setOnClickListener {
                    draft.change(ToolbarChoices.select(draft.order, id, isChecked))
                    refresh()
                }
            }
            row.addView(button, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            fun arrow(step: Int): Button {
                val up = step < 0
                val move = style.button(if (up) "↑" else "↓", false) {
                    draft.shift(id, step)
                    refresh()
                }.apply {
                    setPadding(0, 0, 0, 0)
                    textSize = 20f
                    minimumHeight = style.dp(48)
                    contentDescription = if (up) t("上移$title", "Move $title up") else t("下移$title", "Move $title down")
                    if (up) {
                        tooltipText = t("长按排第一", "Move first")
                        setOnLongClickListener {
                            draft.change(ToolbarChoices.first(draft.order, id))
                            refresh()
                            true
                        }
                    }
                }
                row.addView(move, LinearLayout.LayoutParams(style.dp(48), WRAP_CONTENT).apply { marginStart = style.dp(6) })
                return move
            }
            positions[id] = row
            checks[id] = button
            arrows[id] = arrow(-1) to arrow(1)
        }
        gridButton(recipes, t("常回消息", "Replies")) {
            draft.useLayout(reply = true)
            refresh()
        }
        gridButton(recipes, t("常改文字", "Editing")) {
            draft.useLayout(reply = false)
            refresh()
        }
        undo.setOnClickListener {
            draft.undo()
            refresh()
        }
        redo.setOnClickListener {
            draft.redo()
            refresh()
        }
        clear.setOnClickListener {
            draft.change(emptyList())
            refresh()
        }
        style.add(box, history, 8)
        style.add(box, rows, 6)
        style.add(box, defaults, 6)
        reset.setOnClickListener {
            draft.change(ToolbarChoices.standard)
            refresh()
            scroll.smoothScrollTo(0, 0)
        }
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener { dialog.cancel() }
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if (!draft.changed()) return@setOnClickListener
            dialog.dismiss()
            rememberDraft()
            if (ToolbarChoices.canApply(true, InputOptions.fullToolbar(this), original, currentButtons(true))) {
                toolbarRevert.remember(true, original, draft.order)
                InputOptions.saveFullTools(this, draft.order)
            } else {
                Toast.makeText(this, t("排列已变化，请重新打开再试。", "The layout changed. Open it again to edit."), Toast.LENGTH_SHORT).show()
            }
            render()
        }
        refresh()
    }

    private fun pinnedTool() {
        if (InputOptions.fullToolbar(this)) return fullToolPicker()
        val english = !UiLanguage.usesChinese(this)
        val mode = t("简洁", "Simple")
        val selected = InputOptions.toolbarPin(this, false)
        val original = ToolbarChoices.tools(false, selected)
        val windowDp = resources.configuration.screenWidthDp
        val box = settingsDialogBody()
        val dialog = AlertDialog.Builder(this)
            .setTitle(t("键盘工具栏", "Toolbar") + " · " + mode)
            .setView(android.widget.ScrollView(this).apply { addView(box) })
            .setNegativeButton(android.R.string.cancel, null).create()
        description(box, t("点一下就生效。选错了可以在上一页撤销。",
            "Tap to apply. Undo on the previous screen."))
        fun choose(id: String) {
            dialog.dismiss()
            if (id == selected) return
            if (!ToolbarChoices.canApply(false, InputOptions.fullToolbar(this), original, currentButtons(false))) {
                Toast.makeText(this, t("按钮已变化，请重新选择。", "Buttons changed. Please choose again."), Toast.LENGTH_SHORT).show()
                render()
                return
            }
            rememberDraft()
            toolbarRevert.remember(false, original, ToolbarChoices.tools(false, id))
            InputOptions.setToolbarPin(this, false, id)
            render()
        }
        for (id in ToolbarChoices.options) {
            val fit = ToolbarChoices.placement(ToolbarChoices.tools(false, id), windowDp, english)
            val suffix = if (fit.rest.isEmpty()) "" else t(" · 见工具", " · In Tools")
            controls.pinChoice(box, id, selected == id, english, suffix) { choose(id) }
        }
        description(box, t("其他按钮在「工具」里。不会改动完整模式。", "Other buttons stay in Tools. Full keeps its own layout."))
        dialog.show()
    }

    private fun trySpace() {
        guide(t("试一下空格会选谁", "Try the Space key")) { box, go ->
            description(box, t("假设你在小鹤双拼里把「你到了请叫我。」存成了 ni。这里随便试，不会改设置，也不会发出去。",
                "Suppose ni stands for “你到了请叫我。” (Let me know when you arrive) in Flypy. This practice won’t change your settings or send a message."))
            var choices = SpaceExample.choices(false)
            val tip = t("先点「空格」，再换个开关试试。两项都能直接点。", "Try Space. Change the switch and try again. You can also tap either choice.")
            var refresh: () -> Unit = {}
            toggle(box, t("练习时让简写排第一", "Put my shortcut first in this example"), false) {
                choices = SpaceExample.choices(it)
                refresh()
            }
            heading(box, t("打完 ni", "After typing ni"), 16)
            val result = description(box, tip)
            result.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            fun pick(index: Int) {
                result.text = t("练习结果　", "You picked  ") + choices[index]
            }
            val first = action(box, choices[0]) { pick(0) }
            val second = action(box, choices[1]) { pick(1) }
            action(box, t("空格 · 选第一项", "Space · Pick the first choice"), true) { pick(0) }
            refresh = {
                first.text = choices[0]
                second.text = choices[1]
                result.text = tip
            }
            go(t("回到简写设置", "Back to shortcut settings"), false) { shortcutSettings() }
        }
    }

    private fun currentReplyStep() = TypingTips.replyStep(
        InputOptions.everydayMode(this), InputOptions.addressMode(this),
        InputOptions.sentenceAlternatives(this), InputOptions.count(this),
        InputOptions.chineseSchema(this) == "double_pinyin_flypy",
    )

    private fun replyLabels() = EverydayMode.entries.map {
        when (it) {
            EverydayMode.OFF -> t("关闭", "Off")
            EverydayMode.BOOK -> t("只用词典", "Dictionary only")
            EverydayMode.BOTH -> t("也可以猜一句", "Allow guesses")
        }
    }

    private fun replyMode() {
        val initial = InputOptions.everydayMode(this)
        val originalOrder = InputOptions.replyNearFront(this)
        val full = InputOptions.fullToolbar(this)
        val examples = InputOptions.typingExamples(this, full)
        val streets = InputOptions.addressMode(this)
        val sentences = InputOptions.sentenceAlternatives(this)
        val count = InputOptions.count(this)
        val fly = InputOptions.chineseSchema(this) == "double_pinyin_flypy"
        var selected = initial
        fun step() = TypingTips.replyStep(selected, streets, sentences, count, fly)
        val box = settingsDialogBody()
        val dialog = AlertDialog.Builder(this)
            .setTitle(t("打字时提示常用句", "Suggest everyday replies"))
            .setView(android.widget.ScrollView(this).apply { addView(box) })
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(t("保存", "Save"), null).create()
        val group = android.widget.RadioGroup(this)
        style.add(box, group, 4)
        val labels = replyLabels()
        val options = EverydayMode.entries.map { mode ->
            android.widget.RadioButton(this).apply {
                id = android.view.View.generateViewId()
                text = labels[mode.ordinal]
                setTextColor(style.ink)
                textSize = 16f
                minHeight = style.dp(48)
                setSingleLine(false)
                setPaddingRelative(style.dp(6), style.dp(8), style.dp(6), style.dp(8))
                group.addView(this, android.widget.RadioGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT, WRAP_CONTENT))
            }
        }
        group.check(options[initial.ordinal].id)
        val nearFront = android.widget.CheckBox(this).apply {
            text = t("让词典里的常用句靠前", "Show listed replies earlier")
            setTextColor(style.ink)
            textSize = 16f
            setSingleLine(false)
            minHeight = style.dp(48)
            isChecked = originalOrder
        }
        style.add(box, nearFront, 6)
        val orderHelp = description(box, "").apply {
            accessibilityLiveRegion = android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        // Leave a previous preference intact when disabling or reviewing prerequisites.
        fun finalOrder() = if (TypingTips.replyOrderVisible(step())) nearFront.isChecked else originalOrder
        fun changed() = selected != initial || finalOrder() != originalOrder
        val preview = description(box, "").apply {
            accessibilityLiveRegion = android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        val note = description(box, if (examples)
            t("隐私输入时不提示。自己存的常用语不变。其他候选可能顺延到下一页。",
                "Hidden in private fields. A new reply may move one choice to the next page. Saved phrases stay as they are.")
            else t("隐私输入时不提示。", "Hidden in private fields."))
        fun finish(next: Boolean) {
            dialog.dismiss()
            if (changed()) {
                InputOptions.setEverydayMode(this, selected, finalOrder())
                if (!searching && page == Page.KEYBOARD) {
                    rememberDraft()
                    render(keepPosition = true)
                }
            }
            if (next) when (step()) {
                TypingTips.ReplyStep.SENTENCES -> followTypingLink(TypingArea.WORDS)
                TypingTips.ReplyStep.COUNT -> candidateCount()
                TypingTips.ReplyStep.OFF -> Unit
                else -> {
                    if (searching || page != Page.KEYBOARD) open(Page.KEYBOARD)
                    tryTyping()
                }
            }
        }
        val next = action(box, "") { finish(true) }.apply {
            minHeight = style.dp(48)
            setSingleLine(false)
        }
        fun refresh() {
            val state = step()
            val showOrder = TypingTips.replyOrderVisible(state)
            nearFront.visibility = if (showOrder) View.VISIBLE else View.GONE
            orderHelp.visibility = nearFront.visibility
            orderHelp.text = TypingTips.replyOrderTip(nearFront.isChecked, examples, state).let { t(it.first, it.second) }
            preview.text = TypingTips.replyHint(state, examples).let { t(it.first, it.second) }
            val visible = if (state == TypingTips.ReplyStep.OFF) android.view.View.GONE else android.view.View.VISIBLE
            note.visibility = visible
            next.visibility = visible
            val target = when (state) {
                TypingTips.ReplyStep.SENTENCES -> t("查看整句设置", "Review sentence settings")
                TypingTips.ReplyStep.COUNT -> t("查看候选栏", "Review candidate bar")
                else -> t("去试打", "Try it on the keyboard")
            }
            next.text = if (!changed()) target else t("保存并$target", "Save and ${target.replaceFirstChar { it.lowercase() }}")
        }
        nearFront.setOnCheckedChangeListener { _, _ -> refresh() }
        group.setOnCheckedChangeListener { _, id ->
            val index = options.indexOfFirst { it.id == id }
            if (index >= 0) {
                selected = EverydayMode.entries[index]
                refresh()
            }
        }
        refresh()
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { finish(false) }
    }

    private fun shortcutSettings() = guide(t("在哪种键盘显示简写", "Where shortcuts appear")) { box, go ->
        description(box, t("比如存下「收到，谢谢！」，简写填 sdxx。打完这四个字母，整句话就能出现在选字栏里。",
            "Save “Thanks, got it!” with tgi. Type all three letters to see your reply above the keys."))
        toggle(box, t("中文全拼", "Full Pinyin"), InputOptions.fullShortcuts(this)) {
            InputOptions.setFullShortcuts(this, it)
        }
        description(box, t("简写排在前面，按空格就能填入第一项。",
            "Saved replies come first. Press Space for the first suggestion."))
        go(t("试一下空格会选谁", "Try the Space key"), false, ::trySpace)
        val flyOptions = style.column()
        fun showFlyOptions(on: Boolean) {
            flyOptions.visibility = if (on) View.VISIBLE else View.GONE
        }
        toggle(box, t("小鹤双拼", "Flypy · Double Pinyin"), InputOptions.flyShortcuts(this)) {
            InputOptions.setFlyShortcuts(this, it)
            showFlyOptions(it)
        }
        style.add(box, flyOptions, 0)
        showFlyOptions(InputOptions.flyShortcuts(this))
        toggle(flyOptions, t("简写排第一", "Put my shortcuts first"), InputOptions.flySavedFirst(this)) {
            InputOptions.setFlySavedFirst(this, it)
        }
        description(flyOptions, t("默认点一下常用语来填入，空格仍选原来的第一个词。打开后，打完简写就能按空格填入第一句。同样的字母也能打出普通词时，先看一眼再按空格。",
            "By default, tap a reply. Space keeps any existing first choice. Turn this on to press Space for the first saved reply after typing all its letters. Check the first choice if the letters also spell a word."))
        description(box, t("重新点进输入框生效。两个都关掉也不会删掉内容，聊天时仍能点「工具 → 常用语」。",
            "Reopen the text field after a change. Turning both off keeps your replies in Tools → Phrases."))
        description(box, t("在密码框、隐私模式或要求键盘不要学习的输入框里，简写不会自动出现。",
            "Shortcuts stay hidden in password fields, in private mode and where the app asks the keyboard not to learn."))
        go(t("自己写一句", "Write a reply"), false) { phrases().edit() }
        if (InputOptions.dirty(this)) go(t("应用简写", "Apply shortcuts"), false, ::applyPhraseShortcuts)
        go(t("试试我的简写", "Try my shortcuts"), false) { phrases().tryLetters() }
    }

    private fun spellingLesson() {
        guide(t("练习选对英文单词", "Practice picking a spelling")) { box, go ->
            val on = InputOptions.englishCorrection(this)
            val keepTyped = !on || InputOptions.protectRepeatedLetter(this)
            val prompt = description(box, "")
            val answer = description(box, "")
            answer.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            val choices = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            box.addView(choices)
            var index = 0
            lateinit var next: Button
            fun show() {
                val example = TypingTips.spellingExample(index, keepTyped)
                prompt.text = t(example.prompt.first, example.prompt.second)
                answer.text = t("点一下，看看会写入什么。", "Tap to preview the result.")
                choices.removeAllViews()
                action(choices, t("空格", "Space")) {
                    val result = example.space
                    answer.text = if (index == 0 && !keepTyped)
                        t("$result　已补全。想保留 inputt，可在英文设置里打开「多按一个字母时保留原样」。",
                            "$result · Turn on Keep accidental doubles on Space to keep inputt.")
                    else t("$result　保留原样", "$result · Kept as typed")
                }
                for ((word, note) in example.choices) {
                    action(choices, word) { answer.text = word + "  ·  " + t(note.first, note.second) }
                }
                next.text = t(example.next.first, example.next.second)
            }
            next = action(box, "") {
                index = (index + 1) % 3
                show()
                prompt.announceForAccessibility(prompt.text)
            }
            show()
            description(box, if (on) t("仅用例词练习，不保存，也不发送。", "Practice only. Nothing is saved or sent.")
                else t("纠错已关闭。这里先展示开启后的效果，练习不会更改设置。", "Correction is off. This previews the default with correction on. Your settings stay unchanged."))
            go(t("去看英文设置", "Open typing settings"), false) { showTypingArea(TypingArea.ENGLISH) }
        }
    }

    private fun phraseSettings() {
        guide(t("我的常用语", "My phrases")) { box, go ->
            val sample = PhraseTools.starters(!UiLanguage.usesChinese(this)).first()
            description(box, t("保存一句常说的话，比如「" + sample.text + "」。聊天时点「工具 → 常用语」，再点这句话。不用记字母。",
                "Save a reply like “" + sample.text + "” and tap it in Tools → Phrases when chatting. No letters to remember."))
            go(t("自己写一句", "Write a reply"), true) { phrases().edit() }
            go(t("查找、修改或删除", "Find, edit or delete"), false) { phrases().open() }
            go(t("放在键盘上方", "Pin to the toolbar"), false, ::pinnedTool)
            go(t("一次添加多句", "Add several replies"), false) { phrases().pasteReplies() }
            go(t("练习存一句", "Practice saving a reply"), false) { phrases().learnReply() }
            go(t("挑选回复", "Pick replies"), false) { phrases().chooseExamples() }
            description(box, t("想找现成的句子？点「挑选回复」，搜几个字或换个场景。只选一句，点「先修改」就能改成自己的话。",
                "In Pick replies, search by a few words or choose a topic. Pick one and tap Edit first to make it yours."))
            go(t("照着旧句写一句", "Use a reply as a starting point"), false) { phrases().copyReply() }
            description(box, t("想打几个字母就找到整句？保存时加个简写。比如 sdxx 对应「收到，谢谢！」。", "Want to use a few letters instead? Add a shortcut when saving. Try tgi for “Thanks, got it!”."))
            description(box, ShortcutGuide.next(InputOptions.fullShortcuts(this), InputOptions.flyShortcuts(this),
                !UiLanguage.usesChinese(this), t("sdxx", "tgi"), InputOptions.flySavedFirst(this)))
            if (InputOptions.dirty(this)) {
                description(box, t("添加、修改或删除简写后，点「应用简写」，再用选好的键盘试试。其他改过的打字设置也会一起更新。", "Apply shortcuts to use changes on your chosen keyboard. Other pending typing changes will also apply."))
                go(t("应用简写", "Apply shortcuts"), false, ::applyPhraseShortcuts)
            }
            go(t("试试我的简写", "Try my shortcuts"), false) { phrases().tryLetters() }
            go(t("在哪种键盘显示简写", "Where shortcuts appear"), false, ::shortcutSettings)
            go(t("更多选项", "More options"), false, ::morePhraseOptions)
            description(box, t("想备份或带着简写一起添加？点「更多选项」。", "Open More options to back up or add replies with their own letters."))
        }
    }

    private fun morePhraseOptions() {
        guide(t("常用语选项", "Phrase options")) { box, go ->
            heading(box, t("打几个字母找整句", "Find a reply with a few letters"), 17)
            go(t("在哪种键盘显示简写", "Where shortcuts appear"), false, ::shortcutSettings)
            go(t("简写不好找？检查一下", "Check my shortcuts"), false) { phrases().trouble() }
            if (Build.VERSION.SDK_INT >= 31) {
                description(box, t("想选完「收到」就看到「，谢谢！」？在那句话里打开提示，没选的句子不会出现。", "To finish a short Chinese reply, open that reply and turn on its suggestion. Only replies you choose can appear."))
                go(t("管理选词后的提示", "Set up suggestions"), false) { chineseSuggestions() }
            }
            heading(box, t("一起添加或备份", "Add or back up a list"), 17)
            description(box, t("一行写一句。字母没想好，选「一次添加多句」，再点「帮我想简写」。", "Write one reply per line. For ideas, choose Add several replies and then Suggest letters."))
            go(t("一次添加多句", "Add several replies"), false) { phrases().pasteReplies() }
            go(t("带简写一起添加", "Add replies with shortcuts"), false) { phrases().pasteReplies(true) }
            description(box, t("日常同步只交换学过的词。换手机时，用备份带走常用语。", "Regular sync covers learned words. Use a backup to move your phrases."))
            go(t("备份或从文件添加", "Back up or add from a file"), false, ::phraseFiles)
            go(t("返回我的常用语", "Back to My phrases"), false, ::phraseSettings)
        }
    }

    private fun phraseFiles() = guide(t("常用语文件", "Phrase files")) { box, go ->
        description(box, t("只想把几句回复加进来？不用做文件。回到「常用语选项」，选「一次添加多句」。有简写就选「带简写一起添加」。", "Adding a few replies? Go back to Phrase options and choose Add several replies or Add replies with shortcuts. No file needed."))
        description(box, t("保存一份文件后，可以在新手机上导入。文件里有你写的原文，请存到只有你能看的位置。", "Save a copy and import it on your new phone. It contains your replies in plain text. Store it privately."))
        go(t("保存一份到文件", "Save a copy"), true) { phraseExport.launch(t("陈林君输入法-自定义短语.tsv", "Chen-Linjun-Input-phrases.tsv")) }
        description(box, t("最简单的方法是回到「常用语选项」，点「一次添加多句」，每行写一句。要用表格，请按导出文件的顺序写内容、简写、排序数字。简写可以留空，数字填 10 即可。不要加表头，另存为制表符分隔的 UTF-8 文件。", "For plain lines, choose Add several replies. For spreadsheets, follow the exported format. Use one row per reply, then optional letters and a priority such as 10. Save all three columns as UTF-8 tab-separated text without headings."))
        go(t("从文件添加，保留原有内容", "Add from file, keep existing replies"), false) { phraseImport.launch(arrayOf("text/*", "application/octet-stream")) }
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

    private fun openUpdates() = openExternal(
        UpdatePage.link(packageName, BuildConfig.VERSION_CODE, t("zh", "en") == "en"),
    )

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

    private fun compareVersion(uri: Uri, remember: Boolean = false) {
        lifecycleScope.launch {
            val message = try {
                val info = withContext(Dispatchers.IO) { JSONObject(readTextFile(uri, 16_384)) }
                val code = info.opt("versionCode") as? Int
                val name = info.optString("versionName")
                val sha256 = info.optString("sha256").lowercase()
                require(code != null && code > 0 && name.matches(Regex("[a-zA-Z0-9.+-]{1,40}")) &&
                    sha256.matches(Regex("[0-9a-f]{64}")))
                val named = if (info.has("package")) info.optString("package") else null
                val summary = if (UiLanguage.usesChinese(this@UnifiedSettingsActivity)) "notes" else "notesEn"
                val state = when {
                    !UpdatePage.matches(packageName, named) -> {
                        showNote(t("清单版本不匹配", "Wrong update channel"), t(
                            "日用版和测试版分开更新。请打开当前版本的下载指南，重新选择清单。",
                            "Daily and Test update separately. Select the manifest from this app’s download guide."
                        ))
                        return@launch
                    }
                    code > BuildConfig.VERSION_CODE -> t("发现更高版本", "An update is available")
                    code == BuildConfig.VERSION_CODE -> t("当前版本编号相同", "You have this version")
                    else -> t("该清单属于较早版本", "This manifest is for an older version")
                }
                if (remember) rememberVersionFile(uri)
                t("$state\n当前 ${BuildConfig.VERSION_NAME} · ${BuildConfig.VERSION_CODE}\n", "$state\nInstalled ${BuildConfig.VERSION_NAME} · ${BuildConfig.VERSION_CODE}\n") +
                    t("清单 $name · $code\n\n${info.optString(summary, info.optString("notes")).take(1800)}\n\nSHA-256\n$sha256", "Manifest $name · $code\n\n${info.optString(summary, info.optString("notes")).take(1800)}\n\nSHA-256\n$sha256")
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
        fun typingLink(area: TypingArea, zh: String, en: String, keywords: String, help: HelpTopic? = null) =
            Setting(t(zh, en), groupName(Group.TYPING), keywords, help) { showTypingArea(area) }
        fun jump(group: Group, zh: String, en: String, keywords: String, help: HelpTopic? = null) =
            Setting(t(zh, en), groupName(group), keywords, help) { open(group.page, group) }
        return listOf(Setting(t("照着旧句写一句", "Use a reply as a starting point"), groupName(Group.DICTIONARY),
            "照着旧句写一句 另存为 复制一句 复制短语 改几个字 相似回复 copy reply reuse duplicate phrase") { phrases().copyReply() },
            jump(Group.DISPLAY, "完整模式显示「复制」等小字", "Show shortcut labels in Full mode",
                "长按提示 简化 按键小字 复制 剪贴 粘贴 全选 剪切 shortcut labels copy paste cut hints"),
            Setting(t("键盘模式", "Keyboard mode"), t("键盘", "Keyboard"),
                "简洁 简单 完整 精简 按钮 工具栏 按键小字 中间留空 排序 上移 下移 调整顺序 simple full compact toolbar hints move up move down reorder clear middle") { open(Page.KEYBOARD) },
            Setting(t("放在键盘上方", "Pin to the toolbar"), groupName(Group.TYPING),
                "按钮 固定 顶部 上方 加到键盘 工具栏 自选按钮 顺序 排第一 隐藏 恢复默认 排序 常用语 编辑 表情 剪贴板 choose buttons reorder move first hide pin button toolbar phrases clipboard edit emoji") { pinnedTool() },
            Setting(t("常用语选项", "Phrase options"), groupName(Group.DICTIONARY),
            "带简写一起添加 多条简写 一次添加多句 粘贴 导入短语 批量 备份或从文件添加 检查简写 简写重了 管理选词后的提示 paste many add several replies backup shortcut duplicates") { morePhraseOptions() },
            Setting(t("选一句练习", "Choose an exercise"), t("键盘", "Keyboard"),
                "试打 怎么打字 练打字 新手练习 小鹤练习 双拼练习 中英混输练习 首字母练习 简拼练习 糯米粥 nmz 自由试打 练习打字 键盘练习 你好 地铁 拼音练习 practice free typing typing lesson exercises try keyboard xiaohe") { openPractice() },
            Setting(t("新手指南", "Quick start"), t("键盘", "Keyboard"),
            "新手 第一次 帮助 怎么用 教程 入门 试打 如何使用 new user help guide how to start", HelpTopic.START) { beginners() },
            Setting(t("练习存一句", "Practice saving a reply"), t("键盘", "Keyboard"),
                "试一次 练习怎么存常用语 跟着做 练习回复 短语教程 练一练 try a reply saved reply lesson practice phrases", HelpTopic.PRACTICE) { phrases().learnReply() }) +
            dictionarySettings() + typingSettings() + editingSettings() + sizeSettings() +
            (if (Build.VERSION.SDK_INT >= 31) listOf(
                Setting(t("选完中文后，接着写", "After choosing Chinese words"), groupName(Group.TYPING),
                    "用我的常用语接着写 选完中文 提示下一个词 中文联想 接着打 生日快乐 自动接 关闭推荐 下一词 预测 整句 补全 个人短语 勾选 隐私 暂停提示 自定义 next Chinese word prediction private saved phrases custom replies") { chineseSuggestions() }
            ) else emptyList()) + listOf(
            jump(Group.EDITING, "退格与编辑", "Backspace and editing", "退格 清空 删除 光标 选字 选中 移动 撤销 重做 undo redo cursor clear"),
            Setting(t("在键盘上方显示拼音", "Show Pinyin above the keyboard"), t("键盘", "Keyboard"),
                "隐藏拼音 拼音栏 预编辑 全拼 双拼 hide pinyin preedit", HelpTopic.PINYIN) { open(Page.KEYBOARD) },
            typingLink(TypingArea.WORDS, "长按候选显示来源", "Hold candidates to show their source", "词频 解释"),
            typingLink(TypingArea.WORDS, "本地整句优选", "Rank Chinese sentences locally", "拼音 小鹤 双拼 首选 组句 模型 排序 local model pinyin flypy ranking"),
            Setting(t("打字时提示常用句", "Suggest everyday replies"), groupName(Group.TYPING), "常用句靠前 常用句排前 常用句放后面 常用句太靠后 常用句原来的顺序 show listed replies earlier replies too far back 别猜整句 只用词典 词典和组句 也可以猜一句 中间一个字打全 两个字打全 补打两个字 整句补打两个字 补拼 整句怎么打 wdzailx wandianzlx wandianzailx 三个字打全 整句打全几个字 打几个字再打首字母 spell out three syllables spell out two syllables allow guesses spell out one syllable partial pinyin 首字母猜一句 dictionary only guess sentences 日常对话 聊天整句 常用句子 晚点再联系 wdzlx 打几个字母出一句话 不想看到整句 关闭常用句 聊天用语 everyday replies suggest messages common phrases chat suggestions") { replyMode() },
            typingLink(TypingArea.WORDS, "更多整句候选", "More sentence choices", "候选 组句 全拼 双拼 暂停 提示关闭 保留设置 恢复整句 sentence alternatives paused suggestions resume"),
            typingLink(TypingArea.MIXED, "为品牌和术语留一位", "Reserve a spot for brands and terms", "第七位 首页 品牌 补全 英文 术语 brand slot terms English completion"),
            typingLink(TypingArea.MIXED, "完整品牌词排第一", "Show mixed brand names first", "空格 首选 第一项 品牌名 品牌排第一 保持原样 自动排序 googledt androidsj space first brand name ranking"),
            typingLink(TypingArea.MIXED, "品牌与英文优先", "Prioritize brands and English", "品牌 英语 术语 英文 前缀 排序 联想 补全 候选太靠后 往前排 少滑动 brand rank Latin English terms autocomplete move earlier"),
            typingLink(TypingArea.STREETS, "地址优先", "Prioritize street names", "末尾提示 第七个词 路名提示 路名建议 隐藏街道 street hint suggest at the end 城市 街巷 路名 地名 地址 路名首选 路名靠前 混拼 街道 首字母 全拼 补拼 第二个字 wkl wukl wkangl wukangl city street second syllable first address road initials shortcuts pinyin", HelpTopic.PLACES),
            Setting(t("找品牌、地名和机场", "Find brands, places and airports"), groupName(Group.TYPING),
                "pp dm pphuawei dmbeijing dmde dmsyx 牌子 公司 英文名 中文名 城市 国家 机场代码 三字码 世界地名 德国 北京 华为 三亚 brand place name map country city airport code pinyin Huawei Beijing Germany Sanya") { lookupHelp() },
            Setting(t("打了两个字母，没找到词？", "Can’t find a word after two letters?"), groupName(Group.TYPING),
                "地铁 打不出来 少打几个字 怎么打 多提示一个词 拼音 简拼 补全 首字母 自定义短语 简写 dti ditie dt pinyin shortcuts one more suggestion") { prefixHelp() },
            Setting(t("先显示中文还是时间？", "Words or time first?"), groupName(Group.TYPING),
                "时间 日期 星期 简写 时钟 快捷键 简拼 怎么打日期 sj dt rq xq ts time date calendar timestamp weekday shortcuts") { calendarHelp() },
            typingLink(TypingArea.STREETS, "用首字母找词", "Find words by initials", "每个字打两个字母 两字词 多出一个字 多打出一个字 体温 完成 tiwe wche two letters extra character 补全词放后面 新词放后面 恢复原顺序 排序变了 找回原来的词 旧顺序 补全词排后面 show extra matches later original order keep earlier choices 打首字母时多给一个词 继续打 接着打 补最后一个字 多打一个字母 糯米粥 nmzh refine initials keep typing One more word for initials 展开候选 三个字 expand suggestions 成语 四字成语 画蛇添足 hshetz idioms 半全拼 混合拼音 前两个字打全 拼音加首字母 shujufx mixed pinyin 查首字母 中文词 简拼 生活词 专业词 排到第七位 快递柜 kdg 词被挤走 顺序变了 原来的词 第七个词 恢复顺序 initials letters Chinese dictionary old order missing word seventh word"),
            typingLink(TypingArea.STREETS, "理科术语简拼", "Science abbreviations", "数学 统计 物理 理科 简拼 首字母 缩写 术语 yglsl mdengjz science math statistics physics initials"),
            Setting(t("聊天常用词排前面", "Chat words first"), groupName(Group.TYPING),
                "打两个字母 聊天简拼 聊天和写作分开 写邮件 输入框 发送键 学校 谢谢 明天 收到 首字母 xx sd mt hd chat initials two letters separate chat and writing", HelpTopic.CHAT) { chatHelp() },
            Setting(t("打小写，选大写", "Type lowercase, pick capitals"), groupName(Group.TYPING),
                "英文缩写 字母缩写 小写选大写 API USB PDF CPU 大写字母 acronyms abbreviation uppercase lowercase capitals", HelpTopic.CAPS) { abbreviations() },
            typingLink(TypingArea.MIXED, "小写输入中英混合词", "Mixed terms in lowercase", "中英混输 大小写 拼音 双拼 B超 bchao mixed pinyin Xiaohe usbjk USB接口 AI助手 aizs 英文照打 首字母 拼一半 半拼 usbjiek usbjpk partial spelling"),
            typingLink(TypingArea.ENGLISH, "英文拼写纠错", "English spelling correction", "英文 拼写 纠错 打错了 字母 漏打 多按 少按 拼错 自动改 保留原样 拼错词 空格改了单词 重复字母 多按一个字母时保留原样 连按两次 末尾 自动补长 多按 人名 英文名 大小写 英文首字母 jjohn john name case double letter repeat extra letter inputt space keeps typo misspelling spelling correction autocorrect keep original", HelpTopic.SPELL),
            typingLink(TypingArea.ENGLISH, "优先补全常用英文词", "Prioritize common English completions", "英文 英文单词补全 单词 补全 completion"),
            typingLink(TypingArea.ENGLISH, "连点英文候选时自动加空格", "Add spaces between English candidate taps", "英文空格 自动加空格 spacing"),
            typingLink(TypingArea.MIXED, "中文里也提示英文单词", "Suggest English words in Chinese", "中文打英文 英文找不到 英文不显示 不切英文 blends English in Chinese missing English"),
            typingLink(TypingArea.MIXED, "也显示带空格的写法", "Show a version with spaces", "带空格 中英文 分开 写法 mixed spaces"),
            Setting(t("英文打完一个词，接着写", "Keep writing in English"), groupName(Group.TYPING),
                "英文下一词联想 英文词组接续 提示这段里用过的搭配 重复单词 关掉推荐 英文怎么接着打 品牌 本地模型 Google Drive green tea Predict the next English word English phrase suggestions brands repeated word pairs turn off 英文句末 句号后 逗号后 下一句 接着写 after punctuation sentence starter next sentence", shortcut = "ENGLISH") { englishSuggestions() },
            Setting(t("合并拼读的字母", "Join spelled letters"), t("语音", "Voice"),
                "字母 单词 拼读 连写 英文 英语 中英文混输 缩写 A P I API spelled letters acronyms") { open(Page.VOICE) },
            jump(Group.INSERTION, "检查短句中的杂音", "Check short clips for noise",
                "短句 短语音 短词 误写 杂音 噪音 噪声 清嗓 咳嗽 轻声 说话太轻 没听清 没检测到人声 填错 确认 长按空格 quiet speech cough background noise unclear preview", HelpTopic.REVIEW),
            jump(Group.INSERTION, "直接写入与确认", "Direct insertion and confirmation", "语音 听写 短句 长段 自动插入 编辑 确认 draft review insert", HelpTopic.REVIEW),
            jump(Group.SHORT, "长按空格", "Hold the spacebar", "短句 麦克风 语音 short dictation push to talk", HelpTopic.SHORT),
            jump(Group.RECORDING, "长段听写", "Long dictation", "后台 录音 通知 不限时 连续 时长 暂停 background microphone unlimited continuous 60 120", HelpTopic.LONG),
            jump(Group.RECOGNITION, "识别语言", "Speech language", "听写语言 英语精听 英文 中文 中英混说 兼容收音 麦克风 声音 听不清 收音 速度 用时 识别慢 language microphone compatible timing speed offline model"),
            jump(Group.TERMS, "听错的词", "Dictation fixes", "品牌 型号 空格 英文名 中英混写 名字老是听错 人名写错 改字 常错词 语音纠错 听写别名 语音词典 语音术语 术语表 语音热词 纠正 同音字 整理 建议 上下文 前文 上文 怎么教 试试效果 context corrections voice terms dictation fixes correct spelling misheard wrong names teach a name", HelpTopic.FIX),
            jump(Group.OUTPUT, "文字整理与预览", "Formatting and preview", "数字 空格 改口 校对 原文 preview"),
            jump(Group.LANGUAGE, "界面语言", "App language", "中文 English locale", HelpTopic.LANG),
            jump(Group.DISPLAY, "显示模式", "Display mode", "深色 夜间 暗黑 浅色 跟随系统 dark light theme system", HelpTopic.DISPLAY),
            jump(Group.POSITION, "单手与悬浮键盘", "One-handed and floating keyboard", "左手 右手 浮动 移动 拖动 停靠 大屏 分体 平板 split", HelpTopic.POSITION),
            jump(Group.FEEDBACK, "按键音与振动", "Key sound and vibration", "声音 音效 震动 触感 朗读 feedback speak", HelpTopic.FEEDBACK),
            Setting(t("离线增强包", "Offline packs"), t("高级", "Advanced"), "本机增强 本地增强 性能 预热 加速 提速 语音 模型 万象 ZIP 导入 翻译 performance fast warmup offline packs model") { open(Page.PACKS) },
            Setting(t("最近学习", "Recently learned"), t("词频", "Sync"), "学习 词频 清除") { showLearned() },
            Setting(t("恢复默认输入设置", "Reset input settings"), t("高级", "Advanced"), "重置 默认设置") { resetInputSettings() },
            Setting(t("诊断与自检", "Diagnostics and self-test"), t("高级", "Advanced"), "性能 日志 测试 导出") {
                startActivity(Intent(this, DiagnosticsActivity::class.java))
            },
            jump(Group.MAINTENANCE, "应用词库改动", "Apply dictionary changes", "警告 维护 恢复默认 重置 部署词库 应用简写 reset repair deploy dictionary"),
            Setting(t("本地 GIF", "Saved GIFs"), t("高级", "Advanced"), "表情 动图 图片") { gifSettings() },
            jump(Group.VERSION, "版本与更新", "Version and updates", "检查更新 自动更新 自动检查 升级 下载 官网 离线 日志 APK 安装 GitHub Obtainium download install auto update 安装包"),
            Setting(t("隐私", "Privacy"), t("高级", "Advanced"), "权限 无网 学习 无痕") { privacySettings() },
        ) + listOfNotNull(
            Setting(t("离线翻译", "Offline translation"), t("高级", "Advanced"), "英译中 中译英") { startActivity(WindowAppearance.launch(this, TranslationActivity::class.java)) }
                .takeIf { Build.VERSION.SDK_INT >= 28 },
        ) + SyncPanels.Area.entries.map { area ->
            val group = Group.valueOf(area.name)
            Setting(t(area.zh, area.en), groupName(group), area.keywords, shortcut = area.name) {
                open(Page.SYNC, group)
            }
        } + engineSettings() + pages.flatMap { (name, route, provider) ->
            val managed = setOf(prefs.keyboard.vibrateOnKeyPress.key, prefs.keyboard.soundOnKeyPress.key,
                prefs.keyboard.speakOnKeyPress.key, prefs.keyboard.speakOnCommit.key)
            provider.preferenceDelegatesUi.filterNot { it.key in managed }.map { pref ->
                Setting(getString(pref.title), name) { openNative(route, pref.key) }
            }
        }
    }

    private fun openProblem(task: GuideTask) {
        when (task) {
            GuideTask.START -> beginners()
            GuideTask.SIMPLE, GuideTask.FULL -> open(Page.KEYBOARD)
            GuideTask.PIN -> pinnedTool()
            GuideTask.SPELLING -> spellingLesson()
            GuideTask.PINYIN -> open(Page.KEYBOARD)
            GuideTask.FONT -> showCandidateSize()
            GuideTask.DARK -> open(Group.DISPLAY.page, Group.DISPLAY)
            GuideTask.LANG -> open(Group.LANGUAGE.page, Group.LANGUAGE)
            GuideTask.LOOKUP -> findMixedWord()
            GuideTask.NAME -> phrases().wordShortcut()
            GuideTask.WRITE -> phrases().edit()
            GuideTask.IMPORT -> morePhraseOptions()
            GuideTask.MISSING -> phrases().tryLetters()
            GuideTask.EDIT -> phrases().open()
            GuideTask.BRAND -> showTypingArea(TypingArea.MIXED)
            GuideTask.STREET -> showTypingArea(TypingArea.STREETS)
            GuideTask.PUNCT -> punctuationSettings()
            GuideTask.UNDO -> open(Group.EDITING.page, Group.EDITING)
            GuideTask.REVIEW -> open(Group.INSERTION.page, Group.INSERTION)
            GuideTask.BACKGROUND -> open(Group.RECORDING.page, Group.RECORDING)
            GuideTask.MISHEARD -> open(Group.TERMS.page, Group.TERMS)
            GuideTask.BACKUP -> phraseFiles()
            GuideTask.ENGLISH -> showTypingArea(TypingArea.ENGLISH)
            GuideTask.RANK -> userDictionary.open()
            GuideTask.HAND -> oneHandSettings()
            GuideTask.QUIET -> open(Group.FEEDBACK.page, Group.FEEDBACK)
            GuideTask.REPLIES -> replyMode()
            GuideTask.PRIORITY -> shortcutSettings()
        }
    }

    private fun android.widget.Button.showBackIcon(compact: Boolean? = null) {
        val config = resources.configuration
        val iconOnly = compact ?: SettingsMeasure.compactHeader(config.screenWidthDp, config.fontScale,
            !UiLanguage.usesChinese(this@UnifiedSettingsActivity))
        showTitleIcon(R.drawable.su_arrow_left, iconOnly)
    }

    /** Collapse the text before it can squeeze the title. The tap target and accessible name stay. */
    private fun android.widget.Button.showTitleIcon(drawable: Int, iconOnly: Boolean) =
        headerAction(style, drawable, iconOnly)

    private fun searchPage() {
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        top.addView(style.button(t("返回", "Back"), false, ::closeSearch).apply {
            showBackIcon()
            contentDescription = t("返回设置", "Back to settings")
        })
        top.addView(style.label(t("搜索设置", "Search settings"), 21, style.ink, true).apply {
            ViewCompat.setAccessibilityHeading(this, true)
        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = style.dp(12) })
        style.add(body, top, 0)
        val input = EditText(this).apply {
            isSaveEnabled = false
            hint = t("试试「字太小」或「简写没出来」", "Try font size or missing shortcut")
            isSingleLine = true
            textSize = 16f
            setTextColor(style.ink)
            setHintTextColor(style.muted)
            setPadding(style.dp(12), 0, style.dp(12), 0)
            minHeight = style.dp(50)
            background = style.fill(style.surface, 13)
            imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_ACTION_SEARCH
        }
        style.add(body, input, 10)
        searchField = input
        val results = style.column()
        style.add(body, results, 6)
        val index = settingsIndex()
        fun showMatches(query: String) {
            val (matches, direct, topic, problem) = SettingsSearch.find(index, query)
            results.removeAllViews()
            if (problem != null) {
                heading(results, t(problem.zh, problem.en), 17)
                description(results, t(problem.tipZh, problem.tipEn))
                val path = t(problem.toZh, problem.toEn)
                action(results, t("去这里改", "Open this setting") + " · " + path.substringAfterLast(" → "), true) {
                    hideKeyboard()
                    openProblem(problem)
                }
                if (problem == GuideTask.SIMPLE || problem == GuideTask.FULL) {
                    action(results, t("放在键盘上方", "Pin to the toolbar")) {
                        hideKeyboard()
                        pinnedTool()
                    }
                }
                if (problem == GuideTask.WRITE) {
                    action(results, t("练习存一句", "Practice saving a reply")) {
                        hideKeyboard()
                        phrases().learnReply()
                    }
                    action(results, t("把常用语放在键盘上方", "Pin Phrases to the toolbar")) {
                        hideKeyboard()
                        pinnedTool()
                    }
                }
                if (problem == GuideTask.STREET) {
                    action(results, t("存一个常用路名", "Save a street name")) {
                        hideKeyboard()
                        phrases().wordShortcut(street = true)
                    }
                }
                if (problem == GuideTask.MISSING) {
                    action(results, t("简写不好找？检查一下", "Check my shortcuts")) {
                        hideKeyboard()
                        phrases().trouble()
                    }
                }
                if (problem == GuideTask.PRIORITY) {
                    action(results, t("先试试，不改设置", "Try it without changing settings")) {
                        hideKeyboard()
                        trySpace()
                    }
                }
                if (problem == GuideTask.LOOKUP && topic == HelpTopic.BOOK) {
                    action(results, t("打开我的词典", "Open My dictionary")) {
                        hideKeyboard()
                        myDictionary()
                    }
                }
                if (matches.isEmpty()) return
                heading(results, t("其他相关设置", "Related settings"), 15)
            }
            if (query.isBlank() || matches.isEmpty()) {
                description(results, if (query.isBlank())
                    t("不知道叫什么？直接写想做的事，或选下面一项。", "Describe what you need or pick a task below.")
                else t("没找到这句话。点下面要做的事，或换成「键盘太小」这样的说法。",
                    "No match. Pick a task below, or try a few words like keyboard too small."))
                fun task(route: HelpTopic, caption: String) {
                    index.firstOrNull { it.help == route }?.let { action(results, caption, block = it.open) }
                }
                task(HelpTopic.START, t("第一次用，带我试打", "Help me get started"))
                task(HelpTopic.PRACTICE, t("练习存一句常说的话", "Practice saving a reply"))
                task(HelpTopic.PHRASE, t("我的常用语 · 添加或修改", "Add or edit my replies"))
                task(HelpTopic.ADD, t("加一个名字、品牌或路名", "Add a name, brand or street"))
                task(HelpTopic.BOOK, t("我的词典 · 找词或调整顺序", "Find words or move them up"))
                task(HelpTopic.SHORTCUTS, t("在哪种键盘显示简写", "Where shortcuts appear"))
                task(HelpTopic.FIX, t("改听错的名字", "Fix a misheard name"))
                task(HelpTopic.HEIGHT, t("让键盘变高或变矮", "Make the keyboard taller or shorter"))
                task(HelpTopic.POSITION, t("把键盘往上挪", "Move the keyboard up"))
                task(HelpTopic.FEEDBACK, t("调整按键声和振动", "Change key sound and vibration"))
                task(HelpTopic.PINYIN, t("显示或隐藏键盘上方的拼音", "Show or hide Pinyin above the keys"))
                task(HelpTopic.REVIEW, t("说完先看一遍，再决定是否填入", "Review dictation before inserting"))
                return
            }
            for (item in matches) {
                val primary = item === direct || direct == null && problem == null && topic != null && topic == item.help
                val text = if (item.title == item.group) item.title else item.title + " · " + item.group
                action(results, text, primary) {
                    val area = SyncPanels.Area.entries.firstOrNull { it.name == item.shortcut }
                    if (area != null && direct != null) open(Page.SYNC, Group.valueOf(area.name), query)
                    else {
                        hideKeyboard()
                        item.open()
                    }
                }
                if (topic != null && primary) description(results, t(topic.zh, topic.en))
            }
        }
        input.doAfterTextChanged { query ->
            if (query != null && BaseInputConnection.getComposingSpanStart(query) < 0) {
                showMatches(query.toString())
            }
        }
        input.setOnEditorActionListener { _, kind, _ ->
            if (kind != EditorInfo.IME_ACTION_SEARCH) false else {
                showMatches(input.text.toString())
                hideKeyboard()
                true
            }
        }
        val restore = restoringResults
        restoringResults = null
        if (restore == null) {
            showMatches("")
            input.requestFocus()
            input.post {
                if (searching && input.isAttachedToWindow)
                    getSystemService(InputMethodManager::class.java).showSoftInput(input, 0)
            }
        } else {
            input.setText(restore.query)
            input.setSelection(input.length())
            restorePosition(restore.resultsY)
        }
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
        val step = setup.guide(getString(R.string.trime_app_name), !UiLanguage.usesChinese(this))
        label.text = when {
            step != null -> step.heading
            preparation == Preparation.LOADING -> t("正在准备词库", "Preparing the dictionary")
            preparation == Preparation.FAILED -> t("词库准备中断", "Dictionary setup stopped")
            else -> t("键盘已就绪", "Ready")
        }
        keyboardDetails?.text = when {
            step != null -> step.instruction
            preparation == Preparation.LOADING -> t("首次打开需要准备离线词库。", "First launch prepares your offline dictionary.")
            preparation == Preparation.FAILED -> t("请重试准备离线词库。", "Try preparing the offline dictionary again.")
            else -> t("可在任意应用中输入中文和英文。", "You can type in Chinese or English in any app.")
        }
        keyboardDetails?.visibility = if (ready) View.GONE else View.VISIBLE
        setupButton?.visibility = if (step == null) View.GONE else View.VISIBLE
        setupButton?.text = step?.button.orEmpty()
        findViewById<Button>(SWITCH_BUTTON)?.visibility = if (setup == KeyboardSetup.ACTIVE) View.VISIBLE else View.GONE
        practiceButton?.visibility = if (ready) View.VISIBLE else View.GONE
        practiceCard?.visibility = if (ready) View.VISIBLE else View.GONE
        findViewById<EditText>(TEST_FIELD)?.isEnabled = ready
        findViewById<Button>(RETRY_BUTTON)?.visibility = if (setup == KeyboardSetup.ACTIVE && preparation == Preparation.FAILED) {
            View.VISIBLE
        } else {
            View.GONE
        }
    }

    private fun enableKeyboard() {
        fun showManualSteps() {
            val name = getString(R.string.trime_app_name)
            showNote(t("手动选择键盘", "Select the keyboard manually"),
                t("在手机设置里搜索“键盘”或“输入法”，找到「$name」。先开启它，再把它选为默认键盘。",
                    "Search for Keyboard in Android settings. Enable $name, then choose it as the default keyboard."))
        }
        try {
            if (keyboardSetup() == KeyboardSetup.DISABLED) {
                keyboardSettings.launch(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            } else {
                getSystemService(InputMethodManager::class.java).showInputMethodPicker()
            }
        } catch (_: android.content.ActivityNotFoundException) {
            showManualSteps()
        } catch (_: SecurityException) {
            showManualSteps()
        }
    }

    private fun showPendingPicker() {
        if (!pickerPending || !hasWindowFocus()) return
        pickerPending = false
        if (page == Page.KEYBOARD && keyboardSetup() == KeyboardSetup.SELECT) enableKeyboard()
    }

    // One tap opens one stable detail screen. Rows never expand under a moving finger.
    private fun settingsRow(parent: LinearLayout, group: Group, summary: String = "") {
        val row = LinearLayout(this).apply {
            gravity = android.view.Gravity.CENTER_VERTICAL
            background = style.ripple(style.surface, 12)
            minimumHeight = style.dp(54)
            setPaddingRelative(style.dp(3), style.dp(7), style.dp(4), style.dp(7))
            isFocusable = true
            contentDescription = listOf(groupName(group), summary).filter { it.isNotBlank() }.joinToString(" · ")
            setOnClickListener { open(group.page, group) }
        }
        val icon = when (group) {
            Group.INSERTION -> R.drawable.su_clipboard_check
            Group.OUTPUT -> R.drawable.su_sparkles
            Group.SHORT -> R.drawable.su_space
            Group.RECORDING -> R.drawable.su_audio_lines
            Group.RECOGNITION -> R.drawable.su_mic
            Group.DICTIONARY -> R.drawable.su_book_open_text
            Group.TERMS -> R.drawable.su_spell_check
            Group.BACKUP -> R.drawable.su_database_backup
            Group.HISTORY -> R.drawable.su_history
            Group.DRIVE -> R.drawable.su_cloud_sync
            Group.MERGE -> R.drawable.su_merge
            Group.USB -> R.drawable.su_usb
            Group.LANGUAGE -> R.drawable.su_globe
            Group.MAINTENANCE -> R.drawable.su_wrench
            Group.VERSION -> R.drawable.su_circle_arrow_down
            Group.TYPING -> R.drawable.su_text_cursor_input
            Group.EDITING -> R.drawable.su_clipboard_pen_line
            Group.DISPLAY -> R.drawable.su_palette
            Group.SIZE -> R.drawable.su_keyboard
            Group.POSITION -> R.drawable.su_hand
            Group.FEEDBACK -> R.drawable.su_audio_waveform
        }
        row.addView(ImageView(this).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            setImageResource(icon)
            setColorFilter(style.accent)
        }, LinearLayout.LayoutParams(style.dp(22), style.dp(22)).apply { marginEnd = style.dp(12) })
        val labels = style.column()
        labels.addView(style.label(groupName(group), 16, style.ink, true))
        if (summary.isNotBlank()) labels.addView(style.label(summary, 13, style.muted, false))
        row.addView(labels, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        row.addView(ImageView(this).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            setImageResource(R.drawable.su_chevron_right)
            setColorFilter(style.muted)
        }, LinearLayout.LayoutParams(style.dp(19), style.dp(19)).apply { marginStart = style.dp(6) })
        style.add(parent, row, 1)
        groups[group] = row
    }

    private fun detailCard(group: Group) = style.column().also { card ->
        val padding = style.dp(16)
        card.setPadding(padding, padding, padding, padding)
        card.background = style.fill(style.surface, 19)
        style.add(body, card, 12)
        groups[group] = card
    }

    private fun speechChoices() = SpeechLanguageMenu.choices(
        Enhancements.installed(this, Enhancements.Kind.SPEECH),
        Enhancements.installed(this, Enhancements.Kind.MIXED_SPEECH),
        Enhancements.installed(this, Enhancements.Kind.PRECISION_ENGLISH),
        !UiLanguage.usesChinese(this),
    )

    private fun chooseSpeechLanguage() {
        val options = speechChoices()
        if (options.isEmpty()) {
            open(Page.PACKS)
            return
        }
        val current = VoiceOptions.language(this)
        val box = settingsDialogBody()
        val group = android.widget.RadioGroup(this).apply { orientation = LinearLayout.VERTICAL }
        style.add(box, group, 4)
        val dialog = AlertDialog.Builder(this).setTitle(t("听写语言", "Speech language"))
            .setView(android.widget.ScrollView(this).apply { addView(box) })
            .setNegativeButton(t("取消", "Cancel"), null).create()
        for (entry in options) {
            controls.radio(group, entry.name, entry.detail, entry.id == current) {
                dialog.dismiss()
                if (SpeechLanguageMenu.canSave(entry.id, VoiceOptions.language(this), speechChoices())) {
                    VoiceOptions.preferences(this).edit().putString("recognition_language", entry.id).apply()
                    render()
                }
            }
        }
        dialog.show()
    }

    private fun voicePage() {
        val prefs = VoiceOptions.preferences(this)
        val language = VoiceOptions.language(this)
        val mixedAvailable = Enhancements.installed(this, Enhancements.Kind.MIXED_SPEECH)
        val standardAvailable = Enhancements.installed(this, Enhancements.Kind.SPEECH)
        val precisionAvailable = Enhancements.installed(this, Enhancements.Kind.PRECISION_ENGLISH)
        val languages = SpeechLanguageMenu.choices(
            standardAvailable, mixedAvailable, precisionAvailable, !UiLanguage.usesChinese(this),
        )
        val terms = VoiceTermsDialog(this, style, prefs, ::render) { phrases().edit(suggestedText = it) }
        val voiceAvailable = standardAvailable || mixedAvailable || precisionAvailable
        val full = InputOptions.fullToolbar(this)
        val help = VoiceOverview(!UiLanguage.usesChinese(this))
        val space = VoiceOptions.spaceAction(this)
        val shortDirect = VoiceOptions.insertOnStop(prefs, true)
        val longDirect = VoiceOptions.insertOnStop(prefs, false)
        val start = prefs.getBoolean("start_on_tap", true)
        val pause = InlineVoice.EndMode.read(prefs).pauseMillis
        val seconds = InlineVoice.longLimitSeconds(prefs)
        val languageName = languages.firstOrNull { it.id == language }?.name ?: t("选择语言", "Choose language")
        val compatible = prefs.getBoolean(VoiceOptions.COMPATIBLE_MICROPHONE, false)
        val off = t("关闭", "Off")
        val checkSound = prefs.getBoolean(VoiceOptions.CHECK_SHORT_SOUND, true)
        val shortMode = help.shortInsert(shortDirect, checkSound)
        val review = t("短句", "Short") + " · " + shortMode + "\n" +
            t("长段", "Long") + " · " + help.insert(longDirect)
        fun languageRow(box: LinearLayout) {
            if (languages.size > 1) {
                controls.menu(box, t("听写语言", "Speech language"), R.drawable.su_languages,
                    languageName, ::chooseSpeechLanguage)
            } else if (voiceAvailable) {
                description(box, t("听写语言", "Speech language") + " · " + languageName)
            }
        }
        val selected = voicePanels[full]
        val options = if (selected == null) {
            val card = section(t("离线语音", "Offline dictation"))
            if (voiceAvailable) {
                languageRow(card)
                val shortHint = if (space == VoiceOptions.SpaceAction.OFF) t("长按空格已关闭", "Spacebar dictation is off")
                    else t("长按空格", "Hold space") + " · " + shortMode
                description(card, shortHint + "\n" + t("点麦克风", "Tap mic") + " · " + help.insert(longDirect))
            } else {
                description(card, t("先添加一个语音包，就能在手机上离线听写。", "Add a speech pack to dictate offline."))
                action(card, t("获取离线语音包", "Get an offline dictation pack"), true) { open(Page.PACKS) }
            }
            toggle(card, t("合并拼读的字母", "Join spelled letters"), prefs.getBoolean(VoiceOptions.JOIN_LETTERS, true)) {
                prefs.edit().putBoolean(VoiceOptions.JOIN_LETTERS, it).apply()
            }
            description(card, if (language == VoiceEngine.X_ASR)
                t("A P I 合成 API。点「整理」可核对拼写和大小写，建议由你确认。",
                    "A P I becomes API. Tap Format to review spelling and capitalization. You choose what to change.")
            else t("A P I 合成 API。点「整理」可核对大小写，也可以换回原文。", "A P I becomes API. Tap Format to review capitalization or restore the original."))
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
                action(card, if (ready) t("试用语音", "Try dictation") else t("设置键盘后试用", "Set up the keyboard to try dictation"), true) {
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
            section(t("听写设置", "Dictation settings"))
        } else null
        fun topic(group: Group, summary: String, content: (LinearLayout) -> Unit) {
            if (options != null) {
                val hint = when (group) {
                    Group.INSERTION -> t("短句和长段可以分别设置", "Set short and long speech separately")
                    Group.RECORDING -> help.finish(pause) + " · " + help.limit(seconds)
                    Group.RECOGNITION -> summary
                    else -> if (full) summary else ""
                }
                settingsRow(options, group, hint)
            } else if (selected?.name == group.name) {
                val card = detailCard(group)
                if (feedback.isNotBlank()) description(card, feedback)
                content(card)
            }
        }

        topic(Group.INSERTION, review) { insertion ->
            description(insertion, t("开启后，点听写稿就能在键盘里修改。点「插入」写到当前光标处。关闭后，通常会直接写入。",
                "When on, edit the draft on the keyboard and tap Insert at the cursor. When off, dictation usually goes straight into the field."))
            toggle(insertion, t("短句写入前确认", "Confirm short dictation"), !shortDirect) {
                VoiceOptions.setInsertOnStop(prefs, true, !it)
                render()
            }
            toggle(insertion, t("检查短句中的杂音", "Check short clips for noise"), checkSound) {
                prefs.edit().putBoolean(VoiceOptions.CHECK_SHORT_SOUND, it).apply()
            }
            description(insertion, t("在手机上检查轻声和杂音。即使短句设为直接写入，判断为杂音时，仍会先显示草稿让你确认。",
                "Checks soft speech and noise on this phone. If the sound is unclear, review the draft first, even with direct insertion on."))
            toggle(insertion, t("长段写入前确认", "Confirm long dictation"), !longDirect) {
                VoiceOptions.setInsertOnStop(prefs, false, !it)
                render()
            }
        }

        topic(Group.SHORT, if (space == VoiceOptions.SpaceAction.OFF) off else help.limit(VoiceOptions.shortSeconds(prefs)) + " · " + t("按住", "Hold") + " " + VoiceOptions.holdDelay(this) + " ms") { short ->
            val spaceActions = VoiceOptions.SpaceAction.values()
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
                option(short, t("要按多久", "How long to hold"), holdTimes.map { "$it ms" },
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
        }

        topic(Group.RECORDING, if (prefs.getBoolean(InlineVoice.KEEP_WHEN_HIDDEN, true)) t("收起键盘也能继续", "Keeps going with the keyboard hidden") else t("只在键盘打开时听写", "Dictate with the keyboard open")) { controls ->
            val limits = listOf(0, InlineVoice.SEGMENT_SECONDS, InlineVoice.CONTINUOUS_SECONDS)
            option(controls, t("最长录音", "Recording limit"),
                limits.map { if (it == 0) t("不限时", "No limit") else t("$it 秒", "$it seconds") },
                limits.indexOf(InlineVoice.longLimitSeconds(prefs))) { index ->
                prefs.edit().putInt(InlineVoice.LONG_LIMIT_SECONDS, limits[index]).apply()
                render()
            }
            pauseSetting(controls, prefs)
            val keepWhenHidden = prefs.getBoolean(InlineVoice.KEEP_WHEN_HIDDEN, true)
            toggle(controls, t("收起键盘后继续听写", "Keep dictating when the keyboard closes"), keepWhenHidden) {
                prefs.edit().putBoolean(InlineVoice.KEEP_WHEN_HIDDEN, it).apply()
                render()
            }
            if (keepWhenHidden) {
                description(controls, t("通过通知暂停、继续或完成。输入框离开后，回到原应用打开键盘，确认位置再插入原稿。",
                    "Pause, resume, or finish from the notification. Open the keyboard in the original app and choose where to insert the draft."))
                val notifications = getSystemService(android.app.NotificationManager::class.java)
                if (notifications?.areNotificationsEnabled() == false) {
                    action(controls, t("允许听写通知", "Allow dictation notifications")) {
                        startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName))
                    }
                }
            }
            toggle(controls, t("点语音键立即录音", "Record as soon as voice opens"), start) {
                prefs.edit().putBoolean("start_on_tap", it).apply()
                render()
            }
        }

        topic(Group.RECOGNITION, if (!voiceAvailable) t("还没有语音包", "No speech pack") else languageName + if (compatible) t(" · 兼容收音", " · Compatible microphone") else "") { recognition ->
            languageRow(recognition)
            toggle(recognition, t("兼容收音", "Compatible microphone"), compatible) {
                prefs.edit().putBoolean(VoiceOptions.COMPATIBLE_MICROPHONE, it).apply()
                render()
            }

            description(recognition, t("说话时总提示没听清？打开兼容收音，再试同一句。", "If speech isn’t detected, try the same sentence with Compatible microphone on."))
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
                description(recognition, t("打开键盘时可提前加载听写模型。显示普通话原稿后可准备复听模型，点「整理」才复听。",
                    "The keyboard can prepare the dictation model ahead of time. It can also prepare the Mandarin review model after showing the draft. Review starts when you tap Format."))
            }
            if (language == "auto" && standardAvailable) {
                toggle(recognition, t("混说二次识别", "Retry mixed speech"), prefs.getBoolean(VoiceOptions.MIXED_RECOVERY, false)) {
                    prefs.edit().putBoolean(VoiceOptions.MIXED_RECOVERY, it).apply()
                }
                description(recognition, t("非连续听写混入其他文字时尝试再识别一次。偶尔会多等几秒。",
                    "Retries once when another script appears in a single recording. Some clips may take a few extra seconds."))
            }
            if (full && voiceAvailable) description(recognition, VoiceOptions.recognizerName(language) + " · " + t("离线可用", "Available offline"))
            if (full && !PrivacyControls.enabled && prefs.contains("last_response_ms")) {
                val timing = buildList {
                    add(t("停止到结果 ${prefs.getLong("last_response_ms", 0)} ms", "Result after ${prefs.getLong("last_response_ms", 0)} ms"))
                    if (prefs.contains("last_first_ms") && prefs.getLong("last_first_ms", -1) >= 0) {
                        add(t("首段 ${prefs.getLong("last_first_ms", 0)} ms", "First segment ${prefs.getLong("last_first_ms", 0)} ms"))
                    }
                    if (prefs.contains("last_insert_ms")) add(t("到插入 ${prefs.getLong("last_insert_ms", 0)} ms", "Inserted after ${prefs.getLong("last_insert_ms", 0)} ms"))
                }
                description(recognition, timing.joinToString(" · "))
            }
        }

        topic(Group.TERMS, help.terms(terms.count)) { common ->
            description(common, t("你说的是「小宇」，听写却总写成「小雨」？把两种写法填好，点「试试效果」先看一眼。", "If you see Sara instead of Sarah, enter both spellings and tap Try it first."))
            action(common, t("添加听错的词", "Add a misheard word")) { terms.showEditor() }
            val count = terms.count
            if (count > 0) action(common, t("已保存的词（$count）", "Saved words ($count)")) { terms.showList() }
            if (terms.hasSuggestions) action(common, t("从最近的改词建议里选", "Choose from recent suggestions")) { terms.showSuggestions() }
            description(common, t("同一个名字有几种听错的写法？每行写一种。下次听写后点「整理」才会修改，想撤回时可以恢复原稿。",
                "For one name with several misheard spellings, use one line per spelling. Tap Format after dictating. You can restore the original."))
            action(common, t("从文件一次加多个词", "Add words from a file")) {
                guide(t("从文件添加", "Add from a file")) { box, go ->
                    description(box, t("在纯文本文件里每行写一组，比如「小雨=小宇」。同一写法只保留一份，共可存 50 种。", "Use a text file with one pair per line, like Sara=Sarah. Existing spellings stay. Save up to 50 in total."))
                    go(t("选取文本文件", "Choose a text file"), true) { termsImport.launch(arrayOf("text/*", "application/octet-stream")) }
                }
            }

            toggle(common, t("参考输入框里的前文", "Use nearby text for context"), prefs.getBoolean("context", true)) {
                prefs.edit().putBoolean("context", it).apply()
            }
            description(common, t("只参考光标前最多 96 个字来推荐写法。听写和整理都在手机上完成。", "Uses up to 96 characters before the cursor for suggestions. Recognition and formatting happen on your phone."))
            description(common, t("例如存了「星河ProMax」要写成「星禾ProMax」。听成「星河 pro max」时，到「改词建议」里选。你确认后才会改。",
                "Save 星河ProMax as 星禾ProMax. If you get 星河 pro max, check Word suggestions. Only the change you choose is applied."))
            val remembered = prefs.getStringSet("accepted_term_corrections", emptySet()).orEmpty()
            if (remembered.isNotEmpty()) {
                action(common, t("清除旧版的改词记录（${remembered.size} 条）", "Clear legacy term records (${remembered.size})")) {
                    AlertDialog.Builder(this)
                        .setTitle(t("清除改词记录？", "Clear remembered term suggestions?"))
                        .setNegativeButton(t("取消", "Cancel"), null)
                        .setPositiveButton(t("清除", "Clear")) { _, _ ->
                            prefs.edit().remove("accepted_term_corrections").apply()
                            render()
                        }
                        .show()
                }
            }
        }

        topic(Group.OUTPUT, help.output(prefs.getBoolean(InlineVoice.MIXED_SPACING, true), prefs.getBoolean(InlineVoice.NORMALIZE_NUMBERS, false), prefs.getBoolean(VoiceOptions.MANDARIN_CONTEXT_REVIEW, true))) { output ->
            description(output, t("开启自动间距后，听写会去掉中文标点旁多余的单个空格。点「整理」再处理改口、重复和中英文排版，随时可以恢复原稿。",
                "Auto spacing removes stray spaces next to Chinese punctuation. Tap Format for restarts, repetitions, and spacing between languages. You can restore the original."))
            toggle(output, t("自动调整中英文间距", "Automatic spacing for Chinese and English"), prefs.getBoolean(InlineVoice.MIXED_SPACING, true)) {
                prefs.edit().putBoolean(InlineVoice.MIXED_SPACING, it).apply()
            }
            toggle(output, t("数字与时间用数字显示", "Use digits for numbers and times"), prefs.getBoolean(InlineVoice.NORMALIZE_NUMBERS, false)) {
                prefs.edit().putBoolean(InlineVoice.NORMALIZE_NUMBERS, it).apply()
            }
            description(output, t("点「整理」时，明确的时间和金额可以写成「15:30」和「2300 元」。", "When you tap Format, clear times and amounts can appear as 15:30 and 2,300 yuan."))
            toggle(output, t("整理时建议中文改字", "Suggest Mandarin wording edits"), prefs.getBoolean(VoiceOptions.MANDARIN_CONTEXT_REVIEW, true)) {
                prefs.edit().putBoolean(VoiceOptions.MANDARIN_CONTEXT_REVIEW, it).apply()
            }
            description(output, t("安装「普通话语境核对」和「中英混说增强」后，点「整理」可检查普通话原稿中的同音字。你确认后才会改字。", "With Mandarin context review and Enhanced Chinese and English installed, Format can check Mandarin drafts for sound-alike characters. Changes require your confirmation."))
        }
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
        val modes = listOf(InlineVoice.EndMode.MANUAL, InlineVoice.EndMode.SHORT, InlineVoice.EndMode.BALANCED, InlineVoice.EndMode.LONG)
        val choices = listOf(
            t("手动结束", "Finish manually"),
            t("停顿 0.9 秒后结束", "After 0.9 s of silence"),
            t("停顿 1.7 秒后结束", "After 1.7 s of silence"),
            t("停顿 3 秒后结束", "After 3 s of silence"),
        )
        option(parent, t("何时结束", "When to finish"), choices, modes.indexOf(InlineVoice.EndMode.read(prefs))) { index ->
            modes[index].save(prefs)
            render()
        }
        if (InlineVoice.EndMode.read(prefs) == InlineVoice.EndMode.MANUAL) description(parent, t("手动结束时，思考停顿会继续收音。点「暂停录音」可以歇一下，点「完成识别」开始转写。",
            "Manual mode keeps recording through silence. Tap Pause for a break, or Transcribe to finish."))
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
        val full = InputOptions.fullToolbar(this)
        val target = syncPanels[full]
        if (!ExchangeAccess.enabled(packageName) && !ExchangeAccess.localOnly(target)) {
            val note = if (target == null) section(t("测试机已隔离", "Isolated test device"))
                else detailCard(Group.valueOf(target.name))
            description(note, t("这台手机不会通过 Google Drive 或 USB 同步电脑词频。可以在本机管理词典和备份。",
                "This build keeps learning separate from your computer. Drive and USB sync are off. You can still manage local words and backups."))
            if (target == null) {
                val options = section(t("本机数据", "On this device"))
                settingsRow(options, Group.DICTIONARY)
                settingsRow(options, Group.BACKUP)
                settingsRow(options, Group.HISTORY)
            }
            return
        }
        val help = SyncOverview(!UiLanguage.usesChinese(this))
        val bound = LearningSync.connected(this)
        val hasDrive = bound || (ExchangeAccess.enabled(packageName) && runCatching { packageManager.getApplicationInfo("com.google.android.apps.docs", 0) }.isSuccess)
        val folder = LearningSync.usbFolderName(this)
        val automatic = LearningSync.usbAutomatic(this)
        val paused = PrivacyControls.enabled
        val canSync = !busy && !paused
        val rule = LearningSync.strategy(this).name
        val cloud = help.drive(bound, hasDrive, paused)
        val cable = help.usb(folder != null, automatic, paused)
        val selected = syncPanels[full]
        val report = if (busy) t("正在处理，请稍等…", "Working…") else if (paused) "" else feedback
        val primary = SyncHome.primary(bound, folder != null, hasDrive)
        val options = if (selected == null) {
            val overview = section(t("同步常用词", "Sync word choices"))
            val summary = when (primary) {
                SyncHome.DRIVE -> "Google Drive · $cloud"
                SyncHome.USB -> "USB · $cable"
                SyncHome.CONNECT_DRIVE -> t("连接 Google Drive 后，手机和电脑会自动同步选词记录。", "Connect Google Drive to sync your word choices automatically.")
                SyncHome.CONNECT_USB -> t("用数据线和电脑交换选词记录，也可以安装 Google Drive 后无线同步。", "Transfer word choices by cable, or install Google Drive for wireless sync.")
            }
            description(overview, summary)
            if (paused && !bound && folder == null) description(overview, t("隐私模式已暂停同步。", "Sync is paused in private mode."))
            val recent = if (report.isNotBlank() || paused || (!bound && folder == null)) report else LearningSync.lastResult(this)
            if (recent.isNotBlank()) description(overview, recent).apply {
                maxLines = 3
                ellipsize = android.text.TextUtils.TruncateAt.END
                accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            }
            val caption = when (primary) {
                SyncHome.CONNECT_DRIVE -> t("连接 Google Drive", "Connect Google Drive")
                SyncHome.CONNECT_USB -> t("设置 USB 同步", "Set up USB sync")
                else -> if (busy) t("正在同步…", "Syncing…") else t("立即同步", "Sync now")
            }
            action(overview, caption, true) {
                if (busy || PrivacyControls.enabled) return@action
                when (primary) {
                    SyncHome.DRIVE -> transfer { LearningSync.drive(this) }
                    SyncHome.USB -> transfer { LearningSync.usb(this) }
                    SyncHome.CONNECT_DRIVE -> open(Page.SYNC, Group.DRIVE)
                    SyncHome.CONNECT_USB -> open(Page.SYNC, Group.USB)
                }
            }.isEnabled = canSync
            section(t("管理", "Manage"))
        } else null

        fun topic(area: SyncPanels.Area, summary: String, content: (LinearLayout) -> Unit) {
            val group = Group.valueOf(area.name)
            if (options != null) {
                if (!primary.showRow(area, full)) return
                val hint = if (full || area == SyncPanels.Area.MERGE) summary else ""
                settingsRow(options, group, hint)
            } else if (selected == area) {
                val card = detailCard(group)
                if (report.isNotBlank()) description(card, report).accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
                if (area == SyncPanels.Area.DRIVE || area == SyncPanels.Area.USB || area == SyncPanels.Area.MERGE) {
                    description(card, summary)
                }
                content(card)
            }
        }
        for (area in syncPanels.order(full, bound, folder != null)) when (area) {
            SyncPanels.Area.DRIVE -> topic(area, cloud) { card ->
                if (bound) {
                    action(card, t("立即同步", "Sync now"), true) { transfer { LearningSync.drive(this) } }.isEnabled = canSync
                    action(card, t("断开 Drive", "Disconnect Drive")) {
                        AlertDialog.Builder(this).setTitle(t("断开 Drive？", "Disconnect Drive?"))
                            .setMessage(t("这台手机将停止自动同步。云端文件会保留。", "Automatic Drive sync will stop on this phone. Your files will stay in Drive."))
                            .setNegativeButton(t("取消", "Cancel"), null)
                            .setPositiveButton(t("断开", "Disconnect")) { _, _ -> transfer { LearningSync.disconnectDrive(this) } }.show()
                    }.isEnabled = !busy
                } else {
                    if (!hasDrive) description(card, t("请先安装并登录 Google Drive，再回来连接。也可以直接用 USB。", "Install Google Drive and sign in first, or use USB."))
                    description(card, t("在电脑上准备好同步文件。然后在手机的文件选择器里打开 Google Drive，到同一个文件夹，长按多选以下四份文件。",
                        "Prepare the sync files on your computer. Open Google Drive in the file picker, go to the same folder and press and hold to select all four files."))
                    val files = LearningSync.Dictionary.entries
                    description(card, (files.map { it.inbound } + files.map { it.outbound }).joinToString("\n"))
                    if (hasDrive) action(card, t("选择四份文件并连接", "Choose four files and connect"), true) {
                        drivePicker.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "*/*"
                            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                        })
                    }.isEnabled = canSync
                    else action(card, t("改用 USB", "Use USB instead")) { open(Page.SYNC, Group.USB) }
                }
            }
            SyncPanels.Area.USB -> topic(area, cable) { card ->
                if (folder == null) {
                    val folderName = if (packageName.endsWith(".qa")) "SuishenInputExchangeQA" else "SuishenInputExchange"
                    description(card, t("用数据线连接电脑，选择「文件传输」。在 Windows 开启词频同步，或把电脑的两份文件放到「下载/$folderName」。",
                        "Connect by USB and select File transfer. Enable learning sync on Windows or put both computer files in Download/$folderName."))
                    description(card, LearningSync.Dictionary.entries.joinToString("\n") { it.inbound })
                    description(card, if (automatic) t("选择文件夹后，手机会定时检查。", "The phone will check periodically once you choose the folder.")
                        else t("选择文件夹后，点「立即同步」手动更新。", "After choosing the folder, tap Sync now to update manually."))
                    action(card, t("选择文件夹", "Choose folder"), true, ::chooseUsbFolder).isEnabled = canSync
                } else {
                    description(card, t("当前文件夹", "Selected folder") + "\n" + folder)
                    action(card, t("立即同步", "Sync now"), true) { transfer { LearningSync.usb(this) } }.isEnabled = canSync
                    toggle(card, t("自动检查这个文件夹", "Check this folder automatically"), automatic) {
                        LearningSync.setUsbAutomatic(this, it)
                        render()
                    }
                    if (automatic) description(card, t("打字时会推迟检查。手机只检查这个文件夹，仍要用 USB 和电脑交换文件。",
                        "Checks wait while you type. This only checks the folder. Use USB to transfer files to and from the computer."))
                    action(card, t("更换文件夹", "Change folder"), block = ::chooseUsbFolder).isEnabled = canSync
                }
            }
            SyncPanels.Area.DICTIONARY -> topic(area, t("查拼法、给名字加简写，或保存整句回复。", "Look up spellings, add shortcuts or save full replies.")) { card ->
                settingGrid(card, dictionarySettings())
            }
            SyncPanels.Area.BACKUP -> topic(area, t("把学过的词、常用语和听写改词保存到一个文件。", "Save learned words, phrases and dictation fixes in one file.")) { card ->
                description(card, t("备份包含个人内容，请存到只有自己能打开的位置。恢复前会再请你确认。", "Keep this private file somewhere only you can access. You’ll be asked before restoring it."))
                action(card, t("保存备份", "Save a backup"), true) {
                    backupExport.launch(t("陈林君输入法-词频备份.zip", "Chen-Linjun-Input-learning.zip"))
                }.isEnabled = canSync
                action(card, t("从 ZIP 文件恢复", "Restore from ZIP")) {
                    backupImport.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
                }.isEnabled = canSync
                if (paused) description(card, t("退出隐私模式后可以备份或恢复。", "Leave private mode to back up or restore."))
            }
            SyncPanels.Area.HISTORY -> topic(area, t("上次同步的结果、最近 7 天学的新词。", "Check recent syncs and words learned in the last 7 days.")) { card ->
                val latest = if (paused) "" else LearningSync.lastResult(this)
                if (latest.isNotBlank() && latest != report) description(card, latest)
                action(card, t("查看同步记录", "View sync history")) { exchangeHistory() }.isEnabled = canSync
                action(card, t("最近 7 天新学词", "Words learned in the past 7 days")) { showLearned() }.isEnabled = canSync
                if (paused) description(card, t("隐私模式下不显示记录。", "History is hidden in private mode."))
            }
            SyncPanels.Area.MERGE -> topic(area, help.rule(rule)) { card ->
                description(card, help.explain(rule))
                action(card, t("更改合并方式", "Change merge rule")) { mergeRule() }.isEnabled = !busy
            }
        }
        if (options != null && !full) {
            val extra = SyncPanels.Area.entries.filter { !primary.showRow(it, false) && !primary.isSetupLink(it) }
            if (extra.isNotEmpty()) action(options, t("其他同步设置", "More sync settings")) {
                AlertDialog.Builder(this).setTitle(t("其他同步设置", "More sync settings"))
                    .setItems(extra.map { groupName(Group.valueOf(it.name)) }.toTypedArray()) { _, index ->
                        open(Page.SYNC, Group.valueOf(extra[index].name))
                    }.setNegativeButton(t("取消", "Cancel"), null).show()
            }
        }
    }

    private fun mergeRule() {
        val modes = LearningSync.Strategy.entries
        val help = SyncOverview(!UiLanguage.usesChinese(this))
        AlertDialog.Builder(this).setTitle(t("两边记录不同时", "When records differ"))
            .setSingleChoiceItems(modes.map { help.rule(it.name) }.toTypedArray(), LearningSync.strategy(this).ordinal) { dialog, index ->
                LearningSync.setStrategy(this, modes[index])
                dialog.dismiss()
                render()
            }.setNeutralButton(t("说明", "Details")) { _, _ ->
                showEngineHelp(t("怎么选？", "Which rule should I use?"),
                    modes.joinToString("\n\n") { help.rule(it.name) + "\n" + help.explain(it.name) })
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
        controls.toggle(parent, text, checked, update)
    }

    companion object {
        const val CLIPBOARD_SETTINGS = "open_clipboard_settings"
        const val PHRASE_SETTINGS = "open_my_phrases"
        const val ENHANCEMENT_SETTINGS = "open_enhancement_settings"
        private val TEST_FIELD = View.generateViewId()
        private val RETRY_BUTTON = View.generateViewId()
        private val SWITCH_BUTTON = View.generateViewId()
    }
}
