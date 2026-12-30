// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put

/**
 * Only aggregate counts and durations cross the document boundary. Do not copy
 * arbitrary fields even from a report produced by an older version of this app.
 */
internal object DiagnosticSummary {
    private val buildPattern = Regex("""[0-9]{1,5}\.[0-9]{1,5}\.[0-9]{1,5}(?:-beta\.[0-9]{1,6})?""")
    private fun objectOrNull(text: String?): JsonObject? =
        text?.let { runCatching { Json.parseToJsonElement(it) as? JsonObject }.getOrNull() }

    private fun JsonObjectBuilder.number(source: JsonObject, key: String, limit: Int, integer: Boolean = true) {
        val value = source[key] as? JsonPrimitive ?: return
        if (value.isString) return
        val n = value.doubleOrNull ?: return
        if (!n.isFinite() || n < 0 || n > limit || (integer && n.toInt().toDouble() != n)) return
        if (integer) put(key, n.toInt()) else put(key, n)
    }

    private fun JsonObject.suite() = buildJsonObject {
        for (key in listOf("cases", "first_candidate_count", "top_seven_count")) number(this@suite, key, 100_000)
        for (key in listOf("p50_ms", "p90_ms", "p95_ms", "first_key_p95_ms")) number(this@suite, key, 600_000, false)
    }

    private fun JsonObject.speech() = buildJsonObject {
        for (key in listOf("text_pass", "text_total", "facts_pass", "facts_total")) number(this@speech, key, 100_000)
        val audio = this@speech["audio"] as? JsonObject ?: return@buildJsonObject
        number(audio, "human_recordings", 100_000)
        val all = (audio["scores"] as? JsonObject)?.get("all") as? JsonObject ?: return@buildJsonObject
        for (key in listOf("reference_tokens", "asr_edits")) number(all, key, 1_000_000)
    }

    private fun JsonObjectBuilder.timing(name: String, timing: SessionMetrics.Timing?) {
        if (timing == null) return
        put(name, buildJsonObject {
            put("samples", timing.count)
            put("p90_ms", timing.p90Ms)
        })
    }

    fun encode(
        build: String,
        sdk: Int,
        replay: String?,
        deployment: String?,
        session: SessionMetrics.Summary?,
    ): String = buildJsonObject {
        put("v", 2)
        if (buildPattern.matches(build)) put("build", build)
        if (sdk in 26..200) put("android_sdk", sdk)
        objectOrNull(replay)?.let { source ->
            put("self_test", buildJsonObject {
                put("fixed", source.suite())
                for (key in listOf("holdout", "holdout_v2", "inline_mixed")) {
                    (source[key] as? JsonObject)?.let { put(key, it.suite()) }
                }
                (source["voice"] as? JsonObject)?.let { put("voice", it.speech()) }
            })
        }
        objectOrNull(deployment)?.let { source ->
            put("deploy", buildJsonObject {
                (source["ok"] as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull?.let { put("ok", it) }
                number(source, "warnings", 100_000)
                number(source, "elapsed_ms", 3_600_000)
            })
        }
        if (session != null && !session.empty) put("session", buildJsonObject {
            put("commits", session.commits)
            put("ranked", session.ranked)
            put("first", session.first)
            put("pages", session.pages)
            put("backspaces", session.backspaces)
            put("characters", session.characters)
            put("voice_results", session.voiceResults)
            timing("insert", session.insert)
            timing("show", session.show)
            timing("start", session.start)
            timing("pre_draw", session.preDraw)
            timing("voice", session.voice)
        })
    }.toString()
}
