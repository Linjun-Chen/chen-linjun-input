// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.StateListDrawable
import androidx.core.widget.doAfterTextChanged
import android.text.InputType
import android.text.TextWatcher
import android.text.Editable
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ScrollView
import android.widget.LinearLayout
import java.text.DateFormat
import java.util.Date
import local.rime.ui.UiStyle

internal class VoiceTermsDialog(
    private val context: Context,
    private val style: UiStyle,
    private val prefs: SharedPreferences,
    private val changed: () -> Unit,
    private val toPhrase: (String) -> Unit = {},
) {
    private fun t(zh: String, en: String) = UiLanguage.text(context, zh, en)
    private fun terms() = DictationEditor.parseTerms(prefs.getString("terms", "").orEmpty())

    val count get() = terms().size
    val hasSuggestions get() = VoiceTermHistory.recent(prefs).length() > 0

    fun showList() {
        val usage = VoiceTermHistory.usage(prefs)
        val entries = terms().entries.sortedWith(compareByDescending<Map.Entry<String, String>> {
            usage.optJSONObject(it.key)?.optLong("hits") ?: 0L
        }.thenBy { it.value })
        val search = EditText(context).apply {
            hint = t("搜听错的字或正确的词", "Search either spelling")
            textSize = 16f
            setSingleLine(true)
            imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        }
        val rows = style.column()
        val content = style.column().apply {
            val edge = style.dp(18)
            setPadding(edge, 0, edge, style.dp(8))
            style.add(this, search, 0)
            addView(ScrollView(context).apply { addView(rows) }, LinearLayout.LayoutParams(-1, style.dp(236)))
        }
        val dialog = AlertDialog.Builder(context).setTitle(t("已保存的词", "Saved words")).setView(content)
            .setNegativeButton(t("完成", "Done"), null).create()
        fun refresh() {
            rows.removeAllViews()
            val query = search.text.toString().trim()
            val matches = entries.filter { it.key.contains(query, true) || it.value.contains(query, true) }
            if (matches.isEmpty()) style.add(rows, style.label(t("没找到这个词", "No matching words"), 15, style.muted, false), 10)
            for ((source, target) in matches) {
                style.add(rows, style.button("$source → $target", false) { dialog.dismiss(); showEditor(source) }, 6)
                val stats = usage.optJSONObject(source) ?: continue
                val date = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(stats.optLong("last")))
                style.add(rows, style.label(t("已用 ${stats.optLong("hits")} 次 · $date", "${stats.optLong("hits")} matches · $date"), 13, style.muted, false), 2)
            }
        }
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = refresh()
            override fun afterTextChanged(s: Editable?) = Unit
        })
        refresh()
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        show(dialog)
    }

    fun showSuggestions() {
        val recent = VoiceTermHistory.recent(prefs)
        val entries = terms()
        val pending = (0 until recent.length()).map { recent.optString(it).split(" → ", limit = 2) }
            .filter { it.size == 2 && it[0] !in entries && !invalid(it[0]) && !invalid(it[1]) }
        if (pending.isEmpty()) {
            show(AlertDialog.Builder(context).setTitle(t("最近的改词建议", "Recent word suggestions"))
                .setMessage(t("暂时没有新建议。你也可以直接添加听错的词。", "No new suggestions yet. You can add a misheard word yourself.")).setPositiveButton(t("完成", "Done"), null).create())
            return
        }
        val selected = BooleanArray(pending.size)
        val dialog = AlertDialog.Builder(context).setTitle(t("选出想记住的写法", "Choose spellings to keep"))
            .setMultiChoiceItems(pending.map { it.joinToString(" → ") }.toTypedArray(), selected) { _, index, value ->
                selected[index] = value
            }
            .setNegativeButton(t("取消", "Cancel"), null)
            .setPositiveButton(t("添加", "Add"), null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val rules = pending.filterIndexed { index, _ -> selected[index] }
                    .joinToString("\n") { (source, target) -> "$source=$target" }
                if (rules.isEmpty()) return@setOnClickListener
                val count = runCatching { mergeTerms(prefs, rules) }.getOrElse {
                    android.widget.Toast.makeText(context, t("请检查是否重复或超过 50 种写法", "Check for duplicates or more than 50 spellings"), android.widget.Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (count > 0) changed()
                dialog.dismiss()
            }
        }
        show(dialog)
    }

    fun showEditor(original: String? = null, suggested: String = "", misheard: String = "") {
        val entries = terms()
        val content = style.column().apply {
            val edge = style.dp(24)
            setPadding(edge, style.dp(6), edge, style.dp(8))
        }
        fun field(label: String, example: String, value: String, action: Int, several: Boolean = false, parent: LinearLayout = content): EditText {
            val edit = EditText(context).apply {
                id = View.generateViewId()
                isSaveEnabled = false
                setSingleLine(!several)
                inputType = InputType.TYPE_CLASS_TEXT or (if (several) InputType.TYPE_TEXT_FLAG_MULTI_LINE else 0)
                if (several) { minLines = 2; maxLines = 4 }
                imeOptions = action or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_EXTRACT_UI
                hint = example
                setText(value)
                textSize = 16f
                setTextColor(style.ink)
                setHintTextColor(style.muted)
                minHeight = style.dp(48)
                val inset = style.dp(12)
                setPadding(inset, style.dp(7), inset, style.dp(7))
                background = StateListDrawable().apply {
                    val active = style.fill(style.control, 11).apply { setStroke(style.dp(1), style.accent) }
                    addState(intArrayOf(android.R.attr.state_focused), active)
                    addState(intArrayOf(), style.fill(style.control, 11))
                }
            }
            val title = style.label(label, 15, style.ink, true).apply { labelFor = edit.id }
            style.add(parent, title, 8)
            style.add(parent, edit, 2)
            return edit
        }
        style.add(content, style.label(t("原稿会保留。点「整理」时，才会用上你填的写法。", "Your original stays intact. Tap Format to use your spelling."), 14, style.muted, false), 4)
        val heard = field(t("听写里出现的字，每行一种", "What you see, one version per line"),
            t("例如\n小雨\n小羽", "For example\nSara\nSera"), original ?: misheard, EditorInfo.IME_ACTION_NONE, true)
        val correct = field(t("你想写成", "What you meant"), t("例如 小宇", "e.g. Sarah"),
            original?.let { entries[it] } ?: suggested, EditorInfo.IME_ACTION_DONE)
        heard.nextFocusForwardId = correct.id
        fun checked(): VoiceFixForm.Checked? {
            val result = VoiceFixForm.check(entries, original, heard.text.toString(), correct.text.toString())
            val line = result.line
            val message = when (result.issue) {
                VoiceFixForm.Issue.MISSING -> t("请先填入听写里出现的字", "Enter the misheard text first")
                VoiceFixForm.Issue.WRONG -> t("第 $line 行请填 2 到 48 个字，不含等号或制表符", "Line $line needs 2–48 characters without = or tabs")
                VoiceFixForm.Issue.RIGHT -> t("写下正确的词，最多 48 个字，不含等号", "Enter the intended word, up to 48 characters without =")
                VoiceFixForm.Issue.SAME -> t("第 $line 行已经是正确写法，删掉这一行就好", "Line $line matches your spelling. Remove it.")
                VoiceFixForm.Issue.TAKEN -> t("第 $line 行已存过，请在「已保存的词」里修改", "Line $line is already saved. Edit it in Saved words.")
                VoiceFixForm.Issue.FULL -> t("最多存 50 种写法。请先删掉不需要的。", "You can save 50 spellings. Remove unused ones first.")
                VoiceFixForm.Issue.STALE -> t("这个词已变更，请重新打开。", "This word has changed. Reopen it.")
                null -> return result
            }
            val field = if (result.issue == VoiceFixForm.Issue.RIGHT) correct else heard
            field.requestFocus()
            field.error = message
            return null
        }
        val exampleBox = style.column().apply { visibility = View.GONE }
        val sample = field(t("试一句，不会保存", "Try a sentence, never saved"), t("例如 约小雨明天见。", "e.g. Meet Sara tomorrow."),
            "", EditorInfo.IME_ACTION_DONE, parent = exampleBox)
        val result = style.label("", 15, style.ink, false).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        fun resetPreview() { result.text = "" }
        listOf(heard, correct, sample).forEach { it.doAfterTextChanged { resetPreview() } }
        fun preview(input: VoiceFixForm.Checked) {
            val raw = sample.text.toString().trim()
            if (raw.isEmpty() || raw.length > 240) {
                sample.error = t("请写一句话，最多 240 个字", "Enter a sentence of up to 240 characters")
                return
            }
            val out = VoiceFixForm.preview(input, raw, prefs.getBoolean(InlineVoice.NORMALIZE_NUMBERS, false),
                prefs.getBoolean(InlineVoice.MIXED_SPACING, true))
            result.text = buildString {
                if (out.raw == out.formatted) append(t("整理后和原稿一样", "Format leaves this unchanged"))
                else append(t("整理后\n${out.formatted}", "After Format\n${out.formatted}"))
                out.suggestion?.let {
                    append(t("\n采用第一条建议后\n$it", "\nWith the first suggestion\n$it"))
                }
            }
            result.post { result.requestRectangleOnScreen(android.graphics.Rect(0, 0, result.width, result.height), false) }
        }
        val tryExample = style.button(t("试试效果", "Try it first"), false) {
            val input = checked() ?: return@button
            exampleBox.visibility = View.VISIBLE
            if (sample.text.isBlank()) {
                val word = input.heard.first()
                sample.setText(t("今天说到$word。", "We talked about $word."))
            }
            preview(input)
        }
        style.add(content, tryExample, 8)
        exampleBox.addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
            if (view.visibility == View.VISIBLE) tryExample.visibility = View.GONE
        }
        style.add(exampleBox, style.button(t("再试一次", "Check sentence"), false) {
            checked()?.let { preview(it) }
        }, 4)
        style.add(exampleBox, result, 8)
        style.add(content, exampleBox, 0)
        val builder = AlertDialog.Builder(context)
            .setTitle(if (original == null) t("添加听错的词", "Add a misheard word") else t("修改听错的词", "Edit a misheard word"))
            .setView(ScrollView(context).apply { addView(content) })
            .setNegativeButton(t("取消", "Cancel"), null)
            .setPositiveButton(t("保存", "Save"), null)
        if (original != null) {
            style.add(content, style.button(t("另存为常用语", "Save as a phrase too"), false) { toPhrase(entries.getValue(original)) }, 8)
            builder.setNeutralButton(t("删除", "Delete")) { _, _ ->
                show(AlertDialog.Builder(context)
                    .setTitle(t("删除这个写法？", "Delete this spelling?"))
                    .setMessage("$original → ${entries[original]}")
                    .setNegativeButton(t("取消", "Cancel")) { _, _ -> showEditor(original) }
                    .setPositiveButton(t("删除", "Delete")) { _, _ ->
                        entries.remove(original)
                        save(entries)
                    }
                    .create())
            }
        }
        val dialog = builder.create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val input = checked() ?: return@setOnClickListener
                if (entries != terms()) {
                    heard.error = t("已保存的词有变化，请重新打开。", "Saved words changed. Please reopen this form.")
                    return@setOnClickListener
                }
                dialog.dismiss()
                save(input.entries)
                val n = input.heard.size
                android.widget.Toast.makeText(context, t("已保存 $n 种写法。下次听写后点「整理」。",
                    "Saved $n spelling(s). Tap Format after dictating."), android.widget.Toast.LENGTH_SHORT).show()
            }
        }
        dialog.window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
        )
        show(dialog)
    }

    private fun show(dialog: AlertDialog) {
        dialog.window?.setBackgroundDrawable(InsetDrawable(style.fill(style.surface, 18), style.dp(12)))
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(style.accent)
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(style.muted)
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.setTextColor(style.record)
    }

    private fun invalid(text: String) = text.any { it == '=' || Character.isISOControl(it.code) }

    private fun save(entries: Map<String, String>) {
        prefs.edit().putString("terms", entries.entries.joinToString("\n") { "${it.key}=${it.value}" }).apply()
        changed()
    }

    companion object {
        fun mergeTerms(prefs: SharedPreferences, rules: String): Int {
            val incoming = DictationEditor.parseTerms(rules.removePrefix("\uFEFF"))
            val entries = DictationEditor.parseTerms(prefs.getString("terms", "").orEmpty())
            val additions = incoming.filterKeys { it !in entries }
            require(entries.size + additions.size <= 50) { "最多可保存 50 种听错的写法。" }
            require(prefs.edit().putString("terms", (entries + additions).entries.joinToString("\n") { "${it.key}=${it.value}" }).commit()) {
                "写法未保存，请重试。"
            }
            return additions.size
        }
    }
}
