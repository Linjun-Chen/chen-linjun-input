// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified.choice

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File
import java.io.IOException

class InitialsChoiceTest : StringSpec({
    val source = sequenceOf("src/main/assets", "app/src/main/assets")
        .map { File(it, InitialsBeam.ASSET) }.first { it.isFile }
    val decoder by lazy { InitialsBeam(source.inputStream()) }
    val key = "wmjtyqq"
    "the two supported decoders read the same ranked public transitions" {
        val paths = decoder.decode(key)
        paths.size shouldBe 6
        paths[0].phrase() shouldBe "我梦见她一起去"
        paths[0].score shouldBe -616
        paths[1].phrase() shouldBe "我们今天一起去"
        paths[1].score shouldBe -640
        paths[1].weak shouldBe -177
        paths[1].missing shouldBe 1
        paths[1].supported(7) shouldBe true
        decoder.decode("wmkyyql")[0].phrase() shouldBe "我们可以一起来"
    }
    "short-lived search layers keep every tie and safety score on a seeded spelling set" {
        // Digest computed with the original immutable-path implementation.
        val alphabet = "bcdfghjklmnpqrstvwxyz"
        val random = java.util.Random(32291L)
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        var paths = 0
        repeat(1024) { index ->
            val code = buildString {
                repeat(5 + index % 8) { append(alphabet[random.nextInt(alphabet.length)]) }
            }
            digest.update((code + "\n").toByteArray())
            for (path in decoder.decode(code)) {
                val record = listOf(path.text, path.score, path.weak, path.missing, path.unsafe).joinToString("/")
                digest.update((record + "\n").toByteArray())
                paths++
            }
        }
        paths shouldBe 4014
        digest.digest().joinToString("") { "%02x".format(it) } shouldBe
            "7d28acf8974845317c2af17dbb7006c7c5f6e3eeb80a0fe9efc28b350c0e182a"
    }
    "the spelling repair and address command prefixes do not trigger shorthand" {
        listOf(null, "w", "wmjt", "nimenhaoma", "wmjtyqllhmmjt", "lvxgt", "nvjpx", "dmwqt",
            "pphsh", "wMjyq", "works", "wmjt1", "wmj'tyq", "明天见").forEach { raw ->
            InitialsChoice.valid("rime_ice", raw) shouldBe false
        }
        InitialsChoice.valid("double_pinyin_flypy", key) shouldBe false
        InitialsChoice.valid("melt_eng", key) shouldBe false
        InitialsChoice.valid("rime_ice", key) shouldBe true
    }
    "long initials use the same bounded scorer up to twelve syllables" {
        val eleven = "nrwwyydjyyx"
        for (keys in listOf(eleven, eleven + "m")) {
            InitialsChoice.valid("rime_ice", keys) shouldBe true
            InitialsChoice.valid("double_pinyin_flypy", keys) shouldBe false
            InitialsChoice.valid("melt_eng", keys) shouldBe false
            decoder.decode(keys).first().phrase().length shouldBe keys.length
        }
        val hint = InitialsChoice.propose(decoder, eleven)!!
        hint.words[0] shouldBe "你认为我有用的建议有效"
        hint.indices[0] shouldBe 1
        InitialsChoice.valid("rime_ice", eleven + "mm") shouldBe false
        listOf("pp", "dm", "lv", "nv", "a", "'").forEach {
            InitialsChoice.valid("rime_ice", it + eleven.take(9)) shouldBe false
        }
    }
    "long suggestions need both a good absolute score and a lead over competing readings" {
        val hint = InitialsChoice.propose(decoder, "nrwwyydjyyx")!!
        // Exercise the decision boundary independently of the number of paths.
        hint.count = 2
        hint.indices[0] = 1
        hint.indices[1] = 3
        hint.penalty[0] = 0f
        hint.penalty[1] = 0f
        hint.choose(floatArrayOf(-3.6f, -5f)) shouldBe 0
        hint.choose(floatArrayOf(-3.2f, -3.1f)) shouldBe 0
        hint.choose(floatArrayOf(-3.2f, -3.2f)) shouldBe 0
        hint.choose(floatArrayOf(-3f, -3.25f)) shouldBe 1
        hint.choose(floatArrayOf(-4f, -3.5f)) shouldBe 3
        hint.penalty[1] = .4f
        hint.choose(floatArrayOf(-4f, -3.5f)) shouldBe 0
        hint.choose(floatArrayOf(-3f, Float.NaN)) shouldBe 0
        hint.count = 1
        hint.choose(floatArrayOf(-3.8f)) shouldBe 0
        hint.choose(floatArrayOf(-3.4f)) shouldBe 1
    }
    "long hints remain opt-in at the Lua boundary and keep the original two leading slots" {
        val predict = File(source.parentFile, "suishen_chat_predict.lua").readText()
        predict.contains("mask and 9 or ranked and 12 or 10") shouldBe true
        predict.contains("pathsFor(code,nil,true)") shouldBe true
        val filter = File(source.parentFile, "suishen_whole_initials.lua").readText()
        filter.contains("if i == 3 and length > 10 and not tonumber(ctx:get_property(hintName))") shouldBe true
        filter.contains("length < n - joined or length > n") shouldBe true
        filter.contains("utf8.len(text) ~= n") shouldBe true
        filter.contains("length <= 10 and placement(page, length)") shouldBe true
        filter.contains("if i < 3 then yield(item) end") shouldBe true
    }
    "preparing a shortlist needs no candidate fetch or text from an editor" {
        InitialsChoice.propose(null, key) shouldBe null
        InitialsChoice.propose(decoder, "hello") shouldBe null
        val m = InitialsChoice.propose(decoder, key)!!
        (m.count in 2..4) shouldBe true
        m.indices[0] shouldBe 1
        m.words[0] shouldBe "我梦见她一起去"
        m.words[1] shouldBe "我们今天一起去"
    }
    "only supported, high-scoring alternatives produce an ordinal" {
        val m = InitialsChoice.propose(decoder, key)!!
        val scores = FloatArray(m.count) { -6f }
        scores[1] = -3.5f
        m.choose(scores) shouldBe 2
        scores[0] = -3.5f
        m.choose(scores) shouldBe 1
        scores.fill(-4.05f)
        m.choose(scores) shouldBe 0
        scores[1] = -2.5f
        scores[0] = Float.NaN
        m.choose(scores) shouldBe 0
        m.choose(floatArrayOf(0f)) shouldBe 0
        m.choose(null) shouldBe 0
    }
    "a single supported alternative uses its own score without padding" {
        val m = InitialsChoice.propose(decoder, key)!!
        m.count = 1
        m.choose(floatArrayOf(-2.9f)) shouldBe 1
        m.choose(floatArrayOf(-5f)) shouldBe 0
        m.choose(floatArrayOf(Float.POSITIVE_INFINITY)) shouldBe 0
    }
    "hints never modify the first two slots or displace a complete reading" {
        val lua = File(source.parentFile, "suishen_whole_initials.lua").readText()
        lua.contains("if i < 3 then yield(item) end") shouldBe true
        lua.contains("if i >= 3 then slots") shouldBe true
        lua.contains("if slots[#slots] ~= 7 then return end") shouldBe true
        lua.contains("if c.text == text then return end") shouldBe true
        lua.contains("refresh_non_confirmed_composition") shouldBe false
        lua.contains("get_candidate_at") shouldBe false
    }
    "rank-only events cannot be printable, pressed, or real Android keys" {
        InitialsChoice.VOID shouldBe 0x00ffffff
        (1..4).map { InitialsChoice.event(it) } shouldBe listOf(0x40000010, 0x40000020, 0x40000030, 0x40000040)
        for (bad in listOf(-1,0,5,6,Int.MAX_VALUE)) {
            runCatching { InitialsChoice.event(bad) }.isFailure shouldBe true
        }
    }
    "no text crosses the property notification boundary" {
        val contents = File(source.parentFile, "suishen_whole_initials.lua").readLines()
        contents.filter { it.contains("set_property(") }.map { it.trim() } shouldBe listOf(
            "if old and old ~= \"\" then ctx:set_property(hintName, \"\") end",
            "ctx:set_property(hintName, tostring(index))",
        )
    }
    "unknown and truncated assets disable only optional shorthand" {
        val raw = source.readBytes()
        val cut = raw.copyOf(931)
        raw[5] = 'Z'.code.toByte()
        for (bytes in listOf(cut, raw)) {
            (runCatching { InitialsBeam(bytes.inputStream()) }.exceptionOrNull() is IOException) shouldBe true
        }
    }
})
