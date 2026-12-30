// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.content.Context
import android.net.Uri
import com.osfans.trime.core.data.UserDataManager
import org.json.JSONObject
import java.io.IOException
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

internal object ProfileBackup {
    private const val MANIFEST = "manifest.json"
    private const val PHRASES = "suishen_phrases.tsv"
    private const val LEGACY = "custom_phrase.txt"
    private const val TERMS = "voice_terms.txt"
    private val dictionaries = LearningSync.Dictionary.entries
    private val limits = mapOf(MANIFEST to 8192, PHRASES to PersonalPhrases.MAX_BYTES,
        LEGACY to PersonalPhrases.MAX_BYTES, TERMS to 32_768) + dictionaries.associate { it.outbound to 24 * 1024 * 1024 }

    suspend fun export(context: Context, destination: Uri): String {
        val data = LearningSync.backupSnapshots().mapKeys { it.key.outbound } + mapOf(
            PHRASES to PersonalPhrases.formatted(PersonalPhrases.read(context)).encodeToByteArray(),
            LEGACY to legacyFile().takeIf { it.isFile }?.inputStream()?.use { readBounded(it, limits.getValue(LEGACY)) }.orEmptyBytes(),
            TERMS to voice(context).getString("terms", "").orEmpty().encodeToByteArray(),
        )
        validateTexts(data)
        val table = JSONObject(data.mapValues { sha256(it.value) })
        val manifest = JSONObject().put("format", 1).put("files", table).toString().encodeToByteArray()
        val stream = context.contentResolver.openOutputStream(destination, "wt") ?: throw IOException("无法写入备份。")
        ZipOutputStream(stream.buffered()).use { zip ->
            for ((name, bytes) in data + (MANIFEST to manifest)) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        val reread = read(context, destination)
        check(reread.keys == data.keys && reread.all { (name, bytes) -> bytes.contentEquals(data.getValue(name)) }) {
            "备份写入后校验失败。"
        }
        return "中英文词频、短语和语音术语已备份并回读校验。"
    }

    suspend fun restore(context: Context, source: Uri): String {
        require(!PrivacyControls.enabled) { "请退出隐私模式后恢复词频。" }
        val data = read(context, source)
        validateTexts(data)
        val snapshots = dictionaries.associateWith { data.getValue(it.outbound) }
        LearningSync.validateBackupSnapshots(snapshots)
        val phrases = PersonalPhrases.parse(text(data.getValue(PHRASES)))
        val current = PersonalPhrases.read(context)
        require((current + phrases).distinctBy { it.text to it.code }.size <= PersonalPhrases.LIMIT) {
            "合并后自定义短语会超过上限，请缩小要导入的备份。"
        }
        val rules = text(data.getValue(TERMS))
        val existing = DictationEditor.parseTerms(voice(context).getString("terms", "").orEmpty())
        require((existing.keys + DictationEditor.parseTerms(rules).keys).size <= 50) {
            "合并后术语会超过 50 条，请先整理本机术语。"
        }
        val legacy = legacyFile()
        val oldLegacy = legacy.takeIf { it.isFile }?.inputStream()?.use { text(readBounded(it, limits.getValue(LEGACY))) }.orEmpty()
        val backupLegacy = text(data.getValue(LEGACY))
        val localKeys = legacyRows(oldLegacy).mapTo(hashSetOf(), ::legacyKey)
        val addLegacy = legacyRows(backupLegacy).filter { localKeys.add(legacyKey(it)) }.toList()
        val combined = if (addLegacy.isEmpty()) oldLegacy else
            (if (oldLegacy.isBlank()) "# Rime table\n# coding: utf-8\n#@/db_name\tcustom_phrase.txt\n#@/db_type\ttabledb"
            else oldLegacy.trimEnd('\r', '\n')) + "\n" + addLegacy.joinToString("\n", postfix = "\n")
        require(combined.encodeToByteArray().size <= limits.getValue(LEGACY)) { "合并后的旧版短语超过容量上限。" }

        LearningSync.restoreSnapshots(context, snapshots)
        if (combined != oldLegacy) {
            atomicText(legacy, combined)
            InputOptions.changed(context)
        }
        val phraseCount = PersonalPhrases.merge(context, phrases) + addLegacy.size
        val termCount = VoiceTermsDialog.mergeTerms(voice(context), rules)
        return "词频已恢复并回读 · 新增短语 $phraseCount 条 · 术语 $termCount 条。"
    }

    private fun read(context: Context, source: Uri): Map<String, ByteArray> {
        val stream = context.contentResolver.openInputStream(source) ?: throw IOException("无法读取备份。")
        val contents = mutableMapOf<String, ByteArray>()
        ZipInputStream(stream.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val limit = limits[entry.name] ?: throw IOException("备份里有未知文件。")
                require(!entry.isDirectory && entry.name !in contents) { "备份里有重复文件或目录。" }
                contents[entry.name] = readBounded(zip, limit)
                zip.closeEntry()
            }
        }
        require(contents.keys == limits.keys) { "备份缺少文件。" }
        val manifest = JSONObject(text(contents.remove(MANIFEST)!!))
        require(manifest.getInt("format") == 1) { "备份版本不受支持。" }
        val hashes = manifest.getJSONObject("files")
        require(hashes.keys().asSequence().toSet() == contents.keys &&
            contents.all { (name, bytes) -> hashes.getString(name) == sha256(bytes) }) {
            "备份内容未通过 SHA-256 校验。"
        }
        return contents
    }

    private fun validateTexts(data: Map<String, ByteArray>) {
        PersonalPhrases.parse(text(data.getValue(PHRASES)))
        DictationEditor.parseTerms(text(data.getValue(TERMS)))
        val legacy = text(data.getValue(LEGACY))
        require(legacyRows(legacy).all { row ->
            val parts = row.split('\t')
            parts.size in 2..3 && parts[0].isNotBlank() && parts[1].isNotBlank() &&
                row.none { it != '\t' && Character.isISOControl(it.code) }
        }) { "旧版自定义短语格式不受支持。" }
    }
    private fun legacyRows(raw: String) = raw.removePrefix("\uFEFF").lineSequence().filter { it.isNotBlank() && !it.startsWith('#') }
    private fun legacyKey(row: String) = row.split('\t', limit = 3).take(2)
    private fun voice(context: Context) = context.getSharedPreferences("unified_voice", Context.MODE_PRIVATE)
    private fun legacyFile() = UserDataManager.userDataDir.resolve(LEGACY)
    private fun ByteArray?.orEmptyBytes() = this ?: ByteArray(0)
    private fun text(bytes: ByteArray) = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
    private fun sha256(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") {
        "%02x".format(it.toInt() and 255)
    }
}
