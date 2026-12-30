// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.content.Context
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

internal object LearnedWords {
    data class Word(val dictionary: LearningSync.Dictionary, val code: String, val text: String, val observed: Long)

    private fun file(context: Context) = context.filesDir.resolve("learned-words.json")
    private fun read(context: Context) = if (file(context).isFile) JSONObject(file(context).readText()) else JSONObject()
    fun hasBaseline(context: Context) = file(context).isFile

    fun recent(context: Context, now: Long = System.currentTimeMillis()): List<Word> = runCatching {
        val records = read(context).optJSONArray("recent") ?: JSONArray()
        val threshold = now - TimeUnit.DAYS.toMillis(7)
        (0 until records.length()).map { index ->
            records.getJSONObject(index).let {
                Word(LearningSync.Dictionary.valueOf(it.getString("dictionary")), it.getString("code"),
                    it.getString("text"), it.getLong("observed"))
            }
        }.filter { it.observed in threshold..now }.sortedByDescending { it.observed }
    }.getOrDefault(emptyList())

    fun today(context: Context): Int {
        val midnight = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return recent(context).count { it.observed >= midnight }
    }

    // Calls are serialized with the native backup, merge and removal operations.
    fun observe(context: Context, active: List<Word>, recordNew: Boolean) {
        if (PrivacyControls.enabled) return
        val digest = MessageDigest.getInstance("SHA-256")
        fun key(word: Word): String {
            val bytes = "${word.dictionary.name}\t${word.code}\t${word.text}".encodeToByteArray()
            return Base64.encodeToString(digest.digest(bytes), Base64.NO_WRAP or Base64.NO_PADDING)
        }
        val previous = read(context).optJSONArray("known")
        val known = if (previous == null) emptySet()
            else (0 until previous.length()).mapTo(HashSet()) { previous.getString(it) }
        val current = active.associateBy(::key)
        val recent = recent(context).filter { key(it) in current }.toMutableList()
        if (previous != null && recordNew) recent.addAll(current.filterKeys { it !in known }.values)
        val records = JSONArray()
        for (word in recent.sortedByDescending { it.observed }) {
            records.put(JSONObject().put("dictionary", word.dictionary.name).put("code", word.code)
                .put("text", word.text).put("observed", word.observed))
        }
        if (!PrivacyControls.enabled) atomicText(file(context),
            JSONObject().put("known", JSONArray(current.keys.toList())).put("recent", records).toString())
    }
}
