// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.text.Editable
import android.text.TextWatcher
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.EditText
import android.widget.LinearLayout
import local.rime.ui.UiStyle
import java.util.function.Consumer

/**
 * A local text buffer in the IME window. It never starts a nested input session,
 * so a chat app need not restore focus (or navigate back) to receive the draft.
 * Only InlineVoice may commit the finished draft to the verified host editor.
 */
class InlineDraftPad(
    private val context: Context,
    initial: String,
    insertAllowed: Boolean,
    taps: DictationTaps,
    private val request: Consumer<Boolean>,
    private val whenSettled: Consumer<Runnable>,
) {
    private fun t(zh: String, en: String) = UiLanguage.text(context, zh, en)
    private val style = UiStyle(context)
    private val field = object : EditText(context) {
        override fun onCheckIsTextEditor() = false

        // An IME window is deliberately non-focusable. TextView's built-in
        // handles, blink and tap-to-place depend on window focus. Draw and
        // place a local caret explicitly without stealing the host's focus.
        private val caret = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = this@InlineDraftPad.style.accent
            strokeWidth = resources.displayMetrics.density * 2f
        }
        private val slop = ViewConfiguration.get(context).scaledTouchSlop
        private var downX = 0f
        private var downY = 0f
        private var fromY = 0
        private var scrolled = false
        private var ignoreGesture = false

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (!isEnabled || layout == null) return false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                    fromY = scrollY
                    scrolled = false
                    ignoreGesture = false
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                MotionEvent.ACTION_POINTER_DOWN -> {
                    ignoreGesture = true
                    clearOptions()
                }
                MotionEvent.ACTION_MOVE -> {
                    if (ignoreGesture) return true
                    if (!DraftChoices.isTap(event.x - downX, event.y - downY, slop)) scrolled = true
                    if (scrolled) {
                        clearOptions()
                        val maxY = (layout.height - height + totalPaddingTop + totalPaddingBottom).coerceAtLeast(0)
                        scrollTo(0, (fromY + (downY - event.y).toInt()).coerceIn(0, maxY))
                    }
                }
                MotionEvent.ACTION_UP -> {
                    parent?.requestDisallowInterceptTouchEvent(false)
                    if (!ignoreGesture && !scrolled && DraftChoices.isTap(event.x - downX, event.y - downY, slop)) {
                        val offset = getOffsetForPosition(event.x, event.y)
                        if (offset >= 0 && BaseInputConnection.getComposingSpanStart(text) < 0) {
                            val caret = offset.coerceAtMost(length())
                            val x = event.x + scrollX - totalPaddingLeft
                            val y = event.y + scrollY - totalPaddingTop
                            val hit = DraftChoices.locate(layout, caret, x, y, true)
                            setSelection(DraftChoices.caretForHit(caret, hit, length()))
                            showOptions(hit)
                            invalidate()
                        }
                        performClick()
                    } else {
                        clearOptions()
                    }
                }
                MotionEvent.ACTION_CANCEL -> {
                    ignoreGesture = true
                    clearOptions()
                    parent?.requestDisallowInterceptTouchEvent(false)
                }
            }
            return true
        }

        override fun performClick(): Boolean {
            super.performClick()
            return true
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val lines = layout ?: return
            val at = selectionEnd
            if (at < 0 || at > lines.text.length || selectionStart != at) return
            val line = lines.getLineForOffset(at)
            val x = totalPaddingLeft + lines.getPrimaryHorizontal(at)
            val top = totalPaddingTop + lines.getLineTop(line)
            val bottom = totalPaddingTop + lines.getLineBottom(line)
            canvas.save()
            canvas.clipRect(scrollX, scrollY + totalPaddingTop, scrollX + width, scrollY + height - totalPaddingBottom)
            canvas.drawLine(x, top.toFloat(), x, bottom.toFloat(), caret)
            canvas.restore()
        }
    }.apply {
        isCursorVisible = false
        isSaveEnabled = false
        isSaveFromParentEnabled = false
        showSoftInputOnFocus = false
        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_EXTRACT_UI
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        isFocusableInTouchMode = true
        gravity = Gravity.START or Gravity.TOP
        maxLines = if (resources.configuration.screenHeightDp < 480) 2 else 4
        minLines = 2
        isVerticalScrollBarEnabled = true
        contentDescription = t("听写稿", "Dictation draft")
        setTextColor(style.ink)
        setHintTextColor(style.muted)
        hint = t("在这里修改听写稿", "Edit your draft here")
        textSize = 17f
        background = style.fill(style.control, 12)
        setPadding(style.dp(12), style.dp(8), style.dp(12), style.dp(8))
        setText(initial)
        setSelection(length())
    }

    // BaseInputConnection normally forwards key events to the IME's served
    // view. Never let Enter, Delete or an editor action escape this buffer.
    val connection: InputConnection = object : BaseInputConnection(field, true) {
        override fun getEditable(): Editable = field.text
        override fun sendKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_ENTER || event.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                if (event.action == KeyEvent.ACTION_DOWN) commitText("\n", 1)
                return true
            }
            when (event.action) {
                KeyEvent.ACTION_DOWN -> field.onKeyDown(event.keyCode, event)
                KeyEvent.ACTION_UP -> field.onKeyUp(event.keyCode, event)
            }
            return true
        }
        override fun performEditorAction(actionCode: Int): Boolean = commitText("\n", 1)
        override fun performContextMenuAction(id: Int) = when (id) {
            android.R.id.selectAll, android.R.id.cut, android.R.id.copy, android.R.id.paste,
            android.R.id.pasteAsPlainText, android.R.id.undo, android.R.id.redo -> field.onTextContextMenuItem(id)
            else -> false
        }
    }

    private val wordBar = DraftWordBar(field, style, taps) { whenSettled.accept(it) }
    private fun showOptions(index: Int) { wordBar.offer(index) }
    private fun clearOptions() { wordBar.message() }
    private val finish = style.button(if (insertAllowed) t("插入", "Insert") else t("完成", "Done"), true) {
        request.accept(insertAllowed)
    }
    private val preview = style.button(t("预览", "Preview"), false) { request.accept(false) }
    val view = style.column().apply {
        isSaveFromParentEnabled = false
        setBackgroundColor(style.surface)
        setPadding(style.dp(10), style.dp(4), style.dp(10), style.dp(5))
        addView(wordBar.view, LinearLayout.LayoutParams(-1, style.dp(48)))
        style.add(this, field, 4)
    }

    val actions = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        // Keep both closing actions inside the keyboard footprint. A second
        // tap above it could otherwise reach the chat when this slot closes.
        fun endAction(button: android.widget.TextView, weight: Float) {
            taps.watch(button)
            button.apply {
                minimumWidth = 0
                setPadding(0, 0, 0, 0)
                isSingleLine = true
                setAutoSizeTextTypeUniformWithConfiguration(10, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
            }
            addView(button, LinearLayout.LayoutParams(0, -1, weight).apply { marginEnd = style.dp(3) })
        }
        if (insertAllowed) endAction(preview, 1.4f)
        fun move(label: String, description: String, step: Int) {
            val button = style.button(label, false) {
                if (BaseInputConnection.getComposingSpanStart(field.text) >= 0) {
                    waitForCandidate()
                    return@button
                }
                val position = field.selectionEnd.coerceIn(0, field.length())
                val target = when {
                    step < -1 -> 0
                    step > 1 -> field.length()
                    step < 0 && position > 0 -> Character.offsetByCodePoints(field.text, position, -1)
                    step > 0 && position < field.length() -> Character.offsetByCodePoints(field.text, position, 1)
                    else -> position
                }
                field.setSelection(target)
                showOptions(DraftChoices.adjacent(field.text, target, step))
                field.bringPointIntoView(target)
                field.invalidate()
            }.apply {
                setPadding(0, 0, 0, 0)
                isSingleLine = true
                if (step in -1..1) textSize = 20f
                else setAutoSizeTextTypeUniformWithConfiguration(10, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
                contentDescription = description
            }
            addView(button, LinearLayout.LayoutParams(0, -1, 1f).apply { marginEnd = style.dp(4) })
        }
        move(t("开头", "Start"), t("移到稿件开头", "Move to start"), -2)
        move("←", t("向左移动", "Move left"), -1)
        move("→", t("向右移动", "Move right"), 1)
        move(t("末尾", "End"), t("移到稿件末尾", "Move to end"), 2)
        endAction(finish, 1.4f)
    }

    fun focus() {
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(text: Editable?) {
                wordBar.textChanged()
                field.post { if (field.isAttachedToWindow) field.bringPointIntoView(field.selectionEnd.coerceAtLeast(0)) }
            }
        })
        field.requestFocus()
        field.post { if (field.isAttachedToWindow) field.bringPointIntoView(field.selectionEnd.coerceAtLeast(0)) }
    }

    fun text(): String = field.text.toString()

    fun waitForCandidate() {
        wordBar.message(t("请先选词", "Pick a word first"))
    }

    fun requireText() {
        wordBar.message(t("请先输入文字", "Type some text"))
        field.requestFocus()
    }
}
