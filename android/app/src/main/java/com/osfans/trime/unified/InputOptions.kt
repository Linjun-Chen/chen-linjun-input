// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.content.Context
import android.util.AtomicFile
import com.osfans.trime.core.data.UserDataManager
import java.io.File
import java.io.InputStream

internal object InputOptions {
    enum class Hand(private val chinese: String, private val english: String) {
        FULL("双手键盘", "Full width"), LEFT("靠左", "Left"), RIGHT("靠右", "Right");

        fun label(context: Context) = UiLanguage.text(context, chinese, english)
    }

    enum class Fuzzy(val label: String, val initial: Boolean, vararg val rules: String) {
        Z("z / zh", true, "fuzz/^zh/z/", "fuzz/^z([^h])/zh\$1/"),
        C("c / ch", true, "fuzz/^ch/c/", "fuzz/^c([^h])/ch\$1/"),
        S("s / sh", true, "fuzz/^sh/s/", "fuzz/^s([^h])/sh\$1/"),
        NL("n / l", false, "fuzz/^n/l/", "fuzz/^l/n/"),
        IN("in / ing", true, "fuzz/in\$/ing/", "fuzz/ing\$/in/"),
    }

    enum class SentenceModel(private val chinese: String, private val english: String) {
        SUPPLEMENT("补充长句候选", "Add sentence candidates"),
        RANK("调整整句排序", "Rank sentence candidates"),
        OFF("关闭", "Off");

        fun label(context: Context) = UiLanguage.text(context, chinese, english)

        companion object {
            fun stored(value: String?) = entries.firstOrNull { it.name == value }
        }
    }

    private const val FILE = "unified_input_options"
    const val GRAMMAR_MODEL = "wanxiang-lts-zh-hans"
    private const val GRAMMAR_FILE = "suishen_grammar.custom.yaml"
    private const val SENTENCE_ASSIST_FILE = "suishen_sentence_assist.custom.yaml"
    @JvmStatic fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    fun hand(context: Context) = Hand.entries.firstOrNull { it.name == prefs(context).getString("hand", null) } ?: Hand.FULL
    fun setHand(context: Context, hand: Hand) { prefs(context).edit().putString("hand", hand.name).apply() }
    fun split(context: Context) = prefs(context).getBoolean("split_wide", true)
    fun setSplit(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("split_wide", enabled).apply()
    }
    fun floating(context: Context) = prefs(context).getBoolean("floating", false)
    fun setFloating(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("floating", enabled).apply()
    }
    fun placement(context: Context): Pair<Float, Float> = prefs(context).let {
        it.getFloat("floating_x", .5f) to it.getFloat("floating_y", .7f)
    }
    fun setPlacement(context: Context, x: Float, y: Float) {
        prefs(context).edit().putFloat("floating_x", x).putFloat("floating_y", y).apply()
    }
    fun chineseSchema(context: Context) = prefs(context).getString("chinese_schema", "rime_ice") ?: "rime_ice"
    fun setChineseSchema(context: Context, schema: String) {
        prefs(context).edit().putString("chinese_schema", schema).apply()
    }
    internal const val PINYIN = "show_pinyin"
    internal fun observeDisplay(context: Context, listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener, active: Boolean) {
        if (active) prefs(context).registerOnSharedPreferenceChangeListener(listener)
        else prefs(context).unregisterOnSharedPreferenceChangeListener(listener)
    }
    fun showPinyin(context: Context) = prefs(context).getBoolean(PINYIN, true)
    fun setShowPinyin(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(PINYIN, enabled).apply()
    }

    fun explain(context: Context) = prefs(context).getBoolean("explain_candidates", true)
    fun setExplain(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("explain_candidates", enabled).apply()
    }
    fun localChoice(context: Context) = prefs(context).getBoolean("local_sentence_choice", true)
    fun setLocalChoice(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("local_sentence_choice", enabled).apply()
    }
    fun sentenceAlternatives(context: Context) = prefs(context).getBoolean("sentence_alternatives", true)
    fun setSentenceAlternatives(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("sentence_alternatives", enabled).apply()
    }
    fun mixedFirst(context: Context) = prefs(context).getBoolean("mixed_first", true)
    fun setMixedFirst(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("mixed_first", enabled).apply()
    }
    fun allowMixedFirst(chosen: Boolean, latin: Boolean, mixed: Boolean) = chosen && latin && mixed

