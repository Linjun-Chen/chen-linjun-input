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

    private const val FILE = "unified_input_options"
    const val GRAMMAR_MODEL = "wanxiang-lts-zh-hans"
    const val GRAMMAR_FILE = "suishen_grammar.custom.yaml"
    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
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
    fun explain(context: Context) = prefs(context).getBoolean("explain_candidates", true)
    fun setExplain(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("explain_candidates", enabled).apply()
    }
    fun sentenceAlternatives(context: Context) = prefs(context).getBoolean("sentence_alternatives", true)
    fun setSentenceAlternatives(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("sentence_alternatives", enabled).apply()
    }
    fun englishCorrection(context: Context) = prefs(context).getBoolean("english_correction", true)
    fun setEnglishCorrection(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("english_correction", enabled).apply()
    }
    fun englishCompletion(context: Context) = prefs(context).getBoolean("english_completion", true)
    fun setEnglishCompletion(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("english_completion", enabled).apply()
    }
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
    fun fuzzy(context: Context, group: Fuzzy) = prefs(context).getBoolean(group.name, group.initial)
    fun count(context: Context) = prefs(context).getInt("candidate_count", 7).takeIf { it in 5..9 && it % 2 == 1 } ?: 7
    fun dirty(context: Context) = revision(context) != prefs(context).getLong("applied", 0)
    fun revision(context: Context) = prefs(context).getLong("revision", 0)
    fun grammarRequested(context: Context) = prefs(context).getBoolean("grammar", true)
    fun grammarAvailable(context: Context) = Enhancements.grammarFile(context) != null
    fun grammarText(enabled: Boolean) = if (enabled) "language: $GRAMMAR_MODEL\n" else "language: \"\"\n"

    fun grammarDeployed(): Boolean? {
        val compiled = UserDataManager.userDataDir.resolve("build/rime_ice.schema.yaml")
        if (!compiled.isFile) return null
        return compiled.useLines { lines ->
            lines.dropWhile { it.trimEnd() != "grammar:" }.drop(1)
                .takeWhile { it.firstOrNull()?.isWhitespace() == true }
                .map(String::trim).firstOrNull { it.startsWith("language:") }
                ?.substringAfter(':')?.trim()?.trim('\'', '"') == GRAMMAR_MODEL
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
        remove("hand")
        remove("split_wide")
        remove("floating")
        remove("explain_candidates")
        remove("sentence_alternatives")
        remove("english_punctuation")
        remove("english_correction")
        remove("english_completion")
        remove("english_continuation")
    }

    fun savedFiles(): Map<File, String?> {
        val profile = UserDataManager.userDataDir
        return listOf("suishen_input.custom.yaml", "suishen_menu.custom.yaml", "suishen_phrases.txt", GRAMMAR_FILE)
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
            files[GRAMMAR_FILE] = grammarText(grammarRequested(context) && grammarAvailable(context))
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
