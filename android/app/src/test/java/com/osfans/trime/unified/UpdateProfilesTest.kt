// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class UpdateProfilesTest : StringSpec({
    val daily = "local.rime.unified"
    val qa = "$daily.qa"
    for ((id, asset) in mapOf(daily to "chen-linjun-input-arm64.apk", qa to "chen-linjun-input-test-arm64.apk")) {
        "Expose one matching APK in the $id import and exclude unrelated releases" {
            val profile = Json.parseToJsonElement(requireNotNull(UpdateProfiles.forPackage(id))).jsonObject
            profile.getValue("id").jsonPrimitive.content shouldBe id
            profile.getValue("url").jsonPrimitive.content shouldBe "https://github.com/Linjun-Chen/chen-linjun-input"
            profile.getValue("allowIdChange").jsonPrimitive.content shouldBe "false"
            val options = Json.parseToJsonElement(profile.getValue("additionalSettings").jsonPrimitive.content).jsonObject
            fun param(key: String) = options.getValue(key).jsonPrimitive.content
            listOf("includePrereleases", "includeDrafts", "trackOnly", "invertAPKFilter").forEach {
                param(it) shouldBe "false"
            }
            val filter = Regex(param("apkFilterRegEx"))
            listOf("chen-linjun-input-arm64.apk", "chen-linjun-input-test-arm64.apk", "old-$asset", "$asset.bak",
                asset.replace('.', '-'), "source.zip", "SHA256SUMS").filter { filter.containsMatchIn(it) } shouldBe listOf(asset)
            PackCenter.latest(id)?.substringAfterLast('/') shouldBe asset
            val version = Regex(param("versionExtractionRegEx"))
            version.find("mobile-v1.0.0-beta.534")?.value shouldBe "1.0.0-beta.534"
            version.find("mobile-v1.0.0-beta.534-pre") shouldBe null
            version.find("packs-2026-12-v1") shouldBe null
        }
    }
    "Do not import profiles for unknown variants" {
        for (id in listOf("", "dev", "$daily.test", "$qa.qa", daily.uppercase())) {
            UpdateProfiles.forPackage(id) shouldBe null
        }
    }
})
