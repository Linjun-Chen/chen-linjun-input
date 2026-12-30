// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File
import java.net.URI

class UpdatePageTest : StringSpec({
    "send only the installed build and locale in a fragment, with separate tracks" {
        for ((id, path) in listOf("local.rime.unified" to "/input/", "local.rime.unified.qa" to "/input/test/")) {
            for (english in listOf(false, true)) {
                val uri = URI(UpdatePage.link(id, 10250, english))
                uri.host shouldBe "chenlinjun.com"
                uri.scheme shouldBe "https"
                uri.query shouldBe null
                uri.path shouldBe path
                val language = if (english) "en" else "zh"
                uri.fragment shouldBe "v=10250&lang=" + language + "&update=1"
            }
        }
    }

    "do not direct an unknown package to a different APK" {
        UpdatePage.link("example", 900, false) shouldBe "https://chenlinjun.com/input/help/"
        runCatching { UpdatePage.link("local.rime.unified", 0, true) }.isFailure shouldBe true
    }

    "retain offline comparison and rely on Android for installation" {
        val main = sequenceOf("src/main", "app/src/main").map(::File).first { it.resolve("AndroidManifest.xml").isFile }
        val manifest = main.resolve("AndroidManifest.xml").readText()
        listOf("android.permission.INTERNET", "android.permission.REQUEST_INSTALL_PACKAGES").forEach {
            manifest.contains(it) shouldBe false
        }
        val screen = main.resolve("java/com/osfans/trime/unified/UnifiedSettingsActivity.kt").readText()
        screen.contains("UpdatePage.link(packageName, BuildConfig.VERSION_CODE") shouldBe true
        screen.contains("selectVersionFile()") shouldBe true
        screen.contains("rememberVersionFile(uri)") shouldBe true
    }
})
