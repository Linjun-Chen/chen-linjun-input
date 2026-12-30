// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.content.Context
import android.content.Intent
import android.app.Dialog
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.View
import android.widget.ScrollView
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import local.rime.ui.UiStyle
import java.util.UUID
import java.util.function.BiConsumer

/** One reversible restore, confined to the live editor session. Never parcel the text. */
internal class DraftRestore {
    class Snapshot(val value: String, val start: Int, val end: Int)

    private var pending: Snapshot? = null
    fun available() = pending != null
    fun reset() { pending = null }

    fun swap(original: String, current: String, start: Int, end: Int): Snapshot? {
        val before = pending
        reset()
        if (current == original) return before
        val last = current.length
        pending = Snapshot(current, if (start < 0) last else start.coerceAtMost(last),
            if (end < 0) last else end.coerceAtMost(last))
        return Snapshot(original, original.length, original.length)
    }
}

internal class DictationDraftActivity : LocalizedActivity() {
    enum class Action { CANCEL, REVIEW, FORMAT }

    class Session(
        val original: String,
        var text: String,
        val canFormat: Boolean,
        val review: DraftReviewTask?,
        val result: BiConsumer<Action, String?>,
    ) {
        val id: String = UUID.randomUUID().toString()
        val restore = DraftRestore()
        var opened = false
            internal set
    }

    private var session: Session? = null
    private var editor: EditText? = null
    private var suggestions: AdditiveReview? = null
    private var reviewDialog: Dialog? = null
    private var applying = false
    private var restoring = false
    private var reviewButton: View? = null

    private fun t(zh: String, en: String) = UiLanguage.text(this, zh, en)

