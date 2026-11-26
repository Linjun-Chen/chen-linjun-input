// SPDX-License-Identifier: MIT
package com.osfans.trime.unified

import android.content.Intent
import android.os.Build
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.LinearLayout.LayoutParams
import android.widget.ScrollView
import android.widget.Toast
import com.osfans.trime.data.theme.ThemeScope
import com.osfans.trime.ime.core.TrimeInputMethodService
import com.osfans.trime.ime.keyboard.CommonKeyboardActionListener
import com.osfans.trime.ime.keyboard.KeyboardWindow
import com.osfans.trime.ime.window.BoardWindow
import com.osfans.trime.ime.window.BoardWindowManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import local.rime.ui.UiStyle
import org.kodein.di.DI
import org.kodein.di.instance

class KeyboardToolsWindow(di: DI) : BoardWindow.BarBoardWindow(di) {
    private val service: TrimeInputMethodService by instance()
    private fun t(zh: String, en: String) = UiLanguage.text(service, zh, en)
    private val windows: BoardWindowManager by instance()
    private val scope: ThemeScope by instance()
    private val actions: CommonKeyboardActionListener by instance()
    override val title = t("键盘工具", "Keyboard tools")

    private var body: LinearLayout? = null
    private var page = Page.COMMON
    private enum class Page { COMMON, MORE, MODES, GIFS }

    override fun onCreateView(): View = ScrollView(context).apply {
        clipToPadding = false
        body = UiStyle(context).column().apply {
            val style = UiStyle(context)
            setPadding(style.dp(12), style.dp(8), style.dp(12), style.dp(12))
        }.also { addView(it) }
    }

    private fun showTools(target: Page = Page.COMMON) {
        val content = body ?: return
        page = target
        val style = UiStyle(context)
        content.removeAllViews()
        content.setBackgroundColor(style.page)
        fun row(vararg items: Pair<String, () -> Unit>) {
            val line = LinearLayout(context)
            items.forEachIndexed { index, (label, action) ->
                val button = style.button(label, false) { action() }.apply {
                    setPadding(style.dp(4), style.dp(6), style.dp(4), style.dp(6))
                    background = style.ripple(style.surface, 12)
                }
                line.addView(button, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (index > 0) marginStart = style.dp(8)
                })
            }
            style.add(content, line, 6)
        }
        when (target) {
            Page.COMMON -> {
                row(t("数字与符号", "Numbers & symbols") to { runTool("unified_symbols") },
                    t("剪贴板", "Clipboard") to { runTool("clipboard_window") },
                    t("编辑文字", "Edit text") to { runTool("Keyboard_editor") })
                row(t("表情", "Emoji") to { runTool("liquid_keyboard_emoji") },
                    t("输入模式", "Input mode") to { showTools(Page.MODES) },
                    t("设置", "Settings") to {
                        service.requestHideSelf(0)
                        runTool("Settings")
                    })
                row(t("更多工具", "More tools") to { showTools(Page.MORE) })
            }
            Page.MODES -> {
                row(t("返回工具", "Back to tools") to { showTools() })
                row(t("中文拼音", "Chinese Pinyin") to { selectMode(false) },
                    t("英文联想", "English suggestions") to { selectMode(true) })
            }
            Page.MORE -> {
                row(t("返回工具", "Back to tools") to { showTools() })
                val gifs = t("本地 GIF", "Saved GIFs") to { showGifs() }
                if (Build.VERSION.SDK_INT >= 28) row(gifs, t("离线翻译", "Offline translation") to {
                    windows.attachWindow(KeyboardWindow)
                    service.requestHideSelf(0)
                    context.startActivity(Intent(context, TranslationActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }) else row(gifs)
            }
            Page.GIFS -> showGifs()
        }
    }

    private fun showGifs() {
        val content = body ?: return
        page = Page.GIFS
        val style = UiStyle(context)
        val files = GifShelf.entries(context)
        content.removeAllViews()
        style.add(content, style.button(t("返回更多工具", "Back to more tools"), false) { showTools(Page.MORE) }, 0)
        val editor = service.currentInputEditorInfo
        if (!GifShelf.accepts(editor) || files.isEmpty()) {
            val message = if (files.isEmpty()) t("在随身输入的高级设置添加本地 GIF。", "Add GIFs under Advanced in Suishen Input.")
                else t("当前输入框无法接收 GIF。", "This field cannot receive GIFs.")
            style.add(content, style.label(message, 14, style.muted, false), 8)
            return
        }
        for ((rowNumber, group) in files.chunked(4).withIndex()) {
            val row = LinearLayout(context)
            group.forEachIndexed { index, file ->
                val preview = ImageButton(context).apply {
                    contentDescription = t("发送 GIF ${rowNumber * 4 + index + 1}", "Insert GIF ${rowNumber * 4 + index + 1}")
                    scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                    setImageBitmap(GifShelf.thumbnail(file))
                    background = style.fill(style.surface, 10)
                    setOnClickListener {
                        val info = service.currentInputEditorInfo
                        val connection = service.currentInputConnection
                        val inserted = info != null && connection != null &&
                            runCatching { GifShelf.insert(context, info, connection, file) }.getOrDefault(false)
                        if (inserted) windows.attachWindow(KeyboardWindow)
                        else Toast.makeText(context, t("当前输入框未接收 GIF。", "The current field rejected this GIF."), Toast.LENGTH_SHORT).show()
                    }
                }
                row.addView(preview, LayoutParams(style.dp(66), style.dp(52)).apply {
                    if (index > 0) marginStart = style.dp(5)
                })
            }
            style.add(content, row, 6)
        }
    }

    private fun runTool(name: String) {
        windows.attachWindow(KeyboardWindow)
        actions.listener.onAction(scope.theme.resolveAction(name))
    }

    private fun selectMode(english: Boolean) {
        windows.attachWindow(KeyboardWindow)
        service.postRimeJob {
            val available = selectedSchemata()
            val schema = if (english) available.firstOrNull { it.id in ENGLISH_SCHEMATA }
                else available.firstOrNull { it.id == InputOptions.chineseSchema(context) }
                    ?: available.firstOrNull { it.id == "rime_ice" }
            if (schema != null && (selectedSchemaId() == schema.id || selectSchema(schema.id))) {
                setRuntimeOption("ascii_mode", false)
            } else {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, t("此方案未启用，请到键盘设置启用", "Enable this input scheme in Keyboard settings"), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onAttached() = showTools()
    override fun onDetached() = Unit
    override fun refreshColors() = showTools(page)

    private companion object {
        val ENGLISH_SCHEMATA = setOf("wanxiang_english", "melt_eng")
    }
}
