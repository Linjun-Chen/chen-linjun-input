// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.util.AtomicFile
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.osfans.trime.core.data.UserDataManager
import com.osfans.trime.daemon.RimeDaemon
import com.osfans.trime.daemon.RimeSession
import com.osfans.trime.data.userdict.UserDictManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.TimeUnit
import org.json.JSONArray
import org.json.JSONObject

internal suspend fun RimeSession.awaitKeyboardProfile() = withTimeoutOrNull(300_000) {
    // Trime's dispatcher can accept jobs while librime is still deploying the initial schemas.
    while (!runOnReady { !isEmpty() && enabledSchemata().isNotEmpty() }) delay(350)
    true
} == true

/** The QA application can manage its own dictionary without ever binding a live exchange. */
internal object ExchangeAccess {
    fun enabled(packageName: String) = packageName == "local.rime.unified"
    fun localOnly(area: SyncPanels.Area?) = area == SyncPanels.Area.DICTIONARY ||
        area == SyncPanels.Area.BACKUP || area == SyncPanels.Area.HISTORY
}

object LearningSync {
    private fun requireExchange(context: Context) {
        ensure(ExchangeAccess.enabled(context.packageName), "此测试版已隔离电脑和云端同步。")
    }

    private const val WORK = "unified-drive-learning"
    private const val USB_WORK = "unified-usb-learning"
    private const val USB_TREE = "usb_tree"
    private const val USB_NAME = "usb_name"
    private const val SEED = "android-setup-empty"
    private const val LIMIT = 24 * 1024 * 1024
    private const val HEADER = "RIME-SNAPSHOT-SHA256 "
    private val envelopeSize = HEADER.length + 65
    private const val READ = Intent.FLAG_GRANT_READ_URI_PERMISSION
    private const val WRITE = Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    private val identity = Regex("[A-Za-z0-9_-]{1,80}")
    private val installedId = Regex("""(?m)^installation_id:\s*["']?([A-Za-z0-9_-]{1,80})["']?\s*$""")
    private val lock = Mutex()

    internal enum class Dictionary(val database: String, val inbound: String) {
        CHINESE("rime_ice", "电脑-中文.rimesnap"), ENGLISH("personal_english", "电脑-英文.rimesnap");

        val outbound get() = "$database.userdb.txt"
        val title get() = if (this == CHINESE) "中文" else "英文"
        fun label(context: Context) = if (this == CHINESE) UiLanguage.text(context, "中文", "Chinese")
            else UiLanguage.text(context, "英文", "English")

        fun empty(owner: String = SEED) = ("# Rime user dictionary\n#@/db_name\t$database\n#@/db_type\tuserdb\n" +
            "#@/tick\t0\n#@/user_id\t$owner\n").encodeToByteArray()
    }

    internal data class UserWord(val text: String, val code: String, val count: Int) {
        val key get() = "$code\t$text"
    }

    private data class Snapshot(val bytes: ByteArray, val owner: String, val tick: Long) {
        val records by lazy { readRows(this) }
    }
    private data class PairOfFiles(val inbound: Uri, val outbound: Uri?)
    internal enum class Strategy(val title: String, private val english: String) {
        MAXIMUM("取大", "Rime maximum"), COUNT("按输入次数", "Selection count"), RECENT("按快照时间", "Snapshot time");

        fun label(context: Context) = UiLanguage.text(context, title, english)
    }
    private data class Row(val line: String, val count: Int)
    private data class Counts(val added: Int, val conflicts: Int, val skipped: Int, val retained: Int) {
        operator fun plus(other: Counts) = Counts(
            added + other.added, conflicts + other.conflicts, skipped + other.skipped, retained + other.retained,
        )
        fun json() = JSONObject().put("added", added).put("conflicts", conflicts).put("skipped", skipped).put("native_retained", retained)
    }

    fun connected(context: Context) = ExchangeAccess.enabled(context.packageName) && prefs(context).contains("drive_owner")

    fun lastResult(context: Context) = prefs(context).getString("last_result", "").orEmpty()

    internal fun strategy(context: Context): Strategy =
        Strategy.entries.firstOrNull { it.name == prefs(context).getString("strategy", "") } ?: Strategy.RECENT

    internal fun setStrategy(context: Context, strategy: Strategy) {
        prefs(context).edit().putString("strategy", strategy.name).apply()
    }

    internal fun recentResults(context: Context): JSONArray = runCatching {
        JSONArray(prefs(context).getString("records", "[]"))
    }.getOrElse { JSONArray() }

    private fun recordExchange(context: Context, value: JSONObject) {
        val previous = recentResults(context)
        val next = JSONArray().put(value.put("recorded_at", System.currentTimeMillis()))
        for (index in 0 until minOf(previous.length(), 9)) next.put(previous.getJSONObject(index))
        prefs(context).edit().putString("records", next.toString()).apply()
    }

    fun usbAutomatic(context: Context) = prefs(context).getBoolean("usb_automatic", true)

    fun setUsbAutomatic(context: Context, active: Boolean) {
        prefs(context).edit().putBoolean("usb_automatic", active).apply()
        scheduleUsb(context)
    }

