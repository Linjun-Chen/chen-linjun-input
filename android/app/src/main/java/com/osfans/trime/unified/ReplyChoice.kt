// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import java.security.MessageDigest

/** Per-reply consent stays on the device. Importing or saving text is not consent. */
internal object ReplyChoice {
    private val blocked = listOf("密码", "验证码", "电话", "住址", "身份证", "卡号", "门牌", "账号", "邮箱", "手机号")
    private fun han(c: Char) = c in '一'..'鿿'

    fun preview(text: String): Pair<String, String>? {
        if (text.length !in 3..14 || !text.all { han(it) || it in "，。！？、…～" } ||
            blocked.any(text::contains)) return null
        val leading = text.takeWhile(::han).length
        val min = maxOf(2, text.length - 6)
        val breakAt = if (leading < text.length && leading in min..8 && text.drop(leading).any(::han)) leading else min
        if (breakAt !in 2..8 || leading < breakAt || !text.drop(breakAt).any(::han)) return null
        return text.take(breakAt) to text.drop(breakAt)
    }

    fun id(text: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        val alphabet = "0123456789abcdef"
        return buildString(64) {
            for (byte in bytes) {
                append(alphabet[(byte.toInt() and 255) shr 4])
                append(alphabet[byte.toInt() and 15])
            }
        }
    }

    fun select(before: String, approved: Set<String>, replies: List<String>): List<String> {
        if (approved.isEmpty() || before.length < 2) return emptyList()
        val left = before.takeLast(8).takeLastWhile(::han)
        if (left.length < 2) return emptyList()
        val heads = (2..left.length).map { left.takeLast(it) }
        return replies.asReversed().asSequence().filter { text ->
            heads.any { h -> text.length - h.length in 1..6 && text.startsWith(h) } &&
                preview(text) != null && id(text) in approved
        }.distinct().toList()
    }

    fun keepAfterEdit(ids: Set<String>, old: List<String>, current: List<String>): Set<String> {
        if (ids.isEmpty()) return emptySet()
        val deleted = old.toSet() - current.toSet()
        return ids - deleted.map(::id).toSet()
    }
}
