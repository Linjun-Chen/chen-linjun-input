// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.content.Context
import android.os.SystemClock
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import org.json.JSONObject

internal object VoiceAudioSelfTest {
    private const val CORPUS = "voice-audio-v1"
    private val token = Regex("\\p{sc=Han}|[a-z0-9]+(?:['’][a-z0-9]+)*")

    private data class Score(var cases: Int = 0, var referenceTokens: Int = 0, var asrEdits: Int = 0, var formattedEdits: Int = 0) {
        fun toJson(): JSONObject = JSONObject().put("cases", cases).put("reference_tokens", referenceTokens)
            .put("asr_edits", asrEdits).put("formatted_vs_literal_edits", formattedEdits)
    }

    suspend fun run(context: Context, progress: (Long, Long) -> Unit): JSONObject {
        if (VoiceOptions.language(context) == VoiceEngine.PARAKEET) {
            val precision = Enhancements.precisionEnglishDirectory(context)
            if (precision != null) return runModel(context, precision, VoiceEngine.PARAKEET, progress)
        }
        val standard = Enhancements.speechDirectory(context)
        val mixed = Enhancements.mixedSpeechDirectory(context)
        if (standard == null && mixed == null) return JSONObject().put("status", "pack_missing").put("corpus", CORPUS)
        val compare = standard != null && mixed != null
        val result = runModel(context, standard ?: checkNotNull(mixed), if (standard == null) VoiceEngine.X_ASR else "sensevoice") { completed, count ->
            progress(completed, if (compare) count * 2 else count)
        }
        if (standard != null && mixed != null) {
            result.put("mixed_comparison", runModel(context, mixed, VoiceEngine.X_ASR) { completed, count ->
                progress(count + completed, count * 2)
            })
        }
        return result
    }

    private suspend fun runModel(
        context: Context, directory: File, recognizer: String, progress: (Long, Long) -> Unit,
    ): JSONObject {
        val engine = VoiceEngine()
        return try {
            val bytes = context.assets.open("$CORPUS/index.json").use { it.readBytes() }
            val index = JSONObject(bytes.toString(Charsets.UTF_8)).getJSONArray("samples")
            val clips = List(index.length()) { index.getJSONObject(it) }.filter {
                recognizer != VoiceEngine.PARAKEET || it.getString("language") == "en" || it.getString("condition") == "silence"
            }
            val scores = linkedMapOf<String, Score>()
            val loads = JSONObject()
            val results = JSONArray()
            var silencePassed = false
            var originals = 0
            progress(0, clips.size.toLong())
            for ((position, clip) in clips.withIndex()) {
                currentCoroutineContext().ensureActive()
                val id = clip.getString("id")
                val mode = clip.getString("language")
                val modelLanguage = if (recognizer == "sensevoice") mode else recognizer
                val condition = clip.getString("condition")
                val reference = clip.getString("reference")
                val pcm = context.assets.open("$CORPUS/$id.pcm").use { it.readBytes() }
                check(pcm.size == 2 * clip.getInt("samples") && sha256(pcm) == clip.getString("sha256"))
                val buffer = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                val samples = FloatArray(buffer.remaining()) { buffer.get() / 32768.0f }
                if (!engine.isLoaded(directory, modelLanguage)) {
                    val started = SystemClock.elapsedRealtime()
                    engine.prepare(directory, modelLanguage)
                    if (!loads.has(modelLanguage)) loads.put(modelLanguage, SystemClock.elapsedRealtime() - started)
                }
                val started = SystemClock.elapsedRealtimeNanos()
                val raw = engine.decode(samples)
                val recognized = (SystemClock.elapsedRealtimeNanos() - started) / 1_000_000.0
                val hint = VoicePhraseHints.suggest(raw, "")
                val formatted = DictationEditor.draft(raw, hint, "", true, false, true).formatted
                val formatting = (SystemClock.elapsedRealtimeNanos() - started) / 1_000_000.0 - recognized
                val expected = tokens(reference)
                val rawEdits = distance(expected, tokens(raw))
                val formattedEdits = distance(expected, tokens(formatted))
                when (condition) {
                    "silence" -> silencePassed = raw.isEmpty() && formatted.isEmpty()
                    "original" -> {
                        originals++
                        for (group in listOf("all", mode)) {
                            val score = scores.getOrPut(group) { Score() }
                            score.cases++
                            score.referenceTokens += expected.size
                            score.asrEdits += rawEdits
                            score.formattedEdits += formattedEdits
                        }
                    }
                }
                results.put(JSONObject(clip.toString()).put("raw", raw).put("formatted", formatted)
                    .put("asr_edits", rawEdits).put("formatted_vs_literal_edits", formattedEdits)
                    .put("reference_tokens", expected.size).put("decode_ms", recognized).put("format_ms", formatting))
                progress((position + 1).toLong(), clips.size.toLong())
            }
            JSONObject().put("status", "complete").put("corpus", CORPUS).put("corpus_sha256", sha256(bytes))
                .put("recognizer", recognizer)
                .put("human_recordings", originals).put("controls", clips.size - originals)
                .put("silence_pass", silencePassed).put("model_load_ms", loads)
                .put("scores", JSONObject(scores.mapValues { it.value.toJson() })).put("samples", results)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            JSONObject().put("status", "error").put("corpus", CORPUS).put("reason", error.javaClass.simpleName)
        } catch (error: LinkageError) {
            JSONObject().put("status", "error").put("corpus", CORPUS).put("reason", error.javaClass.simpleName)
        } finally {
            engine.close()
        }
    }

    private fun sha256(value: ByteArray) = MessageDigest.getInstance("SHA-256").digest(value).joinToString("") { "%02x".format(it) }

    private fun tokens(value: String): List<String> = token.findAll(
        Normalizer.normalize(value, Normalizer.Form.NFKC).lowercase(Locale.ROOT),
    ).map { it.value.replace('’', '\'') }.toList()

    private fun distance(reference: List<String>, actual: List<String>): Int {
        var previous = IntArray(actual.size + 1) { it }
        var row = IntArray(actual.size + 1)
        for ((index, expected) in reference.withIndex()) {
            row[0] = index + 1
            for ((column, heard) in actual.withIndex()) {
                val substitution = if (expected == heard) 0 else 1
                row[column + 1] = minOf(row[column] + 1, previous[column + 1] + 1, previous[column] + substitution)
            }
            val spare = previous
            previous = row
            row = spare
        }
        return previous.last()
    }
}