    fun showEnglishWord(context: Context) = prefs(context).getBoolean("english_word_in_chinese", true)
    fun setShowEnglishWord(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("english_word_in_chinese", enabled).apply()
    }
    fun latinPriority(context: Context) = prefs(context).getBoolean("latin_priority", true)
    fun setLatinPriority(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("latin_priority", enabled).apply()
    }
    fun allowLatinPriority(enabled: Boolean, allowed: Boolean, blocked: Boolean, noLearning: Boolean) =
        enabled && allowed && !blocked && !noLearning

    // Old installations used one switch and always preserved rank one.
    fun addressMode(enabled: Boolean, first: Boolean) = if (!enabled) 0 else if (first) 2 else 1
    fun addressMode(context: Context) = prefs(context).let {
        addressMode(it.getBoolean("address_priority", false), it.getBoolean("address_first", false))
    }
    // The low-priority hint does not disable chat, mixed words or whole terms.
    // A missing setting can use the new default. An explicit Off must stay off.
    const val STREET_TAIL = 3
    fun streetChoice(priority: Int, saved: Boolean, hint: Boolean?) = when {
        priority in 1..2 -> priority
        hint ?: !saved -> STREET_TAIL
        else -> 0
    }
    fun streetChoice(context: Context) = prefs(context).let {
        streetChoice(addressMode(context), it.contains("address_priority"),
            if (it.contains("street_tail")) it.getBoolean("street_tail", false) else null)
    }
    fun setAddressMode(context: Context, mode: Int) {
        require(mode in 0..STREET_TAIL)
        prefs(context).edit().putBoolean("address_priority", mode in 1..2)
            .putBoolean("address_first", mode == 2)
            .putBoolean("street_tail", mode == STREET_TAIL).apply()
    }
    fun allowStreetTail(mode: Int, allowed: Boolean, blocked: Boolean, noLearning: Boolean) =
        mode == STREET_TAIL && allowAddressPriority(true, allowed, blocked, noLearning)
    fun allowAddressPriority(enabled: Boolean, isText: Boolean, blocked: Boolean, noLearning: Boolean) =
        enabled && isText && !blocked && !noLearning

    fun chatMode(context: Context): Int = prefs(context).let {
        ChatInitials.preference(it.getBoolean("chat_initials", false), it.getBoolean("chat_by_field", false))
    }
    fun setChatMode(context: Context, mode: Int) {
        require(mode in ChatInitials.OFF..ChatInitials.ALWAYS)
        prefs(context).edit().putBoolean("chat_initials", mode != ChatInitials.OFF)
            .putBoolean("chat_by_field", mode == ChatInitials.AUTO).apply()
    }

    fun prefixHint(context: Context) = prefs(context).getBoolean("prefix_hint", false)
    fun setPrefixHint(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("prefix_hint", enabled).apply()
    }

    fun fullShortcuts(context: Context) = prefs(context).getBoolean("full_shortcuts", true)
    fun flyShortcuts(context: Context) = prefs(context).getBoolean("fly_shortcuts", false)
    fun setFullShortcuts(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("full_shortcuts", enabled).apply()
    }
    fun flySavedFirst(context: Context) = prefs(context).getBoolean("fly_saved_first", false)
    fun setFlySavedFirst(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("fly_saved_first", enabled).apply()
    }
    fun setFlyShortcuts(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("fly_shortcuts", enabled).apply()
    }

    fun calendarFirst(context: Context) = prefs(context).getBoolean("calendar_first", false)
    fun setCalendarFirst(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("calendar_first", enabled).apply()
    }

