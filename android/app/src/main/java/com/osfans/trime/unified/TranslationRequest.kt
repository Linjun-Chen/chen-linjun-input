// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

/**
 * Main-thread gate for an offline translation. A native model can finish
 * after the user edits the source. Neither text nor a text hash is needed.
 */
internal class TranslationRequest {
    class Ticket internal constructor()
    private var pending: Ticket? = null
    private var current: Ticket? = null
    var canCopy: Boolean = false
        private set

    fun invalidate() {
        current = null
        canCopy = false
    }

    fun begin(): Ticket? {
        if (pending != null) return null
        invalidate()
        return Ticket().also {
            pending = it
            current = it
        }
    }

    /** True iff the returned text or error still describes the visible source. */
    fun complete(ticket: Ticket, success: Boolean): Boolean {
        if (ticket !== pending) return false
        pending = null
        if (current !== ticket) return false
        current = null
        canCopy = success
        return true
    }
}