    private fun scheduleUsb(context: Context) {
        val work = WorkManager.getInstance(context)
        if (!ExchangeAccess.enabled(context.packageName)) {
            work.cancelUniqueWork(WORK)
            work.cancelUniqueWork(USB_WORK)
            return
        }
        if (usbAutomatic(context) && usbFolderName(context) != null) {
            work.enqueueUniquePeriodicWork(USB_WORK, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<LearningWorker>(15, TimeUnit.MINUTES)
                    .setInputData(androidx.work.workDataOf("usb" to true))
                    .setInitialDelay(15, TimeUnit.MINUTES).build())
        } else {
            work.cancelUniqueWork(USB_WORK)
        }
    }

    fun refreshUsbSchedule(context: Context) { scheduleUsb(context) }

    private fun prefs(context: Context) = context.getSharedPreferences("unified_sync", Context.MODE_PRIVATE)

    private fun record(context: Context, message: String): String {
        prefs(context).edit().putString("last_result", "${DateFormat.getDateTimeInstance().format(Date())}\n$message").apply()
        return message
    }

    fun errorMessage(error: Exception) = when (error) {
        is SecurityException -> "文件授权已失效，或提供方不支持写入。请重新选择原文件。"
        is FileNotFoundException -> "读取文件失败。请检查文件、网络和 Drive 登录状态。"
        is IOException -> error.message ?: "词频交换中断，可重新尝试。"
        else -> "词频交换中断。请确认输入法已启用，再试一次。"
    }

    private fun ensure(ok: Boolean, message: String) { if (!ok) throw IOException(message) }

