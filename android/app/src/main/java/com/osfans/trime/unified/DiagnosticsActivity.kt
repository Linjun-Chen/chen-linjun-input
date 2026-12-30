package com.osfans.trime.unified

import java.util.Locale

import android.app.AlertDialog
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import androidx.appcompat.widget.SwitchCompat
import android.widget.TextView
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.osfans.trime.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import local.rime.ui.UiStyle
import kotlinx.coroutines.Job
import org.json.JSONObject
import java.io.IOException
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

class DiagnosticsActivity : LocalizedActivity() {
    private fun t(zh: String, en: String) = UiLanguage.text(this, zh, en)
    private lateinit var style: UiStyle
    private lateinit var status: TextView
    private lateinit var health: TextView
    private lateinit var warnings: Button
    private lateinit var exportStatus: TextView
    private lateinit var metrics: TextView
    private lateinit var captureSwitch: SwitchCompat
    private lateinit var missedButton: Button
    private lateinit var detailButton: Button
    private var readJob: Job? = null
    private var currentResult: Previous? = null
    private var offerAfterTest = false
    private var refreshingSwitches = false

    private val selfTest = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            offerAfterTest = true
            if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) refreshPreviousResult()
        }
    }

    private val exportDocument = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            exportStatus.text = t("正在准备诊断文件…", "Preparing diagnostics…")
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val report = diagnosticExport(DiagnosticFiles(this@DiagnosticsActivity))
                    val output = checkNotNull(contentResolver.openOutputStream(uri, "wt"))
                    output.use { it.write(report.toByteArray(Charsets.UTF_8)) }
                }.isSuccess
            }
            exportStatus.text = if (ok) t("已保存诊断文件", "Diagnostics saved") else t("保存失败，请重新选择存储位置", "Could not save. Choose another location.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        UiStyle.applyActivityTheme(this)
        super.onCreate(savedInstanceState)
        style = UiStyle(this)
        val body = style.detailPage(this, t("诊断与自检", "Diagnostics and self-test"))

        val replay = style.card(body, t("拼音与语音自检", "Pinyin and dictation self-test"))
        metrics = note(replay, t("正在读取结果…", "Loading results…"))
        button(replay, t("开始自检", "Run self-test"), primary = true) {
            selfTest.launch(WindowAppearance.launch(this, ImeSelfTestActivity::class.java).apply {
                putExtra("config_stale", InputOptions.dirty(this@DiagnosticsActivity))
                InputOptions.deployedSentenceModel()?.let { putExtra("grammar_mode", it.name) }
            })
        }
        missedButton = style.button("", false) { showMissedPhrases() }.apply { visibility = View.GONE }
        style.add(replay, missedButton, 7)
        detailButton = style.button(t("查看自检详情", "View test details"), false) {
            currentResult?.details?.let { text ->
                AlertDialog.Builder(this).setTitle(t("自检详情", "Test details")).setMessage(text)
                    .setPositiveButton(t("关闭", "Close"), null).show()
            }
        }.apply { visibility = View.GONE }
        style.add(replay, detailButton, 7)

        val live = style.card(body, t("试打统计", "Typing statistics"))
        captureSwitch = SettingsControls(this, style).toggle(
            live, t("临时统计输入表现", "Measure typing for this session"), ImeDiagnostics.enabled,
        ) { checked ->
            if (!refreshingSwitches) {
                ImeDiagnostics.configure(enabled = checked)
                updateSwitches()
                refresh()
            }
        }
        note(live, t("只统计次数和响应时间，跳过密码框。关闭或重启即清空统计。统计期间如发生异常，仅在本机保留时间和类别，可在下方清除。",
            "Counts and timing only. Skips password fields. Counters reset when stopped or restarted. During measurement only, a crash leaves its time and category on this device. You can clear them below."))
        style.add(live, practiceField(secret = false), 9)
        style.add(live, practiceField(secret = true), 8)
        status = note(live, "")
        button(live, t("刷新试打统计", "Refresh statistics")) { refresh() }
        updateSwitches()

        val details = style.card(body, t("部署与导出", "Deployment and export"))
        health = note(details, "")
        warnings = style.button(t("查看部署警告", "View deployment warnings"), false) { showDeploymentWarnings(this) }
        style.add(details, warnings, 7)
        note(details, t("自检明细只留在应用内。导出时由你选保存位置，文件只含软件版本、安卓版本号和汇总数字。",
            "Self-test details stay in this app. Choose where to save a summary with app version, Android API level and totals only."))
        button(details, t("导出统计摘要", "Save summary")) { export() }
        button(details, t("清空自检数据", "Clear self-test data")) { confirmClear() }
        exportStatus = note(details, "").apply {
            accessibilityLiveRegion = android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        button(body, t("返回设置", "Back to settings")) { finish() }
    }

    override fun onResume() {
        super.onResume()
        updateSwitches()
        refresh()
    }

    private fun showMissedPhrases() {
        val misses = currentResult?.overview?.phrases.orEmpty()
        if (misses.isEmpty()) return
        AlertDialog.Builder(this)
            .setTitle(t("选择要添加的短语", "Choose a phrase to add"))
            .setNegativeButton(t("关闭", "Close"), null)
            .setItems(misses.map { (phrase, code) -> "$phrase · $code" }.toTypedArray()) { _, index ->
                val (phrase, code) = misses[index]
                PhrasesDialog(this, style, ::refresh).edit(suggestedText = phrase, suggestedCode = code)
            }.show()
    }

    private data class Previous(
        val message: String,
        val overview: SelfTestOverview? = null,
        val details: String? = null,
    )

    private fun previousResult(): Previous {
        val unreadable = t("上次结果不完整。可以重新自检。", "The last result is incomplete. Run the test again.")
        return try {
            val files = DiagnosticFiles(this)
            files.prune(System.currentTimeMillis())
            val report = files.latestReport() ?: return Previous(t(
                "最近 7 天没有自检结果。只用内置样本，不影响你常用的词。",
                "No results in the past 7 days. Built-in samples leave your learned words unchanged.",
            ))
            val overview = SelfTestOverview.parse(report.toString()) ?: return Previous(unreadable)
            val details = runCatching { replaySummary(this, report) }.getOrNull()
            Previous(overview.describe(::t), overview, details)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: org.json.JSONException) {
            Previous(unreadable)
        } catch (_: Exception) {
            Previous(t("暂时读不到自检文件。请稍后重试。", "Could not read the self-test files. Try again later."))
        }
    }

    private fun refreshPreviousResult() {
        readJob?.cancel()
        currentResult = null
        missedButton.visibility = View.GONE
        detailButton.visibility = View.GONE
        readJob = lifecycleScope.launch {
            val previous = withContext(Dispatchers.IO) { previousResult() }
            if (!isActive) return@launch
            currentResult = previous
            metrics.text = previous.message
            val count = previous.overview?.phrases?.size ?: 0
            if (count > 0) {
                missedButton.text = t("挑选短语添加（$count）", "Choose phrases to add ($count)")
                missedButton.visibility = View.VISIBLE
            }
            if (previous.details != null) detailButton.visibility = View.VISIBLE
            if (offerAfterTest) {
                offerAfterTest = false
                showMissedPhrases()
            }
        }
    }

    private fun practiceField(secret: Boolean): EditText = object : EditText(this) {
        override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? =
            super.onCreateInputConnection(outAttrs).also { if (!secret) ImeDiagnostics.markPractice(outAttrs) }
    }.apply {
        id = if (secret) 0x20000012 else 0x20000011
        isSaveEnabled = false
        hint = if (secret) t("密码框（仅填测试值）", "Password field (test values only)") else t("点这里试打", "Tap here to practice")
        textSize = 16f
        setTextColor(style.ink)
        setHintTextColor(style.muted)
        inputType = InputType.TYPE_CLASS_TEXT or if (secret) InputType.TYPE_TEXT_VARIATION_PASSWORD else 0
        imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_EXTRACT_UI
        minHeight = style.dp(54)
        val padding = style.dp(12)
        setPadding(padding, padding, padding, padding)
        background = style.fill(style.control, 13)
    }

    private fun refresh() {
        val deploy = ImeDiagnostics.latestDeploy()
        val time = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM)
        val crash = ImeDiagnostics.lastCrashTime()
        health.text = buildString {
            if (deploy == null) append(t("等待一次手动部署", "Awaiting a manual deployment")) else {
                append(if (deploy.optBoolean("ok")) t("上次部署成功", "Last deployment succeeded") else t("上次部署失败", "Last deployment failed"))
                append(" · ").append(time.format(Date(deploy.optLong("ts")))).append('\n')
                append(deploy.optLong("elapsed_ms")).append(" ms · ")
                append(if (deploy.has("warnings")) t("${deploy.getInt("warnings")} 条警告", "${deploy.getInt("warnings")} warnings") else t("警告数不可读取", "Warning count unavailable"))
                deploy.optJSONObject("phase_ms")?.let { timing ->
                    for ((name, label) in listOf(
                        "sync" to t("同步文件", "File sync"), "config" to t("检查配置", "Configuration"),
                        "compile" to t("引擎编译", "Engine compilation"), "report" to t("保存结果", "Saving results"),
                    )) if (timing.has(name)) append('\n').append(label).append(" · ").append(timing.getLong(name)).append(" ms")
                }
            }
            if (crash > 0) {
                append(t("\n上次异常退出 · ", "\nLast crash · ")).append(time.format(Date(crash)))
                ImeDiagnostics.lastExitCategory()?.let {
                    append(" · E").append(it.code).append(" ").append(t(it.zh, it.en))
                }
            }
        }
        updateDeploymentWarnings(warnings, deploy)
        status.text = when {
            PrivacyControls.enabled -> t("隐私模式下暂停统计", "Statistics are unavailable in private mode")
            ImeDiagnostics.enabled -> ImeDiagnostics.summary()?.takeUnless { it.empty }
                ?.let { eventSummary(this, it) }
                ?: t("正在统计。试打几个字，再点下方按钮。", "Measuring. Type a few words, then tap below.")
            else -> t("未开启统计", "Measurements off")
        }
        refreshPreviousResult()
    }

    private fun confirmClear() {
        AlertDialog.Builder(this).setTitle(t("清空自检数据？", "Clear self-test data?"))
            .setMessage(t("将停止统计，清除此版本的自检报告、崩溃标记和旧版在「下载」保存的诊断记录。你的词库和单独另存的摘要会保留。",
                "Stops measuring and removes this installation’s self-tests, crash markers and legacy diagnostic logs in Downloads. Your dictionary and separately saved summaries are kept."))
            .setNegativeButton(t("取消", "Cancel"), null)
            .setPositiveButton(t("清空", "Clear")) { _, _ ->
                ImeDiagnostics.clear { ok ->
                    runOnUiThread {
                        updateSwitches()
                        refresh()
                        exportStatus.text = if (ok) t("自检数据已清空", "Self-test data cleared") else t("部分文件未能清空，请重试", "Some files could not be cleared. Try again.")
                    }
                }
            }.show()
    }

    private fun export() {
        exportDocument.launch(t("陈林君输入法-诊断.json", "Chen-Linjun-Input-diagnostics.json"))
    }

    private fun diagnosticExport(files: DiagnosticFiles): String {
        files.prune(System.currentTimeMillis())
        return DiagnosticSummary.encode(
            BuildConfig.VERSION_NAME, Build.VERSION.SDK_INT,
            files.latestReport()?.toString(), ImeDiagnostics.latestDeploy()?.toString(), ImeDiagnostics.summary(),
        )
    }

    private fun updateSwitches() {
        refreshingSwitches = true
        captureSwitch.isChecked = ImeDiagnostics.enabled
        captureSwitch.isEnabled = !PrivacyControls.enabled
        captureSwitch.alpha = if (captureSwitch.isEnabled) 1f else 0.6f
        refreshingSwitches = false
    }

    private fun note(parent: LinearLayout, line: String) = style.label(line, 14, style.muted, false)
        .also { style.add(parent, it, 7) }

    private fun button(parent: LinearLayout, label: String, primary: Boolean = false, onClick: () -> Unit) =
        style.add(parent, style.button(label, primary, onClick), 7)
}

