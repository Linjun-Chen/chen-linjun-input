// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.view.KeyEvent
import com.osfans.trime.R
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.LinearLayout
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
                isSoundEffectsEnabled = false
                minWidth = 0
                minimumWidth = 0
                background = style.ripple(style.surface, 13)
                contentDescription = description
                setPadding(style.dp(4), 0, style.dp(4), 0)
                maxLines = 1
                setAutoSizeTextTypeUniformWithConfiguration(10, 16, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
            }
        fun row(vararg buttons: Button) {
            val line = ToolGrid(context, buttons.size, style.dp(48), style.dp(5), editing = true)
            buttons.forEach { key ->
                key.minimumHeight = maxOf(key.minimumHeight, style.dp(48))
                line.addView(key)
            }
            style.add(body, line, if (body.childCount == 0) 0 else 5)
        }
        fun cursor(label: String, description: String, code: Int, byWord: Boolean = false) =
            (if (ToolArtwork.icon(label) == 0) button(label, description) { move(code) }
             else MotionKey(context, label, description).apply {
                setTextColor(style.accent)
                setPadding(0, 0, 0, 0)
                background = style.ripple(style.surface, 13)
                setOnClickListener { move(code) }
            }).apply {
                if (byWord) setOnLongClickListener { move(code, byWord = true); true }
            }
        fun edit(label: String, action: Int, enabled: Boolean = true) =
            button(label) { edit(action) }.apply {
                isEnabled = enabled
                val icon = when (action) {
                    android.R.id.selectAll -> R.drawable.su_text_select
                    android.R.id.cut -> R.drawable.su_scissors
                    android.R.id.copy -> R.drawable.su_copy
                    android.R.id.paste -> R.drawable.su_clipboard_paste
                    android.R.id.undo -> R.drawable.su_undo_2
                    android.R.id.redo -> R.drawable.su_redo_2
                    else -> 0
                }
                if (icon != 0) ToolArtwork.tile(this, style, icon, tight = true)
            }

        val select = button(t("选字", "Select")) {}
        fun selectionState() {
            select.text = if (selecting) t("正在选字", "Selecting") else t("选字", "Select")
            select.contentDescription = select.text
            select.isSelected = selecting
            ToolArtwork.tile(select, style, R.drawable.su_text_cursor, tight = true)
            select.compoundDrawablesRelative[1]?.setTint(if (selecting) style.onAccent else style.accent)
            select.background = style.ripple(if (selecting) style.accent else style.surface, 13)
            select.setTextColor(if (selecting) style.onAccent else style.ink)
        }
        select.setOnClickListener {
            selecting = !selecting
            selectionState()
        }
        selectionState()
        row(select, edit(t("全选", "Select all"), android.R.id.selectAll),
            edit(t("撤销", "Undo"), android.R.id.undo), edit(t("重做", "Redo"), android.R.id.redo))
        row(cursor(t("行首", "Home"), t("移到行首", "Move to line start"), KeyEvent.KEYCODE_MOVE_HOME),
            cursor("←", t("光标向左", "Cursor left"), KeyEvent.KEYCODE_DPAD_LEFT, byWord = true),
            cursor("↑", t("光标向上", "Cursor up"), KeyEvent.KEYCODE_DPAD_UP),
            cursor("↓", t("光标向下", "Cursor down"), KeyEvent.KEYCODE_DPAD_DOWN),
            cursor("→", t("光标向右", "Cursor right"), KeyEvent.KEYCODE_DPAD_RIGHT, byWord = true),
            cursor(t("行尾", "End"), t("移到行尾", "Move to line end"), KeyEvent.KEYCODE_MOVE_END))
        row(edit(t("剪切", "Cut"), android.R.id.cut, !password),
            edit(t("复制", "Copy"), android.R.id.copy, !password),
            edit(t("粘贴", "Paste"), android.R.id.paste),
            button(t("退格", "Delete")) {
                service.afterComposition(backspace = true) { service.sendDownUpKeyEvent(KeyEvent.KEYCODE_DEL, 0) }
            }.apply { ToolArtwork.tile(this, style, R.drawable.su_delete, tight = true) })
        if (service.allowsFieldClear()) {
            val undoClear = service.canUndoFieldClear()
            val editor = service.currentInputEditorInfo
            val field = service.currentInputConnection
            val label = if (undoClear) t("撤销清空", "Undo clear") else t("清空输入框", "Clear field")
            row(button(label) {
                // A stale Undo must never turn into Clear as the editor changes underneath it.
                val same = editor != null && editor === service.currentInputEditorInfo &&
                    field != null && field === service.currentInputConnection && windows.isAttached(this)
                if (!ToolLayout.stillValid(same, service.allowsFieldClear(), undoClear, service.canUndoFieldClear())) {
                    refreshColors()
                } else if (undoClear) {
                    service.undoFieldClear()
                    refreshColors()
                } else {
                    service.clearCurrentField(::refreshColors)
                }
            }.apply {
                background = style.ripple(if (undoClear) style.accent else style.surface, 13)
                setTextColor(if (undoClear) style.onAccent else style.record)
            })
        }
        style.add(body, style.label(t("点「选字」再移动光标。长按左右箭头可按词移动。",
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
