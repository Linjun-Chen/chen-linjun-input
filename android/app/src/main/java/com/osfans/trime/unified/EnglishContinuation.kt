// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.content.Context
import android.os.Build
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.osfans.trime.data.theme.ThemeScope
import com.osfans.trime.ime.core.TrimeInputMethodService
import com.osfans.trime.util.rippleDrawable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class EnglishContinuation(
    private val context: Context,
    private val service: TrimeInputMethodService,
    private val scope: ThemeScope,
    private val canSuggest: () -> Boolean,
    private val canTap: () -> Boolean,
    private val onChanged: () -> Unit,
) {
    private data class Suggestions(
        val connection: InputConnection,
        val editor: EditorInfo,
        val position: Int,
        val surrounding: EnglishEditorWindow.Slice,
        val menu: EnglishPhraseHints.Menu,
    )

    private var job: Job? = null
    private var shown: Suggestions? = null
    private class Offer(val edit: EnglishCorrection.Pending, val connection: InputConnection, val editor: EditorInfo)
    private val slot = EnglishUndoSlot<Offer>()
    private val undo get() = slot.action
    private var expire: Job? = null
    private var replacing: Job? = null
    val hasCorrectionSlot get() = slot.occupied
    val visible get() = shown != null || hasCorrectionSlot
    private val phrases by lazy {
        runCatching { EnglishPhraseHints(context.assets.open("english_phrases.tsv").bufferedReader()) }.getOrNull()
    }
    private val comma = EnglishCommaWords { context.assets.open("english_comma.tsv").bufferedReader() }
    private val finished = EnglishFinishedWords { context.assets.open("english_finished.tsv").bufferedReader() }
    private val nextWords by lazy { EnglishNextWords(context.assets.open("english_continuation.tsv").bufferedReader()) }

    private val words = List(3) { index ->
        TextView(context).apply {
            gravity = Gravity.CENTER
            setSingleLine()
            ellipsize = TextUtils.TruncateAt.END
            textSize = 15f
            isFocusable = true
            setOnClickListener { choose(index) }
        }
    }

    private val more = TextView(context).apply {
        gravity = Gravity.CENTER
        textSize = 13f
        setSingleLine()
        isFocusable = true
        visibility = View.GONE
        setOnClickListener {
            val suggestion = shown ?: return@setOnClickListener
            if (canTap() && stillActive(suggestion)) {
                val next = suggestion.menu.turn()
                if (next !== suggestion.menu) render(suggestion.copy(menu = next))
            }
        }
    }

    private val restore = TextView(context).apply {
        visibility = View.GONE
        gravity = Gravity.CENTER
        setSingleLine()
        ellipsize = TextUtils.TruncateAt.END
        setAutoSizeTextTypeUniformWithConfiguration(11, 15, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
        isFocusable = true
        setOnClickListener { restoreSpelling() }
    }

    val view = LinearLayout(context).apply {
        gravity = Gravity.CENTER
        addView(restore, LinearLayout.LayoutParams(0, -1, 1.6f))
        for (word in words) addView(word, LinearLayout.LayoutParams(0, -1, 1f))
        val width = (52 * resources.displayMetrics.density).toInt()
        addView(more, LinearLayout.LayoutParams(width, -1))
    }

    init { refreshColors() }

    fun refreshColors() {
        for (word in words + more + restore) {
            word.setTextColor(scope.colors.candidateTextColor)
            word.background = rippleDrawable(scope.colors.hilitedCandidateBackColor)
        }
    }

    fun offer(edit: EnglishCorrection.Pending?) {
        if (edit == null && !hasCorrectionSlot) return
        expire?.cancel()
        expire = null
        replacing?.cancel()
        replacing = null
        slot.clear()
        restore.visibility = View.GONE
        restore.text = ""
        restore.contentDescription = null
        val editor = service.currentInputEditorInfo
        val connection = service.currentInputConnection
        if (edit != null && editor != null && connection != null && Build.VERSION.SDK_INT >= 34 &&
            allowedContext(editor) && !PrivacyControls.editingDraft && service.isInputViewShown) {
            val current = Offer(edit, connection, editor)
            slot.show(current, edit.cursor)
            restore.alpha = 1f
            restore.isEnabled = true
            restore.isFocusable = true
            restore.isClickable = true
            val original = edit.typed
            restore.text = UiLanguage.text(context, "还原 $original", "Undo $original")
            restore.contentDescription = UiLanguage.text(context, "恢复原来的拼写 $original", "Restore original spelling $original")
            restore.visibility = View.VISIBLE
            expire = service.lifecycleScope.launch {
                delay(8_000L)
                // Leave the hit targets in place. Never move a word or the clipboard
                // under the user's finger just because the undo timer expired.
                if (slot.expire(current)) {
                    expire = null
                    replacing?.cancel()
                    replacing = null
                    restore.isEnabled = false
                    restore.isFocusable = false
                    restore.isClickable = false
                    restore.contentDescription = null
                    restore.text = UiLanguage.text(context, "已纠正", "Corrected")
                    restore.alpha = 0.68f
                }
            }
        }
        onChanged()
    }

    fun selection(start: Int, end: Int) {
        if (!hasCorrectionSlot) return
        val current = undo
        if (!slot.at(start, end) || (current != null && !sameEditor(current))) offer(null)
    }

    private fun sameEditor(current: Offer) =
        service.currentInputConnection === current.connection && service.currentInputEditorInfo === current.editor &&
            service.isInputViewShown && allowedContext(current.editor) && !PrivacyControls.editingDraft

    private fun restoreSpelling() {
        val current = undo ?: return
        if (!canTap() || replacing != null || !sameEditor(current) || Build.VERSION.SDK_INT < 34) return
        replacing = service.lifecycleScope.launch {
            val edit = current.edit
            val valid = withContext(Dispatchers.IO) {
                runCatching {
                    current.connection.getSurroundingText(edit.lookBehind, 1, 0)?.let {
                        edit.matches(it.text, it.selectionStart, it.selectionEnd, it.offset)
                    } == true
                }.getOrDefault(false)
            }
            if (undo !== current) return@launch
            replacing = null
            val apply = valid && canTap() && sameEditor(current)
            clear()
            if (apply) service.restoreCorrection(edit, current.connection)
        }
    }

    fun clear() {
        offer(null)
        clearWords()
    }

    private fun clearWords() {
        job?.cancel()
        job = null
        if (shown != null) render(null)
    }

    fun update(start: Int, end: Int) {
        clearWords()
        if (start < 1 || start != end || !canSuggest()) return
        val connection = service.currentInputConnection ?: return
        val editor = service.currentInputEditorInfo ?: return
        job = service.lifecycleScope.launch {
            val guess = withContext(Dispatchers.IO) {
                val surrounding = read(connection, start) ?: return@withContext null
                val lookup = nextWords.lookup(surrounding.before, surrounding.after, surrounding.atStart)
                val directory = if (lookup.canSupplement && InputOptions.englishModel(context))
                    Enhancements.englishModelDirectory(context) else null
                val initial = if (directory == null) lookup.words
                    else lookup.supplement(EnglishContextModel.predict(directory, surrounding.before.trim()))
                val menu = if (InputOptions.englishPhrases(context) && surrounding.after.isEmpty()) {
                    phrases?.menu(surrounding.before, surrounding.after, surrounding.atStart, initial)
                } else null
                val base = menu ?: EnglishPhraseHints.Menu(initial)
                val options = if (directory == null && InputOptions.englishRepeat(context)) {
                    nextWords.forThisMessage(surrounding.before, surrounding.after, surrounding.atStart, base)
                } else base
                val filled = finished.fill(surrounding.before, surrounding.after, surrounding.atStart,
                    directory != null, options)
                val previous = if (surrounding.before.endsWith(", ") && InputOptions.englishComma(context)) {
                    comma.fill(surrounding.before, surrounding.after, surrounding.atStart, directory != null, filled)
                } else filled
                val before = surrounding.before
                val result = if (before.length >= 2 && before.last() == ' ' &&
                    before[before.length - 2] in ".!?" && InputOptions.englishSentenceStart(context)
                ) EnglishSentenceStart.fill(before, surrounding.after, surrounding.atStart, directory != null, previous)
                else previous
                if (result.words.isEmpty()) null else Suggestions(connection, editor, start, surrounding, result)
            }
            if (guess != null && stillActive(guess)) render(guess)
        }
    }

    private fun choose(index: Int) {
        val suggestion = shown ?: return
        val word = suggestion.menu.words.getOrNull(index) ?: return
        if (!canTap() || !stillActive(suggestion)) return
        job?.cancel()
        job = service.lifecycleScope.launch {
            val current = withContext(Dispatchers.IO) { read(suggestion.connection, suggestion.position) }
            if (shown !== suggestion || !canTap() || !stillActive(suggestion)) return@launch
            render(null)
            if (current != null && current == suggestion.surrounding) {
                service.commitEnglishSuggestion((if (current.before.last().isWhitespace()) "" else " ") + word)
            }
        }
    }

    private fun stillActive(suggestion: Suggestions): Boolean = canSuggest() &&
        service.currentInputConnection === suggestion.connection && service.currentInputEditorInfo === suggestion.editor

    private fun render(suggestion: Suggestions?) {
        shown = suggestion
        for ((index, item) in words.withIndex()) {
            val word = suggestion?.menu?.words?.getOrNull(index)
            item.text = word.orEmpty()
            item.visibility = if (word == null) View.GONE else View.VISIBLE
        }
        val extra = suggestion?.menu?.extra
        more.visibility = if (extra.isNullOrEmpty()) View.GONE else View.VISIBLE
        if (!extra.isNullOrEmpty()) {
            val back = suggestion?.menu?.expanded == true
            more.text = if (back) UiLanguage.text(context, "返回", "Back") else UiLanguage.text(context, "更多", "More")
            more.contentDescription = if (back) UiLanguage.text(context, "返回英文联想", "Back to English suggestions")
                else UiLanguage.text(context, "查看更多英文提示", "Show more English suggestions")
        }
        onChanged()
    }

    private fun read(connection: InputConnection, position: Int): EnglishEditorWindow.Slice? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val surrounding = connection.getSurroundingText(EnglishEditorWindow.REQUEST_BEFORE, EnglishEditorWindow.LOOK_AHEAD, 0)
            if (surrounding != null && surrounding.offset >= 0) {
                if (surrounding.offset + surrounding.selectionStart != position ||
                    surrounding.selectionStart != surrounding.selectionEnd) return null
                return EnglishEditorWindow.split(surrounding.text, surrounding.selectionStart, surrounding.offset)
            }
        }
        val request = ExtractedTextRequest().apply {
            hintMaxChars = EnglishEditorWindow.REQUEST_BEFORE + EnglishEditorWindow.LOOK_AHEAD
            hintMaxLines = 1
        }
        val extracted = connection.getExtractedText(request, 0) ?: return null
        if (extracted.startOffset < 0 || extracted.startOffset + extracted.selectionStart != position ||
            extracted.selectionStart != extracted.selectionEnd || extracted.partialStartOffset >= 0) return null
        EnglishEditorWindow.split(extracted.text, extracted.selectionStart, extracted.startOffset)
    }.getOrNull()

    companion object {
        fun allowedContext(info: EditorInfo?): Boolean = info != null && allowedEditor(info) &&
            info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING == 0

        fun allowedEditor(info: EditorInfo?): Boolean {
            if (info == null || PrivacyControls.blocksHistory || PrivacyControls.password(info)) return false
            val type = info.inputType
            if (type and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT ||
                type and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0) return false
            return when (type and InputType.TYPE_MASK_VARIATION) {
                InputType.TYPE_TEXT_VARIATION_URI, InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS, InputType.TYPE_TEXT_VARIATION_FILTER -> false
                else -> true
            }
        }
    }
}
