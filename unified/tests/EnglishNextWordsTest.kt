// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

fun main() {
    val table = """
        # Synthetic continuation fixtures
        know i want to	try	learn
        i want to	learn	know
        want to	know	hear	go
        to	go	learn	do
        you're	welcome
        yes	i	i'm
        world	peace
        good	day
        ^ just in	case
        just in	time	case
        in	the
    """.trimIndent()
    val next = EnglishNextWords(table.reader().buffered())
    fun expect(before: String, vararg words: String, after: String = "", atStart: Boolean = true) {
        val got = next.predict(before, after, atStart)
        check(got == words.toList()) { "$before | $after => $got, expected " + words.contentToString() }
    }
    expect("know I want to ", "try", "learn", "know")
    expect("you know I want to ", "try", "learn", "know")
    expect("know I want to ", "learn", "know", "hear", atStart = false)
    expect("hello. know I want to", "try", "learn", "know", atStart = false)
    expect("I want to ", "learn", "know", "hear")
    expect("want to", "know", "hear", "go")
    expect("I want to", "know", "hear", "go", atStart = false)
    expect("I \t want  to \t", "learn", "know", "hear")
    expect("You’re", "welcome")
    expect("YES ", "I", "I'm")
    expect("Hello, world", "peace")
    expect("hello.\nGood", "day")
    expect("good", "day", after = ".")
    expect("good", after = ".com")
    expect("good", after = "-looking")
    expect("good", after = "bye")
    expect("good", after = "@example")
    expect("me@good")
    expect("version2good")
    expect("test_good")
    expect("café-good")
    expect("世界good")
    expect("good", atStart = false)
    expect("good.")
    expect(" ")
    expect("Just in ", "case", "time", "the")
    expect("  “Just in", "case", "time", "the")
    expect("I got here just in ", "time", "case", "the")
    expect("Earlier. Just in", "time", "case", "the")
    expect("Just in", "the", atStart = false)
    expect("Just in", after = "@example")
    val missing = next.lookup("we really want to ", "", true)
    check(missing.canSupplement)
    check(missing.supplement(listOf("learn", "i'm", "know")) == listOf("know", "learn", "I'm"))
    check(missing.supplement(emptyList()) == missing.words)
    check(!next.lookup("I want to", "", true).canSupplement)
    check(!next.lookup("want to", "", true).canSupplement)
    check(!next.lookup("we really want to", "day", true).canSupplement)
    check(!next.lookup("really want to", "", false).canSupplement)
    println("38 continuation parsing and ranking checks passed")
}
