// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Downloads open in the system browser. No credentials or request headers enter the IME. */
internal object PackCenter {
    const val repository = "https://github.com/Linjun-Chen/chen-linjun-input"
    const val packs = "packs-2026-12-v1"
    const val limit = 8

    fun guide(id: String, english: Boolean): String {
        val track = when (id) {
            "local.rime.unified" -> "daily"
            "local.rime.unified.qa" -> "test"
            else -> return repository
        }
        val suffix = if (english) ".en" else ""
        return "$repository/blob/main/downloads/$track$suffix.md"
    }

    // Each release contains both builds. A missing artifact fails closed in the browser.
    fun latest(id: String): String? {
        val artifact = when (id) {
            "local.rime.unified" -> "chen-linjun-input-arm64.apk"
            "local.rime.unified.qa" -> "chen-linjun-input-test-arm64.apk"
            else -> return null
        }
        return "$repository/releases/latest/download/$artifact"
    }

    fun download(kind: Enhancements.Kind) = "$repository/releases/download/$packs/${kind.filename}"

    enum class Outcome { NEW, REUSED, REPAIRED }
    data class Completed(val kind: Enhancements.Kind, val state: Outcome)
    data class Error(val number: Int, val reason: String)

    class Batch(val total: Int) {
        init { require(total in 1..limit) }
        val done = mutableListOf<Completed>()
        val failed = mutableListOf<Error>()
        val processed get() = done.size + failed.size
        val current get() = (processed + 1).coerceAtMost(total)
        val remaining get() = total - processed

        fun progress(percent: Int): Int =
            if (remaining == 0) 100 else (processed * 100 + percent.coerceIn(0, 99)) / total

        fun accepted(pack: Completed) {
            check(processed < total)
            done += pack
        }

        fun rejected(reason: String) {
            check(processed < total)
            failed += Error(current, reason)
        }

        fun summary(english: Boolean): String {
            val ok = done.size
            val reused = done.count { it.state == Outcome.REUSED }
            val repaired = done.count { it.state == Outcome.REPAIRED }
            val fresh = ok - reused - repaired
            val parts = mutableListOf(if (english) "$ok of $total verified" else "通过校验 $ok/$total")
            if (fresh > 0) parts += if (english) "$fresh installed" else "新安装 $fresh"
            if (reused > 0) parts += if (english) "$reused already current" else "已是最新版 $reused"
            if (repaired > 0) parts += if (english) "$repaired repaired" else "修复 $repaired"
            if (remaining > 0) parts += if (english) "$remaining not checked" else "未检查 $remaining"
            val details = failed.map {
                if (english) "File ${it.number} · ${it.reason}" else "第 ${it.number} 个文件 · ${it.reason}"
            }
            return (listOf(parts.joinToString(" · ")) + details).joinToString("\n")
        }
    }

    /** Use on explicit imports only. A same-sized but damaged model must not mask its replacement. */
    suspend fun identical(file: File, expectedSize: Long, expectedDigest: String): Boolean {
        if (!file.isFile || file.length() != expectedSize) return false
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(128 * 1024)
        file.inputStream().use { input ->
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) } == expectedDigest
    }
}
