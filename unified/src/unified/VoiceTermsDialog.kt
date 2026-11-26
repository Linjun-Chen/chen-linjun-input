// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.StateListDrawable
import android.text.InputFilter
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

    fun showList() {
        val usage = VoiceTermHistory.usage(prefs)
        val entries = terms().entries.sortedWith(compareByDescending<Map.Entry<String, String>> {
            usage.optJSONObject(it.key)?.optLong("hits") ?: 0L
        }.thenBy { it.value })
        val search = EditText(context).apply {
            hint = t("搜索识别写法或正确写法", "Search original or corrected terms")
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
        val dialog = AlertDialog.Builder(context).setTitle(t("语音术语", "Voice terms")).setView(content)
            .setNegativeButton(t("完成", "Done"), null).create()
        fun refresh() {
            rows.removeAllViews()
            val query = search.text.toString().trim()
            val matches = entries.filter { it.key.contains(query, true) || it.value.contains(query, true) }
            if (matches.isEmpty()) style.add(rows, style.label(t("没有匹配的术语", "No matching terms"), 15, style.muted, false), 10)
            for ((source, target) in matches) {
                style.add(rows, style.button("$source → $target", false) { dialog.dismiss(); showEditor(source) }, 6)
                val stats = usage.optJSONObject(source) ?: continue
                val date = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(stats.optLong("last")))
                style.add(rows, style.label(t("命中 ${stats.optLong("hits")} 次 · $date", "${stats.optLong("hits")} matches · $date"), 13, style.muted, false), 2)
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
            show(AlertDialog.Builder(context).setTitle(t("最近术语建议", "Recent term suggestions"))
                .setMessage(t("听写预览出现可修正的术语后，会在这里显示。", "Term corrections suggested during dictation appear here.")).setPositiveButton(t("完成", "Done"), null).create())
            return
        }
        val selected = BooleanArray(pending.size)
        val dialog = AlertDialog.Builder(context).setTitle(t("选择要记住的术语", "Choose a term to remember"))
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
                val count = runCatching { mergeTerms(prefs, rules) }.getOrElse {
                    android.widget.Toast.makeText(context, it.message, android.widget.Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (count > 0) changed()
                dialog.dismiss()
            }
        }
        show(dialog)
    }

    fun showEditor(original: String? = null, suggested: String = "") {
        val entries = terms()
        val content = style.column().apply {
            val edge = style.dp(24)
            setPadding(edge, style.dp(6), edge, style.dp(8))
        }
        fun field(label: String, example: String, value: String, action: Int): EditText {
            val edit = EditText(context).apply {
                id = View.generateViewId()
                inputType = InputType.TYPE_CLASS_TEXT
                setSingleLine(true)
                imeOptions = action or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_EXTRACT_UI
                filters = arrayOf(InputFilter.LengthFilter(48))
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
            style.add(content, title, 8)
            style.add(content, edit, 2)
            return edit
        }
        val heard = field(t("识别成了", "Recognized as"), t("例如 小狼嚎", "e.g. rim"), original.orEmpty(), EditorInfo.IME_ACTION_NEXT)
        val correct = field(t("应该写成", "Correct spelling"), t("例如 小狼毫", "e.g. Rime"), original?.let { entries[it] } ?: suggested.take(48), EditorInfo.IME_ACTION_DONE)
        heard.nextFocusForwardId = correct.id
        val builder = AlertDialog.Builder(context)
            .setTitle(if (original == null) t("添加语音术语", "Add a voice term") else t("编辑语音术语", "Edit voice term"))
            .setView(ScrollView(context).apply { addView(content) })
            .setNegativeButton(t("取消", "Cancel"), null)
            .setPositiveButton(t("保存", "Save"), null)
        if (original != null) {
            style.add(content, style.button(t("同时加到拼音短语", "Also add to Pinyin phrases"), false) { toPhrase(entries.getValue(original)) }, 8)
            builder.setNeutralButton(t("删除", "Delete")) { _, _ ->
                show(AlertDialog.Builder(context)
                    .setTitle(t("删除这条术语？", "Delete this term?"))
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
                val source = heard.text.toString().trim()
                val target = correct.text.toString().trim()
                if (source.length < 2 || invalid(source)) {
                    heard.error = t("填写 2 到 48 个字符，避开等号", "Enter 2 to 48 characters with no equals sign")
                    heard.requestFocus()
                    return@setOnClickListener
                }
                if (target.isEmpty() || source == target || invalid(target)) {
                    correct.error = t("填写不同的写法，避开等号", "Enter a different spelling with no equals sign")
                    correct.requestFocus()
                    return@setOnClickListener
                }
                if (source != original && source in entries) {
                    heard.error = t("这个识别写法已存在", "This recognized spelling already exists")
                    heard.requestFocus()
                    return@setOnClickListener
                }
                if (original == null && entries.size >= 50) {
                    heard.error = t("最多保存 50 条术语", "Up to 50 terms can be saved")
                    heard.requestFocus()
                    return@setOnClickListener
                }
                if (original != null && original != source) entries.remove(original)
                entries[source] = target
                dialog.dismiss()
                save(entries)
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
            require(entries.size + additions.size <= 50) { "最多可保存 50 条语音术语。" }
            require(prefs.edit().putString("terms", (entries + additions).entries.joinToString("\n") { "${it.key}=${it.value}" }).commit()) {
                "术语未保存，请重试。"
            }
            return additions.size
        }
    }
}
