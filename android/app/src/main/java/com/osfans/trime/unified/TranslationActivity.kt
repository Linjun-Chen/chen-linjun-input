// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.os.Build
import android.os.Bundle
import android.os.PersistableBundle
import android.text.InputFilter
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import com.osfans.trime.R
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import io.github.yinvoker.foxlet.ExternalModel
import io.github.yinvoker.foxlet.Foxlet
import io.github.yinvoker.foxlet.LanguagePair
import io.github.yinvoker.foxlet.ModelFiles
import io.github.yinvoker.foxlet.ModelRetention
import io.github.yinvoker.foxlet.Threading
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import local.rime.ui.UiStyle
import org.json.JSONArray

class TranslationActivity : LocalizedActivity() {
    private fun t(zh: String, en: String) = UiLanguage.text(this, zh, en)
    override fun onCreate(savedInstanceState: Bundle?) {
        UiStyle.applyActivityTheme(this)
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT < 28) {
            Toast.makeText(this, t("离线翻译需要 Android 9 或更新系统。", "Offline translation requires Android 9 or newer."), Toast.LENGTH_LONG).show()
            finish()
            return
        }
        val ui = UiStyle(this)
        val content = ui.detailPage(this, t("离线翻译", "Offline translation"))
        if (Enhancements.translationDirectory(this) == null) {
            val start = ui.card(content, t("中文和英文互译", "Chinese and English"))
            ui.add(start, ui.label(t("安装翻译包后，不联网也能翻译。", "Install the translation pack to translate offline."), 15, ui.muted, false), 6)
            ui.add(start, ui.button(t("选择翻译包", "Find the translation pack"), true) {
                startActivity(Enhancements.settings(this))
                finish()
            }, 12)
            return
        }

