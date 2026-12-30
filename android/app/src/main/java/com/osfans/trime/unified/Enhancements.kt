// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.content.Context
import android.content.Intent
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

internal object Enhancements {
    enum class Kind(val prefix: String, private val zh: String, private val en: String) {
        SPEECH("speech", "离线语音", "Offline dictation"),
        MIXED_SPEECH("mixed-speech", "中英混说增强", "Enhanced Chinese and English"),
        PRECISION_ENGLISH("precision-english", "英语精准听写", "Precision English dictation"),
        NUMBER_REVIEW("number-review", "公式数字复核", "Formula number review"),
        MANDARIN_REVIEW("mandarin-review", "普通话语境核对", "Mandarin context review"),
        ENGLISH_MODEL("english-next", "英文上下文联想", "English context suggestions"),
        GRAMMAR("grammar", "万象长句排序", "Wanxiang sentence ranking"),
        TRANSLATE("translate", "离线翻译", "Offline translation");

        fun label(context: Context) = UiLanguage.text(context, zh, en)
        val filename get() = "suishen-$prefix-v1.zip"
    }

    internal data class Entry(val size: Long, val sha256: String)
    class InvalidPack : IOException()
    private val importLock = Mutex()
    @Volatile private var catalogCache: Map<Kind, Map<String, Entry>>? = null

    private fun catalog(context: Context): Map<Kind, Map<String, Entry>> {
        catalogCache?.let { return it }
        val index = context.assets.open("enhancements-v1.json").bufferedReader().use { JSONObject(it.readText()) }
        return Kind.entries.mapNotNull { kind ->
            val section = index.optJSONObject(kind.prefix) ?: return@mapNotNull null
            kind to section.keys().asSequence().associateWith { name ->
                val entry = section.getJSONObject(name)
                Entry(entry.getLong("size"), entry.getString("sha256"))
            }
        }.toMap().also { catalogCache = it }
    }

    fun offered(context: Context, kind: Kind) = kind in catalog(context)
    fun bytes(context: Context, kind: Kind) = catalog(context)[kind].orEmpty().values.sumOf { it.size }
    fun grammarDigest(context: Context) = catalog(context)[Kind.GRAMMAR]?.values?.single()?.sha256

    private fun directory(context: Context, kind: Kind) = when (kind) {
        Kind.GRAMMAR -> context.let {
            val storage = if (it.getSystemService(android.os.UserManager::class.java).isUserUnlocked) it
                else it.createDeviceProtectedStorageContext()
            (storage.getExternalFilesDir(null) ?: storage.filesDir).resolve("rime")
        }
        else -> context.noBackupFilesDir.resolve("enhancements-v1/${kind.prefix}")
    }

    private fun matches(context: Context, kind: Kind, directory: File): Boolean {
        val entries = catalog(context)[kind] ?: return false
        return entries.all { (name, entry) ->
            directory.resolve(name).let { it.isFile && it.length() == entry.size }
        }
    }

    @JvmStatic fun speechDirectory(context: Context): File? = directory(context, Kind.SPEECH)
        .takeIf { matches(context, Kind.SPEECH, it) }

    @JvmStatic fun mixedSpeechDirectory(context: Context): File? = directory(context, Kind.MIXED_SPEECH)
        .takeIf { matches(context, Kind.MIXED_SPEECH, it) }

    @JvmStatic fun precisionEnglishDirectory(context: Context): File? = directory(context, Kind.PRECISION_ENGLISH)
        .takeIf { matches(context, Kind.PRECISION_ENGLISH, it) }

    @JvmStatic fun numberReviewDirectory(context: Context): File? = directory(context, Kind.NUMBER_REVIEW)
        .takeIf { matches(context, Kind.NUMBER_REVIEW, it) }

    @JvmStatic fun mandarinReviewDirectory(context: Context): File? = directory(context, Kind.MANDARIN_REVIEW)
        .takeIf { matches(context, Kind.MANDARIN_REVIEW, it) }

    fun englishModelDirectory(context: Context): File? = directory(context, Kind.ENGLISH_MODEL)
        .takeIf { matches(context, Kind.ENGLISH_MODEL, it) }

    fun grammarFile(context: Context): File? = directory(context, Kind.GRAMMAR)
        .takeIf { matches(context, Kind.GRAMMAR, it) }?.resolve("${InputOptions.GRAMMAR_MODEL}.gram")

    fun translationDirectory(context: Context): File? = directory(context, Kind.TRANSLATE)
        .takeIf { matches(context, Kind.TRANSLATE, it) }
        ?: context.noBackupFilesDir.resolve("bundled-translation-v1").takeIf { matches(context, Kind.TRANSLATE, it) }

    fun installed(context: Context, kind: Kind) = when (kind) {
        Kind.SPEECH -> speechDirectory(context) != null
        Kind.MIXED_SPEECH -> mixedSpeechDirectory(context) != null
        Kind.PRECISION_ENGLISH -> precisionEnglishDirectory(context) != null
        Kind.NUMBER_REVIEW -> numberReviewDirectory(context) != null
        Kind.MANDARIN_REVIEW -> mandarinReviewDirectory(context) != null
        Kind.ENGLISH_MODEL -> englishModelDirectory(context) != null
        Kind.GRAMMAR -> grammarFile(context) != null
        Kind.TRANSLATE -> translationDirectory(context) != null
    }

