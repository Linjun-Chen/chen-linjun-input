package com.osfans.trime.unified

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.text.InputType
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.core.view.doOnPreDraw
import com.osfans.trime.BuildConfig
import com.osfans.trime.core.Candidates
import com.osfans.trime.core.KeyModifiers
import com.osfans.trime.core.KeyValue
import com.osfans.trime.core.RimeResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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
    internal const val MAIN_PRACTICE = "suishen-home-practice"
    private const val CAPTURE = "capture"
    private const val TEXT = "text"
    private const val DEPLOY = "deploy"
    private const val CRASH = "crash"

    private data class Options(val enabled: Boolean = false, val text: Boolean = false)
    internal class Editor(
        val options: Any,
        val practice: Boolean,
        val countPractice: Boolean,
        val kind: String,
        val text: Boolean,
        val inputStart: Long?,
    ) {
        var timing: ViewTiming? = null
        var shown = false
        var page = 0
        var highlighted: Int? = null
    }

    internal class ViewTiming(val start: Long, val restarting: Boolean, val preinflated: Boolean) {
        var frameView: View? = null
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
    internal data class Trial(val first: Int = 0, val backspaces: Int = 0)
    private val trial = MutableStateFlow(Trial())
    internal val trialStats = trial.asStateFlow()
    internal fun clearTrial() { trial.value = Trial() }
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
        val enabled = prefs.getBoolean(CAPTURE, false) && !PrivacyControls.enabled
        val text = prefs.getBoolean(TEXT, false)
        options = Options(enabled, enabled && text)
        if (!enabled && text) prefs.edit().putBoolean(TEXT, false).apply()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                if (options.enabled) {
                    // Keep a timestamp only. Throwable messages can contain entered text.
                    prefs.edit().putLong(CRASH, System.currentTimeMillis()).commit()
                }
            } finally {
                if (previous != null) previous.uncaughtException(thread, error)
                else Process.killProcess(Process.myPid())
            }
        }
    }

    private fun processName(): String? =
        if (Build.VERSION.SDK_INT >= 28) Application.getProcessName() else {
            // The first NUL-terminated entry is the process name on Android 8 and 8.1.
            runCatching { java.io.File("/proc/self/cmdline").readText().substringBefore('\u0000') }.getOrNull()
        }

    internal fun isReplayProcess(context: Context): Boolean =
        processName() == context.packageName + ":ime_selftest"

    internal fun isIsolatedProcess(context: Context): Boolean {
        val process = processName()
        return process == context.packageName + ":ime_selftest" || process == context.packageName + ":offline_translation"
    }

    internal fun configure(enabled: Boolean, text: Boolean = recordsText) {
        val active = enabled && !PrivacyControls.enabled
        val recordText = active && text
        options = Options(active, recordText)
        editor = null
        storageError = false
        writer.execute(::closeJournal)
        prefs.edit().putBoolean(CAPTURE, active).putBoolean(TEXT, recordText).apply()
    }

    internal fun markPractice(info: EditorInfo) {
        info.privateImeOptions = PRACTICE
    }

    fun focus(info: EditorInfo) {
        val started = SystemClock.elapsedRealtimeNanos()
        hide("focus_lost")
        editor = editorFor(info, started)
    }

    private fun editorFor(info: EditorInfo, inputStart: Long?): Editor? {
        if (PrivacyControls.enabled) return null
        val current = options
        val own = info.packageName == BuildConfig.APPLICATION_ID
        val countPractice = own && info.privateImeOptions == MAIN_PRACTICE
        if (!current.enabled && !countPractice) return null
        val type = info.inputType
        val klass = type and InputType.TYPE_MASK_CLASS
        val variant = type and InputType.TYPE_MASK_VARIATION
        val ownPractice = own && (info.privateImeOptions == PRACTICE || countPractice)
        if (info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0 && !ownPractice) return null
        val kind = when (klass) {
            InputType.TYPE_CLASS_TEXT -> {
                if (type and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0 ||
                    variant in privateTextVariations
                ) return null
                "text"
            }
            InputType.TYPE_CLASS_NUMBER -> {
                if (variant == InputType.TYPE_NUMBER_VARIATION_PASSWORD) return null
                "number"
            }
            InputType.TYPE_CLASS_PHONE -> "phone"
            InputType.TYPE_CLASS_DATETIME -> "datetime"
            else -> return null
        }
        return Editor(current, ownPractice, countPractice, kind, ownPractice && current.text, inputStart)
    }

    private val privateTextVariations = setOf(
        InputType.TYPE_TEXT_VARIATION_PASSWORD,
        InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
        InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
        InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
        InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
        InputType.TYPE_TEXT_VARIATION_URI,
    )

    fun startView(info: EditorInfo, restarting: Boolean, preinflated: Boolean) {
        if (!options.enabled) {
            editor = editorFor(info, null)
            return
        }
        val start = SystemClock.elapsedRealtimeNanos()
        val inputStart = editor?.takeIf { it.timing == null }?.inputStart
        hide("window_hidden")
        editor = editorFor(info, inputStart)?.also { it.timing = ViewTiming(start, restarting, preinflated) }
    }

    fun watchFrame(view: View?, schema: () -> String) {
        if (view == null) return
        val current = editor ?: return
        val timing = current.timing ?: return
        if (current.shown || timing.frameView === view) return
        timing.frameView = view
        fun isCurrent() = editor === current && current.timing === timing &&
            timing.frameView === view && !current.shown
        fun isVisible() = view.isAttachedToWindow && view.isShown && view.windowVisibility == View.VISIBLE && view.height > 0
        fun frame(source: String, schemaId: String) {
            val now = SystemClock.elapsedRealtimeNanos()
            if (!isCurrent() || !isVisible()) return
            current.shown = true
            enqueue(current.options, "ime_show") {
                put("schema", schemaId).put("app", BuildConfig.APPLICATION_ID.takeIf { current.practice })
                    .put("input_type", current.kind).put("timing_version", 2).put("frame_source", source)
                    .put("restarting", timing.restarting).put("keyboard_preinflated", timing.preinflated)
                    .put("view_to_frame_ms", (now - timing.start) / 1_000_000)
                current.inputStart?.let { start ->
                    put("latency_ms", (now - start) / 1_000_000)
                    put("start_to_view_ms", (timing.start - start) / 1_000_000)
                }
            }
        }

        view.doOnPreDraw {
            if (!isCurrent()) return@doOnPreDraw
            if (!isVisible()) {
                timing.frameView = null
                return@doOnPreDraw
            }
            val schemaId = schema()
            if (Build.VERSION.SDK_INT >= 29 && view.isHardwareAccelerated) {
                view.viewTreeObserver.registerFrameCommitCallback { frame("frame_commit", schemaId) }
            } else {
                frame("pre_draw", schemaId)
            }
        }
    }

    fun hide(reason: String) {
        val current = editor ?: return
        editor = null
        if (current.shown) enqueue(current.options, "ime_hide") { put("reason", reason) }
    }

    @JvmStatic
    fun action(): Action? {
        val current = editor ?: return null
        return if (current.options === options) Action(current) else null
    }

    fun key(action: Action, value: Int, modifiers: Int) {
        if (!valid(action)) return
        val mods = KeyModifiers.of(modifiers)
        if (mods.release) return
        if (value == 0xff08 && action.editor.countPractice) trial.update { it.copy(backspaces = it.backspaces + 1) }
        if (!options.enabled) return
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
            if (action.editor.practice) {
                val name = if (value in 33..126) value.toChar().toString() else {
                    val key = KeyValue(value)
                    if (key.keyCode == KeyEvent.KEYCODE_UNKNOWN) key.toString()
                    else KeyEvent.keyCodeToString(key.keyCode).removePrefix("KEYCODE_")
                }
                put("key", name)
            }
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
        if (!options.enabled) return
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

    fun candidatePage(page: Int) {
        val current = editor ?: return
        enqueue(current.options, "page") { put("page", page - 1).put("view", "expanded") }
    }

    @JvmStatic
    fun commit(action: Action?, text: String, via: String? = null) {
        if (action == null || !valid(action)) return
        if (action.editor.countPractice && action.index == 0) trial.update { it.copy(first = it.first + 1) }
        if (!options.enabled) return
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

    @JvmStatic
    fun voiceRawRestored() {
        val action = action() ?: return
        if (valid(action)) enqueue(action.editor.options, "voice_raw_restored") {}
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

    internal enum class DeployStage { SYNC, CONFIG, COMPILE, REPORT }
    private val activeDeployment = MutableStateFlow<DeployStage?>(null)
    internal val deploymentStage = activeDeployment.asStateFlow()

    class Deployment internal constructor() {
        internal val start = SystemClock.elapsedRealtimeNanos()
        internal val token: Any = options
        internal val marker = "deploy-${Process.myPid()}-$start"
        internal val timings = linkedMapOf<String, Long>()
        private var phase = DeployStage.SYNC
        private var phaseStart = start

        internal fun advance(next: DeployStage) {
            closePhase()
            phase = next
            phaseStart = SystemClock.elapsedRealtimeNanos()
            activeDeployment.value = next
        }

        internal fun closePhase() { timings[phase.name.lowercase()] = elapsed(phaseStart) }
    }

    fun beginDeployment(): Deployment = Deployment().also {
        activeDeployment.value = DeployStage.SYNC
        Log.i(HEALTH_TAG, "${it.marker} start")
    }

    suspend fun endDeployment(deploy: Deployment, success: Boolean) {
        Log.i(HEALTH_TAG, "${deploy.marker} end")
        deploy.advance(DeployStage.REPORT)
        try {
            withContext(NonCancellable + Dispatchers.IO) {
                val warnings = runCatching { ownWarnings(deploy.marker) }.getOrNull()
                deploy.closePhase()
                val end = System.currentTimeMillis()
                val duration = elapsed(deploy.start)
                val result = JSONObject().put("ts", end).put("ok", success).put("elapsed_ms", duration)
                    .put("phase_ms", JSONObject(deploy.timings))
                if (warnings != null) result.put("warnings", warnings.count).put("warning_details", warnings.details)
                synchronized(this@ImeDiagnostics) {
                    if ((latestDeploy()?.optLong("ts") ?: 0) <= end) prefs.edit().putString(DEPLOY, result.toString()).apply()
                }
                enqueue(deploy.token, "deploy") {
                    put("ok", success).put("elapsed_ms", duration)
                    if (warnings != null) put("warnings", warnings.count)
                }
            }
        } finally {
            activeDeployment.value = null
        }
    }

    private data class Warnings(val count: Int, val details: JSONArray)

    private fun ownWarnings(marker: String): Warnings? {
        val log = ProcessBuilder(
            "/system/bin/logcat", "-d", "-v", "brief", "--pid", Process.myPid().toString(),
            "$HEALTH_TAG:I", "rime.trime:W", "*:S",
        ).redirectErrorStream(true).start()
        try {
            var started = false
            var ended = false
            var warnings = 0
            val groups = linkedMapOf<String, JSONObject>()
            log.inputStream.bufferedReader().useLines { lines ->
                lines.forEach { line ->
                    when {
                        line.startsWith("I/$HEALTH_TAG") && line.endsWith("$marker start") -> started = true
                        line.startsWith("I/$HEALTH_TAG") && line.endsWith("$marker end") -> ended = true
                        started && !ended && (line.startsWith("W/rime.trime(") || line.startsWith("E/rime.trime(")) -> {
                            val message = line.substringAfter("): ")
                            if (line.startsWith("E/") || message.trim() != "glog is already initialized.") {
                                warnings++
                                val info = warningDetail(message).put("level", line[0].toString())
                                val key = info.toString()
                                val previous = groups[key]
                                if (previous != null) previous.put("count", previous.getInt("count") + 1)
                                else if (groups.size < 50) groups[key] = info.put("count", 1)
                            }
                        }
                    }
                }
            }
            return if (log.waitFor() == 0 && started && ended) Warnings(warnings, JSONArray(groups.values)) else null
        } finally {
            log.destroy()
        }
    }

    private val warningSource = Regex("""\b([\w.-]+\.(?:cc|cpp|h)):(\d+)\]""")
    private val warningFile =
        Regex("""(?:^|[\s/="'(<])([\p{L}\p{N}_.-]+\.(?:yaml|lua|txt|gram))(?::(\d+))?(?=[:\s)"',>]|$)""")

    private fun warningDetail(message: String): JSONObject {
        val source = warningSource.find(message)
        val file = warningFile.find(message)
        val lower = message.lowercase()
        val kind = when {
            "duplicate" in lower -> "duplicate"
            "lua" in lower && ("not found" in lower || "no such" in lower) -> "missing_lua"
            listOf("could not find", "not found", "no such", "does not exist").any { it in lower } -> "missing"
            "failed to open" in lower || "cannot open" in lower -> "open"
            "parse" in lower || "syntax" in lower -> "syntax"
            else -> "unspecified"
        }
        return JSONObject().put("kind", kind).apply {
            if (file != null) {
                put("file", file.groupValues[1])
                file.groupValues[2].toIntOrNull()?.let { put("line", it) }
            }
            if (source != null) put("source", source.groupValues[1]).put("source_line", source.groupValues[2].toInt())
        }
    }
}
