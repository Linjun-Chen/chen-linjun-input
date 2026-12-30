// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified

import android.view.inputmethod.EditorInfo
import com.osfans.trime.ime.core.TrimeInputMethodService
import java.lang.ref.WeakReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Same-process only. The practice screen can request one immutable example,
 * never pass text or command a keyboard in another app. Main thread only.
 */
internal object PracticeDraft {
    const val EXAMPLE = "他同意了。"
    const val GOAL = "她同意了。"
    private val session = PracticeHost<TrimeInputMethodService>()

    fun accepts(
        own: Boolean, uid: Int, targetUid: Int, marker: String?, type: Int, flags: Int,
        field: Int, wanted: Int, blocked: Boolean,
    ): Boolean = uid >= 0 && uid == targetUid && field > 0 && field == wanted &&
        flags and EditorInfo.IME_FLAG_NO_EXTRACT_UI != 0 &&
        PrivacyControls.practiceReadings(own, marker, type, flags, blocked)

    // Only visibility travels out of the keyboard. No draft, editor context,
    // Activity or callback is stored here.
    val visible = session.visible
    fun bind(service: TrimeInputMethodService, practice: Boolean) = session.bind(service, practice)
    fun unbind(service: TrimeInputMethodService) = session.unbind(service)
    fun setShown(service: TrimeInputMethodService, visible: Boolean) = session.setShown(service, visible)
    fun start(id: Int): Boolean = session.ready()?.openPracticeDraft(id) == true
}

internal class PracticeHost<T : Any> {
    private var host: WeakReference<T>? = null
    private val shown = MutableStateFlow(false)
    val visible = shown.asStateFlow()

    fun bind(service: T, practice: Boolean) {
        val reset = !practice || host?.get() !== service
        host = if (practice) WeakReference(service) else null
        if (reset) shown.value = false
    }

    fun unbind(service: T) {
        if (host?.get() !== service) return
        host = null
        shown.value = false
    }

    fun setShown(service: T, visible: Boolean) {
        if (host?.get() === service) shown.value = visible
    }

    fun ready(): T? = if (shown.value) null else host?.get()
}
