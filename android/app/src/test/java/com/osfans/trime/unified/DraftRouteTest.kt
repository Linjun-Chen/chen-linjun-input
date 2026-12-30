// SPDX-License-Identifier: MIT
package com.osfans.trime.unified

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class DraftRouteTest : StringSpec({
    val rate = 16000
    val qa = "local.rime.unified.qa"
    val crowded = doubleArrayOf(47.0, .62, .93, 1.37, .17, 1.38, 2.48, .12, .04, .30)
    "frozen weights use total take statistics" {
        DraftRoute.score(crowded) shouldBe DraftRoute.SPLIT
        DraftRoute.score(doubleArrayOf(45.0,.52,.69,.53,.35,3.0,1.35,.14,.0,.10)) shouldBe DraftRoute.GUARD_ONLY
    }
    "acoustic guards precede scoring" {
        for ((feature,value) in listOf(2 to .44, 5 to 7.1, 6 to .99, 0 to Double.NaN)) {
            DraftRoute.score(crowded.copyOf().also { it[feature]=value }) shouldBe DraftRoute.ORIGINAL
        }
        DraftRoute.score(doubleArrayOf()) shouldBe DraftRoute.ORIGINAL
    }
    "privacy, editor, package and language prevent reading any PCM" {
        val pcm = FloatArray(rate*44)
        for (bad in 0..3) {
            DraftRoute.decide(if (bad==0) "local.rime.unified" else qa, if (bad==1) "zh" else "auto",
                bad!=2, bad==3, pcm,rate) { error("unnecessary scan") } shouldBe DraftRoute.ORIGINAL
        }
    }
    "duration and sample rate boundaries" {
        for (n in listOf(0, 40*rate, 60*rate+1)) {
            DraftAcoustics.features(FloatArray(n),rate) { false } shouldBe null
        }
        for (n in listOf(40*rate+1,60*rate)) {
            DraftAcoustics.features(FloatArray(n),rate) { false }!!.size shouldBe 10
        }
        DraftAcoustics.features(FloatArray(45*rate),8000) { false } shouldBe null
    }
    "cancellation during analysis keeps the original path" {
        var calls=0
        DraftRoute.decide(qa,"auto",true,false,FloatArray(rate*47),rate) { ++calls>4 } shouldBe 0
        calls shouldBe 5
    }
    "no split for digital silence, stuck samples and corrupt PCM" {
        for (v in listOf(0f, .1f, Float.NaN)) {
            DraftRoute.decide(qa,"auto",true,false,FloatArray(rate*47){v},rate) {false} shouldBe 0
        }
    }
    "repeat scans are deterministic and leave the input intact" {
        val pcm = FloatArray(48*rate) { if ((it/320)%20<14) (if(it%2==0) .14f else -.14f) else 0f }
        val copy = pcm.copyOf()
        val first = DraftAcoustics.features(pcm,rate) {false}!!
        DraftAcoustics.features(pcm,rate) {false}!!.contentEquals(first) shouldBe true
        pcm.contentEquals(copy) shouldBe true
    }
})
