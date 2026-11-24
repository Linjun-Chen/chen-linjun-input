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
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputFilter
import android.text.InputType
import android.view.View
import android.view.WindowManager
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.osfans.trime.BuildConfig
import com.osfans.trime.daemon.RimeDaemon
import com.osfans.trime.data.prefs.AppPrefs
import com.osfans.trime.ime.core.TrimeInputMethodService
import com.osfans.trime.ui.main.MainActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import local.rime.ui.UiStyle

class UnifiedSettingsActivity : ComponentActivity() {
    private enum class Page(val label: String) { KEYBOARD("键盘"), VOICE("语音"), SYNC("词频") }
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
        if (page != Page.KEYBOARD && ::body.isInitialized) render()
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
        if (target == page) return
        rememberDraft()
        pickerPending = false
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(window.decorView.windowToken, 0)
        page = target
        feedback = ""
        render()
    }

    private fun render() {
        style = UiStyle(this)
        body = style.activityPage(this)
        body.isFocusableInTouchMode = true
        body.requestFocus()
        keyboardState = null
        setupButton = null
        heading(body, "随身输入", 31)
        style.add(body, style.label("拼音、离线语音和词频同步", 14, style.muted, false), 3)

        val tabs = LinearLayout(this)
        tabs.setPadding(style.dp(4), style.dp(4), style.dp(4), style.dp(4))
        tabs.background = style.fill(style.surface, 18)
        Page.entries.forEachIndexed { index, item ->
            val button = style.button(item.label, item == page) { open(item) }
            button.isSelected = item == page
            tabs.addView(button, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply {
                if (index > 0) marginStart = style.dp(4)
            })
        }
        style.add(body, tabs, 14)
        when (page) {
            Page.KEYBOARD -> keyboardPage()
            Page.VOICE -> voicePage()
            Page.SYNC -> syncPage()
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
        description(card, "「123」打数字和符号。「中/英」切换中文和英文直输。")
        action(card, "重试准备词库") { prepareKeyboard() }.id = RETRY_BUTTON
        val settings = section("外观与反馈")
        description(settings, "键盘配色跟随系统。")
        val prefs = AppPrefs.defaultInstance()
        val vibrate = prefs.keyboard.vibrateOnKeyPress
        val sound = prefs.keyboard.soundOnKeyPress
        toggle(settings, "按键振动", vibrate.getValue()) { vibrate.setValue(it) }
        toggle(settings, "按键音", sound.getValue()) { sound.setValue(it) }
        action(settings, "切换键盘") { enableKeyboard() }.id = SWITCH_BUTTON
        refreshKeyboardStatus()
        val advanced = section("高级")
        action(advanced, "键盘布局与方案") { startActivity(Intent(this, MainActivity::class.java)) }
        val version = section("版本与更新")
        description(version, "当前版本 ${BuildConfig.VERSION_NAME}")
        description(version, "下载同一签名的新版安装包，打开后点「更新」，可保留现有设置和学习词频。")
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
            action(card, "打开试打框", true) {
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
        val terms = DictationEditor.parseTerms(prefs.getString("terms", "") ?: "")
        action(context, if (terms.isEmpty()) "编辑自定义术语" else "编辑自定义术语（${terms.size} 条）") {
            editVoiceTerms(prefs)
        }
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

    private fun editVoiceTerms(prefs: SharedPreferences) {
        val editor = EditText(this).apply {
            setText(prefs.getString("terms", ""))
            hint = "小狼嚎=小狼毫\ngogle drive=Google Drive"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            minLines = 3
            maxLines = 7
            filters = arrayOf(InputFilter.LengthFilter(5000))
        }
        val content = style.column().apply {
            setPadding(style.dp(24), style.dp(8), style.dp(24), 0)
            val help = style.label("每行输入「识别写法=正确写法」。整理稿会采用你保存的写法。", 14, style.muted, false)
            style.add(this, help, 0)
            style.add(this, editor, 6)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("自定义语音术语")
            .setView(content)
            .setNegativeButton("取消", null)
            .setPositiveButton("保存", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val rules = editor.text.toString()
                try {
                    DictationEditor.parseTerms(rules)
                } catch (badRule: IllegalArgumentException) {
                    editor.error = badRule.message
                    return@setOnClickListener
                }
                prefs.edit().putString("terms", rules).apply()
                dialog.dismiss()
                render()
            }
        }
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        dialog.show()
    }

    private fun syncPage() {
        val card = section("USB 词频交换")
        description(card, "把电脑词频复制到手机的「下载/RimeExchange」，再选该文件夹。手机会合并并导出中英文词频。")
        action(card, "选择交换文件夹", true) { usbFolder.launch(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)) }.isEnabled = !busy

        val report = if (busy) "正在检查并合并词频…" else feedback.ifEmpty { LearningSync.lastResult(this) }
        if (report.isNotBlank()) {
            val status = description(section("最近操作"), report)
            status.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }

        val cloud = section("Google Drive")
        val bound = LearningSync.connected(this)
        val hasDrive = runCatching { packageManager.getApplicationInfo("com.google.android.apps.docs", 0) }.isSuccess
        description(cloud, when {
            bound -> "已连接。安卓会在有网络时每小时安排一次同步。"
            hasDrive -> "登录 Drive 后，选择同一交换目录的四份快照，即可开启自动同步。"
            else -> "这台手机未安装 Google Drive，可直接使用上面的 USB 交换。"
        })
        if (bound || hasDrive) action(cloud, if (bound) "立即同步" else "连接四份 Drive 快照", true) {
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
