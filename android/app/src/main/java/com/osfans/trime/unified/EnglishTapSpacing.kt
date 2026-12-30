// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** Only remember a cursor offset between taps. No timer or copied editor buffer. */
internal object EnglishTapSpacing {
    const val NONE = -1
    const val LIMIT = 64
    data class Decision(val text: String, val next: Int = NONE)

    private fun latin(c: Char) = c.isLetter() && Character.UnicodeScript.of(c.code) == Character.UnicodeScript.LATIN

    // Generated from the shared public brand inventory (NSI and project
    // entries, see the bundled dictionary credits). Exact label and case only.
    private val dottedBrands = setOf(
        "A. Lange & Söhne",
        "AL.PLAZA",
        "Agnès B.",
        "B.C. Pizza",
        "Bourbon St. Grill",
        "Carl's Jr.",
        "Centre Commercial E.Leclerc",
        "Chuck E. Cheese",
        "D.P. Dough",
        "Dr. Kong",
        "Dr. Martens",
        "Dutch Bros. Coffee",
        "E.Leclerc Espace Culturel",
        "Einstein Bros. Bagels",
        "Giovanni L.",
        "H. Stern",
        "J. Alexander's",
        "J. McLaughlin",
        "J.M. Weston",
        "JoS. A. Bank",
        "M.J. Bale",
        "Mail Boxes Etc.",
        "Mr. Big & Tall",
        "Mr. Brown Café",
        "Mr. Greek",
        "Mr. Hero",
        "Mr. Liempo",
        "Mr. Mark",
        "Mr. Mike's",
        "Mr. Pizza",
        "Mr. Pretzels",
        "Mr. Wish",
        "Mrs. Fields",
        "Mrs. Sporty",
        "MyEyeDr.",
        "Nuxt.js",
        "P. C. Richard & Son",
        "P. Terry's",
        "P.F. Chang's",
        "Poke Bros.",
        "Polarn O. Pyret",
        "Primanti Bros.",
        "Shoe Dept.",
        "Shoe Dept. Encore",
        "St. Galler Kantonalbank",
        "St. John",
        "St. Louis Bar & Grill",
        "St. Regis",
        "Stater Bros.",
        "Tiffany & Co.",
        "U.S. Bank",
        "U.S. Polo Assn.",
    )

    private val reserved = setOf("www", "https", "http", "ftp", "file", "mailto", "tel")
    private val initials = Regex("(?:[A-Z]\\.){2,7}")
    private val shortTitle = Regex("[A-Z][a-z]{0,5}\\.")

    // The English engine can expand a letter run into "i.e." or "e.g.".
    // Require the original alphabetic keys. A period actually typed by
    // the user is always literal. No editor or preedit inference here.
    private val insertedDots = Regex("[A-Za-z]{2,}(?:i\\.e\\.|e\\.g\\.)[A-Za-z]*")

    @JvmStatic
    fun generatedAbbreviation(keys: String, commit: String): Boolean {
        if ('.' !in commit || keys.length !in 4..LIMIT ||
            keys.any { it !in 'a'..'z' && it !in 'A'..'Z' }) return false
        val word = commit.removeSuffix(" ")
        return word.length == keys.length + 2 && word.length <= LIMIT &&
            insertedDots.matches(word) && word.replace(".", "").equals(keys, ignoreCase = true)
    }

    private fun lexical(s: String, generated: Boolean = false): Boolean {
        if (s.length !in 1..LIMIT || !latin(s.first()) || s.lowercase() in reserved) return false
        if (s.any { !latin(it) && it !in '0'..'9' && it !in " '-’&.+#" }) return false
        if ('.' !in s) return latin(s.last()) || s.last() in '0'..'9' || s.endsWith("++") || s.endsWith("#")
        if (s in dottedBrands || (generated && insertedDots.matches(s))) return true
        // Complete names may include initials or a company suffix. Do not infer
        // boundaries in a dotted hostname or a raw token ending in punctuation.
        if (' ' !in s || !(latin(s.last()) || s.last() in '0'..'9' || s.endsWith('.'))) return false
        return s.split(' ').all { token ->
            '.' !in token || initials.matches(token) || shortTitle.matches(token)
        }
    }

    fun possible(text: String, composing: String, generated: Boolean = false) =
        composing.length <= LIMIT && lexical(text.removePrefix(" ").removeSuffix(" "), generated)

    /** Snapshot is read before commit. A pending preedit, if any, is replaced in place. */
    @JvmStatic
    @JvmOverloads
    fun plan(
        anchor: Int, previous: String, composing: String, text: String,
        window: CharSequence, start: Int, end: Int, offset: Int,
        generated: Boolean = false, previousGenerated: Boolean = false,
    ): Decision {
        val raw = Decision(text)
        if (start != end || offset < 0 || start !in composing.length..window.length ||
            !possible(text, composing, generated)) return raw
        val i = start - composing.length
        if (window.subSequence(i, start).toString() != composing) return raw
        // Avoid edits inside words, paths, addresses, token names or decimals.
        val right = window.getOrNull(start)
        if (right != null && !right.isWhitespace() && right !in ",!?;)]}”。，！？；）") return raw
        val pos = offset.toLong() + i
        val prior = previous.removePrefix(" ")
        val linked = anchor >= 0 && pos == anchor.toLong() && !text.startsWith(" ") &&
            previous.length in 1..i && lexical(prior, previousGenerated) &&
            window.subSequence(i - previous.length, i).toString() == previous
        if (!linked && !text.startsWith(" ")) {
            if (i == 0 && offset != 0) return raw
            if (i > 0 && !window[i - 1].isWhitespace() && window[i - 1] !in "([“‘（") return raw
        }
        val insert = if (linked) " $text" else text
        val next = pos + insert.length
        return Decision(insert, if (insert.endsWith(" ") || next > Int.MAX_VALUE) NONE else next.toInt())
    }
}