internal fun updateDeploymentWarnings(button: Button, deploy: JSONObject?) {
    val count = deploy?.optInt("warnings", 0) ?: 0
    button.visibility = if (count > 0) View.VISIBLE else View.GONE
    if (count > 0) button.text = UiLanguage.text(button.context, "查看 $count 条警告", "View warnings ($count)")
}

internal fun formatDeploySeconds(milliseconds: Long): String = String.format(Locale.getDefault(), "%.1f", milliseconds / 1000.0)

internal fun showDeploymentWarnings(context: android.content.Context) {
    fun t(zh: String, en: String) = UiLanguage.text(context, zh, en)
    val deploy = ImeDiagnostics.latestDeploy() ?: return
    val count = deploy.optInt("warnings")
    val details = deploy.optJSONArray("warning_details")
    val message = if (details == null) t("这次部署只记录了警告数。重新部署可查看详情。", "This deployment saved the warning count. Redeploy to collect details.") else buildString {
        var displayed = 0
        val grouped = linkedMapOf<Pair<String, String>, Int>()
        for (index in 0 until details.length()) {
            val warning = details.getJSONObject(index)
            val occurrences = warning.optInt("count", 1)
            displayed += occurrences
            val category = when (warning.optString("kind")) {
                "duplicate" -> t("引擎报告重复定义", "Duplicate definitions")
                "missing_lua" -> t("找不到 Lua 模块", "Lua module missing")
                "missing" -> t("找不到文件或资源", "File or resource missing")
                "open" -> t("无法打开文件", "Could not open a file")
                "syntax" -> t("配置解析警告", "Configuration parsing warning")
                else -> t("引擎警告 · 无可读详情", "Engine warning · No readable details")
            }
            val location = buildString {
                if (warning.has("file")) {
                    append(t("\n文件 ", "\nFile ")).append(warning.getString("file"))
                    if (warning.has("line")) append(t(" · 第 ", " · Line ")).append(warning.getInt("line")).append(t(" 行", " "))
                }
                if (warning.has("source")) {
                    append(t("\n引擎 ", "\nEngine ")).append(warning.getString("source")).append(t(" · 第 ", " · Line "))
                        .append(warning.getInt("source_line")).append(t(" 行", " "))
                }
            }
            val key = category to location
            grouped[key] = grouped.getOrDefault(key, 0) + occurrences
        }
        append(grouped.entries.joinToString("\n\n") { (key, repeats) ->
            val (category, location) = key
            val countLabel = if (repeats > 1) " × $repeats" else ""
            "$category$countLabel$location"
        })
        if (count > displayed) append(t("\n\n另有 ", "\n\nPlus ")).append(count - displayed).append(t(" 条警告", " warnings"))
    }
    AlertDialog.Builder(context).setTitle(t("部署警告 · $count 条", "Deployment warnings · $count"))
        .setMessage(message).setPositiveButton(t("知道了", "OK"), null).show()
}

