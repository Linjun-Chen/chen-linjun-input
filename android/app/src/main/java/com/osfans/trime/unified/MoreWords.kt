// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import java.io.InputStream
import kotlinx.coroutines.CancellationException

/** A user-initiated lookup, separate from the typing engine. Never store the query. */
internal object MoreWords {
    private const val LIMIT = 24
    // Keep the existing matches first. Only packaged, read-only word lists with pronunciations.
    private val sources = listOf(
        "rime/cn_dicts/base.dict.yaml",
        "rime/cn_dicts/ext.dict.yaml",
        "rime/cn_dicts/suishen_expansion_academic_math.dict.yaml",
        "rime/cn_dicts/suishen_expansion_academic_mechanics.dict.yaml",
        "rime/cn_dicts/suishen_expansion_academic_physics.dict.yaml",
        "rime/cn_dicts/suishen_expansion_b256_cow.dict.yaml",
        "rime/cn_dicts/suishen_expansion_b256_indexing.dict.yaml",
        "rime/cn_dicts/suishen_expansion_b256_miaob.dict.yaml",
        "rime/cn_dicts/suishen_expansion_b256_thuocl.dict.yaml",
        "rime/cn_dicts/suishen_expansion_cassotis_computing.dict.yaml",
        "rime/cn_dicts/suishen_expansion_cassotis_daily.dict.yaml",
        "rime/cn_dicts/suishen_expansion_cassotis_idioms.dict.yaml",
        "rime/cn_dicts/suishen_expansion_cassotis_names.dict.yaml",
        "rime/cn_dicts/suishen_expansion_cassotis_proper.dict.yaml",
        "rime/cn_dicts/suishen_expansion_cedict_recent.dict.yaml",
        "rime/cn_dicts/suishen_expansion_cedpane_names.dict.yaml",
        "rime/cn_dicts/suishen_expansion_engineering_communications.dict.yaml",
        "rime/cn_dicts/suishen_expansion_engineering_computing.dict.yaml",
        "rime/cn_dicts/suishen_expansion_engineering_materials.dict.yaml",
        "rime/cn_dicts/suishen_expansion_engineering_mechanisms.dict.yaml",
        "rime/cn_dicts/suishen_expansion_miaob_idioms.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_accounting.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_administration.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_astronomy.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_chemistry.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_civil.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_earth_science.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_ecology.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_econometrics.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_economics.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_education.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_electrical.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_geography.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_geology.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_graphics.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_hydraulics.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_library.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_management.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_marine.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_math_readings.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_media.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_musicians.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_physicists.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_places.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_psychology.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_scientists.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_sociology.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_sports.dict.yaml",
        "rime/cn_dicts/suishen_expansion_reference_statistics.dict.yaml",
        "rime/cn_dicts/suishen_expansion_science_math.dict.yaml",
        "rime/cn_dicts/suishen_expansion_science_physics.dict.yaml",
        "rime/cn_dicts/suishen_expansion_thuocl_names.dict.yaml",
        "rime/cn_dicts/suishen_expansion_topics_diming.dict.yaml",
        "rime/cn_dicts/suishen_expansion_topics_huaxue.dict.yaml",
        "rime/cn_dicts/suishen_expansion_topics_wuzhong.dict.yaml",
        "rime/cn_dicts/suishen_expansion_topics_yaopin.dict.yaml",
        "rime/cn_dicts/suishen_expansion_topics_yixue.dict.yaml",
        "rime/cn_dicts/suishen_expansion_wanxiang_diming.dict.yaml",
        "rime/cn_dicts/suishen_expansion_wanxiang_huaxue.dict.yaml",
        "rime/cn_dicts/suishen_expansion_wanxiang_reviewed.dict.yaml",
        "rime/cn_dicts/suishen_expansion_wanxiang_wuzhong.dict.yaml",
        "rime/cn_dicts/suishen_expansion_wanxiang_yaopin.dict.yaml",
        "rime/cn_dicts/suishen_expansion_wanxiang_yixue.dict.yaml",
        "rime/cn_dicts/suishen_libremath.dict.yaml",
        "rime/cn_dicts/suishen_public_cedict.dict.yaml",
        "rime/cn_dicts/suishen_public_thuocl.dict.yaml",
        "rime/cn_dicts/suishen_public_wanxiang.dict.yaml",
        "rime/cn_dicts/suishen_reviewed_homophones.dict.yaml",
        "rime/cn_dicts/suishen_reviewed_readings.dict.yaml",
        "rime/cn_dicts/suishen_sentence_fragments.dict.yaml",
        "rime/cn_dicts/suishen_transit_zouzou.dict.yaml",
    )

    data class Hit(val row: MixedWordBook.Row, val spelling: String, val split: Int = 0)
    data class Matches(val words: List<Hit>, val truncated: Boolean)

