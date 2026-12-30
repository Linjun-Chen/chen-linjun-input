// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.nio.file.Files

/**
 * A self-test uses only the bundled sample sets. Its detailed results are kept
 * in app-private, non-backup storage. A shareable summary is a separate action.
 * Never read legacy journals, including those left in Downloads by older builds.
 */
internal class DiagnosticFiles(private val context: Context) {
    private val storage = SelfTestStorage(context.noBackupFilesDir)
    private val legacy = Regex("""(?:[0-9]{8}-[0-9]{6}\.jsonl|(?:report|diagnostics)-[0-9]{8}-[0-9]{6}\.json)""")

    internal fun saveReport(now: Long, data: JSONObject): String {
        val reports = storage.folder(create = true)
        val stamp = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), ZoneId.systemDefault()).withNano(0)
        val target = generateSequence(stamp) { it.plusSeconds(1) }
            .map { File(reports, "report-" + SelfTestStorage.format.format(it) + ".json") }
            .first { !it.exists() && !Files.isSymbolicLink(it.toPath()) }
        val temp = File.createTempFile(".pending-", ".tmp", reports)
        try {
            temp.outputStream().use {
                it.write(data.toString().toByteArray(Charsets.UTF_8))
                it.fd.sync()
            }
            if (!temp.renameTo(target)) throw IOException("Cannot save self-test")
        } finally {
            if (temp.exists()) temp.delete()
        }
        return target.name
    }

    fun latestReport(): JSONObject? = storage.reports().firstOrNull()?.first?.let {
        JSONObject(it.readText(Charsets.UTF_8))
    }

    private fun remove(file: File) {
        if (!file.delete() && file.exists()) throw IOException("Cannot clear a diagnostic file")
    }

    fun prune(now: Long) {
        val oldest = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().minusDays(6)
        storage.reports().forEachIndexed { i, (file, time) ->
            if (i >= 9 || time.toLocalDate() < oldest) remove(file)
        }
    }

    // Reached only after the explicit Clear confirmation. Never remove the user's
    // independently saved exports or files belonging to the other installation.
    fun clear() {
        storage.reports().forEach { remove(it.first) }
        SelfTestStorage(context.filesDir, legacy = true).matching(legacy).forEach(::remove)
        if (Build.VERSION.SDK_INT < 29) return
        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val path = if (context.packageName.endsWith(".qa")) "Download/DSH-Go/ime-selftest-qa/" else "Download/DSH-Go/ime-selftest/"
        val owner = MediaStore.Downloads.OWNER_PACKAGE_NAME
        val relative = MediaStore.Downloads.RELATIVE_PATH
        val display = MediaStore.Downloads.DISPLAY_NAME
        val ids = resolver.query(
            collection, arrayOf(MediaStore.Downloads._ID, display),
            "$relative=? AND $owner=?", arrayOf(path, context.packageName), null,
        )?.use { rows ->
            buildList<Pair<Long, String>> {
                while (rows.moveToNext()) {
                    val name = rows.getString(1) ?: continue
                    if (legacy.matches(name)) add(rows.getLong(0) to name)
                }
            }
        } ?: throw IOException("Cannot list old diagnostics")
        for ((id, name) in ids) {
            val uri = ContentUris.withAppendedId(collection, id)
            val removed = resolver.delete(uri, "$relative=? AND $owner=? AND $display=?", arrayOf(path, context.packageName, name))
            if (removed != 1) throw IOException("Cannot remove old diagnostics")
        }
    }
}