class ImeSelfTestActivity : LocalizedActivity() {
    private fun t(zh: String, en: String) = UiLanguage.text(this, zh, en)
    override fun onCreate(savedInstanceState: Bundle?) {
        UiStyle.applyActivityTheme(this)
        super.onCreate(savedInstanceState)
        val style = UiStyle(this)
        val body = style.detailPage(this, t("拼音与语音自检", "Pinyin and dictation self-test"))
        body.keepScreenOn = true
        style.add(body, style.label(t("内置拼音样本 ${ImeSelfTest.TOTAL_CASES} 条。语音使用录音样本，不开麦克风。", "${ImeSelfTest.TOTAL_CASES} built-in typing samples. Dictation uses recordings, never the microphone."), 15, style.muted, false), 4)
        val card = style.card(body, "")
        val result = style.label(t("准备词库", "Preparing dictionary"), 16, style.ink, false).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        style.add(card, result, 0)
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            isIndeterminate = true
        }
        style.add(card, bar, 8)
        val started = SystemClock.elapsedRealtime()
        var current = ImeSelfTest.Progress(ImeSelfTest.Phase.COPY)
        var cancelled = false
        var doneRunning = false

        fun progress(update: ImeSelfTest.Progress) {
            current = update
            val seconds = (SystemClock.elapsedRealtime() - started) / 1000
            val takingTime = if (seconds >= 10) t("\n已用时 ${seconds} 秒", "\nElapsed: ${seconds} s") else ""
            val determinate = update.total > 0
            bar.isIndeterminate = !determinate && update.phase != ImeSelfTest.Phase.REPORT
            if (determinate) bar.progress = (100 * update.completed / update.total).toInt().coerceIn(0, 100)
            result.text = when (update.phase) {
                ImeSelfTest.Phase.COPY -> {
                    val copied = if (determinate) t(" · 复制 ${bar.progress}%", " · Copying ${bar.progress}%") else ""
                    t("准备词库$copied$takingTime", "Preparing the dictionary$copied$takingTime")
                }
                ImeSelfTest.Phase.DEPLOY -> t("准备词库 · 编译自检方案$takingTime", "Compiling self-test schemes$takingTime")
                ImeSelfTest.Phase.REPLAY -> t("回放 ${update.completed}/${update.total}", "Replaying ${update.completed}/${update.total}")
                ImeSelfTest.Phase.AUDIO -> t("离线语音回放 ${update.completed}/${update.total}", "Offline audio replay ${update.completed}/${update.total}")
                ImeSelfTest.Phase.REPORT -> t("生成报告", "Generating report")
            }
        }

