package com.osfans.trime.unified

import android.app.AlertDialog
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.osfans.trime.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import local.rime.ui.UiStyle
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.DateFormat
import java.util.Date
import kotlin.math.ceil
import kotlin.math.roundToInt

class DiagnosticsActivity : ComponentActivity() {
    private lateinit var style: UiStyle
    private lateinit var status: TextView
    private lateinit var health: TextView
    private lateinit var exportStatus: TextView
    private lateinit var metrics: TextView
    private lateinit var captureSwitch: Switch
    private lateinit var textSwitch: Switch
    private var refreshingSwitches = false

    private val exportDocument = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            exportStatus.text = "正在准备诊断文件…"
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val report = diagnosticExport(DiagnosticFiles(this@DiagnosticsActivity))
                    val output = checkNotNull(contentResolver.openOutputStream(uri, "wt"))
                    output.use { it.write(report.toString(2).toByteArray(Charsets.UTF_8)) }
                }.isSuccess
            }
            exportStatus.text = if (ok) "已保存诊断文件" else "保存失败，请重新选择存储位置"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        style = UiStyle(this)
        val body = style.activityPage(this)
        body.isFocusableInTouchMode = true
        body.requestFocus()
        style.add(body, style.label("诊断与自检", 26, style.ink, true), 0)

        val replay = style.card(body, "回放 30 句")
        metrics = note(replay, "正在读取结果…")
        button(replay, "跑一次自检", primary = true) { startActivity(Intent(this, ImeSelfTestActivity::class.java)) }

        val live = style.card(body, "键盘记录")
        captureSwitch = toggle(live, "记录本机输入指标") { checked ->
            ImeDiagnostics.configure(enabled = checked)
            textSwitch.isEnabled = checked
            refresh()
        }
        textSwitch = toggle(live, "记录试打文本") { checked ->
            ImeDiagnostics.configure(enabled = ImeDiagnostics.enabled, text = checked)
            refresh()
        }
        val directory = if (Build.VERSION.SDK_INT >= 29) "下载 / DSH-Go / ime-selftest" else "应用存储"
        note(live, "记录保存到$directory，保留最近 7 天。密码框会自动跳过。开启文本记录后，下方试打的拼音、候选和上屏内容也会写入。")
        style.add(live, practiceField(secret = false), 9)
        style.add(live, practiceField(secret = true), 8)
        status = note(live, "")
        updateSwitches()

        val details = style.card(body, "部署与导出")
        health = note(details, "")
        note(details, "诊断文件包含设备型号、自检报告和最近 200 条脱敏事件。")
        button(details, "导出诊断文件") { export() }
        button(details, "清空自检数据") { confirmClear() }
        exportStatus = note(details, "").apply {
            accessibilityLiveRegion = android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        button(body, "返回设置") { finish() }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun practiceField(secret: Boolean): EditText = object : EditText(this) {
        override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? =
            super.onCreateInputConnection(outAttrs).also { if (!secret) ImeDiagnostics.markPractice(outAttrs) }
    }.apply {
        id = if (secret) 0x20000012 else 0x20000011
        isSaveEnabled = false
        hint = if (secret) "密码框（仅填测试值）" else "点这里试打"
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
            if (deploy == null) append("等待一次手动部署") else {
                append(if (deploy.optBoolean("ok")) "上次部署成功" else "上次部署失败")
                append(" · ").append(time.format(Date(deploy.optLong("ts")))).append('\n')
                append(deploy.optLong("elapsed_ms")).append(" ms · ")
                append(if (deploy.has("warnings")) "${deploy.getInt("warnings")} 条警告" else "警告数不可读取")
            }
            if (crash > 0) append("\n上次记录的异常退出 · ").append(time.format(Date(crash)))
        }
        status.text = when {
            ImeDiagnostics.storageError -> "写入失败。检查存储后，重新打开记录开关。"
            ImeDiagnostics.droppedEvents > 0 -> "待写队列已满，跳过了 ${ImeDiagnostics.droppedEvents} 条事件。"
            ImeDiagnostics.enabled -> "记录已开启"
            else -> "记录已关闭"
        }
        lifecycleScope.launch {
            val summary = withContext(Dispatchers.IO) {
                runCatching {
                    val files = DiagnosticFiles(this@DiagnosticsActivity)
                    files.prune(System.currentTimeMillis())
                    val replay = files.latestReport()
                    val events = files.recentRedactedEvents(200)
                    if (replay == null && events.isEmpty()) "首次运行会准备独立词库。"
                    else listOfNotNull(replay?.let(::replaySummary), eventSummary(events)).joinToString("\n\n")
                }.getOrDefault("无法读取上次结果")
            }
            metrics.text = summary
        }
    }

    private fun confirmClear() {
        AlertDialog.Builder(this).setTitle("清空自检数据？")
            .setMessage("会删除本应用保存的事件、报告和异常标记，并关闭记录。")
            .setNegativeButton("取消", null)
            .setPositiveButton("清空") { _, _ ->
                ImeDiagnostics.clear { ok ->
                    runOnUiThread {
                        updateSwitches()
                        refresh()
                        exportStatus.text = if (ok) "自检数据已清空" else "部分文件未能清空，请重试"
                    }
                }
            }.show()
    }

    private fun export() {
        if (Build.VERSION.SDK_INT < 29) {
            exportDocument.launch("随身输入-诊断.json")
            return
        }
        lifecycleScope.launch {
            exportStatus.text = "正在准备诊断文件…"
            val name = withContext(Dispatchers.IO) {
                runCatching {
                    val files = DiagnosticFiles(this@DiagnosticsActivity)
                    files.saveExport(System.currentTimeMillis(), diagnosticExport(files))
                }.getOrNull()
            }
            exportStatus.text = if (name == null) "保存失败，请检查可用存储空间" else "已保存 $name"
        }
    }

    private fun diagnosticExport(files: DiagnosticFiles): JSONObject {
        files.prune(System.currentTimeMillis())
        val device = JSONObject().put("model", Build.MODEL).put("manufacturer", Build.MANUFACTURER)
            .put("android_sdk", Build.VERSION.SDK_INT).put("abi", Build.SUPPORTED_ABIS.firstOrNull())
        return JSONObject().put("v", 1).put("device", device).put("build", BuildConfig.VERSION_NAME)
            .put("replay", files.latestReport() ?: JSONObject.NULL)
            .put("deploy", ImeDiagnostics.latestDeploy() ?: JSONObject.NULL)
            .put("events", JSONArray(files.recentRedactedEvents(200)))
    }

    private fun updateSwitches() {
        refreshingSwitches = true
        captureSwitch.isChecked = ImeDiagnostics.enabled
        textSwitch.isEnabled = ImeDiagnostics.enabled
        textSwitch.isChecked = ImeDiagnostics.recordsText
        refreshingSwitches = false
    }

    private fun toggle(parent: LinearLayout, label: String, update: (Boolean) -> Unit) = Switch(this).apply {
        text = label
        setTextColor(style.ink)
        minHeight = style.dp(48)
        setOnCheckedChangeListener { _, checked -> if (!refreshingSwitches) update(checked) }
        style.add(parent, this, 4)
    }

    private fun note(parent: LinearLayout, line: String) = style.label(line, 14, style.muted, false)
        .also { style.add(parent, it, 7) }

    private fun button(parent: LinearLayout, label: String, primary: Boolean = false, onClick: () -> Unit) =
        style.add(parent, style.button(label, primary, onClick), 7)
}

class ImeSelfTestActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val style = UiStyle(this)
        val body = style.activityPage(this)
        style.add(body, style.label("30 句自检", 26, style.ink, true), 0)
        val card = style.card(body, "")
        val result = style.label("正在准备独立词库并回放拼音…", 16, style.ink, false)
        style.add(card, result, 0)
        val done = style.button("返回诊断", false) { finish() }
        style.add(body, done, 12)
        lifecycleScope.launch {
            try {
                val output = ImeSelfTest.run(this@ImeSelfTestActivity)
                result.text = "${replaySummary(output.report)}\n已保存 ${output.name}"
                val misses = output.report.getJSONArray("failures")
                for (i in 0 until misses.length()) {
                    val item = misses.getJSONObject(i)
                    val rank = if (item.isNull("rank")) "前 50 个候选未出现" else "排第 ${item.getInt("rank")} 位"
                    style.add(card, style.label("${item.getString("expect")} · $rank", 15, style.ink, true), 12)
                    style.add(card, style.label("首选 ${item.getString("got").ifEmpty { "空" }}", 14, style.muted, false), 3)
                }
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (failure: ImeSelfTest.ReplayFailure) {
                result.text = failure.description
            } catch (_: IOException) {
                result.text = "自检文件读写失败。请检查剩余存储空间。"
            } catch (_: Exception) {
                result.text = "自检意外中断。请返回后重试。"
            } catch (_: LinkageError) {
                result.text = "无法加载自检引擎，请更新同一签名的安装包。"
            }
        }
    }
}

private fun replaySummary(report: JSONObject): String {
    val percent = (report.getDouble("first_candidate_hit") * 100).roundToInt()
    return "${report.getInt("first_candidate_count")}/${report.getInt("cases")} 句首选命中 · $percent%\n" +
        "引擎回放 P90 ${report.getDouble("p90_ms").roundToInt()} ms · ${report.getString("build")}"
}

private fun eventSummary(events: List<JSONObject>): String? {
    if (events.isEmpty()) return null
    val commits = events.filter { it.optString("ev") == "commit" }
    val chars = commits.sumOf { it.optInt("chars") }
    val backspaces = events.count { it.optString("key_kind") == "backspace" }
    val pages = events.count { it.optString("ev") == "page" }
    val latency = commits.filter { it.optString("via") in setOf("candidate", "space") }
    val shows = events.filter { it.optString("ev") == "ime_show" }
    fun p90(samples: List<JSONObject>): String {
        val times = samples.filter { it.has("latency_ms") }.map { it.getLong("latency_ms") }.sorted()
        return if (times.isEmpty()) "待测" else "${times[ceil(times.size * 0.9).toInt() - 1]} ms"
    }
    return buildString {
        append("最近 ${events.size} 条事件\n")
        if (commits.isNotEmpty()) append("首选 ${commits.count { it.optInt("index", -1) == 0 }}/${commits.size} 次 · 翻页 $pages 次\n")
        if (chars > 0) append("退格 $backspaces 次 / 上屏 $chars 字\n")
        append("上屏 P90 ${p90(latency)} · 首帧 P90 ${p90(shows)}")
    }
}
