/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.core

data class CommitProto(
    val text: String?,
)

data class CandidateProto(
    val text: String,
    val comment: String,
    val label: String,
) {
    // Decoration for a second, shorter conversion, never part of committed text.
    val needsAnotherPick: Boolean get() = comment.startsWith("\u001emore\u001e")
    val displayComment: String get() = if (needsAnotherPick) "…" else comment.substringBefore('\u001f')

    // Tap-only variants consume the original spelling but never vote on its first choice.
    val isReadingAlternative: Boolean
        get() = comment == "\u001freading" || comment == "\u001freading-hidden"
    val rankingText: String get() = if (isReadingAlternative) "" else text

    val sourceLabel: String? get() = sourceLabel(true)

    fun sourceLabel(chinese: Boolean): String? =
        when (val source = comment.substringAfter('\u001f', "")) {
            "reading" -> if (chinese) "同音备选" else "Same pronunciation"
            "sentence" -> if (chinese) "整句推荐" else "Sentence suggestion"
            "dictionary" -> if (chinese) "基础词库" else "Dictionary"
            "phrase" -> if (chinese) "自定义短语" else "Personal phrase"
            else -> source.removePrefix("user:").toIntOrNull()?.takeIf { source.startsWith("user:") }?.let {
                when {
                    chinese -> if (it > 0) "用户词 · 选过 $it 次" else "用户词"
                    it == 1 -> "Learned word · picked once"
                    it > 1 -> "Learned word · picked $it times"
                    else -> "Learned word"
                }
            }
        }
}

data class CompositionProto(
    /**
     * Actually we can directly use [String.length] on [preedit], but
     * we add it here for the sake of completeness as it is semantically correct
     */
    val length: Int = 0,
    val cursorPos: Int = 0,
    val selStart: Int = 0,
    val selEnd: Int = 0,
    val preedit: String? = null,
    val commitTextPreview: String? = null,
) {
    internal constructor(text: String) : this(
        text.length,
        text.length,
        text.length,
        text.length,
        text,
    )
}

data class ContextProto(
    val composition: CompositionProto = CompositionProto(),
    val input: String = "",
    val caretPos: Int = 0,
)

data class StatusProto(
    val schemaId: String = "",
    val schemaName: String = "",
    val isDisabled: Boolean = true,
    val isComposing: Boolean = false,
    val isAsciiMode: Boolean = true,
    val isFullShape: Boolean = false,
    val isSimplified: Boolean = false,
    val isTraditional: Boolean = false,
    val isAsciiPunct: Boolean = true,
)

/**
 * The candidate set carried by a [RimeResponse]: a full paged menu when paging
 * mode is on, or a bulk candidate list otherwise.
 */
sealed interface Candidates {
    /** Candidates of the current page */
    val candidates: Array<CandidateProto>

    /** Index of the highlighted candidate */
    val highlighted: Int

    /** Paging mode: the full page menu */
    data class Paged(
        /** Whether there is a previous page to turn to */
        val hasPrevPage: Boolean = false,
        /** Whether there is a next page to turn to */
        val hasNextPage: Boolean = false,
        /** Whether the candidates are laid out horizontally (queried natively) */
        val isHorizontalLayout: Boolean = false,
        override val highlighted: Int = 0,
        override val candidates: Array<CandidateProto> = arrayOf(),
    ) : Candidates {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false

            other as Paged

            if (hasPrevPage != other.hasPrevPage) return false
            if (hasNextPage != other.hasNextPage) return false
            if (isHorizontalLayout != other.isHorizontalLayout) return false
            if (highlighted != other.highlighted) return false
            if (!candidates.contentEquals(other.candidates)) return false

            return true
        }

        override fun hashCode(): Int {
            var result = hasPrevPage.hashCode()
            result = 31 * result + hasNextPage.hashCode()
            result = 31 * result + isHorizontalLayout.hashCode()
            result = 31 * result + highlighted
            result = 31 * result + candidates.contentHashCode()
            return result
        }

        override fun toString(): String = "Paged(hasPrevPage=$hasPrevPage, hasNextPage=$hasNextPage, isHorizontalLayout=$isHorizontalLayout, highlighted=$highlighted, candidatesCount=${candidates.size})"
    }

    /** Bulk list: [total] is the candidate count, or -1 if unknown */
    data class Bulk(
        val total: Int = -1,
        override val highlighted: Int = 0,
        override val candidates: Array<CandidateProto> = arrayOf(),
    ) : Candidates {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false

            other as Bulk

            if (total != other.total) return false
            if (highlighted != other.highlighted) return false
            if (!candidates.contentEquals(other.candidates)) return false

            return true
        }

        override fun hashCode(): Int {
            var result = total
            result = 31 * result + highlighted
            result = 31 * result + candidates.contentHashCode()
            return result
        }

        override fun toString(): String = "Bulk(total=$total, highlighted=$highlighted, candidatesCount=${candidates.size})"
    }
}

/**
 * A combined snapshot of commit, composition, candidates and status,
 * fetched in a single JNI crossing to avoid repeated JVM/C++ boundary switches.
 */
data class RimeResponse(
    val commit: CommitProto,
    val composition: CompositionProto,
    val candidates: Candidates,
    val status: StatusProto,
)
