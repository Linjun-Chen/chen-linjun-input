// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.provider

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.FileNotFoundException
import kotlin.io.path.createTempDirectory

class DocumentSpaceTest : StringSpec({
    fun scenario(run: DocumentSpace.() -> Unit) {
        val tmp = createTempDirectory().toFile().canonicalFile
        try {
            val root = tmp.resolve("files").also { check(it.mkdir()) }
            root.resolve("rime").mkdir()
            root.resolve("rime-extra").mkdir()
            run(DocumentSpace(root))
        } finally {
            tmp.deleteRecursively()
        }
    }

    "preserves existing document IDs including spaces and Chinese names" {
        scenario {
            val target = child("files/rime", "示例 2026.yaml", unique = false)
            check(target.createNewFile())
            id(root) shouldBe "files"
            id(target) shouldBe "files/rime/示例 2026.yaml"
            file(id(target)) shouldBe target
            contains(target) shouldBe true
        }
    }
    "the root is a valid listing target, never a transfer or deletion target" {
        scenario {
            file("files") shouldBe root
            shouldThrow<FileNotFoundException> { file("files", allowRoot = false) }
            shouldThrow<FileNotFoundException> { verifyTree(root) }
            shouldThrow<FileNotFoundException> { checkTransfer(root, root.resolve("copy")) }
        }
    }
    "a folder grant includes only descendants, never similarly named folders" {
        scenario {
            descendant("files", "files/rime") shouldBe true
            descendant("files/rime", "files/rime/词典/索引") shouldBe true
            descendant("files/rime", "files/rime-extra") shouldBe false
            descendant("files", "files") shouldBe false
            descendant("files", "elsewhere") shouldBe false
        }
    }
    "picker returns only valid single names and normalized IDs" {
        scenario {
            for (s in listOf("", ".", "..", "\u0000", "a/b", "a\\b", "a\nb")) {
                shouldThrow<FileNotFoundException> { child("files", s, true) }
            }
            for (s in listOf("", "/files", "documents", "files/", "files//rime", "files/.", "files/..", "files/a\\b")) {
                shouldThrow<FileNotFoundException> { file(s) }
                descendant("files", s) shouldBe false
            }
        }
    }
    "a duplicate file gets a separate name and an explicit rename will not overwrite" {
        scenario {
            val first = child("files", "word.txt", true).apply { writeText("sample") }
            shouldThrow<FileNotFoundException> { child("files", "word.txt", false) }
            child("files", "word.txt", true).name shouldBe "word.txt (2)"
            first.readText() shouldBe "sample"
        }
    }
    "transfers stay in the document space and cannot include the destination" {
        scenario {
            checkTransfer(file("files/rime"), file("files/rime-extra/copy"))
            shouldThrow<FileNotFoundException> { checkTransfer(file("files/rime"), file("files/rime/copy")) }
            contains(root.parentFile!!) shouldBe false
            shouldThrow<FileNotFoundException> { checkTransfer(file("files/rime"), root.parentFile!!.resolve("outside")) }
        }
    }
    "system searches omit learning files but an explicit open can still select them" {
        scenario {
            for (s in listOf("sync/device/sample.txt", "installation.yaml", "custom_phrase.txt", "suishen_phrases.txt",
                "user.yaml", "words.userdb/LOG", ".sync-manifest.json", "receipt.rimesnap", "lua/cold_word_drop/drop_words.lua")) {
                val file = file("files/rime/$s")
                searchable(file) shouldBe false
                id(file) shouldBe "files/rime/$s"
            }
            searchable(root) shouldBe true
            searchable(file("files/rime/default.custom.yaml")) shouldBe true
            searchable(file("files/rime/词表.dict.yaml")) shouldBe true
        }
    }
})