        val done = style.button(t("取消自检", "Cancel self-test"), false) {}
        style.add(body, done, 12)
        val timer = lifecycleScope.launch {
            while (isActive) {
                delay(1_000)
                if (current.phase in setOf(ImeSelfTest.Phase.COPY, ImeSelfTest.Phase.DEPLOY)) progress(current)
            }
        }
        val job = lifecycleScope.launch {
            try {
                val profile = ImeSelfTest.Profile(
                    InputOptions.SentenceModel.stored(intent.getStringExtra("grammar_mode")),
                    intent.getBooleanExtra("config_stale", false),
                )
                val output = ImeSelfTest.run(this@ImeSelfTestActivity, profile) { update ->
                    progress(update)
                    if (update.phase == ImeSelfTest.Phase.REPORT) {
                        bar.progress = bar.max
                        done.isEnabled = false
                    }
                }
                result.text = replaySummary(this@ImeSelfTestActivity, output.report) + "\n" +
                    t("详细结果已保存在本应用内", "Details saved privately in this app")
                val suites = listOf(
                    t("新版独立样本", "New holdout samples") to output.report.getJSONObject("holdout_v2"),
                    t("原版独立样本", "Original holdout samples") to output.report.getJSONObject("holdout"),
                    t("整句中英混输", "Mixed-language sentences") to output.report.getJSONObject("inline_mixed"),
                    t("固定回归样本", "Fixed regression samples") to output.report,
                )
                val missedSuites = suites.filter { (_, suite) -> suite.getJSONArray("failures").length() > 0 }
                if (SelfTestOverview.parse(output.report.toString())?.phrases?.isNotEmpty() == true) {
                    style.add(body, style.button(t("挑选短语添加", "Choose phrases to add"), false) {
                        setResult(RESULT_OK)
                        finish()
                    }, 8)
                }
                if (missedSuites.isNotEmpty()) {
                    val details = style.card(body, t("候选详情", "Candidate details"))
                    for ((name, suite) in missedSuites) {
                        val misses = suite.getJSONArray("failures")
                        style.add(details, style.label(name, 16, style.ink, true), 14)
                        for (i in 0 until misses.length()) {
                            val item = misses.getJSONObject(i)
                            val rank = if (item.isNull("rank")) t("前 50 个候选未出现", "Outside the top 50 candidates") else t("排第 ${item.getInt("rank")} 位", "Ranked ${item.getInt("rank")}")
                            style.add(details, style.label("${item.getString("expect")} · $rank", 15, style.ink, true), 12)
                            style.add(details, style.label(t("首选 ${item.getString("got").ifEmpty { "空" }}", "First candidate: ${item.getString("got").ifEmpty { "empty" }}"), 14, style.muted, false), 3)
                        }
                    }
                }
            } catch (cancel: CancellationException) {
                if (cancelled) result.text = t("已取消，未保存报告。", "Canceled before saving the report.")
                throw cancel
            } catch (failure: ImeSelfTest.ReplayFailure) {
                result.text = failure.description
            } catch (_: IOException) {
                result.text = t("自检文件读写失败。请检查剩余存储空间。", "Could not access self-test files. Check available storage.")
            } catch (_: Exception) {
                result.text = t("自检意外中断。请返回后重试。", "The self-test stopped unexpectedly. Go back and try again.")
            } catch (_: LinkageError) {
                result.text = t("无法加载自检引擎，请更新同一签名的安装包。", "Could not load the self-test engine. Update with an APK signed with the same key.")
            } finally {
                doneRunning = true
                timer.cancel()
                bar.visibility = View.GONE
                body.keepScreenOn = false
                done.text = t("返回诊断", "Back to diagnostics")
                done.isEnabled = true
            }
        }

