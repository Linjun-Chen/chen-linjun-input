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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

internal class EnglishContinuation(
    context: Context,
    private val service: TrimeInputMethodService,
    private val scope: ThemeScope,
    private val canSuggest: () -> Boolean,
    private val canTap: () -> Boolean,
    private val onChanged: () -> Unit,
) {
    private data class ContextWindow(val before: String, val after: String)
    private data class Suggestions(
        val connection: InputConnection,
        val editor: EditorInfo,
        val position: Int,
        val surrounding: ContextWindow,
        val words: List<String>,
    )

    private var job: Job? = null
    private var shown: Suggestions? = null
    val visible get() = shown != null
    private val predictionTable by lazy {
        context.assets.open("english_next.tsv").bufferedReader().useLines { lines ->
            lines.filter { it.isNotEmpty() && !it.startsWith('#') }.associate { row ->
                val columns = row.split('\t')
                columns[0] to columns.drop(1)
            }
        }
    }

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

    val view = LinearLayout(context).apply {
        gravity = Gravity.CENTER
        for (word in words) addView(word, LinearLayout.LayoutParams(0, -1, 1f))
    }

    init { refreshColors() }

    fun refreshColors() {
        for (word in words) {
            word.setTextColor(scope.colors.candidateTextColor)
            word.background = rippleDrawable(scope.colors.hilitedCandidateBackColor)
        }
    }

    fun clear() {
        job?.cancel()
        job = null
        if (shown != null) render(null)
    }

    fun update(start: Int, end: Int) {
        clear()
        if (start < 1 || start != end || !canSuggest()) return
        val connection = service.currentInputConnection ?: return
        val editor = service.currentInputEditorInfo ?: return
        job = service.lifecycleScope.launch {
            val guess = withContext(Dispatchers.IO) {
                val surrounding = read(connection, start) ?: return@withContext null
                val options = predict(surrounding)
                if (options.isEmpty()) null else Suggestions(connection, editor, start, surrounding, options)
            }
            if (guess != null && stillActive(guess)) render(guess)
        }
    }

    private fun choose(index: Int) {
        val suggestion = shown ?: return
        val word = suggestion.words.getOrNull(index) ?: return
        if (!canTap() || !stillActive(suggestion)) return
        job?.cancel()
        job = service.lifecycleScope.launch {
            val current = withContext(Dispatchers.IO) { read(suggestion.connection, suggestion.position) }
            if (shown !== suggestion || !canTap() || !stillActive(suggestion)) return@launch
            render(null)
            if (current != null && current == suggestion.surrounding) {
                service.commitText((if (current.before.last().isWhitespace()) "" else " ") + word)
            }
        }
    }

    private fun stillActive(suggestion: Suggestions): Boolean = canSuggest() &&
        service.currentInputConnection === suggestion.connection && service.currentInputEditorInfo === suggestion.editor

    private fun render(suggestion: Suggestions?) {
        shown = suggestion
        for ((index, item) in words.withIndex()) {
            val word = suggestion?.words?.getOrNull(index)
            item.text = word.orEmpty()
            item.visibility = if (word == null) View.GONE else View.VISIBLE
        }
        onChanged()
    }

    private fun predict(context: ContextWindow): List<String> {
        if (context.after.firstOrNull()?.let { it.isLetterOrDigit() || it == '\'' || it == '’' } == true) {
            return emptyList()
        }
        val sequence = END_WORDS.find(context.before.lowercase(Locale.ROOT).replace('’', '\'')) ?: return emptyList()
        val pair = sequence.groupValues[1]
        val last = sequence.groupValues[2]
        return (predictionTable[pair].orEmpty() + predictionTable[last].orEmpty())
            .distinct().take(3).map { if (it == "i" || it.startsWith("i'")) "I" + it.drop(1) else it }
    }

    private fun read(connection: InputConnection, position: Int): ContextWindow? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val surrounding = connection.getSurroundingText(LOOK_BEHIND, 1, 0)
            if (surrounding != null && surrounding.offset >= 0) {
                if (surrounding.offset + surrounding.selectionStart != position ||
                    surrounding.selectionStart != surrounding.selectionEnd) return null
                return split(surrounding.text, surrounding.selectionStart)
            }
        }
        val request = ExtractedTextRequest().apply { hintMaxChars = LOOK_BEHIND + 1; hintMaxLines = 1 }
        val extracted = connection.getExtractedText(request, 0) ?: return null
        if (extracted.startOffset < 0 || extracted.startOffset + extracted.selectionStart != position ||
            extracted.selectionStart != extracted.selectionEnd || extracted.partialStartOffset >= 0) return null
        split(extracted.text, extracted.selectionStart)
    }.getOrNull()

    private fun split(text: CharSequence, caret: Int): ContextWindow? {
        if (caret !in 1..text.length) return null
        return ContextWindow(
            text.subSequence((caret - LOOK_BEHIND).coerceAtLeast(0), caret).toString(),
            text.subSequence(caret, (caret + 1).coerceAtMost(text.length)).toString(),
        )
    }

    companion object {
        private const val LOOK_BEHIND = 64
        private const val TOKEN = "[a-z]+(?:'[a-z]+)?"
        private val END_WORDS = Regex("(?<![a-z0-9'@./_-])((?:$TOKEN )?($TOKEN))[ \t]*\\z")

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
