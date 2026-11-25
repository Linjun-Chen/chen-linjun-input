package com.osfans.trime.unified

import android.content.Context
import android.content.res.AssetManager
import android.os.SystemClock
import com.osfans.trime.BuildConfig
import com.osfans.trime.core.Rime
import com.osfans.trime.core.RimeMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

internal object ImeSelfTest {
    private const val SCHEMA = "rime_ice"
    private const val LIMIT = 50
    private const val WORK_PREFIX = "ime-replay-"
    private val mutex = Mutex()

    data class Result(val name: String, val report: JSONObject)

    class ReplayFailure(val description: String) : IllegalStateException(description)

    suspend fun run(context: Context): Result = withContext(Dispatchers.IO) {
        require(ImeDiagnostics.isReplayProcess(context)) { "Incorrect replay process" }
        mutex.withLock {
            val cache = context.cacheDir
            // Recover scratch directories left by Android stopping an earlier replay.
            cache.listFiles { file -> file.isDirectory && file.name.matches(Regex("ime-replay-[0-9]+")) }
                ?.forEach { check(it.deleteRecursively()) { "Cannot remove previous replay" } }
            val root = Files.createTempDirectory(cache.toPath(), WORK_PREFIX).toFile()
            try {
                val bundle = copyProfile(context.assets, root)
                val report = measure(context.assets, root, bundle)
                ensureActive()
                val files = DiagnosticFiles(context)
                val now = System.currentTimeMillis()
                files.prune(now)
                Result(files.saveReport(now, report), report)
            } finally {
                root.deleteRecursively()
            }
        }
    }

    private fun copyProfile(assets: AssetManager, target: File): String {
        val manifest = assets.open("checksums.json").bufferedReader().use { JSONObject(it.readText()) }
        val entries = manifest.getJSONObject("files")
        for (path in entries.keys()) {
            if (entries.getString(path).isEmpty() || !(path.startsWith("rime/") || path.startsWith("shared/"))) continue
            val destination = target.resolve(path)
            check(destination.canonicalPath.startsWith(target.canonicalPath + File.separator)) { "Invalid resource path" }
            destination.parentFile?.mkdirs()
            assets.open(path, AssetManager.ACCESS_STREAMING).use { source ->
                destination.outputStream().use { source.copyTo(it, 256 * 1024) }
            }
        }
        return manifest.getString("sha256")
    }

    private fun measure(assets: AssetManager, root: File, bundle: String): JSONObject {
        val prepared = CountDownLatch(1)
        var deployed = false
        val handler: (RimeMessage<*>) -> Unit = { message ->
            if (message is RimeMessage.DeployMessage && message.data != RimeMessage.DeployMessage.State.Start) {
                deployed = message.data == RimeMessage.DeployMessage.State.Success
                prepared.countDown()
            }
        }
        Rime.registerRimeMessageHandler(handler)
        try {
            Rime.startupRime(root.resolve("shared").path, root.resolve("rime").path, BuildConfig.BUILD_VERSION_NAME, true)
            if (!prepared.await(5, TimeUnit.MINUTES)) throw ReplayFailure("准备词库超时。可以返回后重试。")
            if (!deployed) throw ReplayFailure("自检词库部署失败。请检查安装包版本。")
            if (!Rime.selectRimeSchema(SCHEMA) || Rime.getCurrentRimeSchema() != SCHEMA) {
                throw ReplayFailure("自检找不到雾凇方案。请检查安装包版本。")
            }
            Rime.setRimeOption("ascii_mode", false)
            val corpus = assets.open("ime-selftest.tsv").use { it.readBytes() }
            val corpusDigest = MessageDigest.getInstance("SHA-256").digest(corpus).joinToString("") {
                "%02x".format(it.toInt() and 0xff)
            }
            val cases = corpus.toString(Charsets.UTF_8).lineSequence()
                .filter { it.isNotBlank() && !it.startsWith('#') }.map { it.split('\t') }.toList()
            if (cases.size != 30 || cases.any { fields ->
                    fields.size != 3 || fields[1].isEmpty() || fields[2].isEmpty() ||
                        !fields[1].all { it in 'a'..'z' || it == '\'' }
                } || cases.map { it[1] }.distinct().size != 30
            ) throw ReplayFailure("自检语料格式有误。请检查安装包版本。")

            val failures = JSONArray()
            val samples = JSONArray()
            val durations = ArrayList<Double>(cases.size)
            var hits = 0
            for ((category, input, expected) in cases) {
                Rime.clearRimeComposition()
                Rime.getRimeCommit()
                val start = SystemClock.elapsedRealtimeNanos()
                for (key in input) Rime.processRimeKey(key.code, 0)
                val candidates = Rime.getRimeCandidates(0, LIMIT)
                val ms = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000.0
                val index = candidates.indexOfFirst { it.text == expected }
                durations.add(ms)
                val sample = JSONObject().put("category", category).put("input", input).put("expect", expected)
                    .put("got", candidates.firstOrNull()?.text.orEmpty())
                    .put("rank", if (index < 0) JSONObject.NULL else index + 1)
                    .put("latency_ms", ms)
                samples.put(sample)
                if (index == 0) hits++ else failures.put(sample)
            }
            val ranked = durations.sorted()
            return JSONObject().put("v", 1).put("build", BuildConfig.VERSION_NAME)
                .put("schema", SCHEMA).put("cases", cases.size)
                .put("corpus", "zh-v1").put("corpus_sha256", corpusDigest)
                .put("profile_sha256", bundle).put("rank_limit", LIMIT)
                .put("first_candidate_count", hits).put("first_candidate_hit", hits.toDouble() / cases.size)
                .put("avg_latency_ms", durations.average()).put("p90_ms", ranked[ceil(cases.size * 0.9).toInt() - 1])
                .put("failures", failures).put("samples", samples)
        } finally {
            Rime.unregisterRimeMessageHandler(handler)
            Rime.exitRime()
        }
    }
}
