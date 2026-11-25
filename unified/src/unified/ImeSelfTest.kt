package com.osfans.trime.unified

import android.content.Context
import android.content.res.AssetManager
import android.os.SystemClock
import com.osfans.trime.BuildConfig
import com.osfans.trime.core.Rime
import com.osfans.trime.core.RimeMessage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext
import kotlin.math.ceil
import kotlin.math.sqrt

internal object ImeSelfTest {
    private const val SCHEMA = "rime_ice"
    private const val LIMIT = 50
    private const val WORK_PREFIX = "ime-replay-"
    private const val TIMED_RUNS = 3
    private val mutex = Mutex()

    data class Result(val name: String, val report: JSONObject)

    enum class Phase { COPY, DEPLOY, REPLAY, REPORT }

    data class Progress(val phase: Phase, val completed: Long = 0, val total: Long = 0)

    class ReplayFailure(val description: String) : IllegalStateException(description)

    suspend fun run(context: Context, onProgress: (Progress) -> Unit): Result = withContext(Dispatchers.IO) {
        require(ImeDiagnostics.isReplayProcess(context)) { "Incorrect replay process" }
        fun show(progress: Progress) {
            launch(Dispatchers.Main.immediate) { onProgress(progress) }
        }
        mutex.withLock {
            val cache = context.cacheDir
            // Recover scratch directories left by Android stopping an earlier replay.
            cache.listFiles { file -> file.isDirectory && file.name.matches(Regex("ime-replay-[0-9]+")) }
                ?.forEach { check(it.deleteRecursively()) { "Cannot remove previous replay" } }
            val root = Files.createTempDirectory(cache.toPath(), WORK_PREFIX).toFile()
            try {
                val bundle = copyProfile(context.assets, root, ::show)
                val report = measure(context.assets, root, bundle, ::show)
                // The activity closes its cancellation action before publishing the report.
                withContext(Dispatchers.Main.immediate) { onProgress(Progress(Phase.REPORT)) }
                val files = DiagnosticFiles(context)
                val now = System.currentTimeMillis()
                files.prune(now)
                Result(files.saveReport(now, report), report)
            } finally {
                root.deleteRecursively()
            }
        }
    }

