// SPDX-License-Identifier: MIT
package com.osfans.trime.unified

import android.view.View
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
    private val windows: BoardWindowManager by instance()
    private val scope: ThemeScope by instance()
    private val actions: CommonKeyboardActionListener by instance()
    override val title = "键盘工具"

    override fun onCreateView(): View {
        val style = UiStyle(context)
        val content = style.column().apply {
            val edge = style.dp(12)
            setPadding(edge, style.dp(8), edge, edge)
        }
        fun row(vararg items: Pair<String, () -> Unit>) {
            val line = LinearLayout(context)
            items.forEachIndexed { index, (label, action) ->
                val button = style.button(label, false) { action() }
                line.addView(button, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (index > 0) marginStart = style.dp(8)
                })
            }
            style.add(content, line, 6)
        }
        style.add(content, style.label("输入模式", 13, style.muted, true), 0)
        row("中文拼音" to { selectMode(false) }, "英文联想" to { selectMode(true) })
        style.add(content, style.label("常用工具", 13, style.muted, true), 10)
        row("符号" to { runTool("unified_symbols") }, "表情" to { runTool("liquid_keyboard_emoji") },
            "剪贴板" to { runTool("clipboard_window") })
        row("编辑文字" to { runTool("Keyboard_editor") }, "键盘设置" to {
            service.requestHideSelf(0)
            runTool("Settings")
        })
        return ScrollView(context).apply {
            clipToPadding = false
            addView(content)
        }
    }

    private fun runTool(name: String) {
        windows.attachWindow(KeyboardWindow)
        actions.listener.onAction(scope.theme.resolveAction(name))
    }

    private fun selectMode(english: Boolean) {
        windows.attachWindow(KeyboardWindow)
        service.postRimeJob {
            val schema = selectedSchemata().firstOrNull {
                if (english) it.id in ENGLISH_SCHEMATA else it.id == "rime_ice"
            }
            if (schema != null && (selectedSchemaId() == schema.id || selectSchema(schema.id))) {
                setRuntimeOption("ascii_mode", false)
            } else {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "此方案未启用，请到键盘设置启用", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onAttached() = Unit
    override fun onDetached() = Unit

    private companion object {
        val ENGLISH_SCHEMATA = setOf("wanxiang_english", "melt_eng")
    }
}
