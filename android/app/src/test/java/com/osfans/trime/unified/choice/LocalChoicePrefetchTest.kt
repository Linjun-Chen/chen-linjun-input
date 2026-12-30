// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified.choice

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.IOException
import java.util.concurrent.RejectedExecutionException

class LocalChoicePrefetchTest : StringSpec({
    val graph = "lm_step.ort"
    "a busy pool lets the loader finish the same read once without changing the model" {
        val data = ByteArray(ChoiceModel.GRAPH_BYTES)
        data[0] = 11
        data[data.lastIndex] = 77
        val reads = mutableListOf<String>()
        var queued: Runnable? = null
        val assets = LocalChoice.prefetch({ name ->
            reads += name
            if (name == graph) data.inputStream() else byteArrayOf(23).inputStream()
        }) { queued = it }
        assets.open("chars.bin").use { it.read() } shouldBe 23
        assets.open(graph).use { it.readBytes().contentEquals(data) } shouldBe true
        queued!!.run()
        reads shouldBe listOf("chars.bin", graph)
    }
    "failed prefetch retries the original source and never hands off a truncated graph" {
        var reads = 0
        val assets = LocalChoice.prefetch({
            if (++reads == 1) throw IOException("fixture")
            byteArrayOf(42).inputStream()
        }) { it.run() }
        reads shouldBe 1
        assets.open(graph).use { it.read() } shouldBe 42
        reads shouldBe 2
    }
    "validated graph goes to ORT by reference with no second graph buffer" {
        val graphBytes = ByteArray(ChoiceModel.GRAPH_BYTES) { (it % 251).toByte() }
        val source = LocalChoice.prefetch({ graphBytes.inputStream() }) { it.run() }
        val first = source.open(graph).use(LocalChoice::graphBytes)
        val second = source.open(graph).use(LocalChoice::graphBytes)
        (first === second) shouldBe true
        first.contentEquals(graphBytes) shouldBe true
    }
    "graph size is checked even when reading sequentially" {
        for (size in listOf(ChoiceModel.GRAPH_BYTES - 1, ChoiceModel.GRAPH_BYTES + 1)) {
            val error = runCatching { ByteArray(size).inputStream().use(LocalChoice::graphBytes) }.exceptionOrNull()
            (error is IOException) shouldBe true
        }
    }
    "pool rejection keeps the serial loader" {
        val original = LocalChoice.Source { byteArrayOf(9).inputStream() }
        val assets = LocalChoice.prefetch(original) { throw RejectedExecutionException() }
        (assets === original) shouldBe true
    }
})
