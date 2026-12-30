// SPDX-License-Identifier: MIT
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class PracticeDecodingTest : StringSpec({
    val qa = "local.rime.unified.qa"
    "no opt in means no extra work" {
        for (v in listOf(-1,0,5,Int.MAX_VALUE)) {
            PracticeDecoding.read(v) shouldBe 0
            PracticeDecoding.split(v, { error("scanned") }, { error("loaded") }, { error("read") }) shouldBe false
        }
    }
    "requires QA, manual practice, explicit review and an opt in" {
        for (v in 0..4) for (bits in 0..7) {
            PracticeDecoding.capture(if(bits and 1 != 0) qa else "local.rime.unified",v,
                bits and 2 != 0, bits and 4 != 0) shouldBe (if (bits==3) v else 0)
        }
    }
    "the light model never loads the extra detector" {
        for (v in 0..3) {
            PracticeDecoding.split(1,{v},{error("detector")},{false}) shouldBe (v==2)
        }
    }
    "coverage requires both the guard and speech" {
        for (mode in 2..4) for (v in 0..3) for (heard in listOf(true,false)) {
            var calls=0
            PracticeDecoding.split(mode,{v},{calls++;heard},{false}) shouldBe (v in 1..2 && heard)
            calls shouldBe (if(v in 1..2) 1 else 0)
        }
    }
    "privacy or cancellation invalidates all stages" {
        for (mode in 2..4) for (stage in 1..3) {
            var count=0
            PracticeDecoding.split(mode,{2},{true},{++count>=stage}) shouldBe false
            count shouldBe stage
        }
    }
    "unavailable detector keeps the entire take" {
        val pcm = FloatArray(43*16000)
        SpeechCoverage.supported(null,pcm,16000,true) {false} shouldBe false
        SpeechCoverage.supported(null,pcm,16000,false) {error("unnecessary")} shouldBe false
    }
})
