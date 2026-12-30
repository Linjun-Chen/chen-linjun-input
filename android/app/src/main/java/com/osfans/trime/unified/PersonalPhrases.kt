// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.app.AlertDialog
import android.content.Context
import android.text.InputFilter
import android.text.InputType
import android.view.View
import android.widget.LinearLayout
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    internal fun canSuggest(text: String, code: String): Boolean =
        validText(text) && codeForm.matches(code)

    private fun validText(text: String) = text.isNotBlank() && text.length <= 128 &&
        text.none { Character.isISOControl(it.code) }

    private const val HEADER = "# Rime table\n# coding: utf-8\n#@/db_name\tsuishen_phrases.txt\n#@/db_type\ttabledb\n"

    private fun store(context: Context) = context.filesDir.resolve("personal-phrases.tsv")

    fun parse(source: String): List<Entry> = source.removePrefix("\uFEFF").lineSequence().mapIndexedNotNull { index, line ->
        if (line.isBlank() || line.startsWith('#')) return@mapIndexedNotNull null
        val fields = line.split('\t')
        val text = fields[0]
        val code = fields.getOrNull(1).orEmpty()
        val weight = if (fields.size == 2) 10 else fields.getOrNull(2)?.toIntOrNull()
        require(fields.size in 2..3 && validText(text) &&
            (codeForm.matches(code) || (fields.size == 3 && code.isEmpty())) && weight != null && weight in 1..100
        ) { "请检查第 ${index + 1} 行。第一列是内容，第二列是简写，第三列是 1 到 100 的排序数字。" }
        Entry(text, code, weight)
    }.toList().also { entries ->
        require(entries.size <= LIMIT && entries.distinctBy { it.text to it.code }.size == entries.size) {
            "同一句话和简写只能保存一次，最多 $LIMIT 条。"
        }
    }

    fun formatted(entries: List<Entry>) = entries.joinToString("") { "${it.text}\t${it.code}\t${it.weight}\n" }
    fun read(context: Context) = store(context).takeIf { it.isFile }?.let { parse(it.readText()) }.orEmpty()
    // Tap-only replies stay in the local collection and never enter the typing dictionary.
    fun shortcutTable(entries: List<Entry>) = HEADER + formatted(entries.filter { it.code.isNotEmpty() })
    fun asRimeTable(context: Context) = shortcutTable(read(context))

    @Synchronized fun suggestions(context: Context, before: String): List<String> {
        val approved = InputOptions.approvedReplies(context)
        if (approved.isEmpty() || !InputOptions.chineseReplies(context)) return emptyList()
        return ReplyChoice.select(before, approved, read(context).map { it.text })
    }

    @Synchronized fun storeWithChoice(context: Context, old: Entry?, entry: Entry, show: Boolean, start: Boolean) {
        val selected = InputOptions.approvedReplies(context)
        val id = ReplyChoice.id(entry.text)
        val canShow = show && ReplyChoice.preview(entry.text) != null
        if (!canShow && id in selected) InputOptions.setApprovedReplies(context, selected - id)
        put(context, old, entry)
        if (canShow) {
            val after = InputOptions.approvedReplies(context)
            InputOptions.setApprovedReplies(context, after + id, start && selected.isEmpty())
        }
    }

    @Synchronized fun save(context: Context, entries: List<Entry>) {
        val data = formatted(entries)
        require(parse(data) == entries && data.toByteArray().size <= MAX_BYTES)
        val previous = read(context)
        val updateShortcuts = shortcutTable(previous) != shortcutTable(entries)
        val selected = InputOptions.approvedReplies(context)
        if (selected.isNotEmpty()) {
            val keep = ReplyChoice.keepAfterEdit(selected, previous.map { it.text }, entries.map { it.text })
            if (keep != selected) InputOptions.setApprovedReplies(context, keep)
        }
        atomicText(store(context), data)
        if (updateShortcuts) InputOptions.changed(context)
    }

    @Synchronized fun merge(context: Context, entries: List<Entry>): Int {
        val current = read(context)
        val merged = (current + entries).distinctBy { it.text to it.code }
        if (merged != current) save(context, merged)
        return merged.size - current.size
    }

    @Synchronized fun addExamples(
        context: Context, selected: Set<ReplyShelf.Example>, letters: Boolean, shown: List<Entry>
    ) {
        val current = read(context)
        save(context, ReplyShelf.checkedMerge(current, selected, letters, shown))
    }

    @Synchronized fun addBatch(context: Context, source: String, preview: PhraseTools.Batch, letters: Boolean = false): Int {
        val all = read(context)
        val current = if (letters) PhraseTools.withLetters(source, all) else PhraseTools.pasted(source, all)
        require(current == preview && current.fits)
        save(context, all + current.newEntries)
        return current.newEntries.size
    }

    @Synchronized fun acceptDraft(context: Context, original: List<Entry>, draft: String, shown: PhraseTools.Batch) {
        val next = DraftShortcuts.confirm(original, read(context), draft, shown, PrivacyControls.blocksHistory)
        save(context, next)
    }

    @Synchronized fun put(context: Context, previous: Entry?, entry: Entry) {
        val all = read(context)
        require(previous == null || previous in all)
        require(all.none { it != previous && it.text == entry.text && it.code == entry.code })
        save(context, all.filterNot { it == previous } + entry)
    }

    @Synchronized fun remove(context: Context, matched: Set<Entry>) {
        val all = read(context)
        require(all.containsAll(matched))
        save(context, all - matched)
    }
}

internal object ReplyPractice {
    private val valid = Regex("[a-zA-Z][a-zA-Z0-9']{0,63}")
    data class Result(val lines: List<String> = emptyList(), val total: Int = 0,
        val next: String? = null, val invalid: Boolean = false)

    fun lookup(saved: List<PersonalPhrases.Entry>, value: String): Result {
        val key = value.trim()
        if (key.isEmpty()) return Result()
        if (!valid.matches(key)) return Result(invalid = true)
        val same = saved.filter { it.code.equals(key, ignoreCase = true) }
        if (same.isNotEmpty()) {
            val unique = same.sortedByDescending { it.weight }.map { it.text }.distinct()
            return Result(lines = unique.take(3), total = unique.size)
        }
        val possible = saved.asSequence().map { it.code.lowercase(java.util.Locale.ROOT) }
            .filter { it.startsWith(key, ignoreCase = true) }.distinct().take(2).toList()
        return Result(next = possible.singleOrNull()?.drop(key.length))
    }
}

/** Start a new reply with the words alone. Never copy a shortcut, priority or permission. */
internal object ReplyCopy {
    fun draft(source: PersonalPhrases.Entry, blocked: Boolean): String? =
        source.text.takeUnless { blocked || it.isBlank() || it.length > 128 }

    fun changed(original: String, reply: String) = original.trim() != reply.trim()
}

