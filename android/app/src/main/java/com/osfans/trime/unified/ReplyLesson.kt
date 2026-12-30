// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** A single in-memory preview. Only an explicit save from the last page can create an entry. */
internal object ReplyLesson {
    enum class Page { TOOLS, PHRASES, CHOOSE, INSERTED }
    data class Preview internal constructor(val reply: String, val page: Page) {
        val draft get() = if (page == Page.INSERTED) reply else ""
        fun tap(visible: Page): Preview {
            if (visible != page) return this
            val next = Page.entries.getOrNull(page.ordinal + 1) ?: return this
            return Preview(reply, next)
        }
        fun back(): Preview? = Page.entries.getOrNull(page.ordinal - 1)?.let { Preview(reply, it) }

        fun selection(saved: List<PersonalPhrases.Entry>, blocked: Boolean): PhraseTools.Batch? {
            if (blocked || page != Page.INSERTED || clean(reply) != reply) return null
            return PhraseTools.pasted(reply, saved).takeIf {
                it.fits && it.newEntries.singleOrNull() == PersonalPhrases.Entry(reply, "", 10)
            }
        }
    }

    fun example(english: Boolean) = if (english) "I'm on my way." else "我在路上。"

    private fun clean(raw: String): String? {
        if (raw.length > 128 || raw.any { Character.isISOControl(it.code) || it == '\uFEFF' }) return null
        val line = raw.trim()
        if (line.none { !it.isWhitespace() && Character.getType(it) != Character.FORMAT.toInt() }) return null
        if (line.startsWith('#') || !line.toByteArray().decodeToString().equals(line)) return null
        return line
    }

    fun start(raw: String) = clean(raw)?.let { Preview(it, Page.TOOLS) }
}
