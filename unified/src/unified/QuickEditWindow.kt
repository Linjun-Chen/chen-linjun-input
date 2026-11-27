// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.LinearLayout.LayoutParams
import android.widget.ScrollView
import com.osfans.trime.ime.broadcast.InputBroadcastReceiver
import com.osfans.trime.ime.core.TrimeInputMethodService
import com.osfans.trime.ime.keyboard.KeyboardWindow
import com.osfans.trime.ime.window.BoardWindow
import com.osfans.trime.ime.window.BoardWindowManager
import local.rime.ui.UiStyle
import org.kodein.di.DI
import org.kodein.di.instance

class QuickEditWindow(di: DI) : BoardWindow.BarBoardWindow(di), InputBroadcastReceiver {
    private val service: TrimeInputMethodService by instance()
    private val windows: BoardWindowManager by instance()
    private lateinit var body: LinearLayout
    private var selecting = false

    override val title get() = t("编辑文字", "Edit text")
    private fun t(zh: String, en: String) = UiLanguage.text(service, zh, en)

    override fun onCreateView(): View = ScrollView(context).apply {
        isFillViewport = true
        body = UiStyle(context).column()
        addView(body)
    }

    override fun onAttached() = refreshColors()
    override fun onDetached() { selecting = false }
    override fun onStartInput(info: EditorInfo) {
        windows.attachWindow(KeyboardWindow)
    }

    override fun refreshColors() {
        val style = UiStyle(context)
        val password = PrivacyControls.password(service.currentInputEditorInfo)
        body.removeAllViews()
        body.setBackgroundColor(style.page)
        body.setPadding(style.dp(8), style.dp(8), style.dp(8), style.dp(8))
        fun button(label: String, description: String = label, run: () -> Unit): Button =
            style.button(label, false) { run() }.apply {
                background = style.ripple(style.surface, 10)
                contentDescription = description
                setPadding(style.dp(4), 0, style.dp(4), 0)
                maxLines = 1
                setAutoSizeTextTypeUniformWithConfiguration(10, 16, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
            }
        fun row(vararg buttons: Button) {
            val line = LinearLayout(context).apply { isBaselineAligned = false }
            buttons.forEachIndexed { index, key ->
                line.addView(key, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (index > 0) marginStart = style.dp(5)
                })
            }
            style.add(body, line, if (body.childCount == 0) 0 else 5)
        }
        fun cursor(label: String, description: String, code: Int, byWord: Boolean = false) =
            button(label, description) { move(code) }.apply {
                if (byWord) setOnLongClickListener { move(code, byWord = true); true }
            }
        fun edit(label: String, action: Int, enabled: Boolean = true) =
            button(label) { edit(action) }.apply { isEnabled = enabled }

        val select = button(t("选字", "Select")) {}
        fun selectionState() {
            select.text = if (selecting) t("正在选字", "Selecting") else t("选字", "Select")
            select.contentDescription = select.text
            select.isSelected = selecting
            select.background = style.ripple(if (selecting) style.accent else style.surface, 10)
            select.setTextColor(if (selecting) style.onAccent else style.ink)
        }
        select.setOnClickListener {
            selecting = !selecting
            selectionState()
        }
        selectionState()
        row(select, edit(t("全选", "Select all"), android.R.id.selectAll),
            edit(t("撤销", "Undo"), android.R.id.undo), edit(t("重做", "Redo"), android.R.id.redo))
        row(cursor(t("行首", "Line start"), t("移到行首", "Move to line start"), KeyEvent.KEYCODE_MOVE_HOME),
            cursor("←", t("光标向左", "Cursor left"), KeyEvent.KEYCODE_DPAD_LEFT, byWord = true),
            cursor("↑", t("光标向上", "Cursor up"), KeyEvent.KEYCODE_DPAD_UP),
            cursor("↓", t("光标向下", "Cursor down"), KeyEvent.KEYCODE_DPAD_DOWN),
            cursor("→", t("光标向右", "Cursor right"), KeyEvent.KEYCODE_DPAD_RIGHT, byWord = true),
            cursor(t("行尾", "Line end"), t("移到行尾", "Move to line end"), KeyEvent.KEYCODE_MOVE_END))
        row(edit(t("剪切", "Cut"), android.R.id.cut, !password),
            edit(t("复制", "Copy"), android.R.id.copy, !password),
            edit(t("粘贴", "Paste"), android.R.id.paste),
            button(t("删除", "Delete")) { service.afterComposition { service.sendDownUpKeyEvent(KeyEvent.KEYCODE_DEL, 0) } })
        style.add(body, style.label(t("点选字再移动光标。长按左右箭头按词跳转。",
            "Use Select with the arrows. Hold left or right to move by word."), 12, style.muted, false), 5)
    }

    private fun move(code: Int, byWord: Boolean = false) {
        val shift = if (selecting) KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON else 0
        val control = if (byWord) KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON else 0
        service.afterComposition { service.sendDownUpKeyEvent(code, shift or control) }
    }

    private fun edit(action: Int) = service.afterComposition { connection ->
        connection.performContextMenuAction(action)
    }
}
