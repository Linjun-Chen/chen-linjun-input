// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.content.Context
import android.net.Uri
import java.io.IOException
import java.io.InputStream

/** A document picked by the owner or an allowlisted asset in the signed starter APK. */
internal sealed interface PackSource {
    val expected: Enhancements.Kind? get() = null
    fun open(context: Context): InputStream

    class Selected(private val uri: Uri) : PackSource {
        override fun open(context: Context): InputStream =
            context.contentResolver.openInputStream(uri) ?: throw Enhancements.InvalidPack()
    }

    class Included(override val expected: Enhancements.Kind) : PackSource {
        init { require(expected in OfflineSetup.kinds) }
        override fun open(context: Context): InputStream =
            context.assets.open(OfflineSetup.folder + "/" + expected.filename)
    }
}

/** Normal APKs contain no setup directory. Never depend on its presence for future updates. */
internal object OfflineSetup {
    const val folder = "offline-setup-v1"
    val kinds = listOf(Enhancements.Kind.SPEECH, Enhancements.Kind.MIXED_SPEECH, Enhancements.Kind.GRAMMAR)

    fun included(names: List<String>): List<Enhancements.Kind> {
        if (names.size != kinds.size || names.toSet() != kinds.map { it.filename }.toSet()) return emptyList()
        return kinds
    }

    fun included(context: Context): List<Enhancements.Kind> = try {
        included(context.assets.list(folder).orEmpty().toList()).filter { Enhancements.offered(context, it) }
    } catch (_: IOException) {
        emptyList()
    }

    fun missing(included: List<Enhancements.Kind>, installed: (Enhancements.Kind) -> Boolean) =
        included.filter { it in kinds && !installed(it) }.distinct()

    // Never deploy another change the owner left pending, or apply a disabled model.
    fun shouldApply(before: Long?, current: Long, grammarChanged: Boolean, ready: Boolean, finished: Boolean) =
        before != null && before >= 0 && before < Long.MAX_VALUE && current == before + 1 &&
            grammarChanged && ready && finished

    // Internal staging and the final Rime copy may share a volume. Reserve both.
    fun reserve(packs: List<Enhancements.Kind>, size: (Enhancements.Kind) -> Long): Long =
        packs.distinct().sumOf { if (it == Enhancements.Kind.GRAMMAR) 2L * size(it) else size(it) } + 64L * 1024 * 1024
}
