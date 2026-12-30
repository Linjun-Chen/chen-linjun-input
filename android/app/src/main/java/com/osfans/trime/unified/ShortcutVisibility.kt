// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

internal data class ShortcutVisibility(val full: Boolean, val fly: Boolean) {
    fun preferFly(savedFirst: Boolean) = fly && savedFirst

    companion object {
        fun forEditor(
            text: Boolean, password: Boolean, privateMode: Boolean, noLearning: Boolean,
            full: Boolean, fly: Boolean,
        ) = if (text && !password && !privateMode && !noLearning) {
            ShortcutVisibility(full, fly)
        } else {
            ShortcutVisibility(false, false)
        }
    }
}
