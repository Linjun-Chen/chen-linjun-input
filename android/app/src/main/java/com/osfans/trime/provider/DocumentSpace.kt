// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.provider

import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.nio.file.Files

/** Scoped document IDs for explicit sharing through Android's system picker. */
internal class DocumentSpace(directory: File) {
    val root = directory.canonicalFile
    private val name = directory.name
    private fun reject(): Nothing = throw FileNotFoundException("Document unavailable")

    private fun segment(value: String): String {
        if (value.isBlank() || value == "." || value == ".." ||
            value.any { it == '/' || it == '\\' || it.isISOControl() }) reject()
        return value
    }

    private fun checked(parent: File, child: String): File {
        val file = File(parent, segment(child))
        if (Files.isSymbolicLink(file.toPath()) || file.canonicalFile != file) reject()
        return file
    }

    fun file(id: String, allowRoot: Boolean = true): File {
        val parts = id.split('/')
        if (parts.first() != name || (!allowRoot && parts.size == 1)) reject()
        var file = root
        for (i in 1 until parts.size) file = checked(file, parts[i])
        return file
    }

    fun id(file: File): String {
        if (file == root) return name
        if (!file.toPath().startsWith(root.toPath())) reject()
        val value = name + "/" + file.relativeTo(root).invariantSeparatorsPath
        if (this.file(value) != file) reject()
        return value
    }

    fun contains(file: File): Boolean = try {
        id(file)
        true
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    }

    fun descendant(parent: String, child: String): Boolean {
        if (!child.startsWith("$parent/")) return false
        return try {
            file(child).toPath().startsWith(file(parent).toPath())
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    /** Skip private learning records in global file searches. Explicit folder navigation stays available. */
    fun searchable(file: File): Boolean {
        if (!contains(file)) return false
        if (file == root) return true
        return file.relativeTo(root).toPath().none {
            val part = it.toString().lowercase()
            part.startsWith(".") || part == "sync" || part.contains(".userdb") ||
                part.endsWith(".rimesnap") || part in PRIVATE_NAMES
        }
    }

    fun child(parentId: String, displayName: String, unique: Boolean): File {
        val parent = file(parentId)
        if (!parent.isDirectory) reject()
        var target = checked(parent, displayName)
        if (unique) {
            var i = 2
            while (target.exists()) {
                target = checked(parent, "$displayName (${i++})")
            }
        }
        if (target.exists()) reject()
        return target
    }

    fun checkTransfer(source: File, target: File) {
        if (source == root || !contains(source) || !contains(target) || !source.exists() ||
            target.exists() || target.toPath().startsWith(source.toPath())) reject()
    }

    fun verifyTree(dir: File) {
        if (dir == root || !contains(dir)) reject()
        if (dir.isDirectory) {
            dir.walkTopDown().onFail { _, _ -> reject() }.forEach {
                if (!contains(it)) reject()
            }
        }
    }

    companion object {
        private val PRIVATE_NAMES = setOf(
            "user.yaml", "installation.yaml", "custom_phrase.txt", "suishen_phrases.txt",
            "suishen_phrases.tsv", "cold_word_drop", "clipboard", "backups", "backup",
        )
    }
}
