// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File
import java.security.MessageDigest
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class InputIdentityTest : StringSpec({
    val main = sequenceOf("src/main", "app/src/main").map(::File).first { it.isDirectory }.canonicalFile

    "launcher, document roots and input picker use the build-specific label" {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(main.resolve("AndroidManifest.xml"))
        for (tag in listOf("application", "activity-alias", "service")) {
            val nodes = doc.getElementsByTagName(tag)
            val node = (0 until nodes.length).map { nodes.item(it) }.single {
                tag != "service" || it.attributes.getNamedItem("android:name").nodeValue.endsWith("TrimeInputMethodService")
            }
            node.attributes.getNamedItem("android:label").nodeValue shouldBe "@string/trime_app_name"
        }
        main.resolve("java/com/osfans/trime/provider/RimeDataProvider.kt").readText()
            .contains("R.string.trime_app_name") shouldBe true
    }

    "launcher, document picker and Android keyboard subtype use the same channel identity" {
        val root = main.resolve("res")
        for (dir in listOf("xml", "xml-v30")) {
            val text = root.resolve("$dir/method.xml").readText()
            text.contains("@drawable/unified_app_icon") shouldBe true
            text.contains("@string/trime_app_name") shouldBe true
        }
        main.resolve("java/com/osfans/trime/provider/RimeDataProvider.kt").readText()
            .contains("R.mipmap.su_launcher") shouldBe true
        root.resolve("mipmap-anydpi-v33/su_launcher.xml").readText().contains("@drawable/su_mono") shouldBe true
    }

    "all launcher masks keep the original mark and the same stroke geometry" {
        fun paths(name: String): List<String> {
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(main.resolve("res/drawable/$name.xml"))
            val nodes = doc.getElementsByTagName("path")
            return (0 until nodes.length).map { nodes.item(it).attributes.getNamedItem("android:pathData").nodeValue }
        }
        paths("su_mark").size shouldBe 2
        paths("su_mono") shouldBe paths("su_mark")
        paths("unified_app_icon").drop(1) shouldBe paths("su_mark")
    }

    "both languages distinguish daily and test without changing package IDs" {
        for ((dir, daily, test) in listOf(
            Triple("values-zh", "陈林君输入法", "陈林君输入法（测试版）"),
            Triple("values", "Chen Linjun Input", "Chen Linjun Input (Test)")
        )) {
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(main.resolve("res/$dir/unified.xml"))
            val nodes = doc.getElementsByTagName("string")
            val labels = (0 until nodes.length).map { nodes.item(it) }.associate {
                it.attributes.getNamedItem("name").nodeValue to it.textContent
            }
            labels["unified_app_name"] shouldBe daily
            labels["unified_qa_name"] shouldBe test
        }
        val app = main.resolve("../../build.gradle.kts").canonicalFile.readText()
        app.contains("applicationId = \"local.rime.unified\"") shouldBe true
        app.contains("applicationIdSuffix = \".qa\"") shouldBe true
    }

    "public test downloads must be optimized, non-debuggable and use the independent signer" {
        val app = main.resolve("../../build.gradle.kts").canonicalFile.readText()
        val release = app.substringAfter("release {").substringBefore("        debug {")
        release.contains("if (testChannel) applicationIdSuffix = \".qa\"") shouldBe true
        release.contains("if (testChannel) signingConfigs.getByName(\"debug\")") shouldBe true
        release.contains("isDebuggable = false") shouldBe true
        release.contains("isMinifyEnabled = true") shouldBe true
        release.contains("if (testChannel) \"@string/unified_qa_name\"") shouldBe true
    }

    "both update channels keep the original id and selected brand" {
        for (suffix in listOf("", ".qa")) {
            val id = "local.rime.unified$suffix"
            val profile = Json.parseToJsonElement(requireNotNull(UpdateProfiles.forPackage(id))).jsonObject
            profile.getValue("id").jsonPrimitive.content shouldBe id
            profile.getValue("name").jsonPrimitive.content shouldBe
                if (suffix.isEmpty()) "Chen Linjun Input" else "Chen Linjun Input Test"
        }
    }

    "the new name and former name both lead to setup" {
        for (question in listOf("陈林君输入法刚安装", "随身输入刚安装", "set up Chen Linjun Input", "enable Suishen Input")) {
            HelpTopic.find(question) shouldBe HelpTopic.START
        }
        for (question in listOf("启用陈林君输入法", "打开陈林君输入法", "enable Chen Linjun Input", "enable Suishen Input")) {
            ProblemGuide.resolve(question) shouldBe GuideTask.START
        }
    }

    "learning data and personalized shortcuts are not factory assets" {
        val assets = main.resolve("assets")
        val privateFiles = Regex("""(?i)(?:^|/)(?:installation\.yaml|user\.yaml|[^/]+\.userdb(?:\.[^/]+)?|[^/]+\.snapshot|[^/]+\.(?:sqlite3?|db|jks|keystore|pfx|pem)|sync|shared_prefs|databases)(?:/|$)""")
        val matches = assets.walkTopDown().map { it.relativeTo(assets).invariantSeparatorsPath }
            .filter(privateFiles::containsMatchIn).toList()
        // Static lunar calendar reverse index used by lunar.lua. Pin the content as well as the path.
        matches shouldBe listOf("rime/lua/lunar.db")
        val calendar = assets.resolve(matches.single()).readBytes()
        String(calendar, 0, 17, Charsets.US_ASCII) shouldBe "Rime::Reverse/3.1"
        MessageDigest.getInstance("SHA-256").digest(calendar).joinToString("") { "%02x".format(it) } shouldBe
            "30e66ebc3c7223397f2d98368e159ae6d636571056bbe6885f1fcafad56ad1c9"
        val template = assets.resolve("rime/custom_phrase.txt")
        template.useLines { lines -> lines.any { it.isNotBlank() && !it.trimStart().startsWith("#") } } shouldBe false
    }

    "a keyboard update cannot silently enable network access, install packages or cloud backup" {
        val manifest = main.resolve("AndroidManifest.xml").readText()
        manifest.contains("android:allowBackup=\"false\"") shouldBe true
        for (permission in listOf("INTERNET", "REQUEST_INSTALL_PACKAGES", "READ_CONTACTS", "GET_ACCOUNTS")) {
            manifest.contains("android.permission.$permission\"") shouldBe false
        }
    }
})
