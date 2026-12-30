// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/**
 * Fixed categories only. No exception messages, class names, package names,
 * file paths, user text, timestamps from events or stack frames.
 */
internal enum class ExitCategory(val code: Int, val zh: String, val en: String) {
    MEMORY(1, "内存不足", "Low memory"),
    STORAGE(2, "文件读写", "File access"),
    PERMISSION(3, "权限", "Permission"),
    STATE(4, "运行状态", "Unexpected state"),
    RESOURCE(5, "组件加载", "Component loading"),
    OTHER(6, "其他", "Other");

    companion object {
        private class Reported(val category: ExitCategory) :
            IllegalStateException("Keyboard stopped (E" + category.code + ")")

        fun of(error: Throwable): ExitCategory = when (error) {
            is Reported -> error.category
            is OutOfMemoryError -> MEMORY
            is java.io.IOException -> STORAGE
            is SecurityException -> PERMISSION
            is IllegalStateException, is IllegalArgumentException -> STATE
            is LinkageError -> RESOURCE
            else -> OTHER
        }

        fun from(code: Int): ExitCategory? = entries.firstOrNull { it.code == code }

        /** Report a stable failure to Android without passing the original error to our handler. */
        fun systemFailure(category: ExitCategory): RuntimeException =
            Reported(category).apply {
                stackTrace = emptyArray()
            }
    }
}
