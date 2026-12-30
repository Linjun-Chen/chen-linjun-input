// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/** Only the header's Try button creates a return point. No editor text or selection is stored. */
internal class PracticeReturn {
    private var origin: Int? = null
    private var shown = false
    private var returning = false

    fun start(y: Int, visible: Boolean) {
        clear()
        if (!visible) origin = y.coerceAtLeast(0)
    }

    fun onIme(visible: Boolean): Boolean {
        if (origin == null) return false
        if (visible) {
            shown = true
            returning = false
        } else if (shown && !returning) {
            returning = true
            return true
        }
        return false
    }

    fun take(visible: Boolean): Int? {
        if (!returning || visible) return null
        return origin.also { clear() }
    }

    fun clear() {
        origin = null
        shown = false
        returning = false
    }
}