internal class PhrasesDialog(
    private val context: Context,
    private val style: UiStyle,
    private val changed: () -> Unit,
    private val applyShortcuts: (() -> Unit)? = null,
) {
    private fun t(zh: String, en: String) = UiLanguage.text(context, zh, en)
    private fun nextStep(letters: String = "") = ShortcutGuide.next(
        InputOptions.fullShortcuts(context), InputOptions.flyShortcuts(context),
        !UiLanguage.usesChinese(context), letters, InputOptions.flySavedFirst(context),
    )
    private fun panel() = style.column().apply {
        setPadding(style.dp(20), style.dp(8), style.dp(20), style.dp(14))
    }
    private fun hint(box: LinearLayout, label: String) =
        style.add(box, style.label(label, 14, style.muted, false), 6)
    private fun info(box: LinearLayout, label: String) =
        style.add(box, style.label(label, 15, style.ink, true), 12)

    private fun load(): List<PersonalPhrases.Entry>? = try {
        PersonalPhrases.read(context)
    } catch (_: Exception) {
        Toast.makeText(context, t("暂时读不到常用语，原文件已保留。", "Can’t read your phrases. The file has been kept."), Toast.LENGTH_LONG).show()
        null
    }


    fun learnReply() {
        val root = panel().apply { isSaveEnabled = false }
        val scroll = ScrollView(context).apply { addView(root) }
        val dialog = AlertDialog.Builder(context).setTitle(t("练习存一句", "Practice saving a reply"))
            .setView(scroll).setNegativeButton(t("关闭", "Close"), null).create()
        val example = ReplyLesson.example(!UiLanguage.usesChinese(context))
        val entry = field(example, example, Int.MAX_VALUE).apply {
            isSaveEnabled = false
            setSelectAllOnFocus(true)
            contentDescription = t("练习用的句子", "Practice reply")
            if (android.os.Build.VERSION.SDK_INT >= 26) importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        }
        var preview: ReplyLesson.Preview? = null
        var revision = 0

        fun paint() {
            val current = ++revision
            val step = preview
            root.removeAllViews()
            fun button(caption: String, primary: Boolean = false, click: () -> Unit) {
                style.add(root, style.button(caption, primary) {
                    if (current == revision && dialog.isShowing) click()
                }, 10)
            }
            fun advance() {
                if (step == null) return
                preview = step.tap(step.page)
                paint()
            }
            val blocked = PrivacyControls.blocksHistory
            if (blocked && (step?.reply ?: entry.text.toString()) != example) {
                preview = null
                entry.setText(example)
                paint()
                return
            }
            val stage = when (step?.page) {
                null -> t("先选一句话", "Start with a reply")
                ReplyLesson.Page.TOOLS -> t("1 / 3  打开工具", "1 / 3  Open Tools")
                ReplyLesson.Page.PHRASES -> t("2 / 3  找到常用语", "2 / 3  Open Phrases")
                ReplyLesson.Page.CHOOSE -> t("3 / 3  点一下这句话", "3 / 3  Tap the reply")
                ReplyLesson.Page.INSERTED -> t("填好了，还没发送", "Inserted, ready to review")
            }
            val title = style.label(stage, 17, style.ink, true).apply {
                accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            }
            style.add(root, title, 6)
            if (step == null) {
                hint(root, if (blocked) t("隐私模式或密码框里只练习例句，不能保存。", "In private mode or a password field, only the example is available. Saving is off.")
                    else t("用这句试试，或点一下换成自己的话。先练习，最后再决定存不存。", "Try the example or tap to write your own. Decide at the end whether to save."))
                entry.isEnabled = !blocked
                style.add(root, entry, 10)
                button(t("开始练习", "Start practice"), true) {
                    val next = ReplyLesson.start(entry.text.toString())
                    if (next == null) {
                        entry.error = t("写一句 128 字以内的话，别换行，也别用 # 开头。", "Use one line of up to 128 characters. Don't start with #.")
                        entry.requestFocus()
                    } else {
                        entry.error = null
                        context.getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                            .hideSoftInputFromWindow(entry.windowToken, 0)
                        entry.clearFocus()
                        preview = next
                        paint()
                    }
                }
                hint(root, t("不会发消息。关闭练习就会清掉未保存的内容。", "No messages are sent. Closing discards the unsaved draft."))
                return
            }
            hint(root, t("练习输入框", "Practice message"))
            style.add(root, style.label(step.draft.ifEmpty { t("这里还是空的", "Nothing here yet") },
                16, if (step.draft.isEmpty()) style.muted else style.ink, false).apply {
                val pad = style.dp(14)
                setPadding(pad, pad, pad, pad)
                background = style.fill(style.control, 12)
                isSaveEnabled = false
            }, 6)
            when (step.page) {
                ReplyLesson.Page.TOOLS -> button(t("工具", "Tools"), true, ::advance)
                ReplyLesson.Page.PHRASES -> button(t("常用语", "Phrases"), true, ::advance)
                ReplyLesson.Page.CHOOSE -> button(step.reply, true, ::advance)
                ReplyLesson.Page.INSERTED -> {
                    hint(root, t("这只是练习。聊天时点「工具 → 常用语」，选一句，检查后自己发送。", "This was a preview. In a chat, tap Tools → Phrases, choose your reply and review it before sending."))
                    button(t("撤回这句", "Undo insertion")) {
                        preview = step.back()
                        paint()
                    }
                    if (blocked) hint(root, t("隐私模式或密码框里不能保存。", "Saving is off in private mode and password fields."))
                    else {
                        hint(root, t("存到手机后可以直接点选，不用记字母。", "Save on this phone to use it with a tap. No shortcut needed."))
                        button(t("保存到我的常用语", "Save to My phrases"), true) {
                            if (PrivacyControls.blocksHistory) {
                                paint()
                                return@button
                            }
                            val saved = load() ?: return@button
                            val batch = step.selection(saved, PrivacyControls.blocksHistory)
                            if (batch == null) {
                                val message = when {
                                    PrivacyControls.blocksHistory -> t("当前不能保存。", "Saving is unavailable here.")
                                    saved.any { it.text.trim() == step.reply } -> t("这句已经存过了，直接去「工具 → 常用语」就能用。", "Already saved. Use it in Tools → Phrases.")
                                    else -> t("常用语已满，请先删掉不用的句子。", "Your phrases are full. Remove an unused reply first.")
                                }
                                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                            } else if (store {
                                check(!PrivacyControls.blocksHistory)
                                PersonalPhrases.addBatch(context, step.reply, batch)
                            }) {
                                dialog.dismiss()
                                done(batch.newEntries.single(), false)
                            }
                        }
                    }
                }
            }
            if (step.page != ReplyLesson.Page.INSERTED) {
                hint(root, t("这是练习，不会发送或保存。", "Practice only. Nothing is sent or saved."))
                button(t("上一步", "Back")) {
                    preview = step.back()
                    paint()
                }
            } else button(t("换一句再试", "Try another reply")) {
                preview = null
                paint()
            }
            scroll.post { if (current == revision) scroll.scrollTo(0, 0) }
        }

        dialog.setOnDismissListener {
            revision++
            preview = null
            entry.text.clear()
            root.removeAllViews()
        }
        paint()
        dialog.show()
        dialog.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
            android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
    }

    fun chooseExamples() {
        if (PrivacyControls.blocksHistory) {
            Toast.makeText(context, t("退出隐私模式或离开密码框后再试。", "Leave private mode or the password field first."), Toast.LENGTH_LONG).show()
            return
        }
        val saved = load() ?: return
        val state = ReplyShelf.Options(saved)
        val selected = mutableSetOf<ReplyShelf.Example>()
        val box = panel()
        fun choice(label: String) = android.widget.CheckBox(context).apply {
            text = label
            textSize = 15f
            minHeight = style.dp(48)
            setTextColor(style.ink)
            buttonTintList = android.content.res.ColorStateList.valueOf(style.accent)
            isSaveEnabled = false
        }
        box.isFocusableInTouchMode = true
        val search = field(t("搜全部例句，试试「等我」或 dwyx", "Search all replies, try dinner or omw")).apply {
            isSaveEnabled = false
            if (android.os.Build.VERSION.SDK_INT >= 26) importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
        }
        style.add(box, search, 4)
        val topicButton = style.button("", false) {}
        style.add(box, topicButton, 6)
        val tabs = LinearLayout(context)
        style.add(box, tabs, 6)
        val codes = choice(t("也想用字母打出来", "Add letter shortcuts too"))
        style.add(box, codes, 4)
        val explanation = style.label("", 14, style.muted, false)
        style.add(box, explanation, 2)
        val list = style.column()
        style.add(box, list, 4)
        val scroller = ScrollView(context).apply { addView(box) }
        val dialog = AlertDialog.Builder(context).setTitle(t("挑选回复", "Pick replies"))
            .setView(scroller)
            .setNegativeButton(t("取消", "Cancel"), null)
            .setNeutralButton(t("先修改", "Edit first"), null)
            .setPositiveButton(t("保存", "Save"), null).create()
        dialog.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or
            android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        dialog.show()
        val submit = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        val revise = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
        var english = !UiLanguage.usesChinese(context)
        val cn = style.button("中文", false) {}
        val en = style.button("English", false) {}
        for (b in listOf(cn, en)) tabs.addView(b, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            if (b === en) marginStart = style.dp(8)
        })
        var topic = 0
        var limit = 12
        var reviewing = false
        var shown = emptyList<ReplyShelf.Example>()
        val topics = ReplyTopics.topics
        val titles = topics.map { t(it.zh, it.en) }
        fun count() {
            val n = selected.size
            val m = selected.count { it.english }
            val left = state.free
            val review = ReplyTopics.reviewFirst(selected, shown, reviewing)
            cn.text = (if (english) "" else "✓ ") + "中文 · " + (n - m)
            en.text = (if (english) "✓ " else "") + "English · " + m
            cn.isSelected = !english
            en.isSelected = english
            submit.text = when {
                n == 0 -> t("保存", "Save")
                review -> t("查看已选 $n", "Review ($n)")
                else -> t("保存 $n 句", "Save ($n)")
            }
            submit.isEnabled = n > 0 && (review || n <= left)
            revise.visibility = if (n == 1 && !review && left > 0) View.VISIBLE else View.GONE
            explanation.text = when {
                left <= 0 -> t("常用语已满。请先到「查找、修改或删除」腾出位置。", "Your list is full. Remove a few replies under Find, edit or delete.")
                n > left -> t("还可以存 $left 句。请取消几项。", "Room for $left more. Uncheck a few replies.")
                reviewing -> t("只保存勾选的句子。不想存的，去掉勾就行。", "Only checked replies will be saved. Uncheck any you don't want.")
                else -> t("勾选一句就能先改成自己的话。已保存的句子会保留原样。", "Pick one to edit it first. Saved replies stay as they are.")
            } + if (codes.isChecked && left > 0)
                t("\n下面是可用的简写。保存后点「应用简写」。", "\nAvailable letters are shown below. Tap Apply shortcuts after saving.") else ""
        }
        fun rows() {
            list.removeAllViews()
            val needle = search.text.toString()
            val finding = !reviewing && needle.isNotBlank()
            val items = ReplyTopics.show(topic, english, needle, state, selected, reviewing)
            shown = if (reviewing) items else items.take(limit)
            search.visibility = if (reviewing) View.GONE else View.VISIBLE
            tabs.visibility = if (reviewing || finding) View.GONE else View.VISIBLE
            dialog.setTitle(if (reviewing) t("核对要保存的句子", "Check your replies") else t("挑选回复", "Pick replies"))
            topicButton.text = when {
                reviewing -> t("返回继续挑选", "Back to replies")
                finding -> t("清空搜索 · 共 " + items.size + " 句", "Clear search · " + items.size + " results")
                else -> t("换个场景 · ", "Browse topics · ") + titles[topic]
            }
            for (item in shown) {
                val exists = state.exists(item)
                val tail = when {
                    exists -> t("  ·  已保存", "  ·  Saved")
                    codes.isChecked -> "  ·  " + state.letters(item)
                    else -> ""
                }
                val row = choice(item.text + tail)
                row.isEnabled = !exists && state.free > 0
                if (!row.isEnabled) row.setTextColor(style.muted)
                row.isChecked = item in selected
                row.setOnCheckedChangeListener { _, checked ->
                    if (checked) selected.add(item) else selected.remove(item)
                    count()
                }
                style.add(list, row, 1)
            }
            if (items.size > shown.size) style.add(list, style.button(t("再看一些", "Show more"), false) {
                limit += 12
                rows()
            }, 8)
            if (finding && items.isEmpty()) {
                hint(list, t("没找到例句。可以少输几个字，或自己写一句。", "No matches. Try fewer words or write your own reply."))
                if (state.free > 0 && ReplyTopics.writeYourOwn(needle, selected, PrivacyControls.blocksHistory) != null) {
                    style.add(list, style.button(t("用这些字写一句", "Start with these words"), false) {
                        val draft = ReplyTopics.writeYourOwn(search.text.toString(), selected, PrivacyControls.blocksHistory)
                        if (draft != null) {
                            dialog.dismiss()
                            edit(suggestedText = draft)
                        }
                    }, 6)
                }
            }
            count()
        }
        fun resetList() {
            limit = 12
            rows()
            scroller.scrollTo(0, 0)
        }
        cn.setOnClickListener { english = false; resetList() }
        en.setOnClickListener { english = true; resetList() }
        codes.setOnCheckedChangeListener { _, _ -> rows() }
        search.doAfterTextChanged { resetList() }
        topicButton.setOnClickListener {
            when {
                reviewing -> { reviewing = false; resetList() }
                search.text.isNotBlank() -> search.setText("")
                else -> AlertDialog.Builder(context).setTitle(t("选个场景", "Choose a topic"))
                    .setSingleChoiceItems(titles.toTypedArray(), topic) { chooser, index ->
                        topic = index
                        chooser.dismiss()
                        resetList()
                    }.setNegativeButton(t("取消", "Cancel"), null).show()
            }
        }
        revise.setOnClickListener {
            val one = selected.singleOrNull() ?: return@setOnClickListener
            if (PrivacyControls.blocksHistory) {
                Toast.makeText(context, t("退出隐私模式或离开密码框后再试。", "Leave private mode or the password field first."), Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            dialog.dismiss()
            edit(suggestedText = one.text, suggestedCode = if (codes.isChecked) state.letters(one) else "")
        }
        submit.setOnClickListener {
            if (ReplyTopics.reviewFirst(selected, shown, reviewing)) {
                (context.getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager)
                    ?.hideSoftInputFromWindow(search.windowToken, 0)
                reviewing = true
                resetList()
                return@setOnClickListener
            }
            if (selected.size !in 1..state.free) return@setOnClickListener
            val preview = state.preview(selected, codes.isChecked)
            if (store {
                check(!PrivacyControls.blocksHistory)
                PersonalPhrases.addExamples(context, selected.toSet(), codes.isChecked, preview)
            }) {
                dialog.dismiss()
                savedBatch(preview, codes.isChecked)
            }
        }
        resetList()
    }

    fun pasteReplies() = pasteReplies(false)

    fun pasteReplies(letters: Boolean) = pasteList(letters)

    private fun pasteList(letters: Boolean, initial: String? = null, parent: AlertDialog? = null,
                          original: List<PersonalPhrases.Entry>? = null) {
        val all = original ?: load() ?: return
        val view = panel()
        if (initial != null) hint(view, t("每行开头的字母都能改。想换一组开头或只存原句，点「返回原句」。",
            "Change the letters at the start of any line. To leave them out, tap Back to original."))
        else if (letters) hint(view, t("每行先写简写，空一格，再写整句。比如 sdxx 收到，谢谢！\n简写只用英文字母，大写会转成小写。", "Start each line with letters, a space, then your reply. Try omw On my way!\nUppercase letters become lowercase."))
        else hint(view, t("一行写一句，也可以自己粘贴。会跳过已有的回复，不改动原来的简写。", "Write or paste one reply per line. Existing replies and shortcuts stay as they are."))
        val lines = field(if (letters) t("sdxx 收到，谢谢！\nwmsd 我马上到。", "omw On my way!\ntgi Thanks, got it!") else t("我快到了。\n稍后给你答复。", "I'm nearly there.\nI'll reply soon."), max = Int.MAX_VALUE).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setSingleLine(false)
            minLines = 3
            maxLines = 7
            gravity = android.view.Gravity.TOP or android.view.Gravity.START
            isSaveEnabled = false
            if (android.os.Build.VERSION.SDK_INT >= 26) importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            if (initial != null) setText(initial)
        }
        style.add(view, lines, 10)
        val summary = style.label("", 15, style.ink, true)
        style.add(view, summary, 10)
        val suggestLabel = t("帮我想简写", "Suggest letters")
        val offer = if (!letters && context is LifecycleOwner) style.button(suggestLabel, false) {} else null
        val commonStart = if (offer == null) null else field(t("简写开头（选填），例如 w", "Start letters (optional), e.g. w"), max = Int.MAX_VALUE).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            isSaveEnabled = false
            if (android.os.Build.VERSION.SDK_INT >= 26) importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            style.add(view, this, 8)
        }
        if (offer != null) {
            style.add(view, offer, 8)
            hint(view, t("开头留空就好。填 w，这一批都会以 w 开头，例如 wsdxx。可用 1 到 4 个英文字母。", "Leave blank or use 1–4 letters for the whole group. For example, add w to get womw."))
        }
        val examples = style.label("", 14, style.accent, false)
        if (letters) style.add(view, examples, 6)
        if (letters) hint(view, t("保存后点「应用简写」。", "After saving, tap Apply shortcuts. ") + nextStep())
        else hint(view, t("只想点选？直接点「添加」，打字时去「工具 → 常用语」。想用字母？点「帮我想简写」再检查。", "Tap Add to use these in Tools → Phrases. To type them, select Suggest letters and check the list before saving."))
        val dialog = AlertDialog.Builder(context).setTitle(if (initial != null) t("检查简写", "Check the letters") else if (letters) t("带简写一起添加", "Add replies with shortcuts") else t("一次添加多句", "Add several replies"))
            .setView(ScrollView(context).apply { addView(view) })
            .setNegativeButton(if (initial != null) t("返回原句", "Back to original") else t("取消", "Cancel"), null)
            .setPositiveButton(t("添加", "Add"), null).show()
        val add = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        var batch: PhraseTools.Batch? = null
        var running: kotlinx.coroutines.Job? = null
        offer?.setOnClickListener {
            if (batch?.fits != true || running?.isActive == true) return@setOnClickListener
            val before = lines.text.toString()
            val start = commonStart?.text?.toString().orEmpty()
            if (!DraftShortcuts.validStart(start)) {
                commonStart?.error = t("用 1 到 4 个英文字母，或留空。", "Use 1–4 letters or leave blank.")
                commonStart?.requestFocus()
                return@setOnClickListener
            }
            if (PrivacyControls.blocksHistory) {
                summary.text = t("退出隐私模式或离开密码框后再试。", "Leave private mode or the password field first.")
                return@setOnClickListener
            }
            offer.isEnabled = false
            offer.text = t("正在想简写…", "Finding letters…")
            val owner = context as LifecycleOwner
            running = owner.lifecycleScope.launch {
                try {
                    val draft = withContext(Dispatchers.IO) {
                        try {
                            val map = context.assets.open("rime/cn_dicts/8105.dict.yaml").bufferedReader().useLines { PhraseTools.initials(it) }
                            DraftShortcuts.prepareWithStart(before, all, map, false, start)
                        } catch (_: java.io.IOException) { null }
                    }
                    if (start != commonStart?.text?.toString().orEmpty()) return@launch
                    if (!DraftShortcuts.canOpen(before, lines.text.toString(), PrivacyControls.blocksHistory, dialog.isShowing)) return@launch
                    if (draft == null) {
                        summary.text = t("暂时想不到合适的简写。原句还在，你可以直接添加。", "No shortcuts available. Your replies are still here. You can add them as they are.")
                    } else {
                        pasteList(true, draft, dialog, all)
                    }
                } finally {
                    if (dialog.isShowing) {
                        offer.text = suggestLabel
                        offer.isEnabled = batch?.fits == true
                    }
                }
            }
        }
        dialog.setOnDismissListener { running?.cancel() }
        fun refresh() {
            batch = null
            examples.text = ""
            add.isEnabled = false
            offer?.isEnabled = false
            if (lines.length() > 300_000) {
                summary.text = t("内容太长了，请分几次添加。", "Too much text. Try a smaller batch.")
                return
            }
            val next = if (letters) PhraseTools.withLetters(lines.text.toString(), all)
                else PhraseTools.pasted(lines.text.toString(), all)
            batch = next
            val count = next.newEntries.size
            val skip = next.repeated
            val line = next.invalidLine
            val left = next.remaining
            summary.text = when {
                line != null && next.conflict -> t("第 $line 行的简写已被别的回复使用。请换几个字母，原回复会保留。", "Line $line uses a shortcut taken by another reply. Choose new letters. Existing replies are safe.")
                line != null && letters -> t("请检查第 $line 行。先写 1 到 64 个英文字母，空一格，再写 128 字以内的回复。请勿以 # 开头。", "Check line $line. Use 1–64 letters, a space, then up to 128 characters. Don’t start the reply with #.")
                line != null -> t("请检查第 $line 行。每句最多 128 个字符，不要用表格或以 # 开头。", "Check line $line. Use up to 128 characters, no tabs or leading #.")
                count == 0 && skip == 0 -> t("还可以添加 $left 条", "Room for $left more")
                count == 0 -> t("这 $skip 条都存过了", "All $skip replies are already saved")
                count > left -> t("有 $count 条新回复，只能再存 $left 条。请先删去几行。", "$count new replies and only $left spaces. Remove some lines first.")
                else -> t("会添加 $count 条，跳过 $skip 条重复内容", "$count to add, $skip duplicates skipped")
            }
            if (letters && next.fits) {
                val overlaps = next.newEntries.count { PhraseTools.isCalendar(it.code) }
                if (overlaps > 0) summary.append(t("\n有 $overlaps 条也能打出日期或时间。可以保留，或先换几个字母。", "\n$overlaps shortcuts also show a date or time. Keep or edit them before saving."))
                examples.text = next.newEntries.take(3).joinToString("\n") { it.code + "  →  \u2068" + it.text + "\u2069" } +
                    if (count > 3) t("\n只预览前 3 条", "\nShowing the first 3") else ""
            }
            add.isEnabled = next.fits
            offer?.isEnabled = next.fits && running?.isActive != true
        }
        lines.doAfterTextChanged { refresh() }
        refresh()
        add.setOnClickListener {
            val preview = batch ?: return@setOnClickListener
            if (!preview.fits) return@setOnClickListener
            if (original != null && (parent?.isShowing != true || PrivacyControls.blocksHistory)) {
                summary.text = t("暂时不能保存，请返回原句重试。", "Cannot save now. Go back and try again.")
                return@setOnClickListener
            }
            if (store {
                if (original != null) PersonalPhrases.acceptDraft(context, original, lines.text.toString(), preview)
                else PersonalPhrases.addBatch(context, lines.text.toString(), preview, letters)
            }) {
                dialog.dismiss()
                parent?.dismiss()
                savedBatch(preview.newEntries, letters)
            }
        }
    }

    private fun savedBatch(entries: List<PersonalPhrases.Entry>, letters: Boolean) {
        val n = entries.size
        if (letters) {
            val sample = entries.first().code
            val prompt = AlertDialog.Builder(context).setTitle(t("已添加 $n 条", "$n replies added"))
                .setMessage(t("现在就能在「工具 → 常用语」点选。点「应用简写」可更新打字提示。", "Tap it now in Tools → Phrases. Apply shortcuts to update suggestions. ") +
                    nextStep(sample) + "\n\n" + t("其他待生效的打字设置也会一起更新。", "Other pending typing settings will also apply."))
                .setNegativeButton(t("稍后", "Later"), null)
            prompt.setNeutralButton(t("试简写", "Try it")) { _, _ ->
                if (!PrivacyControls.blocksHistory) tryLetters(sample)
            }
            if (applyShortcuts != null) prompt.setPositiveButton(t("应用简写", "Apply shortcuts")) { _, _ -> applyShortcuts.invoke() }
            prompt.show()
        } else Toast.makeText(context, t("已添加 $n 条。打字时点「工具 → 常用语」", "Added $n replies. Find them in Tools → Phrases."), Toast.LENGTH_LONG).show()
    }

    fun tryLetters(start: String = "") {
        val saved = load() ?: return
        val box = panel()
        val title = t("试试我的简写", "Try my shortcuts")
        val hasLetters = saved.any { it.code.isNotEmpty() }
        val builder = AlertDialog.Builder(context).setTitle(title)
            .setView(ScrollView(context).apply { addView(box) })
            .setNegativeButton(t("关闭", "Close"), null)
        if (!hasLetters) {
            hint(box, t("比如想打 sdxx 就找到「收到，谢谢！」，先点下面的例子。改成自己的话，保存后再来试。", "To find a reply with just a few letters, edit the example below, save it and try again."))
            val sample = PhraseTools.starters(!UiLanguage.usesChinese(context))[1]
            val dialog = builder.create()
            style.add(box, style.button(sample.code + "  →  " + sample.text, true) {
                dialog.dismiss()
                edit(suggestedText = sample.text, suggestedCode = sample.code)
            }, 12)
            if (saved.isNotEmpty()) style.add(box, style.button(t("给已有的句子加简写", "Add letters to a saved reply"), false) {
                dialog.dismiss()
                open()
            }, 8)
            dialog.show()
            return
        }
        hint(box, t("这里查看已存的句子。不会发出去，也不会改动常用语。", "Check a saved reply here. Nothing is sent or changed."))
        val keys = field(t("输入简写，比如 sdxx", "Type a shortcut, e.g. tgi"), max = 64).apply {
            isSaveEnabled = false
            if (android.os.Build.VERSION.SDK_INT >= 26) importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_NORMAL or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }
        val feedback = style.label("", 16, style.ink, true).apply {
            isSaveEnabled = false
            maxLines = Int.MAX_VALUE
        }
        style.add(box, keys, 8)
        style.add(box, feedback, 12)
        val dialog = builder.create()
        fun showInput() {
            val plain = keys.text.toString().trim()
            val match = ReplyPractice.lookup(saved, plain)
            feedback.text = when {
                plain.isEmpty() -> t("不记得简写了？点下面的「找一句」。", "Forgot the letters? Tap Find a reply below.")
                match.invalid -> t("只填简写，不要填整句话。请用英文字母开头。", "Type just the shortcut. Start with a letter.")
                match.total > 0 -> match.lines.joinToString("\n") +
                    if (match.total > 1) "\n\n" + t("共 " + match.total + " 句用了这组字母，最多显示三句。可以给它们换不同的简写。", match.total.toString() + " replies use these letters. Up to three are shown. You can give them different shortcuts.") else ""
                match.next != null -> t("再打 " + match.next + " 试试。", "Now type " + match.next + ".")
                else -> t("没找到完整的简写。再打几个字母，或点「找一句」。", "No exact match. Type more letters or tap Find a reply.")
            }
        }
        keys.doAfterTextChanged { showInput() }
        if (start.isNotBlank()) {
            keys.setText(start)
            keys.setSelection(keys.length())
        } else showInput()
        style.add(box, style.button(t("找一句", "Find a reply"), false) { dialog.dismiss(); open() }, 14)
        if (InputOptions.dirty(context) && applyShortcuts != null) {
            hint(box, t("键盘上还没更新？点「应用简写」。其他改过的打字设置也会一起更新。", "Apply shortcuts to update the keyboard. Other pending typing changes will be applied too."))
            style.add(box, style.button(t("应用简写", "Apply shortcuts"), true) {
                dialog.dismiss()
                applyShortcuts.invoke()
            }, 8)
        } else hint(box, nextStep())
        dialog.show()
    }

    fun open() = openList(false)
    fun trouble() = openList(true)

    fun copyReply() = openList(false, copying = true)

    private fun openList(review: Boolean, copying: Boolean = false) {
        if (copying && PrivacyControls.blocksHistory) {
            Toast.makeText(context, t("退出隐私模式或离开密码框后再试。", "Leave private mode or the password field first."), Toast.LENGTH_LONG).show()
            return
        }
        val saved = load() ?: return
        val shared = PhraseTools.sharedCodes(saved)
        val all = if (review) saved.filter { PhraseTools.needsReview(it, shared) } else saved
        val box = panel()
        val search = field(t("搜内容或简写", "Search replies or shortcuts"))
        val rows = style.column()
        if (copying) hint(box, t("点一句，改几个字，再保存。旧句和它的简写都会保留。", "Choose a reply, change a few words and save. Your original reply and shortcut stay as they are."))
        else if (review) hint(box, t("点一句，再点「帮我换个简写」。检查后再保存。打字时，同一个词出现两次，选没写「还要选」的那一个就能直接写完。", "Tap a reply, then Suggest other letters. Save only if you like the change. When you see a word twice, the one without “Pick more” finishes it."))
        else hint(box, t("点一句就能修改。打字时，打开「工具 → 常用语」即可插入。", "Tap a reply to edit it. On the keyboard, go to Tools → Phrases to insert one."))
        if (all.isNotEmpty()) style.add(box, search, 10)
        style.add(box, rows, 6)
        val dialog = AlertDialog.Builder(context).setTitle(if (copying) t("照着旧句写一句", "Start with a saved reply") else if (review) t("检查简写", "Check shortcuts") else t("我的常用语", "My phrases"))
            .setView(ScrollView(context).apply { addView(box) })
            .setNegativeButton(t("关闭", "Close"), null)
            .setPositiveButton(t("添加", "Add")) { _, _ -> edit() }.create()
        fun refresh() {
            rows.removeAllViews()
            val query = search.text.toString().trim()
            val matched = all.asReversed().filter {
                it.text.contains(query, ignoreCase = true) || it.code.contains(query, ignoreCase = true)
            }
            if (matched.isEmpty()) {
                hint(rows, if (review && all.isEmpty()) t("暂时没发现需要检查的简写。", "No shortcuts need a check right now.")
                    else if (all.isEmpty()) t("还没有常用语。点「添加」，先保存一句常用的回复。", "Tap Add to save your first reply.")
                    else t("没找到。换几个字，或点「添加」。", "No matches. Try fewer words or tap Add."))
                return
            }
            hint(rows, if (matched.size > 60) t("共 ${matched.size} 条，先显示最近改过的 60 条。可以继续搜索。", "Showing the latest 60 of ${matched.size}. Search to narrow the list.")
                else t("共 ${matched.size} 条，最近改过的在前面", "${matched.size} replies, most recently edited first"))
            for (entry in matched.take(60)) {
                style.add(rows, style.button(if (entry.code.isEmpty()) entry.text else entry.text + "\n" + entry.code +
                    (if (!review) "" else if (PhraseTools.isCalendar(entry.code)) t(" · 日期或时间", " · Date or time") else if (entry.code.lowercase(java.util.Locale.ROOT) in shared) t(" · 多条回复", " · Several replies")
                        else t(" · 可能多出一个字", " · Possible extra letter")), false) {
                    dialog.dismiss()
                    if (!copying) edit(entry)
                    else ReplyCopy.draft(entry, PrivacyControls.blocksHistory)?.let {
                        edit(suggestedText = it, copying = true)
                    }
                }.apply {
                    gravity = android.view.Gravity.START or android.view.Gravity.CENTER_VERTICAL
                    isAllCaps = false
                }, 6)
            }
            if (!review && query.isNotBlank() && !copying && matched.size > 1) {
                style.add(rows, style.button(t("删除匹配的 ${matched.size} 条…", "Delete ${matched.size} matches…"), false) {
                    confirmRemoval(matched, dialog)
                }, 16)
            }
        }
        search.doAfterTextChanged { refresh() }
        refresh()
        dialog.show()
    }

    private fun confirmRemoval(matches: List<PersonalPhrases.Entry>, parent: AlertDialog) {
        val count = matches.size
        val name = matches.first().text.take(60)
        AlertDialog.Builder(context)
            .setTitle(if (count == 1) t("删除这条常用语？", "Delete this phrase?") else t("删除搜索到的全部 $count 条？", "Delete all $count matches?"))
            .setMessage(if (count == 1) name else t("包括未显示的匹配项。删除后无法撤销。", "This includes matches outside the visible list. You can’t undo this."))
            .setNegativeButton(t("取消", "Cancel"), null)
            .setPositiveButton(t("删除", "Delete")) { _, _ ->
                if (store { PersonalPhrases.remove(context, matches.toSet()) }) {
                    parent.dismiss()
                    done(null, matches.any { it.code.isNotEmpty() })
                }
            }.show()
    }

    fun wordShortcut(value: String = "", street: Boolean = false, fromBook: String = "") {
        if (PrivacyControls.blocksHistory) {
            Toast.makeText(context, t("请先退出隐私模式或离开密码框。", "Leave private mode or the password field first."), Toast.LENGTH_LONG).show()
            return
        }
        if (value.isNotEmpty() && PhraseTools.missingWord(value, false) != value) return
        val saved = if (value.isEmpty()) emptyList() else load() ?: return
        val found = saved.firstOrNull { it.text == value && it.code.isNotEmpty() }
        if (found != null) {
            AlertDialog.Builder(context).setTitle(t("已经有简写了", "This word has a shortcut"))
                .setMessage(found.code + "  →  " + found.text)
                .setNegativeButton(t("关闭", "Close"), null)
                .setNeutralButton(t("修改", "Edit")) { _, _ -> if (!PrivacyControls.blocksHistory) edit(found) }
                .setPositiveButton(t("试简写", "Try it")) { _, _ -> if (!PrivacyControls.blocksHistory) tryLetters(found.code) }.show()
            return
        }
        val personal = if (value.length in 3..10 && fromBook.length == value.length &&
            value.all { it in '一'..'鿿' } && PhraseTools.validNewShortcut(fromBook)) {
            PhraseTools.available("w" + fromBook, saved.mapTo(hashSetOf()) { it.code })
        } else ""
        edit(suggestedText = value, suggestedCode = personal, wordMode = true, street = street)
    }

    fun edit(entry: PersonalPhrases.Entry? = null, suggestedText: String = "", suggestedCode: String = "", wordMode: Boolean = false, copying: Boolean = false, street: Boolean = false) {
        if (copying && (entry != null || suggestedCode.isNotEmpty() || wordMode || PrivacyControls.blocksHistory)) return
        val all = load() ?: return
        val form = panel()
        val text = field(if (street) t("比如，武康路", "For example, 武康路") else if (wordMode) t("比如，小舟", "For example, Google Drive")
            else t("例如，收到，谢谢！", "For example, Thanks, got it!"), entry?.text ?: suggestedText.take(128), if (wordMode) Int.MAX_VALUE else 128)
        val code = field(if (wordMode) t("比如，xz", "For example, gd") else t("例如，sdxx", "For example, tgi"), entry?.code ?: suggestedCode, if (wordMode) Int.MAX_VALUE else 64).apply {
            // Use Latin input for letters without labelling our own editor a password field.
            isSaveEnabled = false
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }
        val weight = field(t("1 到 100", "1 to 100"), (entry?.weight ?: 10).toString(), 3).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        info(form, if (street) t("常用哪条路？", "Which street do you use often?") else if (wordMode) t("想打出哪个词？", "Which word do you want to type?")
            else t("想存哪句话？", "What do you often type?"))
        if (copying) text.isSaveEnabled = false
        style.add(form, text, 6)
        if (copying) hint(form, t("改成另一句话再保存。想用几个字母找到它，可以给新句加个简写。", "Change the words before saving. You can choose new shortcut letters for this reply."))
        else if (street) hint(form, t("只写路名就好。比如「武康路」可以用 wkl。想让 wkl 继续打原来的词？把这里的简写改成 lwkl。", "Only the street name is needed. Try wkl for 武康路. If you already use wkl, change the shortcut below to lwkl."))
        else if (wordMode && suggestedCode.isNotEmpty()) hint(form, t("前面加 w，方便和原来的词分开。字母用过了会再加一个。你也能直接改，保存后点「应用简写」。",
            "A w keeps this separate from the original letters. Extra letters avoid saved shortcuts. Edit freely, save, then tap Apply shortcuts."))
        else if (wordMode) hint(form, t("写好名字，看看下面推荐的字母。以后可以在「我的常用语」里改。", "Enter a name and check the suggested letters below. Edit it later in My phrases."))
        else hint(form, t("填完这句就能保存。打字时点「工具 → 常用语」就能用。", "You can save now. Insert the reply from Tools → Phrases."))
        val selected = InputOptions.approvedReplies(context)
        val enabled = InputOptions.chineseReplies(context)
        val firstUse = !enabled && selected.isEmpty()
        val opt = android.widget.CheckBox(context).apply {
            setTextColor(style.ink)
            textSize = 15f
            minHeight = style.dp(48)
            buttonTintList = android.content.res.ColorStateList.valueOf(style.accent)
            visibility = View.GONE
        }
        val sample = style.label("", 14, style.muted, false).apply { visibility = View.GONE }
        if (!wordMode && android.os.Build.VERSION.SDK_INT >= 31) {
            style.add(form, opt, 6)
            style.add(form, sample, 2)
        }
        var lastText: String? = null
        fun updateExample(phrase: String) {
            if (wordMode || android.os.Build.VERSION.SDK_INT < 31 || phrase == lastText) return
            lastText = phrase
            val example = ReplyChoice.preview(phrase)
            opt.visibility = if (example == null) View.GONE else View.VISIBLE
            sample.visibility = opt.visibility
            opt.isChecked = example != null && selected.isNotEmpty() && ReplyChoice.id(phrase) in selected
            if (example == null) {
                opt.text = ""
                sample.text = ""
                return
            }
            val (head, tail) = example
            opt.text = if (firstUse) t("开启常用语提示，只提示这句", "Turn on saved replies for this phrase")
                else t("允许在键盘上提示这句", "Suggest this reply on the keyboard")
            val preview = t("打出「$head」，就能点「$tail」。", "Type $head and tap $tail.")
            sample.text = if (!enabled && !firstUse)
                t("提示已暂停。到「接着写」里打开后，", "Suggestions are paused. Turn them on in settings. ") + preview
                else preview + t("请留意旁人也能看到。", " Others may see it.")
        }
        val extras = style.column()
        val shortcuts = style.button(t("想用字母找它？点这里（选填）", "Add a letter shortcut (optional)"), false) {
            extras.visibility = if (extras.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
        if (!wordMode) style.add(form, shortcuts, 10)
        extras.visibility = if (!wordMode && code.text.isNullOrBlank()) View.GONE else View.VISIBLE
        style.add(form, extras, 0)
        if (wordMode) info(extras, t("想用别的字母？直接在这里改。", "Want different letters? Type them here."))
        else info(extras, t("想打哪几个字母？大写会转成小写，留空也能点选。", "Uppercase letters become lowercase. Leave blank to insert by tapping."))
        style.add(extras, code, 6)
        val initialCodes = all.filterNot { it == entry }.map { it.code.lowercase(java.util.Locale.ROOT) }.toSet()
        var initials = emptyMap<Char, Char>()
        var ready = false
        val preview = style.label("", 14, style.accent, true).apply {
            background = style.fill(style.control, 12)
            val edge = style.dp(12)
            setPadding(edge, edge, edge, edge)
        }
        val prompt = if (wordMode) WordPreview(all) else null
        val mixed = MixedShortcut(initialCodes)
        var keepEnglish = false
        val keepButton = style.button("", false) { }.apply { visibility = View.GONE }
        fun ordinaryLetters(): String {
            val entered = code.text.toString()
            return prompt?.letters(text.text.toString(), entered, initials, ready, PrivacyControls.blocksHistory)
                ?: PhraseTools.shortcut(entered, entry?.code)
        }
        fun alternative(ordinary: String): String? {
            val raw = text.text.toString()
            if (prompt?.isSaved(raw, ordinary) == true) return null
            return mixed.keepEnglish(raw, code.text.toString(), initials, ready, PrivacyControls.blocksHistory)
                ?.takeUnless { it == ordinary }
        }
        fun effectiveLetters(): String {
            val ordinary = ordinaryLetters()
            return if (keepEnglish) alternative(ordinary) ?: ordinary else ordinary
        }
        val suggest = style.button(t("帮我想个简写", "Suggest letters"), false) {
            val phrase = text.text.toString().trim()
            if (phrase.isBlank()) {
                text.error = t("先填一句话", "Enter your reply first")
                text.requestFocus()
            } else {
                val avoid = initialCodes + effectiveLetters().lowercase(java.util.Locale.ROOT)
                code.setText(if (wordMode) PhraseTools.wordLetters(phrase, initials, avoid)
                    else PhraseTools.suggest(phrase, initials, avoid))
            }
        }
        fun update() {
            val phrase = text.text.toString().trim()
            updateExample(phrase)
            val ordinary = ordinaryLetters()
            val other = alternative(ordinary)
            if (other == null) keepEnglish = false
            val letters = if (keepEnglish && other != null) other else ordinary
            keepButton.visibility = if (other == null) View.GONE else View.VISIBLE
            keepButton.text = when {
                other == null -> ""
                !keepEnglish -> t("保留英文，打 $other", "Keep English letters · $other")
                ordinary.isEmpty() -> t("不加简写，只点选", "Use taps only")
                else -> t("换回 $ordinary", "Switch back to $ordinary")
            }
            if (!wordMode) code.hint = if (keepEnglish) t("已选 · $letters", "Selected · $letters")
                else t("例如，sdxx", "For example, tgi")
            val known = prompt?.isSaved(phrase, letters) == true
            if (wordMode) code.hint = when {
                phrase.isBlank() && street -> t("填好路名后显示推荐字母", "Enter a street for suggestions")
                phrase.isBlank() -> t("填好名字后显示推荐字母", "Enter a name for suggestions")
                letters.isBlank() -> t("可以自己填字母", "Enter letters here")
                code.text.isNotBlank() -> t("自选字母", "Your letters")
                keepEnglish -> t("已选 · $letters", "Selected · $letters")
                known -> t("已保存 · $letters", "Saved · $letters")
                else -> t("推荐 · $letters", "Suggested · $letters")
            }
            val shared = letters.isNotEmpty() && letters.lowercase(java.util.Locale.ROOT) in initialCodes
            val calendar = PhraseTools.isCalendar(letters)
            val tail = PhraseTools.possibleTail(letters, phrase)
            suggest.text = if (shared || calendar || tail || (wordMode && letters.isNotEmpty())) t("帮我换个简写", "Suggest other letters") else t("帮我想个简写", "Suggest letters")
            suggest.isEnabled = ready && phrase.isNotEmpty()
            shortcuts.text = if (letters.isEmpty()) t("用字母找它（选填）", "Letter shortcut (optional)")
                else t("简写 · $letters", "Shortcut · $letters")
            preview.text = when {
                phrase.isEmpty() -> t("填好后，这里会显示输入效果。", "Your preview will appear here.")
                known -> t("已保存。如果还没更新，点「应用简写」。", "Already saved. Tap Apply shortcuts if needed. ") + nextStep(letters)
                wordMode && !ready && letters.isEmpty() -> t("正在准备推荐字母…", "Preparing suggested letters…")
                wordMode && letters.isEmpty() -> t("请写一个名字或词语。", "Enter a name or word.")
                keepEnglish -> "$letters  →  $phrase" + t("\n只保存这组字母。保存后点「应用简写」，再打 $letters 试试。", "\nOnly these letters will be saved. Save, apply shortcuts, then try $letters.")
                wordMode && code.text.isBlank() -> t("保存后点「应用简写」。", "Save, then tap Apply shortcuts. ") + nextStep(letters)
                letters.isEmpty() -> t("可以用每个字的拼音开头。也可以点上面让键盘推荐。", "Use initials or ask the keyboard to suggest letters.")
                else -> "$letters  →  $phrase" +
                    (if (tail) t("\n如果选完还多出一个字，点「帮我换个简写」。保存后点「应用简写」。", "\nIf an extra letter appears, tap Suggest other letters. Save, then apply shortcuts.") else "") +
                    (if (calendar) t("\n这组字母也能打日期或时间。可以保留，或点「帮我换个简写」。", "\nThese letters also show a date or time. Keep them or tap Suggest other letters.") else "") +
                    if (shared) t("\n这组字母还有别的回复。可以保留，或换一组。", "\nAnother reply uses these letters. Keep both or change them.") else ""
            }
        }
        keepButton.setOnClickListener {
            if (alternative(ordinaryLetters()) != null) keepEnglish = !keepEnglish
            update()
        }
        style.add(extras, keepButton, 6)
        style.add(extras, suggest, 6)
        style.add(extras, preview, 10)
        if (!wordMode) hint(extras, t("填了字母，保存后点「应用简写」。", "If you add letters, tap Apply shortcuts after saving. ") + nextStep())
        val advanced = style.column().apply { visibility = View.GONE }
        hint(advanced, t("多句话用了同一组字母时，数字大的更靠前。默认 10，范围 1 到 100。", "When shortcuts match, larger numbers come first. The default is 10, from 1 to 100."))
        style.add(advanced, weight, 6)
        if (!wordMode) style.add(extras, style.button(t("调整同一简写的顺序", "Order matching replies"), false) {
            advanced.visibility = if (advanced.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }, 10)
        style.add(extras, advanced, 0)
        text.doAfterTextChanged { update() }
        code.doAfterTextChanged {
            keepEnglish = false
            update()
        }
        val builder = AlertDialog.Builder(context).setTitle(if (street) t("存一个常用路名", "Save a street name") else if (wordMode) t("加一个名字或词", "Add a name or word") else if (entry == null) t("添加常用语", "New phrase") else t("编辑常用语", "Edit phrase"))
            .setView(ScrollView(context).apply { addView(form) })
            .setNegativeButton(t("取消", "Cancel"), null).setPositiveButton(t("保存", "Save"), null)
        if (entry != null) builder.setNeutralButton(t("删除", "Delete"), null)
        val dialog = builder.show()
        if (entry != null) dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener { confirmRemoval(listOf(entry), dialog) }
        val job = (context as? LifecycleOwner)?.lifecycleScope?.launch {
            val map = withContext(Dispatchers.IO) {
                try {
                    context.assets.open("rime/cn_dicts/8105.dict.yaml").bufferedReader().useLines { PhraseTools.initials(it) }
                } catch (_: java.io.IOException) { emptyMap() }
            }
            if (dialog.isShowing) { initials = map; ready = true; update() }
        }
        dialog.setOnDismissListener { job?.cancel() }
        update()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val reply = text.text.toString().trim()
            if (copying && (PrivacyControls.blocksHistory || !ReplyCopy.changed(suggestedText, reply))) {
                text.requestFocus()
                text.error = if (PrivacyControls.blocksHistory) t("退出隐私模式或离开密码框后再试。", "Leave private mode or the password field first.")
                    else t("和旧句一样。改几个字再保存，旧句会保留。", "Change a few words to save a new reply. The original will stay.")
                return@setOnClickListener
            }
            if (keepEnglish && alternative(ordinaryLetters()) == null) {
                update()
                code.error = t("请再确认一次想用的字母。", "Check your letters before saving.")
                return@setOnClickListener
            }
            val letters = effectiveLetters()
            if (wordMode && PhraseTools.missingWord(text.text.toString(), PrivacyControls.blocksHistory) == null) {
                text.requestFocus()
                text.error = if (PrivacyControls.blocksHistory) t("请退出隐私模式或离开密码框后重试。", "Leave private mode or the password field first.")
                    else t("名字或词语请写在一行里，最多 128 字。网址和邮箱请用「自己写一句」。", "Use a name on one line, up to 128 characters. Use Write a reply for links and email.")
                return@setOnClickListener
            }
            if (prompt?.isSaved(reply, letters) == true) {
                dialog.dismiss()
                wordShortcut(reply)
                return@setOnClickListener
            }
            if (wordMode && letters.isEmpty()) {
                code.requestFocus()
                code.error = t("请稍等，或填几个好记的字母。", "Wait a moment or enter your own letters.")
                return@setOnClickListener
            }
            val order = if (letters.isEmpty()) 10 else weight.text.toString().toIntOrNull()
            val issue = PhraseTools.problem(reply, letters, order, entry, all)
            if (issue != null) {
                val field = when (issue) {
                    PhraseTools.Issue.WEIGHT -> weight.also { advanced.visibility = View.VISIBLE }
                    PhraseTools.Issue.EMPTY, PhraseTools.Issue.TEXT -> text
                    else -> code
                }
                if (field !== text) extras.visibility = View.VISIBLE
                field.requestFocus()
                field.error = when (issue) {
                    PhraseTools.Issue.EMPTY -> t("先填一句话", "Enter a reply")
                    PhraseTools.Issue.TEXT -> t("用一行普通文字，开头不要写 #。", "Use one line and don’t start with #.")
                    PhraseTools.Issue.CODE -> t("只填英文字母，例如 SDXX。最多 64 个。", "Use up to 64 English letters, such as TGI.")
                    PhraseTools.Issue.WEIGHT -> t("请输入 1 到 100 的整数", "Enter a whole number from 1 to 100")
                    PhraseTools.Issue.DUPLICATE -> t("这句话和简写已经存过了。", "This reply and shortcut are already saved.")
                    PhraseTools.Issue.LIMIT -> t("已存满 2,000 条，请先移除不常用的。", "You have 2,000 replies. Remove an old one first.")
                }
                return@setOnClickListener
            }
            val item = PersonalPhrases.Entry(reply, letters, checkNotNull(order))
            if (store {
                if (!wordMode && android.os.Build.VERSION.SDK_INT >= 31)
                    PersonalPhrases.storeWithChoice(context, entry, item, opt.isChecked, firstUse)
                else PersonalPhrases.put(context, entry, item)
            }) {
                dialog.dismiss()
                done(item, !entry?.code.isNullOrEmpty())
            }
        }
    }

    private fun store(block: () -> Unit): Boolean = try {
        block()
        changed()
        true
    } catch (_: Exception) {
        Toast.makeText(context, t("保存失败，请重新打开常用语后再试。", "Could not save. Reopen your phrases and try again."), Toast.LENGTH_LONG).show()
        false
    }

    private fun done(item: PersonalPhrases.Entry?, usedLetters: Boolean) {
        if (!usedLetters && item?.code.isNullOrEmpty()) {
            val message = if (item != null) t("已保存。打字时点「工具 → 常用语」", "Saved. Find it in Tools → Phrases.")
                else t("已从常用语移除", "Removed from Phrases")
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            return
        }
        val prompt = if (item != null && item.code.isEmpty()) t("已保存到常用语。点「应用简写」后，旧字母就不会再提示这句话。", "Saved in Phrases. Apply shortcuts to remove its old letter suggestion.")
            else if (item != null) t("现在就能在「工具 → 常用语」点这句话。点「应用简写」可更新打字提示。", "Tap it now in Tools → Phrases. Apply shortcuts to update suggestions. ") + nextStep(item.code)
            else t("已从常用语移除。应用简写后，旧的字母提示也会移除。", "Removed from Phrases. Apply shortcuts to remove the old suggestion too.")
        val dialog = AlertDialog.Builder(context).setTitle(if (item == null) t("已删除", "Deleted") else t("已保存到这台手机", "Saved on this phone"))
            .setMessage(prompt + "\n\n" + t("应用时会一并更新其他待生效的打字设置。", "Applying also updates any other pending typing settings."))
            .setNegativeButton(t("完成", "Done"), null)
        if (item != null && item.code.isNotBlank()) dialog.setNeutralButton(t("试简写", "Try it")) { _, _ -> tryLetters(item.code) }
        if (applyShortcuts != null) dialog.setPositiveButton(t("应用简写", "Apply shortcuts")) { _, _ -> applyShortcuts.invoke() }
        dialog.show()
    }

    private fun field(label: String, value: String = "", max: Int = 128) = EditText(context).apply {
        hint = label
        setTextColor(style.ink)
        setHintTextColor(style.muted)
        setSingleLine()
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        filters = arrayOf(InputFilter.LengthFilter(max))
        setText(value)
        imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_EXTRACT_UI
    }
}
