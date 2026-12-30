// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipFile

class ReleaseFilesTest : StringSpec({
    "daily and test downloads can never swap places" {
        val url = "https://github.com/Linjun-Chen/chen-linjun-input/releases/latest/download/"
        PackCenter.latest("local.rime.unified") shouldBe url + "chen-linjun-input-arm64.apk"
        PackCenter.latest("local.rime.unified.qa") shouldBe url + "chen-linjun-input-test-arm64.apk"
    }
    "unknown channels never offer an APK" {
        for (id in listOf("", ".qa", "local.rime.unified.dev", "local.rime.unified.qa/", "test")) {
            PackCenter.latest(id) shouldBe null
        }
    }
    "expand the standard toolbar to at least 48 dp without squeezing taller layouts" {
        for (dp in 20..90) ToolbarFace.height(dp, "unified_tools") shouldBe maxOf(48, dp)
    }
    "leave custom theme sizes alone" {
        for (action in listOf(null, "unified_edit", "custom")) ToolbarFace.height(36, action) shouldBe 36
    }
    // Opt-in interoperability check. Paths and per-file metadata come from a local test fixture,
    // never the device or a remote service. No model files are needed for ordinary unit tests.
    val manifest = System.getenv("SUISHEN_RELEASE_FIXTURE")?.let(::File)
    if (manifest != null) {
        val root = requireNotNull(manifest.parentFile)
        val groups = manifest.readLines().map { it.split('\t') }.groupBy { it[0] }
        val expected = Enhancements.Kind.entries.associateWith { kind ->
            groups.getValue(kind.prefix).associate { columns ->
                columns[1] to Enhancements.Entry(columns[2].toLong(), columns[3])
            }
        }
        val bundled = System.getenv("SUISHEN_STARTER_FIXTURE")?.let(::File)
        if (bundled != null) {
            for (kind in OfflineSetup.kinds) {
                "install ${kind.prefix} from a real uncompressed starter asset" {
                    val stage = Files.createTempDirectory(root.toPath(), "starter-check-").toFile()
                    try {
                        ZipFile(bundled).use { apk ->
                            val prefix = "assets/" + OfflineSetup.folder + "/"
                            val all = apk.entries().asSequence().filter { it.name.startsWith(prefix) }
                                .map { it.name.removePrefix(prefix) }.toList()
                            OfflineSetup.included(all) shouldBe OfflineSetup.kinds
                            val file = requireNotNull(apk.getEntry(prefix + kind.filename))
                            file.method shouldBe java.util.zip.ZipEntry.STORED
                            val stream = apk.getInputStream(file)
                            Enhancements.verify(stream, stage, expected) {} shouldBe kind
                        }
                        for ((name, spec) in expected.getValue(kind)) {
                            PackCenter.identical(stage.resolve(name), spec.size, spec.sha256) shouldBe true
                        }
                        stage.walk().count { it.isFile } shouldBe expected.getValue(kind).size
                    } finally {
                        stage.deleteRecursively()
                    }
                }
            }
        }
        for (kind in Enhancements.Kind.entries) {
            "verify the actual release ZIP for ${kind.prefix}" {
                val stage = Files.createTempDirectory(root.toPath(), "verify-").toFile()
                try {
                    val zip = File(groups.getValue(kind.prefix).first()[4])
                    zip.name shouldBe kind.filename
                    val progress = mutableListOf<Int>()
                    Enhancements.verify(zip.inputStream(), stage, expected) { progress.add(it) } shouldBe kind
                    progress.last() shouldBe 99
                    progress.distinct().sorted() shouldBe progress
                    for ((name, spec) in expected.getValue(kind)) {
                        PackCenter.identical(stage.resolve(name), spec.size, spec.sha256) shouldBe true
                    }
                    stage.walk().count { it.isFile } shouldBe expected.getValue(kind).size
                } finally {
                    stage.deleteRecursively()
                }
            }
        }
    }
})