    fun key(raw: String): String? {
        if (raw.length > 128) return null
        val clean = buildString {
            for (ch in raw) when (ch) {
                ' ', '　' -> Unit
                in 'a'..'z', in '一'..'鿿' -> append(ch)
                in 'A'..'Z' -> append(ch.lowercaseChar())
                in 'Ａ'..'Ｚ' -> append('a' + (ch - 'Ａ'))
                in 'ａ'..'ｚ' -> append('a' + (ch - 'ａ'))
                else -> return null
            }
        }
        if (clean.length in 2..12 && clean.all { it in '一'..'鿿' }) return clean
        return clean.takeIf { it.length in 3..40 && it.all { ch -> ch in 'a'..'z' } }
    }

    // Consume a complete syllable or only its initial. Never accept a truncated last syllable
    // or guess that a missing character was meant. Match using the whole word's reading.
    private fun fits(line: String, start: Int, end: Int, keys: String, pos: Int, left: Int): Boolean {
        if (keys.length - pos !in left..left * 6 || start >= end || line[start] != keys[pos]) return false
        var next = start + 1
        while (next < end && line[next] != ' ') next++
        val length = next - start
        if (length !in 1..6) return false
        if (left == 1) return next == end && (keys.length == pos + 1 ||
            (keys.length == pos + length && line.regionMatches(start, keys, pos, length)))
        if (next == end) return false
        if (length > 1 && line.regionMatches(start, keys, pos, length) &&
            fits(line, next + 1, end, keys, pos + length, left - 1)) return true
        return fits(line, next + 1, end, keys, pos + 1, left - 1)
    }

    // The ordinary lookup contract stays strict. Only the dictionary dialog accepts
    // Han plus initials or Pinyin (e.g. 数据fenx), or explains a name as two attested words.
    private fun pieces(raw: String): String? {
        if (raw.length > 128) return null
        val clean = buildString {
            for (ch in raw) when (ch) {
                ' ', '　' -> Unit
                in '一'..'鿿', in 'a'..'z' -> append(ch)
                in 'A'..'Z' -> append(ch.lowercaseChar())
                in 'Ａ'..'Ｚ' -> append('a' + (ch - 'Ａ'))
                in 'ａ'..'ｚ' -> append('a' + (ch - 'ａ'))
                else -> return null
            }
        }
        return clean.takeIf { it.length in 3..40 &&
            (it.length <= 12 || it.any { c -> c in "aeiouv" } || hasDigraph(it)) && it.any { c -> c in 'a'..'z' } && it.any { c -> c in '一'..'鿿' } }
    }

    fun canExplore(raw: String) = key(raw) != null || pieces(raw) != null

    // The settings dialog only. Do not start a dictionary scan on the typing path.
    fun needsFallback(raw: String, immediateMatches: Int) = immediateMatches == 0 && canExplore(raw)

    private fun hasDigraph(keys: String) = keys.contains("zh") || keys.contains("ch") || keys.contains("sh")

    fun explore(raw: String, active: () -> Boolean, open: (String) -> InputStream): Matches =
        scan(raw, active, open, explain = true)

    fun lookup(raw: String, active: () -> Boolean, open: (String) -> InputStream): Matches =
        scan(raw, active, open, explain = false)

    // A letter stands for exactly one initial. A Han character must match at its
    // actual position, so a homophone is never substituted for a known character.
    private fun agrees(line: String, keys: String, start: Int, end: Int): Boolean {
        var pos = start
        for (i in keys.indices) {
            if (pos >= end) return false
            val c = keys[i]
            if ((if (c in 'a'..'z') line[pos] else line[i]) != c) return false
            while (pos < end && line[pos] != ' ') pos++
            pos++
        }
        return pos == end + 1
    }

    // The known Chinese characters are literal anchors. A Latin run may spell out
    // a syllable or give just its initial. Move one dictionary syllable at a time,
    // never skip a character, and require an exact end on both sides.
    private fun mixedFits(
        line: String, keys: String, start: Int, end: Int, count: Int,
        at: Int = 0, pos: Int = 0, digraphs: Boolean = false
    ): Boolean {
        if (at == count) return pos == keys.length && start == end + 1
        val left = count - at
        if (keys.length - pos !in left..left * 6 || start >= end) return false
        val ch = keys[pos]
        val han = ch in '一'..'鿿'
        if (ch != (if (han) line[at] else line[start])) return false
        var next = start + 1
        while (next < end && line[next] != ' ') next++
        val n = next - start
        if (n !in 1..6) return false
        if (!han && n > 1 && line.regionMatches(start, keys, pos, n) &&
            mixedFits(line, keys, next + 1, end, count, at + 1, pos + n, digraphs)) return true
        if (digraphs && ch in "zcs" && n > 2 && line[start + 1] == 'h' &&
            keys.getOrNull(pos + 1) == 'h' &&
            mixedFits(line, keys, next + 1, end, count, at + 1, pos + 2, true)) return true
        return mixedFits(line, keys, next + 1, end, count, at + 1, pos + 1, digraphs)
    }

