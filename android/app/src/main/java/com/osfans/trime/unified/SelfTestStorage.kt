// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale

/** Only the OS-supplied private root may be an alias. Never follow a link below it. */
internal class SelfTestStorage(private val root: File, private val legacy: Boolean = false) {
    fun folder(create: Boolean = false): File {
        val dir = File(root.canonicalFile, if (legacy) "ime-selftest" else "keyboard-checks")
        if (Files.isSymbolicLink(dir.toPath())) throw IOException("Invalid diagnostic folder")
        if (create && !dir.isDirectory && !dir.mkdir() && !dir.isDirectory) throw IOException("Cannot open self-test storage")
        if (dir.canonicalFile != dir || (dir.exists() && !dir.isDirectory)) throw IOException("Unexpected diagnostic folder")
        return dir
    }

    fun matching(pattern: Regex): List<File> {
        val dir = folder()
        if (!dir.exists()) return emptyList()
        val files = dir.listFiles() ?: throw IOException("Cannot list diagnostic files")
        return files.filter {
            pattern.matches(it.name) && !Files.isSymbolicLink(it.toPath()) && it.isFile && it.canonicalFile == it
        }
    }

    // Ignore unrecognized dates, even if they happen to fit the filename pattern.
    fun reports(): List<Pair<File, LocalDateTime>> = matching(reportName).mapNotNull { file ->
        try {
            file to LocalDateTime.parse(file.name.removePrefix("report-").removeSuffix(".json"), format)
        } catch (_: DateTimeParseException) {
            null
        }
    }.sortedByDescending { it.second }

    companion object {
        val format: DateTimeFormatter = DateTimeFormatter.ofPattern("uuuuMMdd-HHmmss", Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT)
        private val reportName = Regex("""report-[0-9]{8}-[0-9]{6}\.json""")
    }
}
