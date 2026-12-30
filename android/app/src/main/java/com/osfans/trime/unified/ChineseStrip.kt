// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.content.Context
import android.os.Build
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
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

internal class ChineseStrip(
    private val context: Context,
    private val service: TrimeInputMethodService,
    private val scope: ThemeScope,
    private val allowed: (Boolean) -> Boolean,
    private val canTap: () -> Boolean,
    private val onChanged: () -> Unit,
) {
    private data class Request(val connection: InputConnection, val editor: EditorInfo, val committed: String)
    private data class Result(val request: Request, val window: ChineseContinuation.Window, val options: List<String>)

    private val table by lazy {
        runCatching { ChineseContinuation(context.assets.open("chinese_continuation.tsv").bufferedReader()) }.getOrNull()
    }
    private var job: Job? = null
    private var last: Request? = null
    private var shown: Result? = null
    private var generation = 0L
    private var pressed: Long? = null
    val visible get() = shown != null

    private val words = List(3) { index ->
        TextView(context).apply {
            gravity = Gravity.CENTER
            setSingleLine()
            ellipsize = TextUtils.TruncateAt.END
            textSize = 15f
            if (Build.VERSION.SDK_INT >= 26) setAutoSizeTextTypeUniformWithConfiguration(10, 16, 1, TypedValue.COMPLEX_UNIT_SP)
            isFocusable = true
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> pressed = generation
                    MotionEvent.ACTION_CANCEL -> pressed = null
                }
                false
            }
            setOnClickListener {
                val down = pressed
                pressed = null
                if (down == null || down == generation) choose(index)
            }
        }
    }

    private val close = TextView(context).apply {
        text = "×"
        textSize = 21f
        gravity = Gravity.CENTER
        isFocusable = true
        contentDescription = UiLanguage.text(context, "收起联想，显示工具", "Dismiss suggestions and show tools")
        setOnClickListener { clear() }
    }

    val view = LinearLayout(context).apply {
        gravity = Gravity.CENTER
        visibility = View.GONE
        for (item in words) addView(item, LinearLayout.LayoutParams(0, -1, 1f))
        addView(close, LinearLayout.LayoutParams((48 * resources.displayMetrics.density).toInt(), -1))
    }

    init { refreshColors() }

    fun refreshColors() {
        for (item in words + close) {
            item.setTextColor(scope.colors.candidateTextColor)
            item.background = rippleDrawable(scope.colors.hilitedCandidateBackColor)
        }
    }

    fun clear() {
        job?.cancel()
        job = null
        last = null
        if (shown != null) render(null)
    }

    fun selection(start: Int, end: Int) {
        if (start != end || start < 0 || (visible && shown?.window?.position != start)) clear()
    }

    private fun active(r: Request) = last === r && service.currentInputConnection === r.connection &&
        service.currentInputEditorInfo === r.editor && allowed(true)

    private fun read(r: Request): ChineseContinuation.Window? = runCatching {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        val s = r.connection.getSurroundingText(ChineseContinuation.WINDOW, 1, 0) ?: return null
        ChineseContinuation.window(s.text, s.selectionStart, s.selectionEnd, s.offset)
    }.getOrNull()

    private fun predict(r: Request, w: ChineseContinuation.Window): List<String> {
        val usePublic = InputOptions.chineseContinuation(context)
        val personal = if (InputOptions.chineseReplies(context)) {
            runCatching { PersonalPhrases.suggestions(context, w.before) }.getOrDefault(emptyList())
        } else emptyList()
        return table?.next(w.before, "", r.committed, personal, usePublic).orEmpty()
    }

    fun committed(text: String) {
        clear()
        if (!ChineseContinuation.canStart(text) || Build.VERSION.SDK_INT < 31 || !allowed(false)) return
        val r = Request(service.currentInputConnection ?: return, service.currentInputEditorInfo ?: return, text)
        last = r
        job = service.lifecycleScope.launch {
            // Rime status and editor selection can trail the commit callback by one frame.
            for (ms in listOf(25L, 60L)) {
                delay(ms)
                if (!active(r)) continue
                val w = withContext(Dispatchers.IO) { read(r) } ?: continue
                if (!w.before.endsWith(text) || !active(r)) continue
                val options = withContext(Dispatchers.IO) { predict(r, w) }
                if (options.isEmpty() || !active(r)) break
                val latest = withContext(Dispatchers.IO) { read(r) }
                if (active(r) && latest == w) {
                    render(Result(r, w, options))
                    return@launch
                }
                break
            }
            if (last === r) last = null
        }
    }

    private fun choose(index: Int) {
        val original = shown ?: return
        val r = original.request
        val word = original.options.getOrNull(index) ?: return
        if (!canTap() || !active(r)) return clear()
        job?.cancel()
        job = service.lifecycleScope.launch {
            val fresh = withContext(Dispatchers.IO) {
                predict(r, original.window).getOrNull(index) == word && read(r) == original.window
            }
            if (shown !== original) return@launch
            val insert = fresh && canTap() && active(r)
            last = null
            render(null)
            if (insert) service.commitText(word)
        }
    }

    private fun render(result: Result?) {
        generation++
        shown = result
        for ((index, item) in words.withIndex()) {
            val word = result?.options?.getOrNull(index)
            item.text = word.orEmpty()
            item.visibility = if (word == null) View.GONE else View.VISIBLE
        }
        view.visibility = if (result == null) View.GONE else View.VISIBLE
        onChanged()
    }
}
