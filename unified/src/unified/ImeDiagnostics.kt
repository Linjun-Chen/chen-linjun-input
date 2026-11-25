package com.osfans.trime.unified

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.text.InputType
import android.util.Log
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.core.view.doOnPreDraw
import com.osfans.trime.BuildConfig
import com.osfans.trime.core.Candidates
import com.osfans.trime.core.KeyModifiers
import com.osfans.trime.core.RimeResponse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream
import java.time.LocalDate
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

object ImeDiagnostics {
    private const val MAX_BYTES = 2 * 1024 * 1024
    private const val HEALTH_TAG = "ImeDeployHealth"
    private const val PRACTICE = "suishen-diagnostic-practice"
    private const val CAPTURE = "capture"
    private const val TEXT = "text"
    private const val DEPLOY = "deploy"
    private const val CRASH = "crash"

    private data class Options(val enabled: Boolean = false, val text: Boolean = false)
    internal class Editor(val options: Any, val app: String?, val kind: String, val text: Boolean) {
        val start = SystemClock.elapsedRealtimeNanos()
        var frameScheduled = false
        var shown = false
        var page = 0
        var highlighted: Int? = null
    }

    class Action internal constructor(internal val editor: Editor) {
        internal val start = SystemClock.elapsedRealtimeNanos()
        var via: String = "engine"
            internal set
        var index: Int? = null
            internal set
    }

    @Volatile private var options = Options()
    @Volatile private var editor: Editor? = null
    @Volatile internal var storageError = false
        private set
    private val dropped = AtomicInteger()
    private val pendingWrites = AtomicInteger()
    internal val droppedEvents get() = dropped.get()
    internal val enabled get() = options.enabled
    internal val recordsText get() = options.text

    private lateinit var prefs: SharedPreferences
    private lateinit var files: DiagnosticFiles
    private val writer = ThreadPoolExecutor(
        1, 1, 20L, TimeUnit.SECONDS, LinkedBlockingQueue(),
        { task -> Thread(task, "ime-diagnostic-writer") },
    ).apply { allowCoreThreadTimeOut(true) }
    private var journal: OutputStream? = null
    private var journalDay: LocalDate? = null
    private var journalSize = 0

