package com.osfans.trime.unified

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.ArrayDeque

internal class DiagnosticFiles(private val context: Context) {
    private val resolver = context.contentResolver
    private val privateDirectory = File(context.filesDir, "ime-selftest")
    private val relativePath = downloadsPath(context)
    private val stampFormat = DateTimeFormatter.ofPattern("uuuuMMdd-HHmmss")
    private val namePattern = Regex("(?:[0-9]{8}-[0-9]{6}\\.jsonl|(?:report|diagnostics)-[0-9]{8}-[0-9]{6}\\.json)")

    private data class Entry(val name: String, val uri: Uri)

    fun day(now: Long): LocalDate = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()

    fun newJournal(now: Long): OutputStream = create(now, "", ".jsonl", "application/x-ndjson", pending = false).second

    fun saveReport(now: Long, report: JSONObject): String = saveJson(now, "report-", report)

    fun saveExport(now: Long, report: JSONObject): String = saveJson(now, "diagnostics-", report)

    private fun saveJson(now: Long, prefix: String, report: JSONObject): String {
        val (entry, output) = create(now, prefix, ".json", "application/json", pending = true)
        try {
            output.use { it.write(report.toString(2).toByteArray(Charsets.UTF_8)) }
            if (Build.VERSION.SDK_INT >= 29) {
                val published = resolver.update(entry.uri, ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }, null, null)
                if (published != 1) throw IOException("Could not publish report")
            }
            return entry.name
        } catch (error: Exception) {
            runCatching { delete(entry) }
            throw error
        }
    }

    private fun create(
        time: Long,
        prefix: String,
        suffix: String,
        mime: String,
        pending: Boolean,
    ): Pair<Entry, OutputStream> {
        val occupied = entries().map { it.name }.toSet()
        val stamp = LocalDateTime.ofInstant(Instant.ofEpochMilli(time), ZoneId.systemDefault()).withNano(0)
        val name = generateSequence(stamp) { it.plusSeconds(1) }
            .map { prefix + stampFormat.format(it) + suffix }
            .first { it !in occupied }
        if (Build.VERSION.SDK_INT < 29) {
            if (!privateDirectory.isDirectory && !privateDirectory.mkdirs()) throw IOException("No diagnostics directory")
            val file = File(privateDirectory, name)
            if (!file.createNewFile()) throw IOException("Diagnostic name already exists")
            return Entry(name, Uri.fromFile(file)) to file.outputStream()
        }

        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
            if (pending) put(MediaStore.Downloads.IS_PENDING, 1)
        }) ?: throw IOException("Downloads unavailable")
        val entry = Entry(name, uri)
        try {
            // MediaStore can rename on a collision with a file belonging to another app.
            // Reject that row so cleanup and export retain an exact filename allowlist.
            val storedName = resolver.query(uri, arrayOf(MediaStore.Downloads.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
            if (storedName != name) throw IOException("Diagnostic filename is occupied")
            return entry to (resolver.openOutputStream(uri, "w") ?: throw IOException("Downloads unavailable"))
        } catch (error: Exception) {
            runCatching { delete(entry) }
            throw error
        }
    }

    private fun entries(): List<Entry> {
        if (Build.VERSION.SDK_INT < 29) {
            return privateDirectory.listFiles().orEmpty()
                .filter { it.isFile && namePattern.matches(it.name) }
                .map { Entry(it.name, Uri.fromFile(it)) }
        }
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        return resolver.query(
            collection,
            arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.DISPLAY_NAME),
            "${MediaStore.Downloads.RELATIVE_PATH}=? AND ${MediaStore.Downloads.OWNER_PACKAGE_NAME}=?",
            arrayOf(relativePath, context.packageName),
            null,
        )?.use { rows ->
            buildList {
                while (rows.moveToNext()) {
                    val name = rows.getString(1)
                    if (namePattern.matches(name)) add(Entry(name, ContentUris.withAppendedId(collection, rows.getLong(0))))
                }
            }
        } ?: throw IOException("Cannot list diagnostics")
    }

    private fun read(entry: Entry) = if (entry.uri.scheme == "file") {
        File(requireNotNull(entry.uri.path)).bufferedReader()
    } else {
        requireNotNull(resolver.openInputStream(entry.uri)).bufferedReader(Charsets.UTF_8)
    }

    private fun delete(entry: Entry) {
        val removed = if (entry.uri.scheme == "file") {
            val file = File(requireNotNull(entry.uri.path))
            file.delete() || !file.exists()
        } else {
            resolver.delete(entry.uri, null, null) == 1
        }
        if (!removed) throw IOException("Cannot remove diagnostic file")
    }

    fun prune(now: Long) {
        val oldest = day(now).minusDays(6)
        entries().filter { entry ->
            val stamp = entry.name.removePrefix("report-").removePrefix("diagnostics-").substringBefore('.')
            LocalDateTime.parse(stamp, stampFormat).toLocalDate() < oldest
        }.forEach(::delete)
    }

    fun clear() = entries().forEach(::delete)

    fun latestReport(): JSONObject? =
        entries().filter { it.name.startsWith("report-") }.maxByOrNull { it.name }
            ?.let { entry -> read(entry).use { JSONObject(it.readText()) } }

    fun recentRedactedEvents(limit: Int): List<JSONObject> {
        val result = ArrayDeque<JSONObject>(limit)
        for (entry in entries().filter { it.name.endsWith(".jsonl") }.sortedByDescending { it.name }) {
            val tail = ArrayDeque<JSONObject>(limit)
            read(entry).useLines { lines ->
                lines.forEach { line ->
                    val event = runCatching { JSONObject(line) }.getOrNull() ?: return@forEach
                    val safe = JSONObject()
                    for (key in SHARE_FIELDS) if (event.has(key)) safe.put(key, event.get(key))
                    if (tail.size == limit) tail.removeFirst()
                    tail.addLast(safe)
                }
            }
            tail.descendingIterator().forEachRemaining { if (result.size < limit) result.addFirst(it) }
            if (result.size == limit) break
        }
        return result.toList()
    }

    companion object {
        fun downloadsPath(context: Context) =
            if (context.packageName.endsWith(".qa")) "Download/DSH-Go/ime-selftest-qa/" else "Download/DSH-Go/ime-selftest/"
        private val SHARE_FIELDS = arrayOf(
            "v", "ts", "ev", "schema", "latency_ms", "key_kind", "candidate_count", "page", "more",
            "index", "via", "chars", "engine", "model", "elapsed_ms", "edited", "ok", "warnings", "reason", "frame_source",
            "timing_version", "view_to_frame_ms", "start_to_view_ms", "restarting", "keyboard_preinflated",
        )
    }
}
