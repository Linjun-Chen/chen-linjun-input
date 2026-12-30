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
import androidx.core.view.ViewCompat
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
        val content = ui.column()
        val edge = ui.dp(16)
        val scroll = android.widget.ScrollView(this).apply {
            addView(content)
            setBackgroundColor(ui.page)
        }
        ViewCompat.setOnApplyWindowInsetsListener(content) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(edge + bars.left, edge + bars.top, edge + bars.right, edge + maxOf(bars.bottom, ime.bottom))
            insets
        }
        ui.add(content, ui.button(t("返回", "Back"), false) { finish() }, 0)
        ui.add(content, ui.label(t("离线翻译", "Offline translation"), 25, ui.ink, true), 14)
        ui.add(content, ui.label(t("简体中文和英文互译。译文可复制到当前应用。", "Translate Simplified Chinese and English. Copy the result to use it in any app."), 14, ui.muted, false), 6)
        if (Enhancements.translationDirectory(this) == null) {
            ui.add(content, ui.label(t("请先安装离线翻译增强包。", "Install the offline translation pack to get started."), 14, ui.muted, false), 8)
            ui.add(content, ui.button(t("安装增强包", "Install enhancement pack"), true) {
                startActivity(Enhancements.settings(this))
                finish()
            }, 10)
            setContentView(scroll)
            return
        }
        var chinese = true
        val mode = ui.button(t("中文 → 英文", "Chinese → English"), false) {}
        mode.setOnClickListener {
            chinese = !chinese
            mode.text = if (chinese) t("中文 → 英文", "Chinese → English") else t("英文 → 中文", "English → Chinese")
        }
        ui.add(content, mode, 10)
        val input = EditText(this).apply {
            hint = t("输入原文", "Enter source text")
            textSize = 17f
            setTextColor(ui.ink)
            setHintTextColor(ui.muted)
            isSaveEnabled = false
            imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            filters = arrayOf(InputFilter.LengthFilter(800))
            minLines = 2
            setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10))
            background = ui.fill(ui.surface, 12)
        }
        ui.add(content, input, 8)
        val result = ui.label("", 18, ui.ink, false).apply {
            setTextIsSelectable(true)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            isSaveEnabled = false
        }
        val copy = ui.button(t("复制译文", "Copy translation"), false) {
            val clip = ClipData.newPlainText("离线译文", result.text)
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
            getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
            Toast.makeText(this, t("已复制译文。", "Translation copied."), Toast.LENGTH_SHORT).show()
        }.apply { visibility = View.GONE }
        val translate = ui.button(t("翻译", "Translate"), true) {}
        translate.setOnClickListener {
            val text = input.text.toString().trim()
            if (text.isEmpty()) {
                input.error = t("请先输入原文", "Enter text to translate")
                return@setOnClickListener
            }
            input.clearFocus()
            androidx.core.view.WindowCompat.getInsetsController(window, content).hide(WindowInsetsCompat.Type.ime())
            val direction = if (chinese) LanguagePair("zh-Hans", "en") else LanguagePair("en", "zh-Hans")
            translate.isEnabled = false
            mode.isEnabled = false
            copy.visibility = View.GONE
            result.text = t("正在进行离线翻译…", "Translating on this device…")
            lifecycleScope.launch {
                try {
                    result.text = translateText(direction, text)
                    copy.visibility = View.VISIBLE
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    result.text = t("翻译失败（${error.javaClass.simpleName}）。可检查手机空间后重试。", "Translation failed (${error.javaClass.simpleName}). Check available storage and try again.")
                } catch (error: LinkageError) {
                    result.text = t("手机无法加载此离线翻译引擎。", "The phone could not load the offline translation engine.")
                } finally {
                    translate.isEnabled = true
                    mode.isEnabled = true
                }
            }
        }
        ui.add(content, translate, 10)
        ui.add(content, result, 14)
        ui.add(content, copy, 8)
        content.isFocusableInTouchMode = true
        setContentView(scroll)
        content.requestFocus()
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
