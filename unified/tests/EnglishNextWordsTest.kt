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
    println("25 continuation parsing and ranking checks passed")
}
