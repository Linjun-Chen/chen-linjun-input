// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.app.AlertDialog
import android.content.Context
import android.net.Uri
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.osfans.trime.unified.LearningSync.Dictionary
import com.osfans.trime.unified.LearningSync.UserWord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import local.rime.ui.UiStyle
import java.io.IOException

internal class UserDictionaryPanel(
    private val activity: ComponentActivity,
    private val rebuild: () -> Unit,
) {
    private fun t(zh: String, en: String) = UiLanguage.text(activity, zh, en)
    private val importers = Dictionary.entries.associateWith { dictionary ->
        activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) withPage(dictionary) { page -> page.load(t("正在导入…", "Importing…")) {
                val count = LearningSync.importUserWords(activity, dictionary, uri)
                t("已导入或更新 $count 条。", "Imported or updated $count entries.")
            } }
        }
    }

    private val exporters = Dictionary.entries.associateWith { dictionary ->
        activity.registerForActivityResult(ActivityResultContracts.CreateDocument("text/tab-separated-values")) { uri ->
            if (uri != null) export(dictionary, uri)
        }
    }

    private var page: WordsPage? = null

    private fun withPage(dictionary: Dictionary, operation: (WordsPage) -> Unit) {
        val current = page?.takeIf { it.dictionary == dictionary && it.visible }
            ?: show(dictionary, load = false)
        operation(current)
    }

    fun open() {
        if (PrivacyControls.enabled) {
            AlertDialog.Builder(activity).setMessage(t("请退出隐私模式后使用用户词典。", "Exit private mode to use the user dictionary."))
                .setPositiveButton(t("关闭", "Close"), null).show()
            return
        }
        show(Dictionary.CHINESE)
    }

    private fun show(dictionary: Dictionary, load: Boolean = true): WordsPage {
        page?.dismiss()
        return WordsPage(dictionary).also {
            page = it
            if (load) it.load(t("正在读取词频…", "Loading learned words…"))
        }
    }

    private fun export(dictionary: Dictionary, uri: Uri) = withPage(dictionary) { page ->
        page.load(t("正在导出…", "Exporting…")) {
            LearningSync.exportUserWords(activity, dictionary, uri)
            t("已导出并回读校验。", "Exported and verified.")
        }
    }

    private inner class WordsPage(val dictionary: Dictionary) {
        private val style = UiStyle(activity)
        private val root = style.column().apply {
            val inset = style.dp(16)
            setPadding(inset, 0, inset, inset)
            isFocusableInTouchMode = true
        }
        private val search = EditText(activity).apply {
            hint = t("搜索词语或编码", "Search words or codes")
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            setSingleLine()
        }
        private val summary = style.label("", 14, style.muted, false)
        private val result = style.label("", 14, style.muted, false)
        private val list = ListView(activity).apply {
            itemsCanFocus = true
            isFocusable = false
            divider = null
        }
        private val selected = linkedSetOf<UserWord>()
        private var words = emptyList<UserWord>()
        private var orderedByText = words
        private var matches = words
        private var byCount = true
        private var loading = false
        private val adapter = WordsAdapter()
        private val delete = style.button(t("移除所选", "Remove selected"), false) { confirmRemoval() }
        private val tools = style.button(t("词典工具", "Dictionary tools"), false) { showTools() }
        private val languages = Dictionary.entries.map { item ->
            style.button(item.label(activity), item == dictionary) { show(item) }
        }
        private val order = style.button(t("按词频", "By frequency"), false) {
            byCount = !byCount
            update()
        }
        private val dialog: AlertDialog
        val visible get() = dialog.isShowing

        init {
            root.addView(row(languages + order))
            style.add(root, search, 4)
            style.add(root, summary, 6)
            style.add(root, result, 3)
            list.adapter = adapter
            root.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
            style.add(root, row(listOf(tools, delete)), 4)
            search.doAfterTextChanged {
                selected.clear()
                update()
            }
            dialog = AlertDialog.Builder(activity).setTitle(t("用户词典", "User dictionary")).setView(root)
                .setPositiveButton(t("关闭", "Close"), null).show()
            dialog.setOnDismissListener { if (page === this) page = null }
            dialog.window?.apply {
                setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
                val screen = activity.resources.displayMetrics
                setLayout(minOf(screen.widthPixels - style.dp(24), style.dp(600)),
                    minOf((screen.heightPixels * .88f).toInt(), style.dp(660)))
            }
            root.requestFocus()
            update()
        }

        fun dismiss() = dialog.dismiss()

        private fun row(buttons: List<Button>) = LinearLayout(activity).apply {
            buttons.forEachIndexed { index, button ->
                val layout = LinearLayout.LayoutParams(0, -2, 1f)
                layout.marginStart = if (index == 0) 0 else style.dp(6)
                addView(button, layout)
            }
        }

        private fun hideSearch() {
            val manager = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            search.windowToken?.let { manager.hideSoftInputFromWindow(it, 0) }
            search.clearFocus()
            root.requestFocus()
        }

        fun load(message: String, operation: (suspend () -> String)? = null) {
            if (loading) return
            hideSearch()
            loading = true
            result.text = message
            update()
            activity.lifecycleScope.launch {
                try {
                    val hidden = withTimeoutOrNull(1500) {
                        while (PrivacyControls.keyboardActive) delay(30)
                        true
                    }
                    if (hidden != true) throw IOException(t("请收起键盘后重试。", "Close the keyboard and try again."))
                    val feedback = operation?.invoke()
                    selected.clear()
                    val entries = LearningSync.userWords(dictionary)
                    val orders = withContext(Dispatchers.Default) {
                        val byText = compareBy(UserWord::text, UserWord::code)
                        entries.sortedWith(compareByDescending(UserWord::count).then(byText)) to
                            entries.sortedWith(byText)
                    }
                    words = orders.first
                    orderedByText = orders.second
                    result.text = feedback.orEmpty()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    result.text = LearningSync.errorMessage(error)
                } finally {
                    loading = false
                    update()
                }
            }
        }

        private fun update() {
            val query = search.text.toString().trim()
            val ordered = if (byCount) words else orderedByText
            matches = if (query.isEmpty()) ordered else ordered.filter {
                it.text.contains(query, ignoreCase = true) || it.code.contains(query, ignoreCase = true)
            }
            summary.text = when {
                loading -> t("${dictionary.label(activity)}词典", "${dictionary.label(activity)} dictionary")
                words.isEmpty() -> t("${dictionary.label(activity)}暂无学习词。选词后可刷新，或导入 TSV。", "No learned ${dictionary.label(activity)} words. Select candidates and refresh, or import a TSV.")
                matches.isEmpty() -> t("没有匹配的词语", "No matching words")
                else -> t("${dictionary.label(activity)} · ${matches.size}/${words.size} 条 · 已选 ${selected.size} 条", "${dictionary.label(activity)} · ${matches.size} of ${words.size} entries · ${selected.size} selected")
            }
            result.visibility = if (result.text.isNullOrEmpty()) View.GONE else View.VISIBLE
            search.isEnabled = !loading
            order.text = if (byCount) t("按词频", "By frequency") else t("按词语", "By word")
            order.isEnabled = !loading
            for ((index, button) in languages.withIndex()) {
                button.isEnabled = !loading && Dictionary.entries[index] != dictionary
            }
            tools.isEnabled = !loading
            delete.isEnabled = !loading && selected.isNotEmpty()
            adapter.notifyDataSetChanged()
        }

        private fun confirmRemoval() {
            hideSearch()
            val pending = selected.toList()
            AlertDialog.Builder(activity).setTitle(t("移除选中的 ${pending.size} 条学习记录？", "Remove ${pending.size} selected learning records?"))
                .setMessage(t("此操作只影响当前语言的学习记录。基础词库仍可使用。", "Removes learned entries in this language. The base dictionary remains available."))
                .setNegativeButton(t("取消", "Cancel"), null)
                .setPositiveButton(t("移除", "Remove")) { _, _ -> load(t("正在移除…", "Removing…")) {
                    val count = LearningSync.editUserWords(activity, dictionary, pending) { -1 }
                    t("已移除并回读 $count 条。", "Removed and verified $count entries.")
                } }.show()
        }

        private fun adjust(word: UserWord) {
            if (loading) return
            hideSearch()
            val dialog = AlertDialog.Builder(activity).setTitle(word.text)
                .setMessage(t("${word.code} · 当前词频 ${word.count}\n调整本机词频。同步时仍按所选合并规则交换。", "${word.code} · Count ${word.count}\nChange this device’s count. Sync still follows your selected merge rule."))
                .setNegativeButton(t("关闭", "Close"), null)
                .setNeutralButton(t("降低词频", "Lower frequency")) { _, _ -> adjust(word, -1) }
                .setPositiveButton(t("提升词频", "Raise frequency")) { _, _ -> adjust(word, 1) }.show()
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).isEnabled = word.count > 1
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = word.count < Int.MAX_VALUE - 1
        }

        private fun adjust(word: UserWord, increment: Int) = load(t("正在调整词频…", "Updating frequency…")) {
            LearningSync.editUserWords(activity, dictionary, listOf(word)) { it.count + increment }
            t("已回读新词频 ${word.count + increment}。", "Verified new count ${word.count + increment}.")
        }

        private fun showTools() {
            hideSearch()
            AlertDialog.Builder(activity).setTitle(t("词典工具", "Dictionary tools"))
                .setItems(arrayOf(t("刷新词典", "Refresh dictionary"), t("导入 TSV", "Import TSV"), t("导出 TSV", "Export TSV"), t("重建索引", "Rebuild index"))) { _, index ->
                    when (index) {
                        0 -> load(t("正在刷新…", "Refreshing…"))
                        1 -> AlertDialog.Builder(activity).setTitle(t("导入${dictionary.label(activity)}词频", "Import learned ${dictionary.label(activity)} words"))
                            .setMessage(t("选择 UTF-8 TSV。每行是词语、编码和可选次数，以 Tab 分隔。同编码保留较高次数。", "Choose a UTF-8 TSV with a word, a code and an optional count per line. Duplicate entries keep the higher count."))
                            .setNegativeButton(t("取消", "Cancel"), null)
                            .setPositiveButton(t("选择文件", "Choose file")) { _, _ -> importers.getValue(dictionary).launch(arrayOf("*/*")) }
                            .show()
                        2 -> exporters.getValue(dictionary).launch("${dictionary.database}-learning.tsv")
                        3 -> AlertDialog.Builder(activity).setTitle(t("重建输入索引？", "Rebuild input index?"))
                            .setMessage(t("重新部署方案、编码和短语。完成后会显示耗时和警告。", "Redeploy schemes, codes and phrases, then show the time taken and any warnings."))
                            .setNegativeButton(t("取消", "Cancel"), null)
                            .setPositiveButton(t("重建", "Rebuild")) { _, _ -> dismiss(); rebuild() }.show()
                    }
                }.show()
        }

        private inner class WordsAdapter : BaseAdapter() {
            override fun getCount() = matches.size
            override fun getItem(position: Int) = matches[position]
            override fun getItemId(position: Int) = position.toLong()

            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val item = getItem(position)
                val controls = (convertView as? LinearLayout) ?: LinearLayout(activity).apply {
                    addView(CheckBox(activity), LinearLayout.LayoutParams(style.dp(48), style.dp(50)))
                    addView(style.button("", false) {}, LinearLayout.LayoutParams(0, -2, 1f).apply {
                        topMargin = style.dp(3)
                        bottomMargin = style.dp(3)
                    })
                }
                (controls.getChildAt(0) as CheckBox).apply {
                    setOnCheckedChangeListener(null)
                    isChecked = item in selected
                    isEnabled = !loading
                    contentDescription = t("选择 ${item.text} ${item.code}", "Select ${item.text} ${item.code}")
                    setOnCheckedChangeListener { _, checked ->
                        if (checked) selected.add(item) else selected.remove(item)
                        summary.text = t("${dictionary.label(activity)} · ${matches.size}/${words.size} 条 · 已选 ${selected.size} 条", "${dictionary.label(activity)} · ${matches.size} of ${words.size} entries · ${selected.size} selected")
                        delete.isEnabled = selected.isNotEmpty()
                    }
                }
                (controls.getChildAt(1) as Button).apply {
                    text = "${item.text} · ${item.code} · ${item.count}"
                    isEnabled = !loading
                    setOnClickListener { adjust(item) }
                }
                return controls
            }
        }
    }
}
