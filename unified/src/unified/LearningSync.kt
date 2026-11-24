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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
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

internal suspend fun RimeSession.awaitKeyboardProfile() = withTimeoutOrNull(300_000) {
    // Trime's dispatcher can accept jobs while librime is still deploying the initial schemas.
    while (!runOnReady { !isEmpty() && enabledSchemata().isNotEmpty() }) delay(350)
    true
} == true

object LearningSync {
    private const val WORK = "unified-drive-learning"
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

    private enum class Dictionary(val database: String, val inbound: String) {
        CHINESE("rime_ice", "电脑-中文.rimesnap"), ENGLISH("personal_english", "电脑-英文.rimesnap");

        val outbound get() = "$database.userdb.txt"

        fun empty() = ("# Rime user dictionary\n#@/db_name\t$database\n#@/db_type\tuserdb\n" +
            "#@/tick\t0\n#@/user_id\t$SEED\n").encodeToByteArray()
    }

    private data class Snapshot(val bytes: ByteArray, val owner: String, val tick: Long)
    private data class PairOfFiles(val inbound: Uri, val outbound: Uri?)

    fun connected(context: Context) = prefs(context).contains("drive_owner")

    fun lastResult(context: Context) = prefs(context).getString("last_result", "").orEmpty()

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
        val tree = savedUsbTree(context) ?: return null
        if (!hasUsbGrant(context.contentResolver, tree)) return null
        return prefs(context).getString(USB_NAME, "已选文件夹")
    }

    suspend fun usb(context: Context, chosenTree: Uri? = null): String = serialized {
        val resolver = context.contentResolver
        val tree = chosenTree ?: savedUsbTree(context) ?: throw IOException("请先选择交换文件夹。")
        ensure(chosenTree != null || hasUsbGrant(resolver, tree), "交换文件夹授权已失效，请重新选择。")
        val root = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val children = children(resolver, root)
        val files = Dictionary.entries.associateWith {
            PairOfFiles(children[it.inbound] ?: throw IOException("目录缺少 ${it.inbound}。"), children[it.outbound])
        }
        val result = exchange(context, files, null, root)
        if (chosenTree == null || rememberUsbFolder(context, tree, root)) result
        else record(context, "$result 如需再次使用这个目录，请重新选择文件夹。")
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

    private suspend fun exchange(
        context: Context,
        files: Map<Dictionary, PairOfFiles>,
        expectedOwner: String?,
        usbRoot: Uri?,
    ): String {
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
            val updates = incoming.mapValues { (dict, next) ->
                val path = desktop.resolve(dict.outbound)
                val previous = if (path.isFile) parse(read(path.inputStream()), dict) else null
                ensure(previous == null || previous.owner == owner && previous.tick <= next.tick,
                    "电脑快照早于手机已收到的版本，请先更新电脑快照。")
                previous?.bytes?.contentEquals(next.bytes) != true
            }
            val oldOutputs = files.mapValues { (dict, urls) ->
                urls.outbound?.let { readDestination(context, it, dict, own) }
            }
            for ((dictionary, changed) in updates) {
                if (changed) writeAtomic(desktop.resolve(dictionary.outbound), incoming.getValue(dictionary).bytes)
            }
            ensure(session.runOnReady { syncUserData() }, "Rime 未能完成词频合并，请稍后重试。")

            val exports = Dictionary.entries.associateWith { dict ->
                val path = sync.resolve(own).resolve(dict.outbound)
                val local = if (path.isFile) parse(read(path.inputStream()), dict) else null
                ensure(local == null || local.owner == own, "本地导出的词频设备身份异常。")
                val old = oldOutputs[dict]
                ensure(old == null || old.owner == SEED || local != null && local.tick >= old.tick,
                    "交换目录中的手机词频更新，请先恢复该设备的记录。")
                local
            }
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
            return record(context, "电脑中英文词频已合并。$coverage" + if (usbRoot == null) "Drive 会继续上传。" else "")
        } finally {
            RimeDaemon.destroySession(sessionName)
        }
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

    private fun parse(raw: ByteArray, dict: Dictionary, envelope: Boolean = false): Snapshot {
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
        val tick = metadata["tick"]?.toLongOrNull() ?: -1
        val owner = metadata["user_id"].orEmpty()
        ensure(metadata["db_name"] == dict.database && metadata["db_type"] == "userdb" &&
            identity.matches(owner) && tick >= 0 && (owner != SEED || tick == 0L && rows == 0), "词频快照的语言、设备或版本无效。")
        return Snapshot(bytes, owner, tick)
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
        if (!LearningSync.connected(applicationContext)) return Result.success()
        return try {
            LearningSync.drive(applicationContext)
            Result.success()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            LearningSync.recordFailure(applicationContext, error)
            Result.retry()
        }
    }
}
