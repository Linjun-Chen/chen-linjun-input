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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

object ImeDiagnostics {
    private const val HEALTH_TAG = "ImeDeployHealth"
    private const val PRACTICE = "suishen-diagnostic-practice"
    internal const val MAIN_PRACTICE = "suishen-home-practice"
    private const val CAPTURE = "capture"
    private const val TEXT = "text"
    private const val DEPLOY = "deploy"
    private const val CRASH = "crash"
    private const val EXIT_CATEGORY = "exit_category"

    internal class Options(val metrics: SessionMetrics? = null) {
        val enabled get() = metrics != null
    }
    internal class Editor(
        val options: Options,
        val countPractice: Boolean,
        val inputStart: Long?,
    ) {
        var timing: ViewTiming? = null
        var shown = false
        var page = 0
        var highlighted: Int? = null
    }

    internal class ViewTiming(val start: Long) {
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
    internal val enabled get() = options.enabled
    internal fun summary() = options.metrics?.snapshot()

    private lateinit var prefs: SharedPreferences
    private lateinit var files: DiagnosticFiles
    private val writer = ThreadPoolExecutor(
        1, 1, 20L, TimeUnit.SECONDS, LinkedBlockingQueue(),
        { task -> Thread(task, "ime-diagnostic-writer") },
    ).apply { allowCoreThreadTimeOut(true) }

    internal fun install(context: Context) {
        files = DiagnosticFiles(context)
        prefs = context.getSharedPreferences("ime-diagnostics", Context.MODE_PRIVATE)
        // Old opt-ins must never silently restart a measurement or capture text.
        prefs.edit().remove(CAPTURE).remove(TEXT).apply()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val category = ExitCategory.of(error)
                if (options.enabled && !PrivacyControls.enabled) {
                    runCatching {
                        prefs.edit().putLong(CRASH, System.currentTimeMillis())
                            .putInt(EXIT_CATEGORY, category.code).commit()
                    }
                }
                previous?.uncaughtException(thread, ExitCategory.systemFailure(category))
            } finally {
                // Android normally terminates in its handler. Also handle it being absent.
                Process.killProcess(Process.myPid())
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

    internal fun configure(enabled: Boolean) {
        // New identity disconnects callbacks from an earlier session.
        options = Options(if (enabled && !PrivacyControls.enabled) SessionMetrics() else null)
        editor = null
    }

    internal fun markPractice(info: EditorInfo) {
        info.privateImeOptions = PRACTICE
    }

    fun focus(info: EditorInfo) {
        val started = SystemClock.elapsedRealtimeNanos()
        hide()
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
        when (klass) {
            InputType.TYPE_CLASS_TEXT -> {
                if (type and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0 ||
                    variant in privateTextVariations
                ) return null
            }
            InputType.TYPE_CLASS_NUMBER -> {
                if (variant == InputType.TYPE_NUMBER_VARIATION_PASSWORD) return null
            }
            InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_DATETIME -> return null
            else -> return null
        }
        return Editor(current, countPractice, inputStart)
    }

    private val privateTextVariations = setOf(
        InputType.TYPE_TEXT_VARIATION_PASSWORD,
        InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
        InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
        InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
        InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
        InputType.TYPE_TEXT_VARIATION_URI,
    )

    fun startView(info: EditorInfo) {
        if (!options.enabled) {
            editor = editorFor(info, null)
            return
        }
        val start = SystemClock.elapsedRealtimeNanos()
        val inputStart = editor?.takeIf { it.timing == null }?.inputStart
        hide()
        editor = editorFor(info, inputStart)?.also { it.timing = ViewTiming(start) }
    }

    fun watchFrame(view: View?) {
        if (view == null) return
        val current = editor ?: return
        val timing = current.timing ?: return
        if (current.shown || timing.frameView === view) return
        timing.frameView = view
        fun isCurrent() = editor === current && current.timing === timing &&
            timing.frameView === view && !current.shown
        fun isVisible() = view.isAttachedToWindow && view.isShown && view.windowVisibility == View.VISIBLE && view.height > 0
        fun frame(committed: Boolean) {
            val now = SystemClock.elapsedRealtimeNanos()
            if (!isCurrent() || !isVisible()) return
            current.shown = true
            current.options.metrics?.frame(
                committed, current.inputStart?.let { (now - it) / 1_000_000 }, (now - timing.start) / 1_000_000,
            )
        }

        view.doOnPreDraw {
            if (!isCurrent()) return@doOnPreDraw
            if (!isVisible()) {
                timing.frameView = null
                return@doOnPreDraw
            }
            if (Build.VERSION.SDK_INT >= 29 && view.isHardwareAccelerated) {
                view.viewTreeObserver.registerFrameCommitCallback { frame(true) }
            } else {
                frame(false)
            }
        }
    }

    fun hide() {
        editor = null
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
        if (value != 0xff08) return
        if (action.editor.countPractice) trial.update { it.copy(backspaces = it.backspaces + 1) }
        action.editor.options.metrics?.backspace()
    }

    fun compose(action: Action, response: RimeResponse, pageDelta: Int) {
        if (!valid(action)) return
        val current = action.editor
        val candidates = response.candidates
        current.highlighted = if (candidates.candidates.isNotEmpty()) candidates.highlighted else null
        val page = when (candidates) {
            is Candidates.Paged -> if (candidates.hasPrevPage) (current.page + pageDelta).coerceAtLeast(1) else 0
            is Candidates.Bulk -> 0
        }
        val changedPage = page != current.page && pageDelta != 0
        current.page = page
        if (changedPage) current.options.metrics?.page()
    }

    fun candidatePage() {
        editor?.options?.metrics?.page()
    }

    @JvmStatic
    fun commit(action: Action?, characters: Int, via: String? = null) {
        if (action == null || !valid(action)) return
        if (action.editor.countPractice && action.index == 0) trial.update { it.copy(first = it.first + 1) }
        val metrics = action.editor.options.metrics ?: return
        val source = via ?: action.via
        val duration = if (source == "candidate" || source == "space") elapsed(action.start) else null
        metrics.insertion(characters, action.index, duration)
    }

    @JvmStatic
    fun voiceResult(action: Action?) {
        if (action != null && valid(action)) action.editor.options.metrics?.speech(elapsed(action.start))
    }

    private fun valid(action: Action) = action.editor === editor && action.editor.options === options
    private fun elapsed(start: Long) = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000

    internal fun clear(onResult: (Boolean) -> Unit) {
        configure(enabled = false)
        writer.execute {
            val result = runCatching { files.clear() }.isSuccess
            if (result) {
                prefs.edit().remove(CRASH).remove(EXIT_CATEGORY).remove(DEPLOY).apply()
            }
            onResult(result)
        }
    }

    internal fun lastExitCategory() = ExitCategory.from(prefs.getInt(EXIT_CATEGORY, 0))
    internal fun lastCrashTime(): Long = prefs.getLong(CRASH, 0)

    internal fun latestDeploy(): JSONObject? = prefs.getString(DEPLOY, null)?.let(::JSONObject)

    internal enum class DeployStage { SYNC, CONFIG, COMPILE, REPORT }
    private val activeDeployment = MutableStateFlow<DeployStage?>(null)
    internal val deploymentStage = activeDeployment.asStateFlow()

    class Deployment internal constructor() {
        internal val start = SystemClock.elapsedRealtimeNanos()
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
