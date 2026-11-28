// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.app.AlertDialog
import android.content.Context
import android.text.InputFilter
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ScrollView
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import local.rime.ui.UiStyle

internal object PersonalPhrases {
    const val LIMIT = 2_000
    const val MAX_BYTES = 1_048_576
    data class Entry(val text: String, val code: String, val weight: Int)
    private val codeForm = Regex("[a-zA-Z][a-zA-Z'0-9]{0,63}")
    private const val HEADER = "# Rime table\n# coding: utf-8\n#@/db_name\tsuishen_phrases.txt\n#@/db_type\ttabledb\n"

    private fun store(context: Context) = context.filesDir.resolve("personal-phrases.tsv")

    fun parse(source: String): List<Entry> = source.removePrefix("\uFEFF").lineSequence().mapIndexedNotNull { index, line ->
        if (line.isBlank() || line.startsWith('#')) return@mapIndexedNotNull null
        val fields = line.split('\t')
        val text = fields[0]
        val code = fields.getOrNull(1).orEmpty()
        val weight = if (fields.size == 2) 10 else fields.getOrNull(2)?.toIntOrNull()
        require(fields.size in 2..3 && text.isNotBlank() && text.length <= 128 &&
            text.none { Character.isISOControl(it.code) } && codeForm.matches(code) && weight != null && weight in 1..100
        ) { "第 ${index + 1} 行需要短语、编码和 1 到 100 的权重。各列之间用制表符。" }
        Entry(text, code, weight)
    }.toList().also { entries ->
        require(entries.size <= LIMIT && entries.distinctBy { it.text to it.code }.size == entries.size) {
            "最多保存 $LIMIT 条不同的短语与编码。"
        }
    }

    fun formatted(entries: List<Entry>) = entries.joinToString("") { "${it.text}\t${it.code}\t${it.weight}\n" }
    fun read(context: Context) = store(context).takeIf { it.isFile }?.let { parse(it.readText()) }.orEmpty()
    fun asRimeTable(context: Context) = HEADER + formatted(read(context))

    @Synchronized fun save(context: Context, entries: List<Entry>) {
        val data = formatted(entries)
        parse(data)
        atomicText(store(context), data)
        InputOptions.changed(context)
    }

    @Synchronized fun merge(context: Context, entries: List<Entry>): Int {
        val current = read(context)
        val merged = (current + entries).distinctBy { it.text to it.code }
        if (merged != current) save(context, merged)
        return merged.size - current.size
    }

    @Synchronized fun put(context: Context, previous: Entry?, entry: Entry) {
        save(context, read(context).filterNot {
            it == previous || (it.text == entry.text && it.code == entry.code)
        } + entry)
    }
}

internal class PhrasesDialog(private val context: Context, private val style: UiStyle, private val changed: () -> Unit) {
    private fun t(zh: String, en: String) = UiLanguage.text(context, zh, en)
    fun open() {
        val arrange = style.column().apply {
            val edge = style.dp(16)
            setPadding(edge, style.dp(8), edge, edge)
        }
        val search = field(t("搜索短语或编码", "Search phrases or codes"))
        val rows = style.column()
        style.add(arrange, search, 3)
        val dialog = AlertDialog.Builder(context).setTitle(t("自定义短语", "Custom phrases"))
            .setView(ScrollView(context).apply { addView(arrange) })
            .setNegativeButton(t("关闭", "Close"), null)
            .setPositiveButton(t("添加", "Add")) { _, _ -> edit() }.create()
        style.add(arrange, style.button(t("批量删除", "Delete matching phrases"), false) {
            val query = search.text.toString().trim()
            val matched = matching(query)
            if (matched.isEmpty()) return@button
            AlertDialog.Builder(context).setTitle(t("删除筛出的 ${matched.size} 条短语？", "Delete ${matched.size} matching phrases?"))
                .setMessage(t("部署后，这些自定义短语将从候选中移除。", "Deploy the dictionary to remove these custom phrases from candidates."))
                .setNegativeButton(t("取消", "Cancel"), null).setPositiveButton(t("删除", "Delete")) { _, _ ->
                    save(PersonalPhrases.read(context) - matched.toSet())
                    dialog.dismiss()
                    open()
                }.show()
        }, 6)
        style.add(arrange, rows, 6)
        fun refresh() {
            rows.removeAllViews()
            val matched = matching(search.text.toString().trim())
            style.add(rows, style.label(if (matched.size > 80) t("共 ${matched.size} 条，先显示前 80 条。", "Showing the first 80 of ${matched.size} entries.")
                else t("共 ${matched.size} 条 · 按权重排序", "${matched.size} entries · Sorted by weight"), 14, style.muted, false), 3)
            for (entry in matched.take(80)) {
                style.add(rows, style.button("${entry.text}  ·  ${entry.code}  ·  ${entry.weight}", false) {
                    dialog.dismiss()
                    edit(entry)
                }, 4)
            }
        }
        search.doAfterTextChanged { refresh() }
        refresh()
        dialog.show()
    }

    fun edit(entry: PersonalPhrases.Entry? = null, suggestedText: String = "", suggestedCode: String = "") {
        val form = style.column().apply {
            val edge = style.dp(16)
            setPadding(edge, style.dp(4), edge, edge)
        }
        val text = field(t("短语", "Phrase"), entry?.text ?: suggestedText.take(128))
        val code = field(t("编码，如 qukuaidi", "Code, e.g. qukuaidi"), entry?.code ?: suggestedCode)
        val weight = field(t("权重 1–100", "Weight (1–100)"), (entry?.weight ?: 10).toString()).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
        }
        listOf(text, code, weight).forEach { style.add(form, it, 6) }
        val builder = AlertDialog.Builder(context).setTitle(if (entry == null) t("添加自定义短语", "Add custom phrase") else t("编辑自定义短语", "Edit custom phrase"))
            .setView(form).setNegativeButton(t("取消", "Cancel"), null).setPositiveButton(t("保存", "Save"), null)
        if (entry != null) builder.setNeutralButton(t("删除", "Delete")) { _, _ ->
            AlertDialog.Builder(context).setTitle(t("删除「${entry.text}」？", "Delete “${entry.text}”?")).setNegativeButton(t("取消", "Cancel"), null)
                .setPositiveButton(t("删除", "Delete")) { _, _ -> save(PersonalPhrases.read(context) - entry) }.show()
        }
        val dialog = builder.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            try {
                val input = "${text.text.toString().trim()}\t${code.text.toString().trim()}\t${weight.text}"
                val new = PersonalPhrases.parse(input).single()
                PersonalPhrases.put(context, entry, new)
                saved()
                dialog.dismiss()
            } catch (error: IllegalArgumentException) {
                code.error = error.message
            }
        }
    }

    private fun matching(query: String) = PersonalPhrases.read(context).filter {
        it.text.contains(query, ignoreCase = true) || it.code.contains(query, ignoreCase = true)
    }.sortedByDescending { it.weight }

    private fun save(entries: List<PersonalPhrases.Entry>) {
        PersonalPhrases.save(context, entries)
        saved()
    }

    private fun saved() {
        changed()
        Toast.makeText(context, t("已保存，部署后生效", "Saved. Deploy the dictionary to apply."), Toast.LENGTH_SHORT).show()
    }

    private fun field(label: String, value: String = "") = EditText(context).apply {
        hint = label
        setText(value)
        setSingleLine()
        filters = arrayOf(InputFilter.LengthFilter(128))
        imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_EXTRACT_UI
    }
}