        val state = TranslationRequest()
        val entry = ui.card(content, "")
        var chinese = true
        val mode = ui.button("", false) {}.apply {
            setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, getDrawable(R.drawable.su_refresh_cw)?.mutate()?.also {
                it.setTint(ui.accent)
            }, null)
            compoundDrawablePadding = ui.dp(8)
            gravity = android.view.Gravity.START or android.view.Gravity.CENTER_VERTICAL
        }
        fun direction() {
            mode.text = if (chinese) t("中文 → 英文", "Chinese → English") else t("英文 → 中文", "English → Chinese")
            mode.contentDescription = if (chinese) {
                t("中文译成英文，点按切换方向", "Chinese to English. Tap to swap languages.")
            } else {
                t("英文译成中文，点按切换方向", "English to Chinese. Tap to swap languages.")
            }
        }
        direction()
        ui.add(entry, mode, 0)
        val input = EditText(this).apply {
            hint = t("输入要翻译的文字", "Enter text to translate")
            textSize = 17f
            setTextColor(ui.ink)
            setHintTextColor(ui.muted)
            isSaveEnabled = false
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            filters = arrayOf(InputFilter.LengthFilter(800))
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 3
            maxLines = 8
            isVerticalScrollBarEnabled = true
            gravity = android.view.Gravity.TOP or android.view.Gravity.START
            setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12))
            background = ui.fill(ui.control, 14)
        }
        fun matchSource() {
            val source = TranslationSource.marker(packageName, chinese)
            input.privateImeOptions = source
            input.imeHintLocales = android.os.LocaleList.forLanguageTags(if (chinese) "zh-Hans" else "en")
            // No restartInput: interrupting a pending pinyin composition can discard letters.
            if (input.hasFocus()) {
                val manager = getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                if (manager?.isActive(input) == true) manager.sendAppPrivateCommand(input, source, null)
            }
        }
        matchSource()
        ui.add(entry, input, 10)
        val counter = ui.label("", 13, ui.muted, false).apply {
            gravity = android.view.Gravity.END
            visibility = View.GONE
        }
        ui.add(entry, counter, 4)
        val action = t("翻译", "Translate")
        val translate = ui.button(action, true) {}
        ui.add(entry, translate, 10)
        val output = ui.card(content, t("译文", "Translation")).apply { visibility = View.GONE }
        val result = ui.label("", 18, ui.ink, false).apply {
            setTextIsSelectable(true)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            isSaveEnabled = false
        }
        val copy = ui.button(t("复制译文", "Copy translation"), false) {
            if (state.canCopy && result.text.isNotBlank()) {
                val clip = ClipData.newPlainText(t("离线译文", "Offline translation"), result.text)
                clip.description.extras = PersistableBundle().apply {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
                getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
                if (Build.VERSION.SDK_INT < 33) {
                    Toast.makeText(this, t("已复制译文。", "Translation copied."), Toast.LENGTH_SHORT).show()
                }
            }
        }.apply { visibility = View.GONE }
        ui.add(output, result, 10)
        ui.add(output, copy, 12)
        fun clearResult() {
            state.invalidate()
            result.text = ""
            output.visibility = View.GONE
            copy.visibility = View.GONE
        }
        mode.setOnClickListener {
            chinese = !chinese
            matchSource()
            direction()
            clearResult()
        }
        input.doAfterTextChanged {
            clearResult()
            val used = it?.length ?: 0
            counter.visibility = if (used >= 600) View.VISIBLE else View.GONE
            counter.text = "$used / 800"
        }
        translate.setOnClickListener {
            val text = input.text.toString().trim()
            if (text.isEmpty()) {
                input.error = t("请先输入原文", "Enter text to translate")
                input.requestFocus()
                return@setOnClickListener
            }
            val pair = if (chinese) LanguagePair("zh-Hans", "en") else LanguagePair("en", "zh-Hans")
            val ticket = state.begin() ?: return@setOnClickListener
            input.clearFocus()
            androidx.core.view.WindowCompat.getInsetsController(window, content).hide(WindowInsetsCompat.Type.ime())
            translate.isEnabled = false
            translate.text = t("正在翻译…", "Translating…")
            output.visibility = View.GONE
            copy.visibility = View.GONE
            result.text = ""
            fun show(message: String, success: Boolean) {
                if (!state.complete(ticket, success)) return
                output.visibility = View.VISIBLE
                copy.visibility = if (success) View.VISIBLE else View.GONE
                result.text = message
                result.post { result.requestRectangleOnScreen(android.graphics.Rect(0, 0, result.width, result.lineHeight * 2)) }
            }
            lifecycleScope.launch {
                try {
                    show(translateText(pair, text), true)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    show(t("暂时无法翻译。检查手机剩余空间和翻译包后重试。", "Couldn’t translate. Check free space and the translation pack, then try again."), false)
                } catch (error: LinkageError) {
                    show(t("这台手机无法加载离线翻译。", "Offline translation couldn’t start on this phone."), false)
                } finally {
                    translate.isEnabled = true
                    translate.text = action
                }
            }
        }
    }

    private suspend fun translateText(pair: LanguagePair, text: String): String = withContext(Dispatchers.IO) {
        val name = "${pair.source}-${pair.target}"
        val directory = checkNotNull(Enhancements.translationDirectory(this@TranslationActivity)).resolve(name)
        val index = assets.open("translate/$name/index.json").bufferedReader().use { JSONArray(it.readText()) }
        val hashes = LinkedHashMap<String, String>()
        for (i in 0 until index.length()) {
            val entry = index.getJSONObject(i)
            val file = entry.getString("name")
            hashes[file] = entry.getString("sha256")
        }
        val foxlet = Foxlet.create(applicationContext) {
            translation {
                threading = Threading.Fixed(2)
                retention = ModelRetention.AfterRequest
            }
        }
        try {
            val model = ExternalModel(pair, ModelFiles.fromDirectory(directory).copy(expectedSha256 = hashes))
            foxlet.translator.translate(text, model).also { check(it.isNotBlank()) }
        } finally {
            withContext(NonCancellable) { foxlet.shutdown() }
        }
    }
}
