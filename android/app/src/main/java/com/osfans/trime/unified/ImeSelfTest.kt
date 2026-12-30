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
    private const val FIXED_CASES = 30
    private const val HOLDOUT_CASES = 20
    private const val HOLDOUT_V2_CASES = 40
    private const val INLINE_MIXED_CASES = 13
    private const val ORIGINAL_CASES = FIXED_CASES + HOLDOUT_CASES + HOLDOUT_V2_CASES
    const val TOTAL_CASES = ORIGINAL_CASES + INLINE_MIXED_CASES
    private val mutex = Mutex()

    data class Result(val name: String, val report: JSONObject)
    data class Profile(val grammar: InputOptions.SentenceModel?, val stale: Boolean)

    enum class Phase { COPY, DEPLOY, REPLAY, AUDIO, REPORT }

    data class Progress(val phase: Phase, val completed: Long = 0, val total: Long = 0)

    class ReplayFailure(val description: String) : IllegalStateException(description)

    suspend fun run(context: Context, profile: Profile, onProgress: (Progress) -> Unit): Result = withContext(Dispatchers.IO) {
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
                val requested = profile.grammar ?: InputOptions.SentenceModel.OFF
                val grammar = if (requested != InputOptions.SentenceModel.OFF) Enhancements.grammarFile(context) else null
                val mode = if (grammar != null) requested else InputOptions.SentenceModel.OFF
                val grammarFiles = InputOptions.grammarFiles(mode)
                val modelHash = if (grammar == null) null else Enhancements.grammarDigest(context)
                val bundle = copyProfile(context.assets, root, grammar, modelHash, grammarFiles, ::show)
                val usesGrammar = grammar != null
                val profileDigest = if (usesGrammar) digest("$bundle\n$modelHash\n${mode.name}".toByteArray()) else bundle
                val report = measure(context.assets, root, profileDigest, ::show)
                val audio = VoiceAudioSelfTest.run(context) { done, total -> show(Progress(Phase.AUDIO, done, total)) }
                report
                    .put("bundled_profile_sha256", bundle).put("config_stale", profile.stale)
                    .put("grammar_enabled", usesGrammar)
                    .put("grammar_mode", mode.name)
                    .put("voice", measureVoice(context.assets).put("audio", audio))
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

    private fun digest(data: ByteArray) = MessageDigest.getInstance("SHA-256").digest(data).joinToString("") {
        "%02x".format(it.toInt() and 0xff)
    }

    private fun measureVoice(assets: AssetManager): JSONObject {
        val raw = assets.open("voice-v1.tsv").use { it.readBytes() }
        val results = raw.inputStream().bufferedReader().use { VoiceRegression.run(it) }
        val text = results.filterNot { it.audio }
        val facts = text.filter { it.category == "facts" }
        val samples = results.map {
            val status = if (it.audio) "requires_audio" else if (it.passed()) "pass" else "fail"
            JSONObject().put("id", it.id).put("category", it.category).put("status", status)
                .put("expected", it.expected).apply {
                    if (!it.audio) put("got", it.result).put("latency_ms", it.milliseconds)
                }
        }
        return JSONObject().put("corpus", "voice-v1").put("corpus_sha256", digest(raw))
            .put("cases", results.size).put("text_pass", text.count { it.passed() }).put("text_total", text.size)
            .put("facts_pass", facts.count { it.passed() }).put("facts_total", facts.size)
            .put("requires_audio", results.size - text.size)
            .put("text_p95_ms", percentile(text.map { it.milliseconds }.sorted(), .95))
            .put("samples", JSONArray(samples))
    }

    private suspend fun copyProfile(
        assets: AssetManager,
        target: File,
        grammar: File?,
        modelHash: String?,
        grammarFiles: Map<String, String>,
        show: (Progress) -> Unit,
    ): String {
        val manifest = assets.open("checksums.json").bufferedReader().use { JSONObject(it.readText()) }
        val entries = manifest.getJSONObject("files")
        val paths = entries.keys().asSequence().filter { path ->
            entries.getString(path).isNotEmpty() && (path.startsWith("rime/") || path.startsWith("shared/"))
        }.toList()
        val total = assets.open("ime-selftest-profile-size.txt").bufferedReader().use { it.readLine().toLong() } + (grammar?.length() ?: 0)
        var copied = 0L
        var lastUpdate = SystemClock.elapsedRealtime()
        show(Progress(Phase.COPY, copied, total))
        val buffer = ByteArray(256 * 1024)
        val rootPath = target.canonicalPath + File.separator
        suspend fun copy(path: String, source: java.io.InputStream, hash: MessageDigest? = null) {
            val destination = target.resolve(path)
            check(destination.canonicalPath.startsWith(rootPath)) { "Invalid resource path" }
            destination.parentFile?.mkdirs()
            source.use {
                destination.outputStream().use { output ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = source.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        hash?.update(buffer, 0, read)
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
        for (path in paths) copy(path, assets.open(path, AssetManager.ACCESS_STREAMING))
        if (grammar != null) {
            val hash = MessageDigest.getInstance("SHA-256")
            val path = "rime/${InputOptions.GRAMMAR_MODEL}.gram"
            copy(path, grammar.inputStream(), hash)
            check(hash.digest().joinToString("") { "%02x".format(it) } == modelHash) { "Invalid sentence model" }
            for ((name, content) in grammarFiles) target.resolve("rime/$name").writeText(content)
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
            show(Progress(Phase.REPLAY, 0, TOTAL_CASES.toLong()))
            val baseline = measureCorpus(assets, "ime-selftest.tsv", FIXED_CASES, "zh-v1") { completed ->
                show(Progress(Phase.REPLAY, completed, TOTAL_CASES.toLong()))
            }
            val holdout = measureCorpus(assets, "ime-holdout.tsv", HOLDOUT_CASES, "zh-holdout-v1") { completed ->
                show(Progress(Phase.REPLAY, FIXED_CASES + completed, TOTAL_CASES.toLong()))
            }
            val holdoutV2 = measureCorpus(assets, "ime-holdout-v2.tsv", HOLDOUT_V2_CASES, "zh-holdout-v2") { completed ->
                show(Progress(Phase.REPLAY, FIXED_CASES + HOLDOUT_CASES + completed, TOTAL_CASES.toLong()))
            }
            val mixed = measureCorpus(assets, "ime-inline-mixed.tsv", INLINE_MIXED_CASES, "inline-mixed") { completed ->
                show(Progress(Phase.REPLAY, ORIGINAL_CASES + completed, TOTAL_CASES.toLong()))
            }
            return baseline.put("v", 6).put("build", BuildConfig.VERSION_NAME).put("schema", SCHEMA).put("primary_suite", "holdout_v2")
                .put("profile_sha256", bundle).put("rank_limit", LIMIT).put("holdout", holdout).put("holdout_v2", holdoutV2)
                .put("inline_mixed", mixed)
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
            val corpusDigest = digest(corpus)
            val cases = corpus.toString(Charsets.UTF_8).lineSequence()
                .filter { it.isNotBlank() && !it.startsWith('#') }.map { it.split('\t') }.toList()
            if (cases.size != size || cases.any { fields ->
                    fields.size != 3 || fields[1].isEmpty() || fields[2].isEmpty() ||
                        !fields[1].all { it in 'a'..'z' || it in 'A'..'Z' || it == '\'' }
                } || cases.map { it[1] }.distinct().size != size
            ) throw ReplayFailure("自检语料格式有误。请检查安装包版本。")

            val failures = JSONArray()
            val samples = JSONArray()
            val durations = ArrayList<Double>(cases.size - 1)
            val firstKeys = ArrayList<Double>(cases.size - 1)
            var hits = 0
            var topSeven = 0
            for ((caseIndex, fields) in cases.withIndex()) {
                val (category, input, expected) = fields
                val warm = replay(input)
                val index = warm.candidates.indexOf(expected)
                val measured = DoubleArray(TIMED_RUNS)
                val measuredFirst = DoubleArray(TIMED_RUNS)
                var consistent = true
                repeat(TIMED_RUNS) { run ->
                    coroutineContext.ensureActive()
                    val sample = replay(input)
                    measured[run] = sample.elapsedMs
                    measuredFirst[run] = sample.firstKeyMs
                    consistent = consistent && warm.candidates == sample.candidates
                }
                val ms = measured.sorted()[TIMED_RUNS / 2]
                val first = measuredFirst.sorted()[TIMED_RUNS / 2]
                if (caseIndex > 0) {
                    durations.add(ms)
                    firstKeys.add(first)
                }
                val sample = JSONObject().put("category", category).put("input", input).put("expect", expected)
                    .put("got", warm.candidates.firstOrNull().orEmpty())
                    .put("rank", if (index < 0) JSONObject.NULL else index + 1)
                    .put("latency_ms", ms)
                    .put("first_key_ms", first)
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
                .put("p90_ms", percentile(ranked, .9)).put("p95_ms", percentile(ranked, .95))
                .put("first_key_p95_ms", percentile(firstKeys.sorted(), .95)).put("stddev_ms", stddev)
                .put("failures", failures).put("samples", samples)
    }

    private fun percentile(sorted: List<Double>, p: Double) = sorted[ceil(sorted.size * p).toInt() - 1]

    private data class Replay(val candidates: List<String>, val elapsedMs: Double, val firstKeyMs: Double)

    private fun replay(input: String): Replay {
        Rime.clearRimeComposition()
        Rime.getRimeCommit()
        val start = SystemClock.elapsedRealtimeNanos()
        Rime.processRimeKey(input[0].code, 0)
        val first = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000.0
        for (index in 1 until input.length) Rime.processRimeKey(input[index].code, 0)
        val candidates = Rime.getRimeCandidates(0, LIMIT)
        val ms = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000.0
        return Replay(candidates.map { it.text }, ms, first)
    }
}
