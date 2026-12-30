// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.ByteArrayOutputStream
import java.net.URI
import java.nio.file.Files
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PackCenterTest : StringSpec({
    "do not remember a manifest intended for a different channel" {
        val qa = "local.rime.unified.qa"
        val daily = "local.rime.unified"
        UpdatePage.matches(qa, daily) shouldBe false
        UpdatePage.matches(daily, qa) shouldBe false
        for (pkg in listOf(daily, qa)) {
            UpdatePage.matches(pkg, null) shouldBe true
            UpdatePage.matches(pkg, pkg) shouldBe true
            UpdatePage.matches(pkg, "") shouldBe false
            UpdatePage.matches(pkg, pkg.uppercase()) shouldBe false
        }
        UpdatePage.matches("unrecognized", null) shouldBe false
    }
    val kinds = Enhancements.Kind.entries
    val first = Enhancements.Kind.SPEECH
    val second = Enhancements.Kind.PRECISION_ENGLISH
    fun digest(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it) }

    "download links are fixed HTTPS destinations, without account data" {
        kinds.size shouldBe PackCenter.limit
        kinds.map { PackCenter.download(it) }.distinct().size shouldBe PackCenter.limit
        for (pack in kinds) {
            val uri = URI(PackCenter.download(pack))
            uri.host shouldBe "github.com"
            uri.scheme shouldBe "https"
            uri.query shouldBe null
            uri.userInfo shouldBe null
            uri.fragment shouldBe null
            uri.path shouldBe "/Linjun-Chen/chen-linjun-input/releases/download/${PackCenter.packs}/suishen-${pack.prefix}-v1.zip"
        }
    }
    "channel and language always lead to the right update instructions" {
        val root = "https://github.com/Linjun-Chen/chen-linjun-input"
        for ((id, page) in listOf("local.rime.unified" to "daily", "local.rime.unified.qa" to "test")) {
            PackCenter.guide(id, false) shouldBe "$root/blob/main/downloads/$page.md"
            PackCenter.guide(id, true) shouldBe "$root/blob/main/downloads/$page.en.md"
        }
        PackCenter.guide("untrusted.qa", false) shouldBe root
    }
    "cancel after partial import keeps successes, errors and unprocessed files separate" {
        val queue = PackCenter.Batch(5)
        queue.accepted(PackCenter.Completed(first, PackCenter.Outcome.NEW))
        queue.rejected("bad zip")
        queue.accepted(PackCenter.Completed(second, PackCenter.Outcome.REPAIRED))
        queue.accepted(PackCenter.Completed(second, PackCenter.Outcome.REUSED))
        queue.summary(false) shouldBe "通过校验 3/5 · 新安装 1 · 已是最新版 1 · 修复 1 · 未检查 1\n第 2 个文件 · bad zip"
        queue.summary(true) shouldBe "3 of 5 verified · 1 installed · 1 already current · 1 repaired · 1 not checked\nFile 2 · bad zip"
        queue.remaining shouldBe 1
    }
    "never accept zero or more than one full set" {
        for (size in listOf(-1, 0, 9, 100)) runCatching { PackCenter.Batch(size) }.isFailure shouldBe true
    }
    for (size in 1..PackCenter.limit) {
        "progress for $size packs is bounded, monotonic and only finishes after all decisions" {
            val queue = PackCenter.Batch(size)
            val all = mutableListOf<Int>()
            repeat(size) {
                for (p in -2..104) all += queue.progress(p)
                queue.accepted(PackCenter.Completed(kinds[it], PackCenter.Outcome.REUSED))
            }
            all.first() shouldBe 0
            all.max() shouldBe 99
            all.zipWithNext().all { (a, b) -> a <= b } shouldBe true
            queue.progress(0) shouldBe 100
            runCatching { queue.rejected("no room") }.isFailure shouldBe true
        }
    }
    "same-sized corrupt data must not prevent repair" {
        val file = Files.createTempFile("pack", ".bin").toFile()
        try {
            val good = byteArrayOf(0, 2, 4)
            val correct = digest(good)
            file.writeBytes(byteArrayOf(0, 1, 4))
            PackCenter.identical(file, 3, correct) shouldBe false
            file.writeBytes(good)
            PackCenter.identical(file, 3, correct) shouldBe true
            PackCenter.identical(file, 2, correct) shouldBe false
        } finally { file.delete() }
        PackCenter.identical(file, 3, "missing") shouldBe false
    }

    val speech = "speech/model.onnx" to byteArrayOf(1, 2, 3)
    val token = "speech/config/tokens.txt" to "a 1".toByteArray()
    val notice = "notices/NOTICE.md" to "licence".toByteArray()
    val other = "precision-english/tokens" to byteArrayOf(4)
    val spec = listOf(speech, token, other).groupBy { if (it == other) second else first }.mapValues { (_, entries) ->
        entries.associate { (name, data) ->
            name.substringAfter('/') to Enhancements.Entry(data.size.toLong(), digest(data))
        }
    }
    suspend fun verify(entries: List<Pair<String, ByteArray>>): Enhancements.Kind {
        val data = ByteArrayOutputStream()
        ZipOutputStream(data).use { zip ->
            entries.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        val root = Files.createTempDirectory("suishen-pack-test").toFile()
        val stage = root.resolve("stage").apply { mkdirs() }
        try {
            return Enhancements.verify(data.toByteArray().inputStream(), stage, spec) {}
        } finally {
            root.listFiles()!!.toList() shouldBe listOf(stage)
            root.deleteRecursively()
        }
    }
    "recognise nested content by catalogue, never the outer filename" {
        verify(listOf(token, notice, speech)) shouldBe first
        verify(listOf(other)) shouldBe second
    }
    val invalid = mapOf(
        "missing" to listOf(speech),
        "only notices" to listOf(notice),
        "mixing kinds" to listOf(speech, token, other),
        "unknown member" to listOf(speech, token, "speech/unknown" to byteArrayOf(1)),
        "wrong hash" to listOf(speech.first to byteArrayOf(1, 1, 1), token),
        "oversize" to listOf(speech.first to ByteArray(4), token),
        "path outside catalogue" to listOf("speech/../unexpected" to byteArrayOf(0)),
        "notice outside catalogue" to listOf("notices/../README" to byteArrayOf(), speech, token),
        "oversize notice" to listOf(speech, token, notice.first to ByteArray(128 * 1024 + 1)),
    )
    for ((category, entries) in invalid) {
        "reject $category" {
            val error = runCatching { verify(entries) }.exceptionOrNull()
            (error is Enhancements.InvalidPack) shouldBe true
        }
    }
})
