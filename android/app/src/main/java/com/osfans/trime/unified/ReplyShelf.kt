// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** Only built-in, user-selected examples. No editor text, clipboard or history. */
internal object ReplyShelf {
    data class Example(val text: String, val letters: String, val english: Boolean)
    val all = listOf(
        Example("收到，谢谢！", "sdxx", false),
        Example("我马上到。", "wmsd", false),
        Example("现在不方便，晚点回复你。", "wdhf", false),
        Example("我在路上。", "wzls", false),
        Example("到了告诉我一声。", "dlgs", false),
        Example("路上小心！", "lsxx", false),
        Example("现在方便说话吗？", "xzfb", false),
        Example("麻烦发一下截图。", "mfjt", false),
        Example("我确认后再回复你。", "wqrh", false),
        Example("预计还要多久？", "hydu", false),
        Example("不用着急，慢慢来。", "bzyj", false),
        Example("辛苦了！", "xkl", false),
        Example("Thanks, got it!", "tgi", true),
        Example("I'm on my way.", "omw", true),
        Example("I'll get back to you soon.", "gbty", true),
        Example("Be right back.", "brb", true),
        Example("Thank you so much!", "tysm", true),
        Example("Talk to you later.", "ttyl", true),
        Example("Let me know.", "lmk", true),
        Example("No worries, take your time.", "nwty", true),
        Example("Could you send a screenshot?", "cyss", true),
        Example("Does that time work for you?", "dttw", true),
        Example("I'm in a meeting right now.", "imtg", true),
        Example("See you soon!", "sysn", true),
    )

    class Options(saved: List<PersonalPhrases.Entry>) {
        val free = PersonalPhrases.LIMIT - saved.size
        private val present = saved.mapTo(HashSet()) { it.text.trim() }
        private val used = saved.mapTo(HashSet()) { it.code.lowercase(java.util.Locale.ROOT) }
        // Reserve every original shortcut first, so hiding a row never changes another row.
        private val reserved = (used + ReplyTopics.catalog.map { it.letters }).toMutableSet()
        private val labels = ReplyTopics.catalog.associateWith { item ->
            when {
                exists(item) -> ""
                item.letters !in used && !PhraseTools.isCalendar(item.letters) -> item.letters
                else -> PhraseTools.available(item.letters, reserved).also { reserved.add(it) }
            }
        }
        fun exists(item: Example) = item.text in present
        fun letters(item: Example) = labels.getValue(item)

        fun preview(picks: Set<Example>, withLetters: Boolean): List<PersonalPhrases.Entry> {
            require(picks.all { it in labels && !exists(it) })
            return ReplyTopics.catalog.filter { it in picks }.map { item ->
                val code = if (withLetters) letters(item).also { require(it.isNotBlank()) } else ""
                PersonalPhrases.Entry(item.text, code, 10)
            }
        }
    }

    fun checkedMerge(
        current: List<PersonalPhrases.Entry>, picks: Set<Example>, withLetters: Boolean,
        shown: List<PersonalPhrases.Entry>
    ): List<PersonalPhrases.Entry> {
        val state = Options(current)
        require(shown.isNotEmpty() && shown.size <= state.free)
        require(shown == state.preview(picks, withLetters))
        return current + shown
    }
}
