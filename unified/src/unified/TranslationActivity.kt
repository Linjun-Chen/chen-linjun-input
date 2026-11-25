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
import androidx.activity.ComponentActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import io.github.yinvoker.foxlet.ExternalModel
import io.github.yinvoker.foxlet.Foxlet
import io.github.yinvoker.foxlet.LanguagePair
import io.github.yinvoker.foxlet.ModelFiles
import io.github.yinvoker.foxlet.ModelRetention
import io.github.yinvoker.foxlet.Threading
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import local.rime.ui.UiStyle
import org.json.JSONArray

class TranslationActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        UiStyle.applySystemTheme(this)
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT < 28) {
            Toast.makeText(this, "离线翻译需要 Android 9 或更新系统。", Toast.LENGTH_LONG).show()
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
        ui.add(content, ui.button("返回", false) { finish() }, 0)
        ui.add(content, ui.label("离线翻译", 25, ui.ink, true), 14)
        ui.add(content, ui.label("简体中文和英文互译。译文可复制到当前应用。", 14, ui.muted, false), 6)
        var chinese = true
        val mode = ui.button("中文 → 英文", false) {}
        mode.setOnClickListener {
            chinese = !chinese
            mode.text = if (chinese) "中文 → 英文" else "英文 → 中文"
        }
        ui.add(content, mode, 10)
        val input = EditText(this).apply {
            hint = "输入原文"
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
        val copy = ui.button("复制译文", false) {
            val clip = ClipData.newPlainText("离线译文", result.text)
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
            getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
            Toast.makeText(this, "已复制译文。", Toast.LENGTH_SHORT).show()
        }.apply { visibility = View.GONE }
        val translate = ui.button("翻译", true) {}
        translate.setOnClickListener {
            val text = input.text.toString().trim()
            if (text.isEmpty()) {
                input.error = "请先输入原文"
                return@setOnClickListener
            }
            input.clearFocus()
            androidx.core.view.WindowCompat.getInsetsController(window, content).hide(WindowInsetsCompat.Type.ime())
            val direction = if (chinese) LanguagePair("zh-Hans", "en") else LanguagePair("en", "zh-Hans")
            translate.isEnabled = false
            mode.isEnabled = false
            copy.visibility = View.GONE
            result.text = "正在进行离线翻译…"
            lifecycleScope.launch {
                try {
                    result.text = translateText(direction, text)
                    copy.visibility = View.VISIBLE
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    result.text = "翻译失败（${error.javaClass.simpleName}）。可检查手机空间后重试。"
                } catch (error: LinkageError) {
                    result.text = "手机无法加载此离线翻译引擎。"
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
        val directory = noBackupFilesDir.resolve("bundled-translation-v1/$name")
        val index = assets.open("translate/$name/index.json").bufferedReader().use { JSONArray(it.readText()) }
        val hashes = LinkedHashMap<String, String>()
        for (i in 0 until index.length()) {
            val entry = index.getJSONObject(i)
            val file = entry.getString("name")
            val size = entry.getLong("size")
            val target = directory.resolve(file)
            hashes[file] = entry.getString("sha256")
            if (target.isFile && target.length() == size) continue
            if (!directory.isDirectory) check(directory.mkdirs())
            val staged = File.createTempFile("model-", ".tmp", directory)
            try {
                val written = assets.open("translate/$name/$file").use { source ->
                    staged.outputStream().use { output -> source.copyTo(output) }
                }
                check(written == size && staged.renameTo(target)) { "Invalid translation asset" }
            } finally {
                staged.delete()
            }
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