    fun subjectInitials(context: Context) = prefs(context).getBoolean("subject_initials", true)
    fun setSubjectInitials(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("subject_initials", enabled).apply()
    }
    fun mixedExact(context: Context) = prefs(context).getBoolean("mixed_exact", true)
    fun setMixedExact(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("mixed_exact", enabled).apply()
    }
    fun everydayMode(context: Context) = prefs(context).let {
        EverydayMode.from(it.getBoolean("everyday_replies", true), it.getBoolean("guess_replies", true))
    }
    fun replyNearFront(context: Context) = prefs(context).getBoolean("reply_near_front", true)
    fun setEverydayMode(context: Context, mode: EverydayMode, nearFront: Boolean) {
        prefs(context).edit().putBoolean("everyday_replies", mode.replies)
            .putBoolean("guess_replies", mode.guess)
            .putBoolean("reply_near_front", nearFront).apply()
    }
    const val EXACT_SPELLING = "exact_spelling_first"
    fun preferExact(context: Context) = prefs(context).getBoolean(EXACT_SPELLING, true)
    fun setPreferExact(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(EXACT_SPELLING, enabled).apply()
    }
    fun showWholeTerms(context: Context) = prefs(context).getBoolean("whole_terms", true)
    fun setShowWholeTerms(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("whole_terms", enabled).apply()
    }
    fun deferInitials(context: Context) = prefs(context).getBoolean("defer_initials", false)
    fun setDeferInitials(context: Context, later: Boolean) {
        prefs(context).edit().putBoolean("defer_initials", later).apply()
    }
    fun showSpaced(context: Context) = prefs(context).getBoolean("mixed_spaced", true)
    fun setShowSpaced(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("mixed_spaced", enabled).apply()
    }
    fun protectRepeatedLetter(context: Context) = prefs(context).getBoolean("protect_repeated_letter", true)
    fun setProtectRepeatedLetter(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("protect_repeated_letter", enabled).apply()
    }
    fun englishCorrection(context: Context) = prefs(context).getBoolean("english_correction", true)
    fun setEnglishCorrection(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("english_correction", enabled).apply()
    }
    fun brandSlot(context: Context) = prefs(context).getBoolean("brand_slot", false)
    fun setBrandSlot(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("brand_slot", enabled).apply()
    }
    fun englishCompletion(context: Context) = prefs(context).getBoolean("english_completion", true)
    fun setEnglishCompletion(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("english_completion", enabled).apply()
    }
    fun englishSpaceCompletion(context: Context) = prefs(context).getBoolean("english_space_completion", false)
    fun setEnglishSpaceCompletion(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("english_space_completion", enabled).apply()
    }
    fun englishSpacing(context: Context) = prefs(context).getBoolean("english_tap_spacing", true)
    fun setEnglishSpacing(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("english_tap_spacing", enabled).apply()
    }
    fun englishSentenceStart(context: Context) = prefs(context).getBoolean("english_sentence_start", true)
    fun setEnglishSentenceStart(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("english_sentence_start", enabled).apply()
    }
    fun englishComma(context: Context) = prefs(context).getBoolean("english_comma", true)
    fun setEnglishComma(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("english_comma", enabled).apply()
    }
    fun englishRepeat(context: Context) = prefs(context).getBoolean("english_repeat", false)
    fun setEnglishRepeat(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("english_repeat", enabled).apply()
    }
    fun englishPhrases(context: Context) = prefs(context).getBoolean("english_phrases", false)
    fun setEnglishPhrases(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("english_phrases", enabled).apply()
    }

    fun approvedReplies(context: Context): Set<String> =
        prefs(context).getStringSet("approved_reply_ids", emptySet()).orEmpty().toSet()

    fun setApprovedReplies(context: Context, selected: Set<String>, start: Boolean = false) {
        prefs(context).edit().apply {
            putStringSet("approved_reply_ids", selected.toSet())
            if (start) putBoolean("chinese_replies", true)
        }.apply()
    }

    fun chineseContinuation(context: Context) = prefs(context).getBoolean("chinese_continuation", true)
    fun setChineseContinuation(context: Context, enabled: Boolean) =
        prefs(context).edit().putBoolean("chinese_continuation", enabled).apply()

    fun chineseReplies(context: Context) = prefs(context).getBoolean("chinese_replies", false)
    fun setChineseReplies(context: Context, enabled: Boolean) =
        prefs(context).edit().putBoolean("chinese_replies", enabled).apply()

    fun englishContinuation(context: Context) = prefs(context).getBoolean("english_continuation", true)
    fun setEnglishContinuation(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("english_continuation", enabled).apply()
    }
    fun englishModel(context: Context) = prefs(context).getBoolean("english_model", true)
    fun setEnglishModel(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("english_model", enabled).apply()
    }
    fun englishPunctuation(context: Context) = prefs(context).getBoolean("english_punctuation", false)
    fun setEnglishPunctuation(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("english_punctuation", enabled).apply()
    }
    fun backspaceClear(context: Context) = prefs(context).getBoolean("backspace_clear", true)
    fun setBackspaceClear(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("backspace_clear", enabled).apply()
    }
    fun toolbarPin(context: Context, full: Boolean): String =
        ToolbarChoices.sanitize(prefs(context).getString(ToolbarChoices.key(full), null))

