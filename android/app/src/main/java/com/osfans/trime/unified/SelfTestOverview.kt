// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/** Read the visible counters independently of optional timings and audio metadata in older reports. */
internal data class SelfTestOverview(
    val cases: Int,
    val first: Int,
    val topSeven: Int?,
    val audio: Int?,
    val phrases: List<Pair<String, String>>,
    val partial: Boolean,
) {
    fun describe(t: (String, String) -> String) = buildString {
        if (partial) append(t("部分结果可读。", "Partial result. "))
        append(t("上次测试 $cases 句，$first 句排第一", "Last test · $first of $cases ranked first"))
        topSeven?.let { append(t("，$it 句进入前七", " · $it in the top seven")) }
        append(t("。", "."))
        audio?.let { append(t("\n另测了 $it 段内置录音。", "\nAlso tested $it built-in recordings.")) }
        if (phrases.isNotEmpty()) append(t("\n可以把没排第一的词加到个人短语。", "\nYou can add missed words to your phrases."))
    }

    companion object {
        private val groups = listOf("holdout_v2", "holdout", "inline_mixed")
        private fun JsonObject.count(key: String) =
            (get(key) as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull?.takeIf { it in 0..100_000 }

        private fun JsonObject.label(key: String) = (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content

        fun parse(json: String): SelfTestOverview? {
            val report = runCatching { Json.parseToJsonElement(json) as? JsonObject }.getOrNull() ?: return null
            var cases = 0
            var first = 0
            var topSeven: Int? = 0
            var partial = false
            val misses = linkedSetOf<Pair<String, String>>()
            val suites = groups.mapNotNull {
                val suite = report[it] as? JsonObject
                if (it in report && suite == null) partial = true
                suite
            } + listOf(report)
            for (suite in suites) {
                val count = suite.count("cases")
                val hits = suite.count("first_candidate_count")
                if (count == null || hits == null || count < 1 || hits > count) {
                    partial = true
                    continue
                }
                cases += count
                first += hits
                val top = suite.count("top_seven_count")
                topSeven = if (top != null && top in hits..count) topSeven?.plus(top) else null
                if (count == hits) continue
                val rows = suite["failures"] as? JsonArray ?: continue
                for (entry in rows.take(count - hits)) {
                    val row = entry as? JsonObject ?: continue
                    if (row.count("rank") == 1) continue
                    val text = row.label("expect") ?: continue
                    val code = row.label("input") ?: continue
                    if (PersonalPhrases.canSuggest(text, code)) misses.add(text to code)
                }
            }
            if (cases == 0) return null
            val audio = (report["voice"] as? JsonObject)?.get("audio") as? JsonObject
            val recordings = audio?.takeIf { it.label("status") == "complete" }
                ?.count("human_recordings")?.takeIf { it > 0 }
            return SelfTestOverview(cases, first, topSeven, recordings, misses.toList(), partial)
        }
    }
}