    override fun onCreate(savedInstanceState: Bundle?) {
        val dark = UiStyle.applyActivityTheme(this)
        super.onCreate(savedInstanceState)
        val edit = active?.takeIf { it.id == intent.getStringExtra(EXTRA_EDIT) } ?: run {
            finish()
            return
        }
        session = edit
        edit.opened = true
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
        val style = UiStyle(this)
        val content = style.column().apply { setBackgroundColor(style.page) }
        val edge = style.dp(16)
        ViewCompat.setOnApplyWindowInsetsListener(content) { view, insets ->
            val bounds = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(edge + bounds.left, edge + bounds.top, edge + bounds.right,
                edge + maxOf(bounds.bottom, keyboard.bottom))
            insets
        }
        val field = EditText(this).apply {
            hint = t("听写稿", "Dictation draft")
            setTextSize(17f)
            setLineSpacing(style.dp(4).toFloat(), 1f)
            setTextColor(style.ink)
            setHintTextColor(style.muted)
            setPadding(edge, edge, edge, edge)
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            privateImeOptions = EDITOR
            isSaveEnabled = false
            background = style.fill(style.surface, 14)
            setText(edit.text)
            val start = savedInstanceState?.getInt(SELECTION_START, length()) ?: length()
            val end = savedInstanceState?.getInt(SELECTION_END, length()) ?: length()
            setSelection(start.coerceIn(0, length()), end.coerceIn(0, length()))
        }
        editor = field
        if (!edit.original.contentEquals(field.text)) edit.restore.reset()
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val heading = style.label(t("编辑听写稿", "Edit dictation draft"), 23, style.ink, true)
        ViewCompat.setAccessibilityHeading(heading, true)
        header.addView(heading, LinearLayout.LayoutParams(0, -2, 1f))
        fun isOriginal() = edit.original.contentEquals(field.text)

        val format = style.button(t("整理", "Format"), false) {
            if (isOriginal()) {
                complete(edit, Action.FORMAT, edit.original)
                finish()
            }
        }
        val restore = style.button("", false) {
            if (active === edit && session === edit && !isFinishing && !isDestroyed && hasWindowFocus()) {
                val next = edit.restore.swap(edit.original, field.text.toString(), field.selectionStart, field.selectionEnd)
                if (next != null) {
                    restoring = true
                    try {
                        field.setText(next.value)
                        field.setSelection(next.start, next.end)
                    } finally {
                        restoring = false
                    }
                }
            }
        }.apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            setSingleLine(false)
            minimumHeight = style.dp(48)
        }
        fun updateDraftActions() {
            val original = isOriginal()
            val undo = original && edit.restore.available()
            format.visibility = if (original && edit.canFormat) View.VISIBLE else View.GONE
            restore.visibility = if (!original || undo) View.VISIBLE else View.GONE
            restore.text = if (undo) t("撤销恢复", "Undo restore") else t("恢复原稿", "Restore original")
            // Allow both buttons to wrap, including with large fonts or in split screen.
            val two = undo && edit.canFormat
            val narrow = resources.configuration.screenWidthDp / resources.configuration.fontScale < 390
            heading.visibility = if (two || (narrow && restore.visibility == View.VISIBLE)) View.GONE else View.VISIBLE
            val weight = if (heading.visibility == View.GONE) 1f else 0f
            for (button in listOf(format, restore)) {
                val params = button.layoutParams as? LinearLayout.LayoutParams ?: continue
                val width = if (weight > 0f) 0 else LinearLayout.LayoutParams.WRAP_CONTENT
                if (params.width != width || params.weight != weight) {
                    params.width = width
                    params.weight = weight
                    button.layoutParams = params
                }
            }
        }
        for (button in listOf(format, restore)) {
            button.setSingleLine(false)
            header.addView(button, LinearLayout.LayoutParams(-2, -2).apply { marginStart = style.dp(8) })
        }
        updateDraftActions()
        style.add(content, header, 0)
        content.addView(field, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = style.dp(10) })
        val review = edit.review
        if (review != null && isOriginal() && review.available()) {
            val find = style.button(t("复听并对照", "Check for gaps"), false) {}
            reviewButton = find
            find.setOnClickListener {
                if (active !== edit || !isOriginal() || !review.available()) {
                    stopReview()
                    return@setOnClickListener
                }
                find.isEnabled = false
                find.text = t("正在本机复听…", "Checking on device…")
                val launched = review.start { result ->
                    if (session !== edit || active !== edit || isFinishing || isDestroyed ||
                        !isOriginal() || PrivacyControls.blocksHistory || !hasWindowFocus()) {
                        result?.close()
                        stopReview()
                    } else if (result == null) {
                        find.text = t("没有可用的补充片段", "No usable fragments")
                    } else {
                        suggestions = result
                        find.visibility = View.GONE
                        if (result.reference() != null) showComparison(edit, field, style, result)
                        else showSuggestion(edit, field, style, result, 0)
                    }
                }
                if (!launched) {
                    find.text = t("暂时无法复听", "Check unavailable")
                }
            }
            style.add(content, find, 8)
            if (edit.original.isEmpty()) find.post {
                if (active === edit && !isFinishing && find.isAttachedToWindow) find.callOnClick()
            }
        }
        val actions = LinearLayout(this)
        val cancel = style.button(t("取消", "Cancel"), false) { finish() }
        actions.addView(cancel, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = style.dp(8) })
        val save = style.button(
            t("返回预览", "Back to preview"),
            true,
        ) {
            if (active === edit && field.text.isNotBlank()) {
                complete(edit, Action.REVIEW, field.text.toString())
                finish()
            }
        }
        save.isEnabled = field.text.isNotBlank()
        field.doAfterTextChanged {
            if (!restoring) edit.restore.reset()
            if (!applying) stopReview()
            save.isEnabled = !it.isNullOrBlank()
            updateDraftActions()
        }
        actions.addView(save, LinearLayout.LayoutParams(0, -2, 2f))
        style.add(content, actions, 10)
        setContentView(content)
        field.requestFocus()
    }

    private fun stopReview() {
        reviewButton?.visibility = View.GONE
        suggestions?.close()
        suggestions = null
        reviewDialog?.dismiss()
        reviewDialog = null
        session?.review?.close()
    }

    private fun showComparison(edit: Session, field: EditText, style: UiStyle, review: AdditiveReview) {
        val alternate = review.reference() ?: return stopReview()
        if (active !== edit || PrivacyControls.blocksHistory || review.preview() != field.text.toString()) {
            stopReview()
            return
        }
        val dialog = Dialog(this)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val body = style.column().apply {
            setBackgroundColor(style.surface)
            val p = style.dp(18)
            setPadding(p, p, p, p)
        }
        style.add(body, style.label(t("对照听写稿", "Compare drafts"), 19, style.ink, true), 0)
        val trial = DraftTrial.useful(edit.original, alternate)
        val caution = DraftTrial.caution(edit.original, alternate)
        val note = when {
            !trial -> t("复听稿仅供参考。核对差异后，回到原稿编辑。", "Read only. Check the differences and edit your original.")
            caution -> t("两稿的关键信息可能不同。请核对金额、时间和操作意图。", "Check amounts, dates and actions carefully. The drafts may disagree.")
            else -> t("试用只会更新草稿。确认插入前可以恢复原稿。", "Try the draft here. You can restore the original before inserting.")
        }
        style.add(body, style.label(note, 14, style.muted, false), 6)
        fun passage(title: String, text: String) {
            style.add(body, style.label(title, 14, style.accent, true), 16)
            style.add(body, style.label(text, 17, style.ink, false).apply {
                setLineSpacing(style.dp(4).toFloat(), 1f)
            }, 4)
        }
        passage(t("原稿", "Original"), edit.original)
        passage(t("复听稿", "Second pass"), alternate)
        if (trial) {
            val checked = if (caution) android.widget.CheckBox(this).apply {
                text = t("我已核对两稿的关键信息", "I checked the key differences")
                setTextColor(style.ink)
                textSize = 15f
                minHeight = style.dp(48)
                isSaveEnabled = false
                style.add(body, this, 10)
            } else null
            val use = style.button(t("试用复听稿", "Try this draft"), true) {
                val live = reviewDialog === dialog && dialog.isShowing && dialog.window?.decorView?.hasWindowFocus() == true &&
                    session === edit && active === edit && suggestions === review && !isFinishing && !isDestroyed &&
                    edit.review?.current() == true
                val text = DraftTrial.stage(review, edit.original, field.text.toString(),
                    true, checked?.isChecked == true, live, PrivacyControls.blocksHistory)
                stopReview()
                if (text != null) {
                    field.setText(text)
                    field.setSelection(field.length())
                    field.requestFocus()
                }
            }
            use.isEnabled = !caution
            checked?.setOnCheckedChangeListener { _, value -> use.isEnabled = value }
            style.add(body, use, 12)
            style.add(body, style.label(t("只更新草稿。可点「恢复原稿」，确认插入后才会写入。", "Draft only. Restore or edit before confirming insertion."),
                13, style.muted, false), 6)
        }
        style.add(body, style.button(t("返回编辑原稿", "Edit original"), !trial) { stopReview() }, 12)
        dialog.setOnCancelListener { stopReview() }
        dialog.setContentView(ScrollView(this).apply { addView(body) })
        reviewDialog = dialog
        dialog.show()
        dialog.window?.setLayout((resources.displayMetrics.widthPixels - style.dp(32)).coerceAtMost(style.dp(520)), -2)
    }

    private fun showSuggestion(edit: Session, field: EditText, style: UiStyle, review: AdditiveReview, index: Int) {
        val choices = review.proposals()
        if (active !== edit || index !in choices.indices || PrivacyControls.blocksHistory ||
            review.preview() != field.text.toString()) {
            stopReview()
            return
        }
        val patch = choices[index]
        val original = edit.original
        val right = original.substring(patch.offset)
        val left = field.text.toString().dropLast(right.length)
        val lead = left.substring(left.offsetByCodePoints(left.length, -minOf(26, left.codePointCount(0, left.length))))
        val tail = right.substring(0, right.offsetByCodePoints(0, minOf(26, right.codePointCount(0, right.length))))
        val context = SpannableString(lead + patch.insertion + tail).apply {
            setSpan(ForegroundColorSpan(style.accent), lead.length, lead.length + patch.insertion.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val dialog = Dialog(this)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val body = style.column().apply {
            setBackgroundColor(style.surface)
            val p = style.dp(18)
            setPadding(p, p, p, p)
        }
        val title = if (original.isEmpty()) t("找回的片段", "Recovered fragment") else
            t("建议补入", "Suggested insertion") + "  " + (index + 1) + " / " + choices.size
        style.add(body, style.label(title, 19, style.ink, true), 0)
        val note = if (original.isEmpty()) t("可能有错漏，请核对后使用。", "This may be incomplete. Check before using.")
            else t("彩色文字是建议补入的部分。", "Only the highlighted text will be added.")
        style.add(body, style.label(note, 14, style.muted, false), 6)
        val passage = style.label("", 17, style.ink, false).apply {
            text = context
            setLineSpacing(style.dp(4).toFloat(), 1f)
            contentDescription = title + " " + patch.insertion
        }
        style.add(body, passage, 12)
        val actions = LinearLayout(this)
        fun advance(use: Boolean) {
            if (reviewDialog !== dialog || !dialog.isShowing) return
            if (active !== edit || session !== edit || suggestions !== review || isFinishing || isDestroyed ||
                dialog.window?.decorView?.hasWindowFocus() != true || edit.review?.current() != true ||
                PrivacyControls.blocksHistory || !review.select(index, use, field.text.toString(), false, PrivacyControls.blocksHistory)) {
                stopReview()
                return
            }
            if (use) {
                val text = review.preview() ?: return stopReview()
                applying = true
                try {
                    field.setText(text)
                    field.setSelection((text.length - right.length).coerceIn(0, text.length))
                } finally {
                    applying = false
                }
            }
            dialog.dismiss()
            if (index + 1 < choices.size) showSuggestion(edit, field, style, review, index + 1) else stopReview()
        }
        dialog.setOnCancelListener { stopReview() }
        actions.addView(style.button(t("跳过", "Skip"), false) { advance(false) },
            LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = style.dp(8) })
        actions.addView(style.button(t("补到草稿", "Add to draft"), true) { advance(true) },
            LinearLayout.LayoutParams(0, -2, 2f))
        style.add(body, actions, 12)
        if (index + 1 < choices.size) {
            style.add(body, style.button(t("结束检查，保留已选", "Finish with current draft"), false) {
                stopReview()
            }, 8)
        }
        dialog.setContentView(ScrollView(this).apply { addView(body) })
        reviewDialog = dialog
        dialog.show()
        dialog.window?.setLayout((resources.displayMetrics.widthPixels - style.dp(32)).coerceAtMost(style.dp(520)), -2)
    }

    override fun onStop() {
        stopReview()
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        editor?.let {
            session?.text = it.text.toString()
            outState.putInt(SELECTION_START, it.selectionStart)
            outState.putInt(SELECTION_END, it.selectionEnd)
        }
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        if (isFinishing) session?.let { complete(it, Action.CANCEL, null) }
        super.onDestroy()
    }

    companion object {
        const val EDITOR = "com.osfans.trime.dictation_draft"
        private const val EXTRA_EDIT = "dictation_edit_session"
        private const val SELECTION_START = "draft_selection_start"
        private const val SELECTION_END = "draft_selection_end"
        private var active: Session? = null

        @JvmStatic
        fun open(
            context: Context,
            original: String,
            text: String,
            canFormat: Boolean,
            review: DraftReviewTask?,
            result: BiConsumer<Action, String?>,
        ): Session {
            val edit = Session(original, text, canFormat, review, result)
            active?.restore?.reset()
            active?.review?.close()
            active = edit
            try {
                context.startActivity(Intent(context, DictationDraftActivity::class.java)
                    .putExtra(EXTRA_EDIT, edit.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return edit
            } catch (failed: RuntimeException) {
                discard(edit)
                throw failed
            }
        }

        @JvmStatic
        fun discard(edit: Session?) {
            edit?.restore?.reset()
            edit?.review?.close()
            if (active === edit) active = null
        }

        private fun complete(edit: Session, action: Action, result: String?) {
            if (active !== edit) return
            edit.restore.reset()
            edit.review?.close()
            active = null
            edit.result.accept(action, result)
        }
    }
}