    fun setToolbarPin(context: Context, full: Boolean, action: String) {
        val edit = prefs(context).edit().putString(ToolbarChoices.key(full), ToolbarChoices.sanitize(action))
        if (full) edit.remove(ToolbarChoices.FULL_ORDER)
        edit.apply()
    }

    fun fullTools(context: Context): List<String> =
        ToolbarChoices.restore(prefs(context).getString(ToolbarChoices.FULL_ORDER, null), toolbarPin(context, true))

    fun saveFullTools(context: Context, order: List<String>) {
        prefs(context).edit()
            .putString(ToolbarChoices.FULL_ORDER, ToolbarChoices.encode(order))
            .putString(ToolbarChoices.key(true), order.firstOrNull() ?: ToolbarChoices.DEFAULT)
            .apply()
    }

    fun typingExamples(context: Context, full: Boolean): Boolean {
        val p = prefs(context)
        val key = TypingTips.exampleKey(full)
        return TypingTips.examples(full, if (p.contains(key)) p.getBoolean(key, full) else null)
    }
    fun setTypingExamples(context: Context, full: Boolean, show: Boolean) {
        prefs(context).edit().putBoolean(TypingTips.exampleKey(full), show).apply()
    }

    fun shortcutLabels(context: Context) = prefs(context).getBoolean("key_shortcut_labels", false)
    fun setShortcutLabels(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("key_shortcut_labels", enabled).apply()
    }

    fun fullToolbar(context: Context) = prefs(context).getBoolean("full_toolbar", false)
    fun setFullToolbar(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("full_toolbar", enabled).apply()
    }
    fun fuzzy(context: Context, group: Fuzzy) = prefs(context).getBoolean(group.name, group.initial)
    fun count(context: Context) = prefs(context).getInt("candidate_count", 7).takeIf { it in 5..9 && it % 2 == 1 } ?: 7
    fun dirty(context: Context) = revision(context) != prefs(context).getLong("applied", 0)
    fun revision(context: Context) = prefs(context).getLong("revision", 0)
    fun grammarRequested(context: Context) = sentenceModel(context) != SentenceModel.OFF
    fun grammarAvailable(context: Context) = Enhancements.grammarFile(context) != null
    fun sentenceModel(context: Context): SentenceModel {
        val preferences = prefs(context)
        SentenceModel.stored(preferences.getString("sentence_model_mode", null))?.let { return it }
        if (!preferences.getBoolean("grammar", true)) return SentenceModel.OFF
        return if (deployedSentenceModel() == SentenceModel.RANK) SentenceModel.RANK else SentenceModel.SUPPLEMENT
    }

    fun setSentenceModel(context: Context, model: SentenceModel) = changed(context) {
        putString("sentence_model_mode", model.name)
        putBoolean("grammar", model != SentenceModel.OFF)
    }

    fun grammarFiles(mode: SentenceModel): Map<String, String> {
        fun language(enabled: Boolean) = if (enabled) "language: $GRAMMAR_MODEL\n" else "language: \"\"\n"
        return mapOf(
            GRAMMAR_FILE to language(mode == SentenceModel.RANK),
            SENTENCE_ASSIST_FILE to language(mode == SentenceModel.SUPPLEMENT),
        )
    }

    fun grammarDeployed() = deployedSentenceModel()?.let { it != SentenceModel.OFF }

    fun deployedSentenceModel(): SentenceModel? {
        val compiled = UserDataManager.userDataDir.resolve("build/rime_ice.schema.yaml")
        if (!compiled.isFile) return null
        val lines = compiled.readLines()
        fun usesWanxiang(section: String) = lines.asSequence().dropWhile { it.trimEnd() != "$section:" }
            .drop(1).takeWhile { it.firstOrNull()?.isWhitespace() == true }
            .map(String::trim).firstOrNull { it.startsWith("language:") }
            ?.substringAfter(':')?.trim()?.trim('\'', '"') == GRAMMAR_MODEL
        return when {
            usesWanxiang("grammar") -> SentenceModel.RANK
            usesWanxiang("suishen_model_alternatives") -> SentenceModel.SUPPLEMENT
            else -> SentenceModel.OFF
        }
    }