        fun leave() {
            when {
                doneRunning || cancelled -> finish()
                current.phase == ImeSelfTest.Phase.REPORT -> Unit
                else -> {
                    cancelled = true
                    timer.cancel()
                    job.cancel()
                    result.text = t("已取消。临时词库正在清理。", "Canceled. Cleaning up temporary dictionaries.")
                    bar.visibility = View.GONE
                    body.keepScreenOn = false
                    done.text = t("返回诊断", "Back to diagnostics")
                }
            }
        }
        done.setOnClickListener { leave() }
        onBackPressedDispatcher.addCallback(this) { leave() }
    }
}

private fun replaySummary(context: android.content.Context, report: JSONObject): String {
    fun t(zh: String, en: String) = UiLanguage.text(context, zh, en)
    val percent = (report.getDouble("first_candidate_hit") * 100).roundToInt()
    val latency = if (report.has("p50_ms")) {
        val p50 = report.getDouble("p50_ms").roundToInt()
        val p90 = report.getDouble("p90_ms").roundToInt()
        val deviation = report.getDouble("stddev_ms").roundToInt()
        t("引擎回放 P50 $p50 ms · P90 $p90 ms · 标准差 $deviation ms", "Engine replay P50 $p50 ms · P90 $p90 ms · Std dev $deviation ms")
    } else {
        t("旧版引擎回放 P90 ${report.getDouble("p90_ms").roundToInt()} ms", "Previous engine replay P90 ${report.getDouble("p90_ms").roundToInt()} ms")
    }
    return buildString {
        for ((key, title) in listOf(
            "holdout_v2" to t("新版独立样本", "New holdout"),
            "holdout" to t("原版独立样本", "Original holdout"),
            "inline_mixed" to t("整句中英混输", "Mixed-language sentences"),
        )) {
            val suite = report.optJSONObject(key) ?: continue
            val accuracy = (suite.getDouble("first_candidate_hit") * 100).roundToInt()
            val cases = suite.getInt("cases")
            val hits = suite.getInt("first_candidate_count")
            val page = suite.getInt("top_seven_count")
            append(t("$title $hits/$cases 首选 · $accuracy% · $page/$cases 进前七\n", "$title $hits/$cases top picks · $accuracy% · $page/$cases in top 7\n"))
        }
        append(t("固定回归 ${report.getInt("first_candidate_count")}/${report.getInt("cases")} 首选 · $percent%\n", "Fixed regression ${report.getInt("first_candidate_count")}/${report.getInt("cases")} top picks · $percent%\n"))
        if (report.has("p95_ms")) {
            val p95 = report.getDouble("p95_ms").roundToInt()
            val firstKey = String.format(Locale.ROOT, "%.2f", report.getDouble("first_key_p95_ms"))
            append(t("整段 P95 $p95 ms · 首键引擎 P95 $firstKey ms\n", "Full replay P95 $p95 ms · First key P95 $firstKey ms\n"))
            append(if (report.optBoolean("grammar_enabled")) t("自检万象组句已启用\n", "Wanxiang sentence model on\n") else t("自检万象组句未启用\n", "Wanxiang sentence model off\n"))
            if (report.optBoolean("config_stale")) append(t("有待部署的配置，本次沿用已部署的语法设置。\n", "The test used the currently deployed grammar settings.\n"))
        }
        report.optJSONObject("voice")?.let {
            val pass = it.getInt("text_pass")
            val total = it.getInt("text_total")
            val facts = it.getInt("facts_pass")
            val factsTotal = it.getInt("facts_total")
            append(t("听写整理 $pass/$total · 文本事实校验 $facts/$factsTotal\n", "Dictation formatting $pass/$total · Text fact checks $facts/$factsTotal\n"))
            val audio = it.optJSONObject("audio")
            when (audio?.optString("status")) {
                "complete" -> {
                    val count = audio.getInt("human_recordings")
                    val score = audio.getJSONObject("scores").getJSONObject("all")
                    val units = score.getInt("reference_tokens")
                    val error = String.format(Locale.getDefault(), "%.1f", score.getInt("asr_edits") * 100.0 / units)
                    val name = VoiceOptions.recognizerName(audio.optString("recognizer"))
                    append(t("$name · 真人录音 $count 条 · 识别错误率 $error%\n", "$name · $count human recordings · $error% recognition error\n"))
                }
                "pack_missing" -> append(t("安装语音增强包后可回放真人录音。\n", "Install the dictation pack to replay human recordings.\n"))
                "error" -> append(t("录音回放中断。可检查语音包后重试。\n", "Audio replay stopped. Check the dictation pack and try again.\n"))
            }
            val comparison = audio?.optJSONObject("mixed_comparison")
            if (comparison?.optString("status") == "complete") {
                val baseline = audio.optJSONObject("scores")?.optJSONObject("auto")
                val enhanced = comparison.getJSONObject("scores").getJSONObject("auto")
                val heard = enhanced.getInt("asr_edits")
                val units = enhanced.getInt("reference_tokens")
                if (baseline != null) {
                    val original = baseline.getInt("asr_edits")
                    append(t("中英混说编辑错误 · 标准 $original/$units · 增强 $heard/$units\n",
                        "Mixed dictation edits · Standard $original/$units · Enhanced $heard/$units\n"))
                } else {
                    append(t("中英混说增强编辑错误 $heard/$units\n", "Enhanced mixed dictation edits $heard/$units\n"))
                }
            } else if (comparison != null) {
                append(t("中英混说增强回放中断。\n", "Enhanced dictation replay stopped.\n"))
            }
        }
        append(latency).append('\n').append(report.getString("build"))
    }
}

