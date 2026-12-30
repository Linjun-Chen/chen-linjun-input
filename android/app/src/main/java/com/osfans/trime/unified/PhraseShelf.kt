// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** A view of saved text for the current panel only. Never associate use with a recipient. */
internal class PhraseShelf(entries: List<PersonalPhrases.Entry>) {
    enum class Tab { ALL, SHORTCUT, TAP }
    data class Item(val text: String, val letters: List<String>) {
        fun label(full: Boolean): String {
            if (!full || letters.isEmpty()) return text
            val extra = if (letters.size > 2) "  +${letters.size - 2}" else ""
            return text + "\n" + letters.take(2).joinToString("  ·  ") + extra
        }
    }

    private val all = entries.asReversed().groupBy { it.text }.map { (text, copies) ->
        Item(text, copies.map { it.code }.filter { it.isNotBlank() }.distinct())
    }
    private val typed = all.filter { it.letters.isNotEmpty() }
        .sortedWith(compareBy<Item, String>(String.CASE_INSENSITIVE_ORDER) { it.letters.first() })
    private val tapped = all.filter { it.letters.isEmpty() }

    fun tabs(full: Boolean): List<Tab> = buildList {
        add(Tab.ALL)
        if (full && typed.isNotEmpty() && (tapped.isNotEmpty() || typed.size > 1)) add(Tab.SHORTCUT)
        if (full && tapped.isNotEmpty() && typed.isNotEmpty()) add(Tab.TAP)
    }

    fun items(tab: Tab): List<Item> = when (tab) {
        Tab.ALL -> all
        Tab.SHORTCUT -> typed
        Tab.TAP -> tapped
    }
}
