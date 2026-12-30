// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File
import java.io.IOException

class SpellingReaderTest : StringSpec({
    class Stub : SpellingReader.Backend {
        val calls = mutableListOf<String>()
        var onLoad: () -> Unit = {}
        var onRead: () -> Unit = {}

        override fun load(model: File) {
            calls += "load-" + model.name
            onLoad()
        }

        override fun read(samples: FloatArray): String {
            calls += "read"
            onRead()
            return "D R I V E"
        }

        override fun release() {
            calls += "release"
        }
    }

    val x = File("x")
    val audio = FloatArray(32000)

    "preparing a recognizer neither reads the recording nor creates two models" {
        val stub = Stub()
        val reader = SpellingReader(stub)
        reader.prepare(x) { true } shouldBe true
        reader.prepare(x) { true } shouldBe true
        stub.calls shouldBe listOf("load-x")
        reader.review(x, audio) { true } shouldBe "D R I V E"
        reader.close()
        stub.calls shouldBe listOf("load-x", "read", "release")
    }

    "a rejected tap or an empty recording never starts the recognizer" {
        val stub = Stub()
        val reader = SpellingReader(stub)
        reader.prepare(x) { false } shouldBe false
        reader.review(x, audio) { false } shouldBe ""
        reader.review(x, floatArrayOf()) { true } shouldBe ""
        reader.review(x, FloatArray(128001)) { true } shouldBe ""
        stub.calls shouldBe emptyList()
    }

    "a model changed between the draft and Format is not reused" {
        val stub = Stub()
        val reader = SpellingReader(stub)
        reader.prepare(x) { true }
        reader.review(File("y"), audio) { true } shouldBe "D R I V E"
        stub.calls shouldBe listOf("load-x", "release", "load-y", "read", "release")
    }

    "cancel while loading discards the reader before seeing samples" {
        val stub = Stub()
        var active = true
        stub.onLoad = { active = false }
        SpellingReader(stub).review(x, audio) { active } shouldBe ""
        stub.calls shouldBe listOf("load-x", "release")
    }

    "a late result after editor change is ignored" {
        val stub = Stub()
        var active = true
        stub.onRead = { active = false }
        SpellingReader(stub).review(x, audio) { active } shouldBe ""
        stub.calls shouldBe listOf("load-x", "read", "release")
    }

    "failed preparation releases its resources and may recover on a tap" {
        val stub = Stub()
        val reader = SpellingReader(stub)
        stub.onLoad = { throw IOException() }
        reader.prepare(x) { true } shouldBe false
        stub.onLoad = {}
        reader.review(x, audio) { true } shouldBe "D R I V E"
        stub.calls shouldBe listOf("load-x", "release", "load-x", "read", "release")
    }

    "idle expiry and memory trim are idempotent" {
        val stub = Stub()
        val reader = SpellingReader(stub)
        reader.prepare(x) { true }
        reader.close()
        reader.close()
        reader.review(x, audio) { true } shouldBe "D R I V E"
        stub.calls shouldBe listOf("load-x", "release", "load-x", "read", "release")
    }

    "a missing native library during the second read cannot invalidate the first transcript" {
        val stub = Stub()
        stub.onRead = { throw UnsatisfiedLinkError() }
        SpellingReader(stub).review(x, audio) { true } shouldBe ""
        stub.calls shouldBe listOf("load-x", "read", "release")
    }
})