private fun eventSummary(context: android.content.Context, totals: SessionMetrics.Summary): String {
    fun t(zh: String, en: String) = UiLanguage.text(context, zh, en)
    fun format(ms: SessionMetrics.Timing) = t("${ms.p90Ms} 毫秒内（共 ${ms.count} 次）", "within ${ms.p90Ms} ms (${ms.count} samples)")
    return buildString {
        append(t("本次试打", "This session"))
        if (totals.ranked > 0) append(t("\n首选 ${totals.first}/${totals.ranked} 次", "\nTop picks ${totals.first}/${totals.ranked}"))
        append(t("\n输入 ${totals.characters} 字 · 退格 ${totals.backspaces} 次 · 翻页 ${totals.pages} 次",
            "\n${totals.characters} characters · ${totals.backspaces} backspaces · ${totals.pages} page turns"))
        totals.insert?.let { append(t("\n九成选词在${format(it)}上屏", "\n90% of selections inserted ${format(it)}")) }
        totals.show?.let { append(t("\n九成键盘在${format(it)}显示", "\n90% of keyboard views ready ${format(it)}")) }
        totals.preDraw?.let { append(t("\n九成键盘在${format(it)}准备绘制", "\n90% ready to draw ${format(it)}")) }
        totals.voice?.let { append(t("\n九成听写在${format(it)}完成（含说话时间）", "\n90% of dictations finished ${format(it)} including speaking time")) }
    }
}