    private suspend fun copyProfile(
        assets: AssetManager,
        target: File,
        show: (Progress) -> Unit,
    ): String {
        val manifest = assets.open("checksums.json").bufferedReader().use { JSONObject(it.readText()) }
        val entries = manifest.getJSONObject("files")
        val paths = entries.keys().asSequence().filter { path ->
            entries.getString(path).isNotEmpty() && (path.startsWith("rime/") || path.startsWith("shared/"))
        }.toList()
        val total = assets.open("ime-selftest-profile-size.txt").bufferedReader().use { it.readLine().toLong() }
        var copied = 0L
        var lastUpdate = SystemClock.elapsedRealtime()
        show(Progress(Phase.COPY, copied, total))
        val buffer = ByteArray(256 * 1024)
        val rootPath = target.canonicalPath + File.separator
        for (path in paths) {
            val destination = target.resolve(path)
            check(destination.canonicalPath.startsWith(rootPath)) { "Invalid resource path" }
            destination.parentFile?.mkdirs()
            assets.open(path, AssetManager.ACCESS_STREAMING).use { source ->
                destination.outputStream().use { output ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = source.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        copied += read
                        val now = SystemClock.elapsedRealtime()
                        if (now - lastUpdate >= 250) {
                            show(Progress(Phase.COPY, copied, total))
                            lastUpdate = now
                        }
                    }
                }
            }
        }
        return manifest.getString("sha256")
    }

    private suspend fun measure(
        assets: AssetManager,
        root: File,
        bundle: String,
        show: (Progress) -> Unit,
    ): JSONObject {
        show(Progress(Phase.DEPLOY))
        val prepared = CompletableDeferred<Boolean>()
        val handler: (RimeMessage<*>) -> Unit = { message ->
            if (message is RimeMessage.DeployMessage && message.data != RimeMessage.DeployMessage.State.Start) {
                prepared.complete(message.data == RimeMessage.DeployMessage.State.Success)
            }
        }
        Rime.registerRimeMessageHandler(handler)
        try {
            Rime.startupRime(root.resolve("shared").path, root.resolve("rime").path, BuildConfig.BUILD_VERSION_NAME, true)
            val deployed = withTimeoutOrNull(300_000) { prepared.await() }
                ?: throw ReplayFailure("准备词库超时。可以返回后重试。")
            if (!deployed) throw ReplayFailure("自检词库部署失败。请检查安装包版本。")
            if (!Rime.selectRimeSchema(SCHEMA) || Rime.getCurrentRimeSchema() != SCHEMA) {
                throw ReplayFailure("自检找不到雾凇方案。请检查安装包版本。")
            }
            Rime.setRimeOption("ascii_mode", false)
            show(Progress(Phase.REPLAY, 0, 50))
            val baseline = measureCorpus(assets, "ime-selftest.tsv", 30, "zh-v1") { completed ->
                show(Progress(Phase.REPLAY, completed, 50))
            }
            val holdout = measureCorpus(assets, "ime-holdout.tsv", 20, "zh-holdout-v1") { completed ->
                show(Progress(Phase.REPLAY, 30 + completed, 50))
            }
            return baseline.put("v", 2).put("build", BuildConfig.VERSION_NAME).put("schema", SCHEMA)
                .put("profile_sha256", bundle).put("rank_limit", LIMIT).put("holdout", holdout)
        } finally {
            Rime.unregisterRimeMessageHandler(handler)
            Rime.exitRime()
        }
    }

    private suspend fun measureCorpus(
        assets: AssetManager,
        filename: String,
        size: Int,
        suite: String,
        show: (Long) -> Unit,
    ): JSONObject {
            val corpus = assets.open(filename).use { it.readBytes() }
            val corpusDigest = MessageDigest.getInstance("SHA-256").digest(corpus).joinToString("") {
                "%02x".format(it.toInt() and 0xff)
            }
            val cases = corpus.toString(Charsets.UTF_8).lineSequence()
                .filter { it.isNotBlank() && !it.startsWith('#') }.map { it.split('\t') }.toList()
            if (cases.size != size || cases.any { fields ->
                    fields.size != 3 || fields[1].isEmpty() || fields[2].isEmpty() ||
                        !fields[1].all { it in 'a'..'z' || it == '\'' }
                } || cases.map { it[1] }.distinct().size != size
            ) throw ReplayFailure("自检语料格式有误。请检查安装包版本。")

            val failures = JSONArray()
            val samples = JSONArray()
            val durations = ArrayList<Double>(cases.size - 1)
            var hits = 0
            var topSeven = 0
            for ((caseIndex, fields) in cases.withIndex()) {
                val (category, input, expected) = fields
                val warm = replay(input)
                val index = warm.candidates.indexOf(expected)
                val measured = DoubleArray(TIMED_RUNS)
                var consistent = true
                repeat(TIMED_RUNS) { run ->
                    coroutineContext.ensureActive()
                    val sample = replay(input)
                    measured[run] = sample.elapsedMs
                    consistent = consistent && warm.candidates == sample.candidates
                }
                val ms = measured.sorted()[TIMED_RUNS / 2]
                if (caseIndex > 0) durations.add(ms)
                val sample = JSONObject().put("category", category).put("input", input).put("expect", expected)
                    .put("got", warm.candidates.firstOrNull().orEmpty())
                    .put("rank", if (index < 0) JSONObject.NULL else index + 1)
                    .put("latency_ms", ms)
                    .put("timed_runs_ms", JSONArray(measured.toList()))
                    .put("ranking_consistent", consistent)
                samples.put(sample)
                if (index == 0) hits++ else failures.put(sample)
                if (index in 0..6) topSeven++
                show(caseIndex + 1L)
            }
            val ranked = durations.sorted()
            val mean = durations.average()
            val stddev = sqrt(durations.map { (it - mean) * (it - mean) }.average())
            val timing = JSONObject().put("clock", "elapsedRealtimeNanos")
                .put("scope", "first_rime_key_to_candidate_read")
                .put("warmups_per_case", 1).put("timed_runs_per_case", TIMED_RUNS)
                .put("per_case", "median").put("excluded_case_indices", JSONArray(listOf(1)))
                .put("sample_count", durations.size)
            return JSONObject().put("cases", cases.size).put("corpus", suite).put("corpus_sha256", corpusDigest)
                .put("first_candidate_count", hits).put("first_candidate_hit", hits.toDouble() / cases.size)
                .put("top_seven_count", topSeven)
                .put("timing", timing)
                .put("avg_latency_ms", mean).put("p50_ms", ranked[ranked.size / 2])
                .put("p90_ms", ranked[ceil(ranked.size * 0.9).toInt() - 1]).put("stddev_ms", stddev)
                .put("failures", failures).put("samples", samples)
    }

    private data class Replay(val candidates: List<String>, val elapsedMs: Double)

    private fun replay(input: String): Replay {
        Rime.clearRimeComposition()
        Rime.getRimeCommit()
        val start = SystemClock.elapsedRealtimeNanos()
        for (key in input) Rime.processRimeKey(key.code, 0)
        val candidates = Rime.getRimeCandidates(0, LIMIT)
        val ms = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000.0
        return Replay(candidates.map { it.text }, ms)
    }
}