    private fun scan(raw: String, active: () -> Boolean, open: (String) -> InputStream, explain: Boolean): Matches {
        val pattern = if (explain) pieces(raw) else null
        val keys = pattern ?: key(raw) ?: return Matches(emptyList(), false)
        val chinese = pattern == null && keys.first() in '一'..'鿿'
        val ends = mutableMapOf<String, MutableSet<String>>()
        val join = explain && chinese && keys.length >= 4
        val found = linkedSetOf<Hit>()
        val extra = linkedSetOf<Hit>()
        val allowDigraph = explain && !chinese && hasDigraph(keys)
        val longerInitials = linkedSetOf<Hit>()
        fun checkActive() {
            if (!active()) throw CancellationException("Word search closed")
        }
        for (asset in sources) {
            checkActive()
            open(asset).reader(Charsets.UTF_8).buffered(64 * 1024).use { reader ->
                var n = 0
                while (true) {
                    if ((n++ and 511) == 0) checkActive()
                    val line = reader.readLine() ?: break
                    if (chinese && !join && !line.startsWith(keys)) continue
                    if (join && (line.isEmpty() || keys.indexOf(line.first()) < 0)) continue
                    val count = line.indexOf('\t')
                    if (count !in 2..12 || line.length <= count + 1 || line[0] !in '一'..'鿿') continue
                    val partial = chinese && keys.length != count
                    if (partial) {
                        if (!join || count > keys.length - 2 || found.isNotEmpty()) continue
                        if (!line.regionMatches(0, keys, 0, count) && !line.regionMatches(0, keys, keys.length - count, count)) continue
                    } else if (chinese && !line.startsWith(keys)) continue
                    if (pattern != null && count > pattern.length) continue
                    if (!chinese && (if (keys.first() in 'a'..'z') line[count + 1] else line.first()) != keys.first()) continue
                    val start = count + 1
                    val end = line.indexOf('\t', start).let { if (it < 0) line.length else it }
                    val ordinary = when {
                        chinese -> true
                        pattern == null -> fits(line, start, end, keys, 0, count)
                        count == pattern.length -> agrees(line, pattern, start, end)
                        else -> mixedFits(line, pattern, start, end, count)
                    }
                    if (!ordinary && (!allowDigraph || count >= keys.length || longerInitials.size > LIMIT ||
                        !mixedFits(line, keys, start, end, count, digraphs = true))) continue
                    val text = line.substring(0, count)
                    if (!text.all { it in '一'..'鿿' }) continue
                    val spelling = line.substring(start, end)
                    val syllables = spelling.split(' ')
                    if (syllables.size != count || syllables.any { part ->
                            part.length !in 1..6 || part.any { it !in 'a'..'z' }
                        }) continue
                    if (partial) {
                        ends.getOrPut(text) { mutableSetOf() }.add(spelling)
                        continue
                    }
                    if (!ordinary) {
                        longerInitials.add(hit(text, spelling))
                        continue
                    }
                    // Retain the original order even when a full syllable
                    // happens to be a set of initials for a longer term.
                    if (pattern != null && count < pattern.length) {
                        if (extra.size <= LIMIT) extra.add(hit(text, spelling))
                        continue
                    }
                    found.add(hit(text, spelling))
                    if (found.size > LIMIT && !chinese) {
                        checkActive()
                        return Matches(found.take(LIMIT), true)
                    }
                }
            }
        }
        checkActive()
        if (join && found.isEmpty()) {
            // A single whole-word match always wins. Never guess between readings.
            var result: Hit? = null
            for (at in 2..(keys.length - 2)) {
                val left = ends[keys.take(at)] ?: continue
                val right = ends[keys.drop(at)] ?: continue
                val first = left.singleOrNull() ?: return Matches(emptyList(), false)
                val last = right.singleOrNull() ?: return Matches(emptyList(), false)
                val reading = first + " " + last
                if (result != null && result.spelling != reading) return Matches(emptyList(), false)
                if (result == null) result = hit(keys, reading, at)
            }
            if (result != null) found.add(result)
        }
        if (extra.isNotEmpty() || longerInitials.isNotEmpty()) {
            found.addAll(extra)
            found.addAll(longerInitials)
            return Matches(found.take(LIMIT), found.size > LIMIT)
        }
        return Matches(found.toList(), false)
    }

    private fun hit(text: String, spelling: String, split: Int = 0): Hit {
        val initials = spelling.split(' ').joinToString("") { it.first().toString() }
        return Hit(MixedWordBook.Row(text, initials, spelling.replace(" ", ""), ""), spelling, split)
    }
}
