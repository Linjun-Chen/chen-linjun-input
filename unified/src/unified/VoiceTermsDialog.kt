// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.StateListDrawable
import android.text.InputFilter
import android.text.InputType
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ScrollView
import local.rime.ui.UiStyle

internal class VoiceTermsDialog(
    private val context: Context,
    private val style: UiStyle,
    private val prefs: SharedPreferences,
    private val changed: () -> Unit,
) {
    private fun terms() = DictationEditor.parseTerms(prefs.getString("terms", "").orEmpty())

    val count get() = terms().size

    fun showList() {
        val entries = terms().entries.toList()
        show(AlertDialog.Builder(context)
            .setTitle("已添加的术语")
            .setItems(entries.map { "${it.key} → ${it.value}" }.toTypedArray()) { _, index ->
                showEditor(entries[index].key)
            }
            .setNegativeButton("关闭", null)
            .create())
    }

    fun showEditor(original: String? = null) {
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
        val heard = field("识别成了", "例如 小狼嚎", original.orEmpty(), EditorInfo.IME_ACTION_NEXT)
        val correct = field("应该写成", "例如 小狼毫", original?.let { entries[it] }.orEmpty(), EditorInfo.IME_ACTION_DONE)
        heard.nextFocusForwardId = correct.id
        val builder = AlertDialog.Builder(context)
            .setTitle(if (original == null) "添加语音术语" else "编辑语音术语")
            .setView(ScrollView(context).apply { addView(content) })
            .setNegativeButton("取消", null)
            .setPositiveButton("保存", null)
        if (original != null) {
            builder.setNeutralButton("删除") { _, _ ->
                show(AlertDialog.Builder(context)
                    .setTitle("删除这条术语？")
                    .setMessage("$original → ${entries[original]}")
                    .setNegativeButton("取消") { _, _ -> showEditor(original) }
                    .setPositiveButton("删除") { _, _ ->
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
                    heard.error = "填写 2 到 48 个字符，避开等号"
                    heard.requestFocus()
                    return@setOnClickListener
                }
                if (target.isEmpty() || source == target || invalid(target)) {
                    correct.error = "填写不同的写法，避开等号"
                    correct.requestFocus()
                    return@setOnClickListener
                }
                if (source != original && source in entries) {
                    heard.error = "这个识别写法已存在"
                    heard.requestFocus()
                    return@setOnClickListener
                }
                if (original == null && entries.size >= 50) {
                    heard.error = "最多保存 50 条术语"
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
}
