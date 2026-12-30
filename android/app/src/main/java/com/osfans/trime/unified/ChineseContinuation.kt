// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import java.io.BufferedReader

/** A sorted, read-only set of public completions. Never retain editor or user text here. */
internal class ChineseContinuation(reader: BufferedReader) {
    private val rows = reader.useLines { lines -> lines.filter { it.isNotBlank() }.toList() }

    private fun lookup(key: String): List<String> {
        val i = rows.binarySearchBy(key) { it.substringBefore('\t') }
        return if (i < 0) emptyList() else rows[i].split('\t').drop(1)
    }

    fun next(before: String, after: String, committed: String, personal: List<String>, usePublic: Boolean): List<String> {
        if (after.isNotEmpty() || !canStart(committed) || !before.endsWith(committed)) return emptyList()
        val context = before.takeLast(WINDOW).takeLastWhile(::han)
        if (context.length < 2) return emptyList()
        val out = linkedSetOf<String>()
        if (personal.isNotEmpty()) {
            for (size in context.length downTo 2) {
                val head = context.takeLast(size)
                for (reply in personal) {
                    if (!reply.startsWith(head) || reply.length - size !in 1..6) continue
                    if (!reply.all { han(it) || it in "，。！？、…～" }) continue
                    if (blocked.any(reply::contains)) continue
                    val tail = reply.substring(size)
                    if (tail.any(::han)) out.add(tail)
                    if (out.size == 3) return out.toList()
                }
            }
        }
        if (usePublic) {
            for (size in minOf(5, context.length) downTo 2) {
                for (word in lookup(context.takeLast(size))) {
                    if (word.length !in 1..6 || !word.all(::han) || context.endsWith(word)) continue
                    if (out.none { it.startsWith(word) || word.startsWith(it) }) out.add(word)
                    if (out.size == 3) return out.toList()
                }
            }
        }
        return out.toList()
    }

    data class Window(val before: String, val position: Int)

    companion object {
        const val WINDOW = 8
        private val blocked = listOf("密码", "验证码", "电话", "住址", "身份证", "卡号", "门牌", "账号", "邮箱", "手机号")
        private fun han(c: Char) = c in '一'..'鿿'
        fun canStart(value: String) = value.length in 1..WINDOW && value.all(::han)

        fun window(text: CharSequence?, start: Int, end: Int, offset: Int): Window? {
            if (text == null || offset < 0 || start !in 2..WINDOW || start != end || end != text.length) return null
            if (offset > Int.MAX_VALUE - start) return null
            return Window(text.toString(), offset + start)
        }
    }
}