    suspend fun connectDrive(context: Context, selected: List<Uri>) = serialized {
        requireExchange(context)
        ensure(!PrivacyControls.enabled, "隐私模式已暂停词频同步。")
        ensure(!connected(context), "请先断开原有 Drive 连接。")
        val resolver = context.contentResolver
        ensure(selected.size == 4 && selected.toSet().size == 4, "请同时选择同一交换目录中的四份文件。")
        val named = selected.associateBy { uri ->
            val provider = uri.authority?.let { context.packageManager.resolveContentProvider(it, 0) }
            ensure(provider?.packageName == "com.google.android.apps.docs", "请在系统选择器中打开 Google Drive 后选择原文件。")
            displayName(resolver, uri)
        }
        val incoming = Dictionary.entries.associateWith { dictionary ->
            val uri = named[dictionary.inbound] ?: throw IOException("缺少 ${dictionary.inbound}。")
            parse(read(resolver, uri, LIMIT + envelopeSize), dictionary, envelope = true)
        }
        val owner = desktopOwner(incoming)
        val own = localOwner()
        ensure(owner != own, "电脑快照的身份与手机相同。")
        Dictionary.entries.forEach { dictionary ->
            val out = named[dictionary.outbound] ?: throw IOException("缺少 ${dictionary.outbound}。")
            val target = parse(read(resolver, out), dictionary)
            ensure(target.owner == SEED || target.owner == own, "该 Drive 交换目录已分配给另一台手机。")
        }

        val grants = mutableListOf<Pair<Uri, Int>>()
        val work = WorkManager.getInstance(context)
        try {
            val editor = prefs(context).edit().putString("drive_owner", owner)
            for (dictionary in Dictionary.entries) {
                val input = named.getValue(dictionary.inbound)
                val output = named.getValue(dictionary.outbound)
                resolver.takePersistableUriPermission(input, READ)
                grants += input to READ
                resolver.takePersistableUriPermission(output, READ or WRITE)
                grants += output to (READ or WRITE)
                editor.putString(dictionary.inbound, input.toString()).putString(dictionary.outbound, output.toString())
            }
            val request = PeriodicWorkRequestBuilder<LearningWorker>(1, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setInitialDelay(1, TimeUnit.HOURS)
                .build()
            work.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
                .result.get(15, TimeUnit.SECONDS)
            ensure(editor.commit(), "无法保存 Drive 文件授权。")
        } catch (error: Exception) {
            work.cancelUniqueWork(WORK)
            grants.forEach { (uri, flags) -> runCatching { resolver.releasePersistableUriPermission(uri, flags) } }
            throw error
        }
        Unit
    }

    suspend fun disconnectDrive(context: Context): String = serialized {
        WorkManager.getInstance(context).cancelUniqueWork(WORK)
        val prefs = prefs(context)
        val editor = prefs.edit().remove("drive_owner")
        for (dictionary in Dictionary.entries) {
            for ((key, flags) in listOf(dictionary.inbound to READ, dictionary.outbound to (READ or WRITE))) {
                prefs.getString(key, null)?.let { raw ->
                    runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(raw), flags) }
                }
                editor.remove(key)
            }
        }
        ensure(editor.commit(), "未能保存断开状态，请重试。")
        record(context, "Drive 已断开。")
    }

    suspend fun drive(context: Context): String = serialized {
        requireExchange(context)
        ensure(!PrivacyControls.enabled, "隐私模式已暂停词频同步。")
        val saved = prefs(context)
        val owner = saved.getString("drive_owner", null) ?: throw IOException("请先连接 Drive。")
        val files = Dictionary.entries.associateWith {
            PairOfFiles(Uri.parse(checkNotNull(saved.getString(it.inbound, null))),
                Uri.parse(checkNotNull(saved.getString(it.outbound, null))))
        }
        exchange(context, files, owner, null)
    }

    private fun savedUsbTree(context: Context) = prefs(context).getString(USB_TREE, null)?.let(Uri::parse)

    private fun hasUsbGrant(resolver: ContentResolver, tree: Uri) = resolver.persistedUriPermissions.any {
        it.uri == tree && it.isReadPermission && it.isWritePermission
    }

    fun usbFolderName(context: Context): String? {
        if (!ExchangeAccess.enabled(context.packageName)) return null
        val tree = savedUsbTree(context) ?: return null
        if (!hasUsbGrant(context.contentResolver, tree)) return null
        return prefs(context).getString(USB_NAME, "已选文件夹")
    }

    suspend fun usb(context: Context, chosenTree: Uri? = null): String = serialized {
        requireExchange(context)
        ensure(!PrivacyControls.enabled, "隐私模式已暂停词频同步。")
        val resolver = context.contentResolver
        val tree = chosenTree ?: savedUsbTree(context) ?: throw IOException("请先选择交换文件夹。")
        ensure(chosenTree != null || hasUsbGrant(resolver, tree), "交换文件夹授权已失效，请重新选择。")
        val root = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val children = children(resolver, root)
        val files = Dictionary.entries.associateWith {
            PairOfFiles(children[it.inbound] ?: throw IOException("目录缺少 ${it.inbound}。"), children[it.outbound])
        }
        val result = exchange(context, files, null, root)
        if (chosenTree == null || rememberUsbFolder(context, tree, root)) {
            if (chosenTree != null) scheduleUsb(context)
            result
        } else record(context, "$result 如需再次使用这个目录，请重新选择文件夹。")
    }

    private fun rememberUsbFolder(context: Context, tree: Uri, root: Uri): Boolean {
        val resolver = context.contentResolver
        val previous = savedUsbTree(context)
        val hadGrant = hasUsbGrant(resolver, tree)
        try {
            resolver.takePersistableUriPermission(tree, READ or WRITE)
        } catch (_: SecurityException) {
            return false
        }
        val label = runCatching { displayName(resolver, root) }.getOrDefault("已选文件夹")
        val preferences = prefs(context)
        val previousName = preferences.getString(USB_NAME, null)
        if (!preferences.edit().putString(USB_TREE, tree.toString()).putString(USB_NAME, label).commit()) {
            preferences.edit().putString(USB_TREE, previous?.toString()).putString(USB_NAME, previousName).apply()
            if (!hadGrant) runCatching { resolver.releasePersistableUriPermission(tree, READ or WRITE) }
            return false
        }
        if (previous != null && previous != tree) {
            runCatching { resolver.releasePersistableUriPermission(previous, READ or WRITE) }
        }
        return true
    }

    private suspend fun <T> serialized(block: suspend () -> T): T = withContext(Dispatchers.IO) { lock.withLock { block() } }

    private suspend fun <T> withSession(name: String, block: suspend (RimeSession) -> T): T {
        val session = RimeDaemon.createSession(name)
        try {
            ensure(session.awaitKeyboardProfile(), "键盘词库尚未准备好。请稍后重试。")
            return block(session)
        } finally {
            RimeDaemon.destroySession(name)
        }
    }

    private suspend fun takeNativeSnapshots(session: RimeSession, own: String): Map<Dictionary, Snapshot> {
        val present = session.runOnReady {
            withIdleUserDictionaries {
                val existing = UserDictManager.getUserDictList().toSet()
                Dictionary.entries.filter { it.database in existing }.onEach { dict ->
                    ensure(UserDictManager.backupUserDict(dict.database), "无法获取${dict.title}词频快照。请先收起键盘。")
                }
            }
        }.toSet()
        return Dictionary.entries.associateWith { dict ->
            if (dict in present) readNativeSnapshot(dict, own) else parse(dict.empty(own), dict)
        }
    }

    private fun readNativeSnapshot(dictionary: Dictionary, owner: String): Snapshot {
        val file = UserDataManager.userDataDir.resolve("sync").resolve(owner).resolve(dictionary.outbound)
        return parse(read(file.inputStream()), dictionary, native = true).also {
            ensure(it.owner == owner, "本地词频设备身份异常。")
        }
    }

    private fun captureDictionary(dictionary: Dictionary, owner: String): Snapshot {
        if (dictionary.database !in UserDictManager.getUserDictList()) return parse(dictionary.empty(owner), dictionary)
        ensure(UserDictManager.backupUserDict(dictionary.database), "无法读取${dictionary.title}用户词典。")
        return readNativeSnapshot(dictionary, owner)
    }

    internal suspend fun userWords(dictionary: Dictionary): List<UserWord> = withDictionary(dictionary) { before ->
        before.records.mapNotNull { (key, row) ->
            if (row.count > 0) UserWord(key.substringAfter('\t'), key.substringBefore('\t'), row.count) else null
        }
    }

    internal suspend fun editUserWords(
        context: Context,
        dictionary: Dictionary,
        words: List<UserWord>,
        edit: (UserWord) -> Int,
    ): Int = modifyDictionary(context, dictionary) { current ->
        for (word in words) ensure(current.records[word.key]?.count == word.count,
            "有词条已变化。请刷新词典后重试。")
        words.associateWith(edit)
    }

    internal suspend fun importUserWords(context: Context, dictionary: Dictionary, uri: Uri): Int {
        val incoming = withContext(Dispatchers.IO) {
            val bytes = read(context.contentResolver, uri)
            val content = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
            val words = linkedMapOf<String, UserWord>()
            for ((index, line) in content.removePrefix("\uFEFF").lineSequence().withIndex()) {
                if (line.isBlank() || line.startsWith('#') && '\t' !in line || line.startsWith("#@/")) continue
                val fields = line.split('\t')
                val text = fields[0]
                val code = fields.getOrNull(1)?.trim().orEmpty()
                val count = if (fields.size == 2) 1 else fields.getOrNull(2)?.trim()?.toIntOrNull()
                ensure(fields.size in 2..3 && text.isNotBlank() && code.isNotEmpty() &&
                    text.none(Char::isISOControl) && code.none(Char::isISOControl) &&
                    count != null && count in 0 until Int.MAX_VALUE, "第 ${index + 1} 行格式有误，请核对词语、编码和次数。")
                if (checkNotNull(count) == 0) continue
                val word = UserWord(text, code, count)
                if (word.count > (words[word.key]?.count ?: 0)) words[word.key] = word
            }
            words.values
        }
        return modifyDictionary(context, dictionary) { current ->
            incoming.filter { it.count > (current.records[it.key]?.count ?: 0) }.associateWith { it.count }
        }
    }

    internal suspend fun exportUserWords(context: Context, dictionary: Dictionary, uri: Uri) {
        val words = userWords(dictionary)
        withContext(Dispatchers.IO) {
            val bytes = buildString {
                appendLine("# Rime user dictionary export")
                appendLine("# no comment")
                for (word in words) appendLine("${word.text}\t${word.code}\t${word.count}")
            }.encodeToByteArray()
            ensure(bytes.size <= LIMIT, "词典导出超过 24 MB，请改用词频备份。")
            val output = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("无法写入词典文件。")
            output.use { it.write(bytes) }
            ensure(read(context.contentResolver, uri).contentEquals(bytes), "词典导出回读失败。")
        }
    }

    private suspend fun <T> withDictionary(dictionary: Dictionary, action: (Snapshot) -> T): T =
        withOpenDictionary(dictionary) { owner -> action(captureDictionary(dictionary, owner)) }

    private suspend fun <T> withOpenDictionary(dictionary: Dictionary, action: (String) -> T): T = serialized {
        ensure(!PrivacyControls.enabled, "请退出隐私模式后使用用户词典。")
        withSession("unified-user-dictionary") { session ->
            val owner = localOwner() ?: throw IOException("请先完成键盘初始化。")
            // Complete the mutation and its readback even if the settings activity is closed.
            withContext(NonCancellable) {
                session.runOnReady {
                    withIdleUserDictionaries {
                        ensure(!PrivacyControls.enabled, "隐私模式已暂停${dictionary.title}用户词典。")
                        action(owner)
                    }
                }
            }
        }
    }

    private suspend fun modifyDictionary(
        context: Context,
        dictionary: Dictionary,
        plan: (Snapshot) -> Map<UserWord, Int>,
    ): Int = withOpenDictionary(dictionary) { owner ->
        val before = captureDictionary(dictionary, owner)
        val changes = plan(before)
        if (changes.isEmpty()) return@withOpenDictionary 0
        ensure(changes.values.all { it == -1 || it in 1 until Int.MAX_VALUE }, "词频已达到可调整的上限。")
        val recovery = context.filesDir.resolve("word-frequency-before-edit")
        ensure(recovery.isDirectory || recovery.mkdir(), "无法保存编辑前的词频。")
        writeAtomic(recovery.resolve(dictionary.outbound), before.bytes)
        val expected = changes.mapValues { (word, value) ->
            if (value < 0) -kotlin.math.abs(checkNotNull(before.records[word.key]).count) else value
        }
        try {
            writeUserWords(dictionary, changes, before)
            val actual = captureDictionary(dictionary, owner)
            ensure(expected.all { (word, count) -> actual.records[word.key]?.count == count },
                "词频回读与预期不一致。")
        } catch (error: Exception) {
            try {
                val actual = captureDictionary(dictionary, owner)
                val undo = changes.keys.mapNotNull { word ->
                    val old = before.records[word.key]?.count ?: 0
                    val found = actual.records[word.key]?.count ?: 0
                    if (old == found) null else word to (if (old > 0) old else -1)
                }.toMap()
                if (undo.isNotEmpty()) writeUserWords(dictionary, undo, actual)
                val restored = captureDictionary(dictionary, owner)
                ensure(changes.keys.all { word ->
                    val old = before.records[word.key]?.count ?: 0
                    val value = restored.records[word.key]?.count ?: 0
                    if (old > 0) old == value else value <= 0
                }, "部分词频未还原。")
            } catch (rollback: Exception) {
                error.addSuppressed(rollback)
                throw IOException("词频编辑中断。编辑前快照已保存在本机应用目录。", error)
            }
            throw IOException("词频编辑失败，已回读恢复原有选词记录。", error)
        }
        changes.size
    }

    private fun writeUserWords(dictionary: Dictionary, changes: Map<UserWord, Int>, before: Snapshot) {
        var expected = 0
        val tsv = buildString {
            appendLine("# no comment")
            for ((word, next) in changes) {
                // Native positive import uses max(old, new). Reset a lower count in the same
                // import stream before applying it, while librime's sessions are idle.
                if (next in 1 until (before.records[word.key]?.count ?: 0)) {
                    appendLine("${word.text}\t${word.code}\t-1")
                    expected++
                }
                appendLine("${word.text}\t${word.code}\t$next")
                expected++
            }
        }
        val imported = UserDictManager.importUserDict(tsv.byteInputStream(), dictionary.database, "unified-words.tsv")
            .getOrThrow()
        ensure(imported == expected, "词典写入条数不一致。")
    }

    private fun observeLearning(context: Context, snapshots: Map<Dictionary, Snapshot>, recordNew: Boolean) {
        if (PrivacyControls.enabled) return
        val now = System.currentTimeMillis()
        val active = snapshots.flatMap { (dictionary, snapshot) ->
            snapshot.records.mapNotNull { (key, row) ->
                if (row.count <= 0) null
                else LearnedWords.Word(dictionary, key.substringBefore('\t'), key.substringAfter('\t'), now)
            }
        }
        LearnedWords.observe(context, active, recordNew)
    }

    internal suspend fun refreshLearned(context: Context) = serialized {
        ensure(!PrivacyControls.enabled, "请退出隐私模式后查看学习记录。")
        withSession("unified-learning-review") { session ->
            val owner = localOwner() ?: throw IOException("请先完成键盘初始化。")
            observeLearning(context, takeNativeSnapshots(session, owner), recordNew = true)
        }
    }

    internal suspend fun forgetLearned(context: Context, word: LearnedWords.Word) = serialized {
        ensure(!PrivacyControls.enabled, "请退出隐私模式后编辑学习记录。")
        withSession("unified-learning-remove") { session ->
            val owner = localOwner() ?: throw IOException("请先完成键盘初始化。")
            val key = "${word.code}\t${word.text}"
            val before = takeNativeSnapshots(session, owner)
            ensure((before.getValue(word.dictionary).records[key]?.count ?: 0) > 0, "此条词频已变更。请刷新后重试。")
            val entry = "${word.text}\t${word.code}\t-1\n".byteInputStream()
            session.runOnReady {
                withIdleUserDictionaries {
                    ensure(!PrivacyControls.enabled, "隐私模式已暂停词频操作。")
                    val imported = UserDictManager.importUserDict(entry, word.dictionary.database, "forget.tsv").getOrThrow()
                    ensure(imported == 1, "删除未完成。")
                }
            }
            val after = takeNativeSnapshots(session, owner)
            ensure((after.getValue(word.dictionary).records[key]?.count ?: 0) < 0, "删除未通过词频回读。")
            observeLearning(context, after, recordNew = false)
        }
    }

    internal suspend fun backupSnapshots(): Map<Dictionary, ByteArray> = serialized {
        withSession("unified-backup-export") { session ->
            val owner = localOwner() ?: throw IOException("请先完成键盘初始化。")
            takeNativeSnapshots(session, owner).mapValues { it.value.bytes }
        }
    }

    internal fun validateBackupSnapshots(snapshots: Map<Dictionary, ByteArray>) {
        ensure(snapshots.keys == Dictionary.entries.toSet(), "备份须包含中英文词频。")
        val parsed = snapshots.mapValues { (dict, bytes) -> parse(bytes, dict) }
        desktopOwner(parsed)
    }

    internal suspend fun restoreSnapshots(context: Context, snapshots: Map<Dictionary, ByteArray>) = serialized {
        ensure(!PrivacyControls.enabled, "请退出隐私模式后恢复词频。")
        validateBackupSnapshots(snapshots)
        withSession("unified-backup-import") { session ->
            val owner = localOwner() ?: throw IOException("请先完成键盘初始化。")
            val before = takeNativeSnapshots(session, owner)
            observeLearning(context, before, recordNew = true)
            val recovery = context.filesDir.resolve("word-frequency-before-restore")
            ensure(recovery.isDirectory || recovery.mkdir(), "无法保存恢复前的词频。")
            for ((dict, snap) in before) writeAtomic(recovery.resolve(dict.outbound), snap.bytes)
            val scratch = java.nio.file.Files.createTempDirectory(context.cacheDir.toPath(), "rime-restore-").toFile()
            try {
                val stages = snapshots.mapValues { (dict, data) -> scratch.resolve(dict.outbound).also { writeAtomic(it, data) } }
                session.runOnReady {
                    withIdleUserDictionaries {
                        for ((dict, file) in stages) {
                            ensure(UserDictManager.restoreUserDict(file.path), "${dict.title}词频恢复中断。已保留恢复前的两份快照。")
                        }
                    }
                }
                ensure(session.awaitKeyboardProfile(), "恢复后键盘未就绪，请重新打开。")
                val after = takeNativeSnapshots(session, owner)
                for ((dict, data) in snapshots) verifyCounts(parse(data, dict), before.getValue(dict), after.getValue(dict))
                observeLearning(context, after, recordNew = false)
            } finally {
                scratch.deleteRecursively()
            }
        }
    }

    private suspend fun exchange(
        context: Context,
        files: Map<Dictionary, PairOfFiles>,
        expectedOwner: String?,
        usbRoot: Uri?,
    ): String {
        requireExchange(context)
        val resolver = context.contentResolver
        val incoming = files.mapValues { (dict, urls) ->
            parse(read(resolver, urls.inbound, LIMIT + envelopeSize), dict, envelope = true)
        }
        val owner = desktopOwner(incoming)
        ensure(expectedOwner == null || expectedOwner == owner, "电脑快照已换成其他设备。")
        val sessionName = "unified-learning-sync"
        val session = RimeDaemon.createSession(sessionName)
        try {
            ensure(session.awaitKeyboardProfile(),
                "键盘词库尚未准备好。请稍后重试。")
            val own = localOwner() ?: throw IOException("键盘尚未准备好。请先打开键盘试打一次。")
            ensure(own != owner, "电脑快照的身份与手机相同。")
            val sync = UserDataManager.userDataDir.resolve("sync")
            val desktop = sync.resolve(owner)
            ensure(desktop.mkdirs() || desktop.isDirectory, "未能准备本地词频目录。")
            val oldOutputs = files.mapValues { (dict, urls) ->
                urls.outbound?.let { readDestination(context, it, dict, own) }
            }
            for ((dict, next) in incoming) {
                val path = desktop.resolve(dict.outbound)
                val previous = if (path.isFile) parse(read(path.inputStream()), dict) else null
                ensure(previous == null || previous.owner == owner && previous.tick <= next.tick,
                    "电脑快照早于手机已收到的版本，请先更新电脑快照。")
            }
            val chosen = strategy(context)
            val before = takeNativeSnapshots(session, own)
            observeLearning(context, before, recordNew = true)
            val selected = incoming.mapValues { (dict, next) ->
                val urls = files.getValue(dict)
                val desktopTime = lastModified(resolver, urls.inbound)
                val phoneTime = urls.outbound?.let { lastModified(resolver, it) } ?: 0
                val local = before.getValue(dict)
                // Since userdb ticks are device counters, use file modification time only
                // when the current phone snapshot exactly matches its previous output.
                val remoteIsNewer = oldOutputs[dict]?.bytes?.contentEquals(local.bytes) == true &&
                    phoneTime > 0 && desktopTime > phoneTime
                planned(next, local, chosen, remoteIsNewer)
            }
            ensure(!PrivacyControls.enabled, "隐私模式已暂停词频同步。")
            for ((dictionary, next) in selected) {
                val path = desktop.resolve(dictionary.outbound)
                if (!path.isFile || !read(path.inputStream()).contentEquals(next.bytes)) writeAtomic(path, next.bytes)
            }
            session.runOnReady {
                withIdleUserDictionaries {
                    val existing = UserDictManager.getUserDictList().toSet()
                    for (dict in Dictionary.entries) {
                        if (dict.database !in existing) {
                            ensure(UserDictManager.restoreUserDict(desktop.resolve(dict.outbound).path),
                                "无法准备${dict.title}词频。")
                        }
                    }
                }
            }
            ensure(session.runOnReady { syncUserData() }, "Rime 未能完成词频合并，请稍后重试。")

            val exports = Dictionary.entries.associateWith { dict ->
                val path = sync.resolve(own).resolve(dict.outbound)
            val local = if (path.isFile) readNativeSnapshot(dict, own) else null
                val old = oldOutputs[dict]
                ensure(old == null || old.owner == SEED || local != null && local.tick >= old.tick,
                    "交换目录中的手机词频更新，请先恢复该设备的记录。")
                local
            }
            val counts = Dictionary.entries.associateWith { dict ->
                val local = before.getValue(dict)
                val output = exports[dict] ?: local
                verifyCounts(selected.getValue(dict), local, output)
                summarize(incoming.getValue(dict), local, selected.getValue(dict), output)
            }
            observeLearning(context, before.mapValues { (dict, local) -> exports[dict] ?: local }, recordNew = false)
            for ((dict, urls) in files) {
                val bytes = exports[dict]?.bytes ?: dict.empty()
                if (oldOutputs[dict]?.bytes?.contentEquals(bytes) == true) continue
                val target = urls.outbound ?: usbRoot?.let {
                    DocumentsContract.createDocument(resolver, it, "text/plain", dict.outbound)
                } ?: throw IOException("未能创建 ${dict.outbound}。")
                writeDestination(context, target, bytes)
            }
            val count = exports.values.count { it != null }
            val coverage = if (count == 2) "手机中英文词频均已导出并回读。"
                else "已导出 $count 种手机词频。首次选词后，其余语言会自动加入。"
            val total = counts.values.reduce(Counts::plus)
            recordExchange(context, JSONObject().put("channel", if (usbRoot == null) "Drive" else "USB")
                .put("strategy", chosen.title).put("total", total.json())
                .put("zh", counts.getValue(Dictionary.CHINESE).json())
                .put("en", counts.getValue(Dictionary.ENGLISH).json()))
            val result = "新增 ${total.added} · 冲突 ${total.conflicts}（${chosen.title}） · 跳过 ${total.skipped}"
            val retained = if (total.retained > 0) " · Rime 保留 ${total.retained} 条本机较强记录" else ""
            return record(context, "$result$retained\n$coverage" + if (usbRoot == null) "Drive 会继续上传。" else "")
        } finally {
            RimeDaemon.destroySession(sessionName)
        }
    }

    private fun lastModified(resolver: ContentResolver, uri: Uri): Long = runCatching {
        resolver.query(uri, arrayOf(DocumentsContract.Document.COLUMN_LAST_MODIFIED), null, null, null)?.use {
            if (it.moveToFirst()) it.getLong(0) else 0
        } ?: 0
    }.getOrDefault(0)

    private fun readRows(snapshot: Snapshot): Map<String, Row> = buildMap {
        val format = Regex("""c=(-?\d+) d=([0-9.+eE-]+) t=(\d+)""")
        for (line in snapshot.bytes.decodeToString().removePrefix("\uFEFF").lineSequence()) {
            if (line.isEmpty() || line.startsWith('#')) continue
            val fields = line.split('\t', limit = 3)
            val value = fields.getOrNull(2)?.let(format::matchEntire)
            val count = value?.groupValues?.get(1)?.toIntOrNull()
            val weight = value?.groupValues?.get(2)?.toDoubleOrNull()
            val tick = value?.groupValues?.get(3)?.toLongOrNull()
            ensure(!fields[0].isBlank() && !fields[1].isBlank() && count != null && count != Int.MIN_VALUE &&
                weight != null && weight.isFinite() && weight >= 0 && tick != null && tick <= snapshot.tick,
                "词频记录的编码、计数或权重无效。")
            val key = fields[0].trimEnd(' ') + '\t' + fields[1]
            ensure(put(key, Row(line, checkNotNull(count))) == null, "词频快照中存在重复记录。")
        }
    }

    private fun planned(incoming: Snapshot, local: Snapshot, strategy: Strategy, remoteIsNewer: Boolean): Snapshot {
        if (strategy == Strategy.MAXIMUM) return incoming
        val known = local.records
        val allowed = incoming.records.filter { (key, remote) ->
            val phone = known[key]
            phone == null || phone.count == remote.count || when (strategy) {
                Strategy.MAXIMUM -> true
                Strategy.COUNT -> remote.count >= 0 && (phone.count >= 0 || remote.count > kotlin.math.abs(phone.count))
                Strategy.RECENT -> remoteIsNewer
            }
        }
        val header = incoming.bytes.decodeToString().removePrefix("\uFEFF").lineSequence().takeWhile { it.startsWith('#') }
        val payload = (header + allowed.values.asSequence().map { it.line }).joinToString("\n", postfix = "\n")
        return incoming.copy(bytes = payload.encodeToByteArray())
    }

    private fun verifyCounts(incoming: Snapshot, before: Snapshot, after: Snapshot) {
        val local = before.records
        val actual = after.records
        for ((key, remote) in incoming.records) {
            val old = local[key]?.count ?: 0
            if (kotlin.math.abs(remote.count) > kotlin.math.abs(old)) {
                ensure(actual[key]?.count == remote.count, "Rime 上报合并成功，但词频回读不一致。")
            }
        }
    }

    private fun summarize(incoming: Snapshot, before: Snapshot, attempted: Snapshot, after: Snapshot): Counts {
        val old = before.records
        val sent = attempted.records
        val actual = after.records
        var added = 0
        var conflicts = 0
        var skipped = 0
        var retained = 0
        for ((key, remote) in incoming.records) {
            val phone = old[key]
            if (phone != null && phone.count != remote.count && phone.count != 0) {
                conflicts++
                if (key in sent && actual[key]?.count != remote.count) retained++
            } else if (remote.count > 0 && phone?.count != remote.count && actual[key]?.count == remote.count) added++
            else skipped++
        }
        return Counts(added, conflicts, skipped, retained)
    }

    private fun desktopOwner(incoming: Map<Dictionary, Snapshot>): String {
        val owners = incoming.values.map { it.owner }.toSet()
        ensure(owners.size == 1 && SEED !in owners, "两份电脑词频须来自同一台设备。")
        return owners.single()
    }

    private fun localOwner() = UserDataManager.userDataDir.resolve("installation.yaml").takeIf { it.isFile }
        ?.readText()?.let { installedId.find(it)?.groupValues?.get(1) }

    private fun children(resolver: ContentResolver, root: Uri): Map<String, Uri> = buildMap {
        val id = DocumentsContract.getDocumentId(root)
        val list = DocumentsContract.buildChildDocumentsUriUsingTree(root, id)
        val cursor = resolver.query(list, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_DOCUMENT_ID), null, null, null) ?: throw IOException("无法读取所选目录。")
        cursor.use {
            while (it.moveToNext()) {
                val name = it.getString(0)
                ensure(put(name, DocumentsContract.buildDocumentUriUsingTree(root, it.getString(1))) == null, "目录中存在同名文件。")
            }
        }
    }

    private fun displayName(resolver: ContentResolver, uri: Uri): String = resolver.query(uri,
        arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    } ?: throw IOException("无法读取文件名。")

    private fun read(resolver: ContentResolver, uri: Uri, limit: Int = LIMIT) =
        read(resolver.openInputStream(uri) ?: throw IOException("文件暂时不可读。"), limit)

    private fun read(input: InputStream, limit: Int = LIMIT): ByteArray = input.use {
        val buffer = java.io.ByteArrayOutputStream()
        val block = ByteArray(16 * 1024)
        while (true) {
            val count = it.read(block)
            if (count < 0) break
            ensure(buffer.size() + count <= limit, "单份词频超出 24 MB。")
            buffer.write(block, 0, count)
        }
        buffer.toByteArray()
    }

    private fun parse(raw: ByteArray, dict: Dictionary, envelope: Boolean = false, native: Boolean = false): Snapshot {
        val bytes = if (envelope) {
            val end = HEADER.length + 64
            ensure(raw.size > end && raw[end] == '\n'.code.toByte() &&
                raw.copyOfRange(0, HEADER.length).decodeToString() == HEADER, "电脑快照的校验头不完整。")
            raw.copyOfRange(end + 1, raw.size).also {
                ensure(hash(it).equals(raw.copyOfRange(HEADER.length, end).decodeToString(), true), "电脑快照未写完或校验失败。")
            }
        } else raw
        val text = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
        ensure(text.startsWith("# Rime user dictionary") && text.endsWith('\n'), "词频快照不完整。")
        val metadata = mutableMapOf<String, String>()
        var rows = 0
        for (line in text.lineSequence()) {
            if (line.startsWith("#@/")) {
                val entry = line.substring(3).split('\t', limit = 2)
                ensure(entry.size == 2 && metadata.put(entry[0], entry[1]) == null, "词频快照的头信息无效。")
            } else if (line.isNotEmpty() && !line.startsWith('#')) {
                ensure(line.count { it == '\t' } == 2, "词频记录格式无效。")
                rows++
            }
        }
        // Native TSV import can create a userdb before the first selection advances its clock.
        val initialTick = native && "tick" !in metadata
        val tick = if (initialTick) 0 else metadata["tick"]?.toLongOrNull() ?: -1
        val owner = metadata["user_id"].orEmpty()
        ensure(metadata["db_name"] == dict.database && metadata["db_type"] == "userdb" &&
            identity.matches(owner) && tick >= 0 && (owner != SEED || tick == 0L && rows == 0), "词频快照的语言、设备或版本无效。")
        val canonical = if (initialTick) text.replaceFirst("\n", "\n#@/tick\t0\n").encodeToByteArray() else bytes
        return Snapshot(canonical, owner, tick).also { it.records }
    }

    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it.toInt() and 255) }

    private fun writeAtomic(file: File, bytes: ByteArray) {
        val atomic = AtomicFile(file)
        val output = atomic.startWrite()
        try {
            output.write(bytes)
            atomic.finishWrite(output)
        } catch (error: Exception) {
            atomic.failWrite(output)
            throw error
        }
        ensure(file.readBytes().contentEquals(bytes), "本地词频回读校验失败。")
    }

    private fun pending(context: Context, uri: Uri): File = context.filesDir.resolve("sync-pending-${hash(uri.toString().encodeToByteArray())}")

    private fun readDestination(context: Context, uri: Uri, dict: Dictionary, own: String): Snapshot? {
        val raw = read(context.contentResolver, uri)
        val current = try {
            parse(raw, dict)
        } catch (error: IOException) {
            val file = pending(context, uri)
            if (!file.exists()) throw error
            val partial = parse(read(file.inputStream()), dict)
            if (partial.owner !in listOf(own, SEED) || raw.size >= partial.bytes.size ||
                !raw.indices.all { raw[it] == partial.bytes[it] }) throw error
            return null
        }
        ensure(current.owner == own || current.owner == SEED, "交换目录已属于另一台手机，请使用专用目录。")
        return current
    }

    private fun writeDestination(context: Context, uri: Uri, bytes: ByteArray) {
        val resolver = context.contentResolver
        val temp = pending(context, uri)
        writeAtomic(temp, bytes)
        val output = try { resolver.openOutputStream(uri, "wt") }
            catch (_: FileNotFoundException) { resolver.openOutputStream(uri, "rwt") }
        (output ?: throw IOException("文件提供方不支持写入。")).use { it.write(bytes) }
        ensure(read(resolver, uri).contentEquals(bytes), "交换文件的回读校验失败，稍后会重试。")
        temp.delete()
    }

    internal fun recordFailure(context: Context, error: Exception) { record(context, errorMessage(error)) }
}

class LearningWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        if (!ExchangeAccess.enabled(applicationContext.packageName)) return Result.success()
        val usb = inputData.getBoolean("usb", false)
        if (PrivacyControls.enabled || if (usb) !LearningSync.usbAutomatic(applicationContext) ||
            LearningSync.usbFolderName(applicationContext) == null else !LearningSync.connected(applicationContext)
        ) return Result.success()
        if (PrivacyControls.keyboardActive) return Result.retry()
        return try {
            if (usb) LearningSync.usb(applicationContext) else LearningSync.drive(applicationContext)
            Result.success()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            LearningSync.recordFailure(applicationContext, error)
            if (usb && error is SecurityException) Result.success() else Result.retry()
        }
    }
}
