// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.widget.EditText
import android.widget.LinearLayout
import local.rime.ui.UiStyle

/**
 * One stable row above a local draft. Only a deliberate touch or arrow move
 * reveals alternatives. The host InputConnection never receives these edits.
 */
internal class DraftWordBar(
    private val field: EditText,
    private val style: UiStyle,
    private val taps: DictationTaps,
    private val ready: (Runnable) -> Unit,
) {
    private val context = field.context
    private fun t(zh: String, en: String) = UiLanguage.text(context, zh, en)
    private var revision = 0L
    private var ticket = 0L
    private val neutral = t("编辑听写稿", "Edit draft")
    private val heading = style.label(neutral, 15, style.ink, true).apply {
        gravity = Gravity.CENTER
        isSingleLine = true
        setAutoSizeTextTypeUniformWithConfiguration(11, 15, 1, TypedValue.COMPLEX_UNIT_SP)
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }
    val view = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        addView(heading, LinearLayout.LayoutParams(0, -1, 1f))
    }

    init {
        DraftChoices.example(field.text)?.let { message(t("点「$it」可换字", "Tap $it to change it")) }
    }

    private fun composing() = BaseInputConnection.getComposingSpanStart(field.text) >= 0

    fun message(text: String = neutral) {
        ticket++
        if (view.childCount > 1) view.removeViews(1, view.childCount - 1)
        heading.gravity = Gravity.CENTER
        if (heading.text != text) heading.text = text
    }

    fun textChanged() {
        revision++
        message()
    }

    fun offer(index: Int) {
        val caret = field.selectionStart
        message()
        if (field.selectionEnd != caret || composing() || index !in field.text.indices ||
            (caret != index && caret != index + 1)) return
        val before = field.text[index]
        val options = DraftChoices.options(before)
        if (options.isEmpty()) return
        heading.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        heading.text = t("把「$before」换成", "Replace $before with")
        for (after in options) {
            val edit = DraftChoices.Edit(index, caret, before, after, revision)
            action(edit, false)
        }
    }

    private fun action(edit: DraftChoices.Edit, undo: Boolean) {
        val tag = ticket
        val before = edit.before
        val after = edit.after
        val label = if (undo) t("撤销", "Undo") else after.toString()
        val accessible = if (undo) t("撤销换字，恢复「$after」", "Undo and restore $after")
            else t("把「$before」换成「$after」", "Replace $before with $after")
        val button = style.button(label, false) {
            if (tag == ticket && field.isAttachedToWindow) {
                ready(Runnable { apply(edit, undo, tag) })
            }
        }.apply {
            isSingleLine = true
            contentDescription = accessible
            setPadding(0, 0, 0, 0)
            minWidth = 0
            minimumWidth = 0
            setAutoSizeTextTypeUniformWithConfiguration(11, if (undo) 15 else 19, 1, TypedValue.COMPLEX_UNIT_SP)
        }
        taps.watch(button)
        view.addView(button, LinearLayout.LayoutParams(style.dp(if (undo) 82 else 56), -1).apply {
            marginStart = style.dp(6)
        })
    }

    private fun apply(edit: DraftChoices.Edit, undo: Boolean, tag: Long) {
        if (tag != ticket || !field.isAttachedToWindow || !field.isEnabled) return
        if (!edit.applies(field.text, field.selectionStart, field.selectionEnd, composing(), revision)) {
            message()
            return
        }
        // Replacing one BMP character cannot change offsets elsewhere in the draft.
        val end = edit.index + 1
        field.text.replace(edit.index, end, edit.after.toString())
        field.setSelection(end)
        field.bringPointIntoView(end)
        field.invalidate()
        if (!undo && revision == edit.revision + 1 && field.text[edit.index] == edit.after) {
            message("${edit.before} → ${edit.after}")
            heading.gravity = Gravity.START or Gravity.CENTER_VERTICAL
            action(edit.undo(revision), true)
        }
    }
}
