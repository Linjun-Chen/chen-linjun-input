// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.io.File
import java.nio.LongBuffer
import java.util.concurrent.FutureTask
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

internal object EnglishContextModel {
    private const val SUGGESTION_DEADLINE_MS = 180L
    private val worker = ThreadPoolExecutor(1, 1, 20L, TimeUnit.SECONDS, LinkedBlockingQueue()).apply {
        allowCoreThreadTimeOut(true)
    }

    // Owned by the single worker. Keep the model warm without retaining editor text.
    private var instance: Runtime? = null
    private var failedDirectory: File? = null

    suspend fun predict(directory: File, prompt: String): List<String> =
        withTimeoutOrNull(SUGGESTION_DEADLINE_MS) {
            suspendCancellableCoroutine { continuation ->
                val work = FutureTask {
                    if (!continuation.isActive) return@FutureTask
                    val words = try {
                        val model = load(directory)
                        if (continuation.isActive && model != null) model.predict(prompt) else emptyList()
                    } catch (_: Exception) {
                        disable(directory)
                        emptyList()
                    } catch (_: LinkageError) {
                        disable(directory)
                        emptyList()
                    }
                    continuation.resume(words)
                }
                continuation.invokeOnCancellation {
                    work.cancel(false)
                    worker.remove(work)
                }
                // A queued task older than the editor selection is discarded by the cancellation handler.
                worker.execute(work)
                if (!continuation.isActive) worker.remove(work)
            }
        } ?: emptyList()

    private fun load(directory: File): Runtime? {
        if (directory == failedDirectory) return null
        instance?.let { return it }
        return Runtime(directory).also { instance = it }
    }

    private fun disable(directory: File) {
        try {
            instance?.close()
        } catch (_: Exception) {
            // The base lookup remains available if the optional runtime cannot be used.
        } finally {
            instance = null
            failedDirectory = directory
        }
    }

    private class Runtime(directory: File) : AutoCloseable {
        private val tokenizer = EnglishModelTokens(directory.resolve("english-tokens.bin").inputStream())
        private val environment = OrtEnvironment.getEnvironment()
        private val session = OrtSession.SessionOptions().use { options ->
            options.setIntraOpNumThreads(3)
            options.setInterOpNumThreads(1)
            environment.createSession(directory.resolve("model.int8.onnx").absolutePath, options)
        }

        fun predict(prompt: String): List<String> {
            if ("<|endoftext|>" in prompt) return emptyList()
            val ids = tokenizer.encode(prompt)
            if (ids.isEmpty() || ids.size > 96) return emptyList()
            val dimensions = longArrayOf(1L, ids.size.toLong())
            val unmasked = LongArray(ids.size) { 1L }
            return OnnxTensor.createTensor(environment, LongBuffer.wrap(ids), dimensions).use { input ->
                OnnxTensor.createTensor(environment, LongBuffer.wrap(unmasked), dimensions).use { attention ->
                    session.run(mapOf("input_ids" to input, "attention_mask" to attention), setOf("logits")).use { outputs ->
                        val logits = (outputs.get(0) as OnnxTensor).floatBuffer
                        val offset = (ids.size - 1) * EnglishModelTokens.VOCABULARY
                        tokenizer.topWords { logits.get(offset + it) }
                    }
                }
            }
        }

        override fun close() = session.close()
    }
}