    @JvmStatic fun settings(context: Context, speech: Boolean = false) = Intent(context, UnifiedSettingsActivity::class.java)
        .putExtra("voice", speech).putExtra(UnifiedSettingsActivity.ENHANCEMENT_SETTINGS, !speech)

    suspend fun import(
        context: Context, source: PackSource, progress: (Int) -> Unit,
    ): PackCenter.Completed = importLock.withLock {
        val catalogs = catalog(context)
        val root = context.noBackupFilesDir.resolve("enhancements-v1").apply { mkdirs() }
        val stage = Files.createTempDirectory(root.toPath(), "verify-").toFile()
        try {
            // Embedded packs and document imports share the exact same verifier and rollback.
            val permitted = source.expected?.let { mapOf(it to catalogs.getValue(it)) } ?: catalogs
            val selected = verify(source.open(context), stage, permitted, progress)
            val target = directory(context, selected)
            val stored = if (selected == Kind.TRANSLATE) translationDirectory(context) ?: target else target
            val expected = catalogs.getValue(selected)
            val existing = expected.keys.any { stored.resolve(it).isFile }
            if (existing && expected.all { (path, entry) ->
                    PackCenter.identical(stored.resolve(path), entry.size, entry.sha256)
                }
            ) return@withLock PackCenter.Completed(selected, PackCenter.Outcome.REUSED)
            currentCoroutineContext().ensureActive()
            run {
                when (selected) {
                    Kind.GRAMMAR -> {
                        val model = catalogs.getValue(selected).keys.single()
                        target.mkdirs()
                        // Stage the final file on the same filesystem as Rime's user directory.
                        val next = File.createTempFile(".grammar-", ".tmp", target)
                        try {
                            stage.resolve(model).copyTo(next, overwrite = true)
                            currentCoroutineContext().ensureActive()
                            Files.move(next.toPath(), target.resolve(model).toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
                        } finally {
                            next.delete()
                        }
                    }
                    else -> {
                        val previous = Files.createTempDirectory(root.toPath(), "replace-").toFile()
                        val backup = previous.resolve("old")
                        try {
                            if (target.exists()) Files.move(target.toPath(), backup.toPath(), ATOMIC_MOVE)
                            try {
                                Files.move(stage.toPath(), target.toPath(), ATOMIC_MOVE)
                            } catch (error: IOException) {
                                if (backup.exists()) Files.move(backup.toPath(), target.toPath(), ATOMIC_MOVE)
                                throw error
                            }
                        } finally {
                            // Leave the old copy available if restoration itself failed.
                            if (target.exists()) previous.deleteRecursively() else previous.delete()
                        }
                    }
                }
            }
            check(installed(context, selected))
            PackCenter.Completed(selected, if (existing) PackCenter.Outcome.REPAIRED else PackCenter.Outcome.NEW)
        } finally {
            stage.deleteRecursively()
        }
    }

    internal suspend fun verify(
        input: java.io.InputStream, stage: File, catalogs: Map<Kind, Map<String, Entry>>, progress: (Int) -> Unit,
    ): Kind {
        var selected: Kind? = null
        var completed = 0L
        var percent = -1
        val seen = mutableSetOf<String>()
        val notices = mutableSetOf<String>()
        val buffer = ByteArray(64 * 1024)
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                currentCoroutineContext().ensureActive()
                val member = zip.nextEntry ?: break
                val name = member.name
                if (name.matches(Regex("notices/[a-zA-Z0-9_.-]+"))) {
                    if (!notices.add(name) || notices.size > 8) throw InvalidPack()
                    try { readBounded(zip, 128 * 1024) } catch (_: IllegalArgumentException) { throw InvalidPack() }
                    continue
                }
                val kind = Kind.entries.firstOrNull { name.startsWith("${it.prefix}/") } ?: throw InvalidPack()
                if (selected != null && selected != kind || member.isDirectory) throw InvalidPack()
                selected = kind
                val pack = catalogs[kind] ?: throw InvalidPack()
                val path = name.substringAfter('/')
                val entry = pack[path] ?: throw InvalidPack()
                if (!seen.add(path) || (member.size >= 0 && member.size != entry.size)) throw InvalidPack()
                val total = pack.values.sumOf { it.size }
                val digest = MessageDigest.getInstance("SHA-256")
                val target = stage.resolve(path)
                target.parentFile?.mkdirs()
                var written = 0L
                target.outputStream().use { output ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val length = zip.read(buffer)
                        if (length < 0) break
                        written += length
                        if (written > entry.size) throw InvalidPack()
                        digest.update(buffer, 0, length)
                        output.write(buffer, 0, length)
                        val next = ((completed + written) * 100 / total).toInt().coerceAtMost(99)
                        if (next != percent) { progress(next); percent = next }
                    }
                    output.fd.sync()
                }
                if (written != entry.size || digest.digest().joinToString("") { "%02x".format(it) } != entry.sha256) {
                    throw InvalidPack()
                }
                completed += written
            }
        }
        val kind = selected ?: throw InvalidPack()
        if (seen != catalogs.getValue(kind).keys) throw InvalidPack()
        return kind
    }
}
