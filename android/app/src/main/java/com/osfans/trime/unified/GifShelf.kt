// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import android.content.ClipDescription
import com.osfans.trime.R
import java.io.File
import java.security.MessageDigest

class GifFileProvider : FileProvider(R.xml.unified_gif_paths)

internal object GifShelf {
    private const val LIMIT = 12
    private const val MAX_BYTES = 2 * 1024 * 1024
    private val filename = Regex("[a-f0-9]{64}\\.gif")

    private fun folder(context: Context) = context.filesDir.resolve("keyboard-gifs")

    fun entries(context: Context): List<File> = folder(context).listFiles()
        ?.filter { it.isFile && filename.matches(it.name) }
        ?.sortedByDescending { it.lastModified() }.orEmpty()

    @Synchronized
    fun import(context: Context, uri: Uri): String {
        val files = folder(context)
        val bytes = requireNotNull(context.contentResolver.openInputStream(uri)) { "无法读取所选 GIF。" }
            .use { readBounded(it, MAX_BYTES) }
        val header = bytes.take(6).toByteArray().toString(Charsets.US_ASCII)
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        require(header in setOf("GIF87a", "GIF89a") && options.outMimeType == "image/gif" &&
            options.outWidth in 1..1920 && options.outHeight in 1..1920 && bytes.lastOrNull() == 0x3b.toByte()
        ) { "请选择完整的 GIF，单边最大 1920 像素。" }
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val target = files.resolve("$hash.gif")
        if (target.isFile) return "这个 GIF 已经在本机收藏。"
        require(entries(context).size < LIMIT) { "本机最多收藏 $LIMIT 个 GIF。请先移除一个。" }
        if (!files.isDirectory) check(files.mkdirs()) { "无法创建本机 GIF 收藏夹。" }
        val temp = File.createTempFile("incoming-", ".tmp", files)
        try {
            temp.writeBytes(bytes)
            check(temp.renameTo(target)) { "保存 GIF 失败。" }
        } finally {
            temp.delete()
        }
        return "已添加 GIF。打开键盘工具即可使用。"
    }

    fun thumbnail(file: File): Bitmap? = BitmapFactory.decodeFile(file.path,
        BitmapFactory.Options().apply { inSampleSize = 8 })

    fun accepts(editor: EditorInfo?): Boolean = editor != null && !PrivacyControls.password(editor) &&
        EditorInfoCompat.getContentMimeTypes(editor).any { ClipDescription.compareMimeTypes("image/gif", it) }

    fun insert(context: Context, editor: EditorInfo, connection: InputConnection, file: File): Boolean {
        if (!accepts(editor) || file !in entries(context)) return false
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.gifs", file)
        val content = InputContentInfoCompat(uri, ClipDescription("GIF", arrayOf("image/gif")), null)
        return InputConnectionCompat.commitContent(connection, editor, content,
            InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)
    }
}