    fun changed(context: Context, values: android.content.SharedPreferences.Editor.() -> Unit = {}) {
        val shared = prefs(context)
        shared.edit().apply(values).putLong("revision", revision(context) + 1).apply()
    }

    fun markDeployed(context: Context, revision: Long) {
        prefs(context).edit().putLong("applied", revision).apply()
    }

    fun reset(context: Context) = changed(context) {
        Fuzzy.entries.forEach { remove(it.name) }
        remove("candidate_count")
        remove("grammar")
        putString("sentence_model_mode", SentenceModel.SUPPLEMENT.name)
        remove("hand")
        remove("split_wide")
        remove("floating")
        remove(PINYIN)
        remove("explain_candidates")
        remove("sentence_alternatives")
        remove("local_sentence_choice")
        remove(OnDevicePerformance.KEY)
        remove("english_word_in_chinese")
        remove("mixed_exact")
        remove("mixed_spaced")
        remove(EXACT_SPELLING)
        remove("whole_terms")
        remove("defer_initials")
        remove("everyday_replies")
        remove("guess_replies")
        remove("reply_near_front")
        remove("mixed_first")
        remove("subject_initials")
        remove("chat_initials")
        remove("chat_by_field")
        remove("address_priority")
        remove("address_first")
        remove("street_tail")
        remove("english_punctuation")
        remove("english_correction")
        remove("protect_repeated_letter")
        remove("english_completion")
        remove("english_space_completion")
        remove("english_tap_spacing")
        remove("chinese_continuation")
        remove("chinese_replies")
        remove("approved_reply_ids")
        remove("english_continuation")
        remove("english_phrases")
        remove("english_repeat")
        remove("english_comma")
        remove("english_sentence_start")
        remove("backspace_clear")
        remove("full_toolbar")
        remove(ToolbarChoices.key(false))
        remove(ToolbarChoices.key(true))
        remove(ToolbarChoices.FULL_ORDER)
    }

    fun savedFiles(): Map<File, String?> {
        val profile = UserDataManager.userDataDir
        return listOf("suishen_input.custom.yaml", "suishen_menu.custom.yaml", "suishen_phrases.txt",
            GRAMMAR_FILE, SENTENCE_ASSIST_FILE)
            .map(profile::resolve).associateWith { file -> file.takeIf(File::isFile)?.readText() }
    }

    fun restoreFiles(originals: Map<File, String?>) {
        for ((file, text) in originals) {
            if (file.takeIf(File::isFile)?.readText() == text && (!file.exists() || file.isFile)) continue
            if (text == null) check(!file.exists() || file.delete()) { "无法还原配置文件。" }
            else atomicText(file, text)
        }
    }

    fun stage(context: Context) {
        val profile = UserDataManager.userDataDir
        val rules = Fuzzy.entries.filter { fuzzy(context, it) }.flatMap { it.rules.asList() }
        val patch = if (rules.isEmpty()) "patch: {}\n" else
            "patch:\n  \"speller/algebra/+\":\n" + rules.joinToString("") { "    - $it\n" }
        val files = linkedMapOf(
            "suishen_input.custom.yaml" to patch,
            "suishen_menu.custom.yaml" to "patch:\n  menu/page_size: ${count(context)}\n",
            "suishen_phrases.txt" to PersonalPhrases.asRimeTable(context),
        )
        if (Enhancements.offered(context, Enhancements.Kind.GRAMMAR)) {
            val mode = if (grammarAvailable(context)) sentenceModel(context) else SentenceModel.OFF
            files.putAll(grammarFiles(mode))
        }
        for ((name, value) in files) {
            val file = profile.resolve(name)
            if (!file.isFile || file.readText() != value) atomicText(file, value)
        }
    }
}

internal fun atomicText(file: File, value: String) {
    val atomic = AtomicFile(file)
    val stream = atomic.startWrite()
    try {
        stream.write(value.toByteArray(Charsets.UTF_8))
        atomic.finishWrite(stream)
    } catch (error: Exception) {
        atomic.failWrite(stream)
        throw error
    }
    check(file.readText() == value) { "配置文件写入后校验失败。" }
}

internal fun readBounded(stream: InputStream, limit: Int): ByteArray {
    val output = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val size = stream.read(buffer)
        if (size < 0) break
        require(output.size() + size <= limit) { "文件超过大小限制。" }
        output.write(buffer, 0, size)
    }
    return output.toByteArray()
}