    internal fun install(context: Context) {
        files = DiagnosticFiles(context)
        prefs = context.getSharedPreferences("ime-diagnostics", Context.MODE_PRIVATE)
        options = Options(prefs.getBoolean(CAPTURE, false), prefs.getBoolean(TEXT, false))
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                if (enabled) {
                    // Keep a timestamp only. Throwable messages can contain entered text.
                    prefs.edit().putLong(CRASH, System.currentTimeMillis()).commit()
                }
            } finally {
                if (previous != null) previous.uncaughtException(thread, error)
                else Process.killProcess(Process.myPid())
            }
        }
    }

    internal fun isReplayProcess(context: Context): Boolean {
        val process = if (Build.VERSION.SDK_INT >= 28) Application.getProcessName() else {
            // The first NUL-terminated entry is the process name on Android 8 and 8.1.
            runCatching { java.io.File("/proc/self/cmdline").readText().substringBefore('\u0000') }.getOrNull()
        }
        return process == context.packageName + ":ime_selftest"
    }

    internal fun configure(enabled: Boolean, text: Boolean = recordsText) {
        options = Options(enabled, text)
        editor = null
        storageError = false
        writer.execute(::closeJournal)
        prefs.edit().putBoolean(CAPTURE, enabled).putBoolean(TEXT, text).apply()
    }

    internal fun markPractice(info: EditorInfo) {
        info.privateImeOptions = PRACTICE
    }

    fun focus(info: EditorInfo) {
        hide("focus_lost")
        val current = options
        if (!current.enabled) return
        val type = info.inputType
        val klass = type and InputType.TYPE_MASK_CLASS
        val variant = type and InputType.TYPE_MASK_VARIATION
        val ownPractice = info.packageName == BuildConfig.APPLICATION_ID && info.privateImeOptions == PRACTICE
        if (info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0 && !ownPractice) return
        val kind = when (klass) {
            InputType.TYPE_CLASS_TEXT -> {
                if (type and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0 ||
                    variant in privateTextVariations
                ) return
                "text"
            }
            InputType.TYPE_CLASS_NUMBER -> {
                if (variant == InputType.TYPE_NUMBER_VARIATION_PASSWORD) return
                "number"
            }
            InputType.TYPE_CLASS_PHONE -> "phone"
            InputType.TYPE_CLASS_DATETIME -> "datetime"
            else -> return
        }
        editor = Editor(current, if (ownPractice) info.packageName else null, kind, ownPractice && current.text)
    }

    private val privateTextVariations = setOf(
        InputType.TYPE_TEXT_VARIATION_PASSWORD,
        InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
        InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
        InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
        InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
        InputType.TYPE_TEXT_VARIATION_URI,
    )

    fun watchFrame(view: View?, info: EditorInfo?, schema: () -> String) {
        if (!options.enabled || view == null || info == null) return
        if (editor == null) focus(info)
        val current = editor ?: return
        if (current.frameScheduled) return
        current.frameScheduled = true
        view.doOnPreDraw {
            if (editor !== current) return@doOnPreDraw
            if (!view.isShown || view.height == 0) {
                current.frameScheduled = false
                return@doOnPreDraw
            }
            val schemaId = schema()
            if (Build.VERSION.SDK_INT >= 29 && view.isHardwareAccelerated) {
                view.viewTreeObserver.registerFrameCommitCallback { frame(current, schemaId, "frame_commit") }
            } else {
                frame(current, schemaId, "pre_draw")
            }
        }
    }

    private fun frame(current: Editor, schemaId: String, source: String) {
        if (editor !== current) return
        val frameMs = elapsed(current.start)
        current.shown = true
        enqueue(current.options, "ime_show") {
            put("schema", schemaId).put("app", current.app).put("input_type", current.kind)
                .put("latency_ms", frameMs).put("frame_source", source)
        }
    }

    fun hide(reason: String) {
        val current = editor ?: return
        editor = null
        if (current.shown) enqueue(current.options, "ime_hide") { put("reason", reason) }
    }

    @JvmStatic
    fun action(): Action? {
        if (!options.enabled) return null
        val current = editor ?: return null
        return if (current.options === options) Action(current) else null
    }

    fun key(action: Action, value: Int, modifiers: Int) {
        if (!valid(action)) return
        val mods = KeyModifiers.of(modifiers)
        if (mods.release) return
        val duration = elapsed(action.start)
        enqueue(action.editor.options, "key") {
            val kind = when (value) {
                0xff08 -> "backspace"
                0x20 -> "space"
                0xff0d -> "enter"
                0xff55, 0xff56 -> "page"
                else -> if (value in 33..126) "character" else "control"
            }
            val flags = JSONArray()
            if (mods.shift) flags.put("shift")
            if (mods.ctrl) flags.put("ctrl")
            if (mods.alt) flags.put("alt")
            if (mods.meta) flags.put("meta")
            put("key_kind", kind).put("mods", flags).put("latency_ms", duration)
            if (action.editor.text) put("key", if (value in 33..126) value.toChar().toString() else kind)
        }
    }

    fun compose(action: Action, response: RimeResponse, pageDelta: Int) {
        if (!valid(action)) return
        val current = action.editor
        val composition = response.composition
        val candidates = response.candidates
        current.highlighted = if (candidates.candidates.isNotEmpty()) candidates.highlighted else null
        val page = when (candidates) {
            is Candidates.Paged -> if (candidates.hasPrevPage) (current.page + pageDelta).coerceAtLeast(1) else 0
            is Candidates.Bulk -> 0
        }
        val changedPage = page != current.page && pageDelta != 0
        current.page = page
        if (changedPage) enqueue(current.options, "page") { put("page", page) }
        if (composition.length == 0 && candidates.candidates.isEmpty()) return
        enqueue(current.options, "compose") {
            val displayed = candidates.candidates.take(9)
            val more = when (candidates) {
                is Candidates.Paged -> candidates.hasNextPage || candidates.candidates.size > displayed.size
                is Candidates.Bulk -> candidates.total < 0 || candidates.total > displayed.size
            }
            put("schema", response.status.schemaId).put("candidate_count", candidates.candidates.size)
                .put("page", page).put("more", more)
            if (current.text) {
                put("composing", composition.preedit.orEmpty().take(120))
                put("candidates", JSONArray(displayed.map { it.text.take(120) }))
            }
        }
    }

    @JvmStatic
    fun commit(action: Action?, text: String, via: String? = null) {
        if (action == null || !valid(action)) return
        val duration = elapsed(action.start)
        val index = action.index
        val source = via ?: action.via
        enqueue(action.editor.options, "commit") {
            put("via", source).put("latency_ms", duration).put("chars", text.codePointCount(0, text.length))
            if (index != null) put("index", index)
            if (action.editor.text) put("text", text.take(240))
        }
    }

    @JvmStatic
    fun voiceStart(action: Action?) {
        if (action == null || !valid(action)) return
        enqueue(action.editor.options, "voice_start") {
            put("engine", "sherpa-onnx").put("model", "SenseVoiceSmall INT8")
        }
    }

    @JvmStatic
    fun voiceResult(action: Action?, raw: String, formatted: String) {
        if (action == null || !valid(action)) return
        val duration = elapsed(action.start)
        enqueue(action.editor.options, "voice_result") {
            put("elapsed_ms", duration).put("edited", raw != formatted)
            if (action.editor.text) put("raw", raw.take(240)).put("final", formatted.take(240))
        }
    }

    private fun valid(action: Action) = action.editor === editor && action.editor.options === options
    private fun elapsed(start: Long) = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000

    private fun enqueue(token: Any, event: String, fields: JSONObject.() -> Unit) {
        if (token !== options || !options.enabled || storageError) return
        if (pendingWrites.incrementAndGet() > 256) {
            pendingWrites.decrementAndGet()
            dropped.incrementAndGet()
            return
        }
        val now = System.currentTimeMillis()
        writer.execute {
            try {
                if (token !== options || storageError) return@execute
                val line = JSONObject().put("v", 1).put("ts", now).put("ev", event).apply(fields)
                val bytes = (line.toString().replace("\u2028", "\\u2028").replace("\u2029", "\\u2029") + "\n")
                    .toByteArray(Charsets.UTF_8)
                val day = files.day(now)
                if (journal == null || journalDay != day || journalSize + bytes.size > MAX_BYTES) {
                    closeJournal()
                    if (token !== options) return@execute
                    files.prune(now)
                    journal = files.newJournal(now)
                    journalDay = day
                    journalSize = 0
                }
                if (token !== options) return@execute
                journal?.write(bytes)
                journal?.flush()
                journalSize += bytes.size
            } catch (_: Exception) {
                if (token === options) storageError = true
                closeJournal()
            } finally {
                pendingWrites.decrementAndGet()
            }
        }
    }

    private fun closeJournal() {
        runCatching { journal?.close() }
        journal = null
    }

    internal fun clear(onResult: (Boolean) -> Unit) {
        configure(enabled = false, text = false)
        writer.execute {
            val result = runCatching { files.clear() }.isSuccess
            if (result) {
                dropped.set(0)
                prefs.edit().remove(CRASH).remove(DEPLOY).apply()
            }
            onResult(result)
        }
    }

    internal fun lastCrashTime(): Long = prefs.getLong(CRASH, 0)

    internal fun latestDeploy(): JSONObject? = prefs.getString(DEPLOY, null)?.let(::JSONObject)

    class Deployment internal constructor() {
        internal val start = SystemClock.elapsedRealtimeNanos()
        internal val token: Any = options
        internal val marker = "deploy-${Process.myPid()}-$start"
    }

    fun beginDeployment(): Deployment = Deployment().also { Log.i(HEALTH_TAG, "${it.marker} start") }

    fun endDeployment(deploy: Deployment, success: Boolean) {
        val duration = elapsed(deploy.start)
        val end = System.currentTimeMillis()
        Log.i(HEALTH_TAG, "${deploy.marker} end")
        CoroutineScope(Dispatchers.IO).launch {
            val warningCount = runCatching { ownWarningCount(deploy.marker) }.getOrNull()
            val result = JSONObject().put("ts", end).put("ok", success).put("elapsed_ms", duration)
            if (warningCount != null) result.put("warnings", warningCount)
            synchronized(this@ImeDiagnostics) {
                if ((latestDeploy()?.optLong("ts") ?: 0) <= end) prefs.edit().putString(DEPLOY, result.toString()).apply()
            }
            enqueue(deploy.token, "deploy") {
                put("ok", success).put("elapsed_ms", duration)
                if (warningCount != null) put("warnings", warningCount)
            }
        }
    }

    private fun ownWarningCount(marker: String): Int? {
        val log = ProcessBuilder(
            "/system/bin/logcat", "-d", "-v", "brief", "--pid", Process.myPid().toString(),
            "$HEALTH_TAG:I", "rime.trime:W", "*:S",
        ).redirectErrorStream(true).start()
        try {
            var started = false
            var ended = false
            var warnings = 0
            log.inputStream.bufferedReader().useLines { lines ->
                lines.forEach { line ->
                    when {
                        line.startsWith("I/$HEALTH_TAG") && line.endsWith("$marker start") -> started = true
                        line.startsWith("I/$HEALTH_TAG") && line.endsWith("$marker end") -> ended = true
                        started && !ended && line.startsWith("W/rime.trime(") -> warnings++
                    }
                }
            }
            return if (log.waitFor() == 0 && started && ended) warnings else null
        } finally {
            log.destroy()
        }
    }
}
