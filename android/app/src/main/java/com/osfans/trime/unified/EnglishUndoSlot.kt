// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/**
 * A stable location for Undo and then a non-actionable status. A timeout drops the
 * pending spelling and editor reference. Only a numeric cursor survives until
 * movement, another edit, or the normal end-of-input reset.
 */
internal class EnglishUndoSlot<T : Any> {
    private var cursor: Int? = null
    var action: T? = null
        private set
    val occupied get() = cursor != null

    fun show(offer: T, position: Int) {
        action = offer
        cursor = position
    }

    fun expire(expected: T): Boolean {
        if (expected !== action) return false
        action = null
        return true
    }

    fun at(start: Int, end: Int): Boolean = start == end && cursor == start

    fun clear() {
        action = null
        cursor = null
    }
}
